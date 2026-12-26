package io.github.vidwathnkaranth.songnotes.core.storage

import java.time.format.DateTimeFormatter
import java.time.LocalDateTime
import io.github.vidwathnkaranth.songnotes.core.model.AudioTrack
import io.github.vidwathnkaranth.songnotes.core.model.FileJson
import io.github.vidwathnkaranth.songnotes.core.model.LibraryFile
import io.github.vidwathnkaranth.songnotes.core.model.MusicLink
import io.github.vidwathnkaranth.songnotes.core.model.Page
import io.github.vidwathnkaranth.songnotes.core.model.SCHEMA_VERSION
import io.github.vidwathnkaranth.songnotes.core.model.Setlist
import io.github.vidwathnkaranth.songnotes.core.model.SetlistFile
import io.github.vidwathnkaranth.songnotes.core.model.Song
import io.github.vidwathnkaranth.songnotes.core.model.SongFile
import io.github.vidwathnkaranth.songnotes.core.model.isLyrics
import io.github.vidwathnkaranth.songnotes.core.model.lyricPages
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationException
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()

/** A file waiting to be copied into a song. */
class NewFile(val name: String, val open: () -> InputStream)

/** One thing in the trash. [name] is the file or folder name inside `.trash`. */
data class Trashed(val name: String, val deletedAt: Long, val kind: Kind, val songId: String?, val title: String) {
    enum class Kind { song, setlist, page, audio }
}

/**
 * Reads and writes the library folder. The folder is the master copy.
 * Not thread-safe: [Library] makes sure only one write runs at a time.
 */
