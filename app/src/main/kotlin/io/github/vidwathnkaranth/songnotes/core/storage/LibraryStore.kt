package io.github.vidwathnkaranth.songnotes.core.storage

import java.security.MessageDigest
import io.github.vidwathnkaranth.songnotes.core.model.PLAIN_VERSION
import java.time.format.DateTimeFormatter
import java.time.LocalDateTime
import io.github.vidwathnkaranth.songnotes.core.model.AudioTrack
import io.github.vidwathnkaranth.songnotes.core.model.Edit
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
import io.github.vidwathnkaranth.songnotes.core.model.musicLink
import io.github.vidwathnkaranth.songnotes.core.model.youtubeLink
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationException
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.EOFException
import java.io.File
import java.io.FileNotFoundException
import java.io.FilterOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

fun newId(): String = UUID.randomUUID().toString()

/** A problem described in words for the user. */
class Told(message: String, cause: Throwable? = null) : IOException(message, cause)

/** A file waiting to be copied into a song. */
class NewFile(val name: String, val open: () -> InputStream)

/** One thing in the trash. [name] is the file or folder name inside `.trash`. */
data class Trashed(val name: String, val deletedAt: Long, val kind: Kind, val songId: String?, val title: String) {
    enum class Kind { song, setlist, page, audio, picture }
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
            // Unreadable just now is not damaged: writing over it would lose the order of the songs.
            if (file !is Parsed.Damaged) return
        }
        val backup = if (LIBRARY_BACKUP in names) read(LibraryFile.serializer(), LIBRARY_BACKUP) as? Parsed.Good else null
        tree.writeText(LIBRARY, encode(LibraryFile.serializer(), backup?.value ?: LibraryFile(id = newId())))
        tree.makeFolder(SONGS)
        tree.makeFolder(SETLISTS)
    }

    /** The user's own order of the songs, by id. */
    fun loadOrder(): List<String> = (read(LibraryFile.serializer(), LIBRARY) as? Parsed.Good)?.value?.order.orEmpty()

    fun saveOrder(ids: List<String>) {
        check(!readOnly) { "Read-only" }
        val now = (read(LibraryFile.serializer(), LIBRARY) as? Parsed.Good)?.value ?: throw IOException("library.json is damaged")
        save(LIBRARY, LIBRARY_BACKUP, LibraryFile.serializer(), now.copy(order = ids))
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
            // Versions 1.0.4 to 1.0.7 could import a song without its name. The folder’s name is better than nothing.
            is Parsed.Good -> return Song(folder, main.value.let { if (it.title.isBlank()) it.copy(title = folder) else it }, readOnly)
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
        val song = SongFile(id = newId(), title = folder, added = now(), pages = pages, audio = audio, picture = files("$path/covers").lastOrNull { it.startsWith(PICTURE) }?.let { "covers/$it" })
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
        save("${song.path}/$SONG", "${song.path}/$BACKUP", SongFile.serializer(), song.data.copy(schemaVersion = song.data.needs))
    }

    fun saveSetlist(setlist: Setlist) {
        check(!setlist.readOnly) { "Read-only" }
        val path = "$SETLISTS/${setlist.file}"
        tree.makeFolder(SETLISTS)
        save(path, "$path.bak", SetlistFile.serializer(), setlist.data.copy(schemaVersion = PLAIN_VERSION))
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
     * Saves lyrics as a text file with one page or more, or as one long page when they [scroll]. With [old], they take that file's place in the page order.
     * The new file is safely there before the old one goes to the trash.
     */
    fun saveLyrics(song: Song, old: String?, text: String, scroll: Boolean = false): Song {
        val oldText = old?.let { runCatching { readLyrics(song, it) }.getOrNull() }
        val next = addFiles(song, "pages", listOf(NewFile("Lyrics ${LocalDateTime.now().format(LYRICS_TIME)}.txt") { text.byteInputStream() })) { data, names -> withLyrics(data, old, "pages/${names[0]}", text, scroll, oldText) }
        if (old != null) quietly { trash("${song.path}/$old", Trashed.Kind.page, song.id, old.leaf()) }
        return next
    }

    /** Shows lyrics as one long page, or as single pages again. The text file stays as it is. */
    fun scrollLyrics(song: Song, file: String, scroll: Boolean): Song =
        song.copy(data = withLyrics(song.data, file, file, readLyrics(song, file), scroll)).also(::saveSong)

    /** Puts the pages of the lyrics in [file] where those of [old] were, or last. */
    private fun withLyrics(data: SongFile, old: String?, file: String, text: String, scroll: Boolean, oldText: String? = null): SongFile {
        val before = data.pages.filter { old != null && it.file == old }
        // Ids stay, so ticks and setlists still mean the same page.
        // Writing stays too, but only while the page keeps its shape. The screens ask before it would go.
        val sameShape = before.firstOrNull()?.scrolls == scroll
        val split = sameShape && !scroll
        // A page the user removed from these lyrics stays away while its words are still the same.
        val oldParts = if (split && oldText != null) lyricPages(oldText) else emptyList()
        val parts = lyricPages(text).withIndex().filter { (i, words) -> words != oldParts.getOrNull(i) || before.any { it.pdfPage == i } }.map { it.index }
        val pages = (if (scroll) listOf(null) else parts.ifEmpty { lyricPages(text).indices.toList() }).mapIndexed { i, part ->
            val was = if (split) before.find { it.pdfPage == part } else before.getOrNull(i)
            Page(was?.id ?: newId(), file, part, was?.edit?.takeIf { sameShape })
        }
        val at = data.pages.indexOfFirst { it.file == old }.takeIf { it >= 0 } ?: data.pages.size
        val unticked = before.isNotEmpty() && before.last().id in data.hidden
        return data.copy(
            pages = data.pages.take(at) + pages + data.pages.drop(at).filter { it.file != old },
            hidden = when {
                // One long page shows when any part of it did.
                scroll && before.any { it.id !in data.hidden } -> data.hidden - before.map { it.id }.toSet()
                unticked -> data.hidden + (pages.map { it.id } - before.map { it.id }.toSet())
                else -> data.hidden
            },
        )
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

    // ---- export and import ----

    /** Every file the song needs, as a path inside its folder. */
    private fun filesOf(data: SongFile) =
        (data.pages.map { it.file } + data.audio.map { it.file } + data.links.mapNotNull { it.cover } + listOfNotNull(data.picture)).distinct()

    /** Packs the whole song into a zip file. What setlists show is the sender's own choice, so it stays behind. */
    fun exportSong(song: Song, out: OutputStream) = ZipOutputStream(out).use { zip ->
        zip.setLevel(Deflater.BEST_SPEED)  // photos and recordings are already small
        zip.putNextEntry(ZipEntry(SONG))
        zip.write(encode(SongFile.serializer(), song.data.copy(schemaVersion = song.data.needs, hidden = emptySet())).encodeToByteArray())
        for (file in filesOf(song.data)) {
            zip.putNextEntry(ZipEntry(file))
            val input = try { tree.open("${song.path}/$file") } catch (e: FileNotFoundException) { throw Told("“${file.leaf()}” is missing from this song’s folder, so the song was not exported.", e) }
            input.use { it.copyTo(zip, 256 * 1024) }
        }
    }

    /** Packs several songs into one file: a zip that holds the export of each song, in this order. */
    fun exportSongs(songs: List<Song>, out: OutputStream) = ZipOutputStream(out).use { zip ->
        zip.setLevel(Deflater.NO_COMPRESSION)
        // Closing one song must not close the file around it.
        val part = object : FilterOutputStream(zip) {
            override fun write(b: ByteArray, off: Int, len: Int) = zip.write(b, off, len)
            override fun close() = flush()
        }
        songs.forEachIndexed { i, song ->
            zip.putNextEntry(ZipEntry("${i + 1} ${safeName(song.title)}.zip"))
            try { exportSong(song, part) } catch (e: Told) { throw Told("“${song.title}”: ${e.message}", e) }
        }
    }

    /** Takes a file with several songs apart into [dir], one file for each song. Empty for any other file, also one that holds a single song. */
    fun splitSongs(input: InputStream, dir: File): List<File> {
        val songs = mutableListOf<File>()
        var room = MOST_BYTES
        try {
            ZipInputStream(input).use { zip ->
                for (entry in generateSequence { zip.nextEntry }.take(MOST_FILES)) {
                    if (entry.name == SONG) return emptyList()
                    // A Mac adds hidden files of its own.
                    if (!entry.name.endsWith(".zip", true) || entry.name.leaf().startsWith(".")) continue
                    // The name in the zip is never used as a place on the device.
                    val file = File(dir, "${songs.size}.zip").also { songs += it }
                    file.outputStream().use { out ->
                        val part = ByteArray(256 * 1024)
                        while (true) {
                            val n = zip.read(part)
                            if (n < 0) break
                            room -= n
                            if (room < 0) throw Told("This file is too big to import.")
                            out.write(part, 0, n)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            throw if (e is ZipException || e is EOFException || e is IllegalArgumentException) Told(CUT_OFF, e) else e
        }
        return songs
    }

    /**
     * Reads what an exported song holds, without adding it. Somebody else made this file, so nothing in it is trusted:
     * names must stay inside the song's folder, links must lead where they say, and every id is new.
     */
    fun peekSong(input: InputStream): SongFile {
        val text = try {
            ZipInputStream(input).use { zip ->
                generateSequence { zip.nextEntry }.take(MOST_FILES).firstOrNull { it.name == SONG }?.let {
                    val part = ByteArray(MOST_TEXT)
                    var size = 0
                    while (size < part.size) { val n = zip.read(part, size, part.size - size); if (n < 0) break; size += n }
                    if (size == part.size) null else part.decodeToString(0, size)
                }
            }
        } catch (_: IllegalArgumentException) { null } catch (_: ZipException) { null } ?: throw Told(NOT_A_SONG)
        val sent = when (val read = parse(SongFile.serializer(), text)) {
            is Parsed.Good -> read.value
            is Parsed.Newer -> throw Told("This song was exported by a newer version of the app. Update the app, then import it again.")
            Parsed.Damaged -> throw Told(NOT_A_SONG)
        }
        fun ok(file: String, dir: String) = file.startsWith("$dir/") && file.count { it == '/' } == 1 && '\\' !in file && file.leaf() !in listOf("", ".", "..")
        if (!sent.pages.all { ok(it.file, "pages") } || !sent.audio.all { ok(it.file, "audio") } ||
            !(sent.links.mapNotNull { it.cover } + listOfNotNull(sent.picture)).all { ok(it, "covers") } || filesOf(sent).size > MOST_FILES
        ) throw Told(NOT_A_SONG)
        return SongFile(
            id = newId(), title = sent.title.trim().take(200).ifEmpty { "Song" }, tags = sent.tags.take(50), added = now(),
            orientation = sent.orientation, timerSeconds = sent.timerSeconds.coerceIn(5, 3600), picture = sent.picture,
            pages = sent.pages.map { it.copy(id = newId(), edit = it.edit?.takeIf(Edit::isSound)) }, audio = sent.audio.map { it.copy(id = newId()) },
            videos = sent.videos.mapNotNull { v -> youtubeLink(v.url)?.let { v.copy(id = newId(), url = it) } },
            links = sent.links.mapNotNull { l -> musicLink(l.url)?.let { l.copy(id = newId(), url = it) } },
        )
    }

    /** Adds an exported song as a new one, called [title] if that is given. [open] is called twice. On any failure nothing is left behind. */
    fun importSong(title: String? = null, open: () -> InputStream): Song {
        val data = open().use(::peekSong).let { it.copy(title = title?.ifBlank { null } ?: it.title) }
        val folder = freeName(SONGS, safeName(data.title).ifEmpty { "Song" })
        val path = "$SONGS/$folder"
        val files = filesOf(data)
        tree.makeFolder(SONGS)
        try {
            tree.makeFolder(path)
            files.map { it.parent() }.distinct().forEach { tree.makeFolder("$path/$it") }
            unpack(open, files) { "$path/$it" }
            return Song(folder, data).also(::saveSong)
        } catch (e: Throwable) {
            quietly { tree.delete(path) }
            throw e
        }
    }

    /**
     * Adds what an exported song holds to a [song] that is already here, last in each list. Nothing of the song itself changes.
     * What it already has is left out, so sending a song again only brings what is new. On any failure the song stays as it was.
     */
    fun importInto(song: Song, latest: () -> SongFile = { song.data }, open: () -> InputStream): Song {
        val sent = open().use(::peekSong).let { all ->
            all.copy(
                videos = all.videos.filter { v -> song.videos.none { it.url == v.url } }, links = all.links.filter { l -> song.links.none { it.url == l.url } },
                picture = all.picture.takeIf { song.data.picture == null },
            )
        }
        // From the name in the zip to the name it gets here.
        val placed = mutableMapOf<String, String>()
        try {
            filesOf(sent).map { it.parent() }.distinct().forEach { tree.makeFolder("${song.path}/$it") }
            val prints = unpack(open, filesOf(sent)) { file ->
                val dir = file.parent()
                "$dir/${freeName("${song.path}/$dir", safeName(file.leaf()).ifEmpty { "file" })}".also { placed[file] = it }.let { "${song.path}/$it" }
            }
            val here = filesOf(song.data).filter { it.parent() != "covers" }.groupBy { file ->
                // A file that is gone or cannot be read is not the same as any other.
                try { fingerprint(tree.open("${song.path}/$file")) } catch (_: IOException) { null }
            }
            fun twins(file: String) = here[prints.getValue(file)].orEmpty()
            /** The same picture or words, and no edits or writing by the sender that are missing here. */
            fun known(page: Page) = twins(page.file).let { same ->
                song.pages.any { it.file in same && (it.pdfPage == page.pdfPage && it.edit == page.edit || page.edit == null && (page.isLyrics || it.pdfPage == page.pdfPage)) }
            }
            val pages = sent.pages.filterNot(::known).map { it.copy(file = placed.getValue(it.file)) }
            val audio = sent.audio.filter { twins(it.file).isEmpty() }.map { it.copy(file = placed.getValue(it.file)) }
            val links = sent.links.map { it.copy(cover = it.cover?.let(placed::getValue)) }
            val picture = sent.picture?.let(placed::getValue)
            val next = song.copy(data = latest().let {
                it.copy(pages = it.pages + pages, audio = it.audio + audio, videos = it.videos + sent.videos, links = it.links + links, picture = it.picture ?: picture)
            })
            if (next.data != latest()) saveSong(next)
            (placed.values - filesOf(next.data).toSet()).forEach { quietly { tree.delete("${song.path}/$it") } }
            return next
        } catch (e: Throwable) {
            placed.values.forEach { quietly { tree.delete("${song.path}/$it") } }
            throw e
        }
    }

    /** Writes the [wanted] files of a zip to where [place] says, and returns the fingerprint of each. Anything else in the zip is ignored. */
    private fun unpack(open: () -> InputStream, wanted: List<String>, place: (String) -> String): Map<String, List<Byte>> {
        val missing = wanted.toMutableSet()
        val prints = mutableMapOf<String, List<Byte>>()
        var room = MOST_BYTES
        try {
            ZipInputStream(open()).use { zip ->
                for (entry in generateSequence { zip.nextEntry }) if (missing.remove(entry.name)) {
                    val print = MessageDigest.getInstance("SHA-256")
                    tree.write(place(entry.name)) { out ->
                        val part = ByteArray(256 * 1024)
                        while (true) {
                            val n = zip.read(part)
                            if (n < 0) break
                            room -= n
                            if (room < 0) throw Told("This song is too big to import.")
                            print.update(part, 0, n)
                            out.write(part, 0, n)
                        }
                    }
                    prints[entry.name] = print.digest().toList()
                }
            }
        } catch (e: Exception) {
            throw if (e is ZipException || e is EOFException || e is IllegalArgumentException) Told(CUT_OFF, e) else e
        }
        if (missing.isNotEmpty()) throw Told(CUT_OFF)
        return prints
    }

    /** Two files with the same fingerprint hold the same bytes. */
    private fun fingerprint(input: InputStream): List<Byte> = input.use {
        val print = MessageDigest.getInstance("SHA-256")
        val part = ByteArray(256 * 1024)
        while (true) { val n = it.read(part); if (n < 0) break; print.update(part, 0, n) }
        print.digest().toList()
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

    /** Sets the song's own picture, or takes it away when [picture] is null. The old one goes to the trash once the song is saved. */
    fun savePicture(song: Song, picture: NewFile?, latest: () -> SongFile = { song.data }): Song {
        val old = song.data.picture
        val next = if (picture != null) addFiles(song, "covers", listOf(picture)) { _, names -> latest().copy(picture = "covers/${names[0]}") }
        else song.copy(data = song.data.copy(picture = null)).also(::saveSong)
        if (old != null) quietly { trash("${song.path}/$old", Trashed.Kind.picture, song.id, old.leaf()) }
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
            Trashed.Kind.page, Trashed.Kind.audio, Trashed.Kind.picture -> {
                val song = songs.find { it.id == item.songId }
                    ?: throw IOException("Restore the song first, then this file.")
                val sub = when (item.kind) { Trashed.Kind.page -> "pages"; Trashed.Kind.audio -> "audio"; else -> "covers" }
                val free = freeName("${song.path}/$sub", name)
                tree.move(from, "${song.path}/$sub/$free")
                val file = "$sub/$free"
                val data = when (item.kind) {
                    Trashed.Kind.audio -> song.data.copy(audio = song.audio + AudioTrack(newId(), file, free.substringBeforeLast('.'), now()))
                    Trashed.Kind.page -> song.data.copy(pages = song.pages + pagesOf("${song.path}/$file", file))
                    else -> song.data.copy(picture = file)
                }
                saveSong(song.copy(data = data))
                // The two pictures change places.
                val old = song.data.picture
                if (item.kind == Trashed.Kind.picture && old != null) quietly { trash("${song.path}/$old", Trashed.Kind.picture, song.id, old.leaf()) }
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
        private const val LIBRARY_BACKUP = "library.json.bak"
        const val SONGS = "Songs"
        const val SETLISTS = "Setlists"
        const val TRASH = ".trash"
        const val SONG = "song.json"
        const val BACKUP = "song.json.bak"
        const val TRASH_DAYS = 30
        const val PICTURE = "Picture "
        private const val SEP = "~"
        private const val MOST_FILES = 5_000
        private const val MOST_TEXT = 8_000_000
        private const val MOST_BYTES = 4_000_000_000L
        private const val NOT_A_SONG = "This is not a song exported from this app."
        private const val CUT_OFF = "This song file is not complete. Ask for it again."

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