class LibraryStore(
    private val tree: Tree,
    private val pdfPageCount: (path: String) -> Int,
    private val now: () -> Long = System::currentTimeMillis,
) {
    // ---- opening ----

    fun isLibrary() = tree.list("")?.any { it.name == LIBRARY || (it.name == SONGS && it.isFolder) } == true

    /** True when a newer version of the app made this library, so nothing in it may be changed. */
    var readOnly = false
        private set

    fun openOrCreate() {
        val names = tree.list("")?.map { it.name } ?: throw FileNotFoundException("The library folder is gone")
        if (LIBRARY in names) {
            val file = runCatching { parse(LibraryFile.serializer(), tree.readText(LIBRARY)) }.getOrNull()
            readOnly = file is Parsed.Newer
            // A damaged library.json holds nothing we need, so it is safe to write again below.
            if (file != null && file !is Parsed.Damaged) return
        }
        tree.writeText(LIBRARY, FileJson.encodeToString(LibraryFile.serializer(), LibraryFile(id = newId())))
        tree.makeFolder(SONGS)
        tree.makeFolder(SETLISTS)
    }

    fun songFolders(): List<String> = tree.list(SONGS).orEmpty().filter { it.isFolder }.map { it.name }

    /**
     * Loads one song. Falls back to the backup, then to rebuilding from the files themselves.
     * [report] receives a sentence for the user when something had to be repaired.
     */
    fun loadSong(folder: String, report: (String) -> Unit = {}): Song? {
        val path = "$SONGS/$folder"
        val names = tree.list(path)?.map { it.name } ?: return null
        val main = if (SONG in names) read(SongFile.serializer(), "$path/$SONG") else Parsed.Damaged
        when (main) {
            is Parsed.Good -> return Song(folder, main.value, readOnly)
            is Parsed.Newer -> return Song(
                folder, main.value ?: SongFile(id = "newer-$folder", title = folder), readOnly = true,
            )
            Parsed.Damaged -> Unit
        }
        val backup = if (BACKUP in names) read(SongFile.serializer(), "$path/$BACKUP") else Parsed.Damaged
        if (backup is Parsed.Good) {
            if (!readOnly) tree.writeText("$path/$SONG", encode(SongFile.serializer(), backup.value))
            report("“${backup.value.title}” was restored from its backup.")
            return Song(folder, backup.value, readOnly)
        }
        if (backup is Parsed.Newer) return Song(
            folder, backup.value ?: SongFile(id = "newer-$folder", title = folder), readOnly = true,
        )
        return rebuild(folder, names, report)
    }

    private fun rebuild(folder: String, names: List<String>, report: (String) -> Unit): Song? {
        val path = "$SONGS/$folder"
        val pages = files("$path/pages").flatMap { name ->
            val file = "pages/$name"
            pagesOf("$path/$file", file)
        }
        val audio = files("$path/audio").map { AudioTrack(newId(), "audio/$it", it.substringBeforeLast('.'), now()) }
        if (pages.isEmpty() && audio.isEmpty() && SONG !in names) return null
        val song = SongFile(id = newId(), title = folder, added = now(), pages = pages, audio = audio)
        if (!readOnly) {
            if (SONG in names) tree.move("$path/$SONG", "$path/song.damaged.${now()}.json")
            tree.writeText("$path/$SONG", encode(SongFile.serializer(), song))
        }
        report("“$folder” was rebuilt from its files. Check the page order.")
        return Song(folder, song, readOnly)
    }

    /** One page for a photo, several for a PDF or long lyrics. */
    private fun pagesOf(path: String, file: String): List<Page> {
        val count = runCatching { if (file.isPdf()) pdfPageCount(path) else if (file.isLyrics()) lyricPages(tree.readText(path)).size else 0 }.getOrDefault(1)
        return if (count == 0) listOf(Page(newId(), file)) else List(count) { Page(newId(), file, it) }
    }

    private fun files(path: String) =
        tree.list(path).orEmpty().filter { !it.isFolder && !it.name.startsWith(".") }.map { it.name }.sortedWith(NaturalOrder)

    fun loadSetlists(report: (String) -> Unit = {}): List<Setlist> {
        val names = tree.list(SETLISTS).orEmpty().filter { !it.isFolder }.map { it.name }.toSet()
        val mains = names.filter { it.endsWith(".json") }.toSet()
        // A backup without its main file means a save was cut off at the worst moment.
        val orphans = names.filter { it.endsWith(".json.bak") }.map { it.removeSuffix(".bak") }.toSet() - mains
        return (mains + orphans).mapNotNull { name ->
            val main = if (name in mains) read(SetlistFile.serializer(), "$SETLISTS/$name") else Parsed.Damaged
            when (main) {
                is Parsed.Good -> Setlist(name, main.value, readOnly)
                is Parsed.Newer -> main.value?.let { Setlist(name, it, readOnly = true) }
                Parsed.Damaged -> {
                    val backup = if ("$name.bak" in names) read(SetlistFile.serializer(), "$SETLISTS/$name.bak") else Parsed.Damaged
                    if (backup is Parsed.Good) {
                        if (!readOnly) tree.writeText("$SETLISTS/$name", encode(SetlistFile.serializer(), backup.value))
                        report("The setlist “${backup.value.title}” was restored from its backup.")
                        Setlist(name, backup.value, readOnly)
                    } else {
                        report("The setlist “${name.removeSuffix(".json")}” is damaged and could not be opened.")
                        null
                    }
                }
            }
        }
    }

    // ---- saving ----

    fun saveSong(song: Song) {
        check(!song.readOnly) { "Read-only" }
        save("${song.path}/$SONG", "${song.path}/$BACKUP", SongFile.serializer(), song.data.copy(schemaVersion = SCHEMA_VERSION))
    }

    fun saveSetlist(setlist: Setlist) {
        check(!setlist.readOnly) { "Read-only" }
        val path = "$SETLISTS/${setlist.file}"
        tree.makeFolder(SETLISTS)
        save(path, "$path.bak", SetlistFile.serializer(), setlist.data.copy(schemaVersion = SCHEMA_VERSION))
    }

    private fun <T> save(path: String, backup: String, format: kotlinx.serialization.KSerializer<T>, value: T) {
        // Only a readable file may replace the backup, or one bad save would ruin both copies.
        val current = try { tree.readText(path) } catch (_: FileNotFoundException) { null }
        when (current?.let { parse(format, it) }) {
            is Parsed.Good -> tree.writeText(backup, current)
            is Parsed.Newer -> throw IOException("This file was made by a newer version of the app")
            else -> Unit
        }
        tree.writeText(path, encode(format, value))
    }

    /** Creates the song's folder with [files] inside it. On any failure nothing is left behind. */
    fun createSong(title: String, tags: List<String>, files: List<NewFile>, pages: (names: List<String>) -> List<Page>): Song {
        val folder = freeName(SONGS, safeName(title).ifEmpty { "Song" })
        val path = "$SONGS/$folder"
        tree.makeFolder(SONGS)
        try {
            tree.makeFolder(path)
            val copied = copyInto("$path/pages", files)
            val data = SongFile(id = newId(), title = title.trim(), tags = tags, added = now(), pages = pages(copied))
            return Song(folder, data).also(::saveSong)
        } catch (e: Throwable) {
            quietly { tree.delete(path) }
            throw e
        }
    }

    /** Copies [files] into the song and saves it. On any failure the song stays as it was. */
    fun addFiles(song: Song, sub: String, files: List<NewFile>, change: (song: SongFile, names: List<String>) -> SongFile): Song {
        val dir = "${song.path}/$sub"
        val copied = copyInto(dir, files)
        try {
            return song.copy(data = change(song.data, copied)).also(::saveSong)
        } catch (e: Throwable) {
            copied.forEach { quietly { tree.delete("$dir/$it") } }
            throw e
        }
    }

    /**
     * Saves lyrics as a text file with one page or more. With [old], they take that file's place in the page order.
     * The new file is safely there before the old one goes to the trash.
     */
    fun saveLyrics(song: Song, old: String?, text: String): Song {
        val next = addFiles(song, "pages", listOf(NewFile("Lyrics ${LocalDateTime.now().format(LYRICS_TIME)}.txt") { text.byteInputStream() })) { data, names ->
            val before = data.pages.filter { old != null && it.file == old }
            // Ids stay, so ticks and setlists still mean the same page.
            val pages = List(lyricPages(text).size) { Page(before.getOrNull(it)?.id ?: newId(), "pages/${names[0]}", it) }
            val at = data.pages.indexOfFirst { it.file == old }.takeIf { it >= 0 } ?: data.pages.size
            val unticked = before.isNotEmpty() && before.last().id in data.hidden
            data.copy(
                pages = data.pages.take(at) + pages + data.pages.drop(at).filter { it.file != old },
                hidden = if (unticked) data.hidden + pages.drop(before.size).map { it.id } else data.hidden,
            )
        }
        if (old != null) quietly { trash("${song.path}/$old", Trashed.Kind.page, song.id, old.leaf()) }
        return next
    }

    fun readLyrics(song: Song, file: String): String = tree.readText("${song.path}/$file")

    private fun copyInto(dir: String, files: List<NewFile>): List<String> {
        tree.makeFolder(dir)
        val done = mutableListOf<String>()
        try {
            for (file in files) {
                val name = freeName(dir, safeName(file.name).ifEmpty { "file" })
                done += name
                file.open().use { input -> tree.write("$dir/$name") { input.copyTo(it, 256 * 1024) } }
            }
        } catch (e: Throwable) {
            done.forEach { quietly { tree.delete("$dir/$it") } }
            throw e
        }
        return done
    }

    fun createSetlist(data: SetlistFile): Setlist {
        tree.makeFolder(SETLISTS)
        val base = safeName(data.title).ifEmpty { "Setlist" }
        return Setlist(freeName(SETLISTS, "$base.json"), data).also(::saveSetlist)
    }

    // ---- trash ----

    fun trashSong(song: Song) = trash(song.path, Trashed.Kind.song, "", song.folder)

    fun trashSetlist(setlist: Setlist) {
        trash("$SETLISTS/${setlist.file}", Trashed.Kind.setlist, "", setlist.file)
        tree.delete("$SETLISTS/${setlist.file}.bak")
    }

    /** Saves the song without these pages, then moves files nothing uses any more to the trash. */
    fun removePages(song: Song, ids: Set<String>): Song {
        val next = song.copy(data = song.data.copy(pages = song.pages.filter { it.id !in ids }))
        saveSong(next)
        val stillUsed = next.pages.map { it.file }.toSet()
        song.pages.map { it.file }.distinct().filter { it !in stillUsed }.forEach { file ->
            quietly { trash("${song.path}/$file", Trashed.Kind.page, song.id, file.leaf()) }
        }
        return next
    }

    fun removeAudio(song: Song, track: AudioTrack): Song {
        val next = song.copy(data = song.data.copy(audio = song.audio - track))
        saveSong(next)
        quietly { trash("${song.path}/${track.file}", Trashed.Kind.audio, song.id, track.file.leaf()) }
        return next
    }

    /** Fills in a music link that is already in the song. An older cover goes once nothing needs it. */
    fun saveCard(song: Song, link: MusicLink, picture: NewFile?): Song {
        val old = song.links.find { it.id == link.id } ?: return song
        val next = addFiles(song, "covers", listOfNotNull(picture)) { data, names ->
            val new = link.copy(cover = names.firstOrNull()?.let { "covers/$it" } ?: old.cover)
            data.copy(links = data.links.map { if (it.id == link.id) new else it })
        }
        if (picture != null) old.cover?.let { quietly { tree.delete("${song.path}/$it") } }
        return next
    }

    /** The cover is only a copy of what the music service shows, so it does not go to the trash. */
    fun removeLink(song: Song, link: MusicLink): Song {
        val next = song.copy(data = song.data.copy(links = song.links.filter { it.id != link.id }))
        saveSong(next)
        link.cover?.let { quietly { tree.delete("${song.path}/$it") } }
        return next
    }

    private fun trash(path: String, kind: Trashed.Kind, songId: String, name: String) {
        tree.makeFolder(TRASH)
        // Everything needed to put it back is in the name, so there is no extra file to lose.
        var stamp = now()
        val taken = tree.list(TRASH).orEmpty().map { it.name.substringBefore(SEP) }.toSet()
        while (stamp.toString() in taken) stamp++
        tree.move(path, "$TRASH/$stamp$SEP$kind$SEP$songId$SEP$name")
    }

    fun listTrash(): List<Trashed> = tree.list(TRASH).orEmpty().mapNotNull { entry ->
        val part = entry.name.split(SEP, limit = 4)
        val kind = Trashed.Kind.entries.find { it.name == part.getOrNull(1) }
        val time = part[0].toLongOrNull()
        if (part.size < 4 || kind == null || time == null) null
        else Trashed(entry.name, time, kind, part[2].ifEmpty { null }, part[3].removeSuffix(".json"))
    }.sortedByDescending { it.deletedAt }

    /** Puts something back. [songs] is needed to find the song a page or recording belongs to. */
    fun restore(item: Trashed, songs: List<Song>) {
        val from = "$TRASH/${item.name}"
        val name = item.name.split(SEP, limit = 4)[3]
        when (item.kind) {
            Trashed.Kind.song -> tree.move(from, "$SONGS/${freeName(SONGS, name)}")
            Trashed.Kind.setlist -> tree.move(from, "$SETLISTS/${freeName(SETLISTS, name)}")
            Trashed.Kind.page, Trashed.Kind.audio -> {
                val song = songs.find { it.id == item.songId }
                    ?: throw IOException("Restore the song first, then this file.")
                val sub = if (item.kind == Trashed.Kind.page) "pages" else "audio"
                val free = freeName("${song.path}/$sub", name)
                tree.move(from, "${song.path}/$sub/$free")
                val file = "$sub/$free"
                val data = if (item.kind == Trashed.Kind.audio) {
                    song.data.copy(audio = song.audio + AudioTrack(newId(), file, free.substringBeforeLast('.'), now()))
                } else {
                    song.data.copy(pages = song.pages + pagesOf("${song.path}/$file", file))
                }
                saveSong(song.copy(data = data))
            }
        }
    }

    fun deleteForever(item: Trashed) = tree.delete("$TRASH/${item.name}")

    fun purgeTrash() {
        if (readOnly) return
        listTrash().filter { now() - it.deletedAt > TRASH_DAYS * 24L * 60 * 60 * 1000 }.forEach(::deleteForever)
    }

    // ---- helpers ----

    /** For tidying up, where a failure must not hide the real error or undo a finished save. */
    private inline fun quietly(block: () -> Unit) {
        try { block() } catch (_: IOException) { }
    }

    private fun freeName(dir: String, wanted: String): String {
        val taken = tree.list(dir).orEmpty().map { it.name.lowercase() }.toSet()
        if (wanted.lowercase() !in taken) return wanted
        val dot = wanted.lastIndexOf('.').takeIf { it > 0 } ?: wanted.length
        return generateSequence(2) { it + 1 }
            .map { "${wanted.substring(0, dot)} $it${wanted.substring(dot)}" }
            .first { it.lowercase() !in taken }
    }

    private sealed interface Parsed<out T> {
        data class Good<T>(val value: T) : Parsed<T>
        /** Written by a newer app. [value] is whatever could still be understood. */
        data class Newer<T>(val value: T?) : Parsed<T>
        data object Damaged : Parsed<Nothing>
    }

    /** An unreadable disk is not a damaged file, so real read errors are passed on, not repaired. */
    private fun <T> read(format: DeserializationStrategy<T>, path: String) = parse(format, tree.readText(path))

    private fun <T> parse(format: DeserializationStrategy<T>, text: String): Parsed<T> = try {
        val json = FileJson.parseToJsonElement(text).jsonObject
        val version = json["schemaVersion"]?.jsonPrimitive?.int ?: SCHEMA_VERSION
        if (version > SCHEMA_VERSION) {
            Parsed.Newer(runCatching { FileJson.decodeFromJsonElement(format, json) }.getOrNull())
        } else {
            Parsed.Good(FileJson.decodeFromJsonElement(format, json))
        }
    } catch (_: SerializationException) {
        Parsed.Damaged
    } catch (_: IllegalArgumentException) {
        Parsed.Damaged
    }

    private fun <T> encode(format: SerializationStrategy<T>, value: T) = FileJson.encodeToString(format, value)

    companion object {
        const val LIBRARY = "library.json"
        const val SONGS = "Songs"
        const val SETLISTS = "Setlists"
        const val TRASH = ".trash"
        const val SONG = "song.json"
        const val BACKUP = "song.json.bak"
        const val TRASH_DAYS = 30
        private const val SEP = "~"

        fun String.isPdf() = endsWith(".pdf", ignoreCase = true)

        /** A name that is never used twice, because pictures of pages are remembered by file name. */
        private val LYRICS_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HHmmss")

        /** Keeps every script and everything else a file system allows. */
        fun safeName(name: String) = name
            .map { if (it in "\\/:*?\"<>|~" || it.isISOControl()) ' ' else it }.joinToString("")
            .replace(Regex("\\s+"), " ").trim().trimStart('.').trimEnd('.', ' ')
            .let { if (it.length <= 80) it else shorten(it) }

        private fun shorten(name: String): String {
            val ext = name.substringAfterLast('.', "").takeIf { it.length in 1..5 }?.let { ".$it" }.orEmpty()
            return name.take(80 - ext.length).trimEnd('.', ' ') + ext
        }
    }
}

/** `page2` before `page10`. */
object NaturalOrder : Comparator<String> {
    private val parts = Regex("\\d+|\\D+")
    override fun compare(a: String, b: String): Int {
        val x = parts.findAll(a.lowercase()).map { it.value }.toList()
        val y = parts.findAll(b.lowercase()).map { it.value }.toList()
        for (i in 0 until minOf(x.size, y.size)) {
            val byNumber = x[i][0].isDigit() && y[i][0].isDigit()
            val c = if (byNumber) x[i].toBigInteger().compareTo(y[i].toBigInteger()) else x[i].compareTo(y[i])
            if (c != 0) return c
        }
        return x.size - y.size
    }
}
