package io.github.vidwathnkaranth.songnotes.core.storage

import io.github.vidwathnkaranth.songnotes.core.model.pageNames
import io.github.vidwathnkaranth.songnotes.core.model.lyricPages
import android.graphics.Bitmap
import java.io.ByteArrayOutputStream
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.system.ErrnoException
import android.system.OsConstants
import io.github.vidwathnkaranth.songnotes.R
import io.github.vidwathnkaranth.songnotes.core.model.AudioTrack
import io.github.vidwathnkaranth.songnotes.core.model.FileJson
import io.github.vidwathnkaranth.songnotes.core.model.MusicLink
import io.github.vidwathnkaranth.songnotes.core.model.Page
import io.github.vidwathnkaranth.songnotes.core.model.Setlist
import io.github.vidwathnkaranth.songnotes.core.model.SetlistFile
import io.github.vidwathnkaranth.songnotes.core.model.Shows
import io.github.vidwathnkaranth.songnotes.core.model.Song
import io.github.vidwathnkaranth.songnotes.core.model.SongFile
import io.github.vidwathnkaranth.songnotes.core.render.PageRenderer
import io.github.vidwathnkaranth.songnotes.core.settings.SettingsStore
import io.github.vidwathnkaranth.songnotes.core.web.fetchCard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

sealed interface LibraryState {
    /** Settings are still being read. Lasts a few milliseconds. */
    data object Starting : LibraryState

    /** No library yet, or [lost] when its folder can no longer be opened. */
    data class NoFolder(val lost: Boolean = false) : LibraryState
    data class Ready(val songs: List<Song>, val setlists: List<Setlist>, val checking: Boolean = false) : LibraryState {
        fun song(id: String) = songs.find { it.id == id }
        fun setlist(id: String) = setlists.find { it.id == id }
    }
}

/** A page the user chose but has not saved yet. */
data class Incoming(val id: String, val uri: Uri, val name: String, val pdfPage: Int? = null)

/** A song in an exported file: what it holds and where to read it. */
class SentSong(val uri: Uri, val data: SongFile)

/**
 * The one place the screens talk to about songs and setlists.
 *
 * Changes appear on screen at once and are written to the folder in the background, one at a time.
 * `index.json` in the app's private storage is only a cache for a fast start; the folder always wins.
 */
class Library(
    private val context: Context,
    private val scope: CoroutineScope,
    private val settings: SettingsStore,
    private val renderer: PageRenderer,
) {
    @Serializable private data class Index(val rootId: String, val songs: List<Song>, val setlists: List<Setlist>)

    private val _state = MutableStateFlow<LibraryState>(LibraryState.Starting)
    val state: StateFlow<LibraryState> = _state.asStateFlow()
    private val _busy = MutableStateFlow<String?>(null)
    /** What is being copied right now, for the progress line. */
    val busy: StateFlow<String?> = _busy.asStateFlow()
    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private val writing = Mutex()
    private val indexFile = File(context.filesDir, "index.json")
    private lateinit var tree: SafTree
    private lateinit var store: LibraryStore

    val ready get() = _state.value as? LibraryState.Ready
    fun say(text: String) { _messages.trySend(text) }
    fun uri(song: Song, file: String): Uri = tree.uri("${song.path}/$file")

    // ---- opening ----

    fun start() = scope.launch(Dispatchers.IO) {
        val saved = settings.state.first { it != null }!!
        if (saved.treeUri == null || saved.rootId == null) {
            _state.value = LibraryState.NoFolder()
            return@launch
        }
        use(Uri.parse(saved.treeUri), saved.rootId)
        runCatching { FileJson.decodeFromString(Index.serializer(), indexFile.readText()) }.getOrNull()
            ?.takeIf { it.rootId == saved.rootId }
            ?.let { _state.value = LibraryState.Ready(it.songs, it.setlists, checking = true) }
        scan()
    }

    private fun use(uri: Uri, rootId: String) {
        tree = SafTree(context, uri, rootId)
        store = LibraryStore(tree, pdfPageCount = { path -> runBlocking { renderer.pageCount(tree.uri(path)) } })
    }

    fun rescan() = scope.launch(Dispatchers.IO) {
        renderer.forget()
        (_state.value as? LibraryState.Ready)?.let { _state.value = it.copy(checking = true) }
        scan()
    }

    private suspend fun scan() = writing.withLock {
        try {
            store.openOrCreate()
            store.purgeTrash()
            val songs = coroutineScope {
                store.songFolders().map { folder -> async(Dispatchers.IO.limitedParallelism(6)) { load(folder) } }.awaitAll()
            }.filterNotNull()
            publish(inOrder(withUniqueIds(songs), store.loadOrder()), store.loadSetlists(::say))
        } catch (_: FileNotFoundException) {
            _state.value = LibraryState.NoFolder(lost = true)
        } catch (e: IOException) {
            say(explain(e, "The library could not be checked."))
            _state.update { if (it is LibraryState.Ready) it.copy(checking = false) else LibraryState.NoFolder(lost = true) }
        }
    }

    private fun load(folder: String): Song? = try {
        store.loadSong(folder, ::say)
    } catch (_: IOException) {
        say("“$folder” could not be read just now. Nothing was changed.")
        ready?.songs?.find { it.folder == folder }
    }

    /** A song folder copied in the Files app carries the same id twice; the copy gets its own. */
    private fun withUniqueIds(songs: List<Song>): List<Song> {
        val seen = mutableSetOf<String>()
        return songs.sortedBy { it.folder.length }.map { song ->
            if (seen.add(song.id) || song.readOnly) song
            else song.copy(data = song.data.copy(id = newId())).also { store.saveSong(it) }
        }
    }

    /** The list of songs is always kept in the user's own order. New ones come last. */
    private fun inOrder(songs: List<Song>, ids: List<String>): List<Song> {
        val place = ids.withIndex().associate { it.value to it.index }
        return songs.sortedWith(compareBy({ place[it.id] ?: Int.MAX_VALUE }, { it.data.added }))
    }

    fun reorder(ids: List<String>) {
        if (store.readOnly) return say(READ_ONLY)
        fun show() { _state.update { if (it is LibraryState.Ready) it.copy(songs = inOrder(it.songs, ids)) else it }; saveIndex() }
        show()
        // Shown again after saving, because a check of the folder may have just put the old order back.
        write("The order could not be saved.") { store.saveOrder(ids); show() }
    }

    private fun publish(songs: List<Song>, setlists: List<Setlist>) {
        _state.value = LibraryState.Ready(songs, setlists)
        saveIndex()
    }

    private fun saveIndex() {
        val now = ready ?: return
        val rootId = settings.now.rootId ?: return
        scope.launch(indexWriter) {
            runCatching { indexFile.writeText(FileJson.encodeToString(Index.serializer(), Index(rootId, now.songs, now.setlists))) }
        }
    }
    private val indexWriter = Dispatchers.IO.limitedParallelism(1)

    /** Null on success, otherwise what to tell the user. */
    suspend fun openFolder(uri: Uri, create: Boolean): String? = withContext(Dispatchers.IO) {
        if (!SafTree.accepts(uri)) {
            return@withContext "This folder can’t hold a library. Open the picker’s side menu (☰), choose the internal storage and pick a folder there, not Downloads or a cloud app."
        }
        try {
            context.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
            val picked = DocumentsContract.getTreeDocumentId(uri)
            val rootId = findRoot(uri, picked, create)
                ?: return@withContext "There is no library in this folder. First time on this device? Tap “Create a new library”. Otherwise choose the folder that holds library.json."
            writing.withLock {
                use(uri, rootId)
                store.openOrCreate()
            }
            settings.update { it.copy(treeUri = uri.toString(), rootId = rootId) }
            settings.state.first { it?.rootId == rootId }
            scan()
            null
        } catch (e: IOException) {
            explain(e, "This folder could not be used. Choose another one.")
        } catch (_: SecurityException) {
            "Android did not allow access to this folder. Choose another one."
        }
    }

    /** Uses the picked folder, or the library just inside it, or makes a new folder inside it. */
    private fun findRoot(uri: Uri, picked: String, create: Boolean): String? {
        val top = SafTree(context, uri, picked)
        fun isLibrary(path: String) = top.list(path)?.any { it.name == LibraryStore.LIBRARY } == true
        fun id(path: String) = DocumentsContract.getDocumentId(top.uri(path))
        if (isLibrary("")) return picked
        val children = top.list("") ?: throw FileNotFoundException(picked)
        if (!create) {
            children.filter { it.isFolder }.find { isLibrary(it.name) }?.let { return id(it.name) }
            return picked.takeIf { children.any { it.isFolder && it.name == LibraryStore.SONGS } }
        }
        // An empty folder made for this is used as it is. Documents and the like always get a folder inside.
        val shared = listOf(Environment.DIRECTORY_DOCUMENTS, Environment.DIRECTORY_DOWNLOADS, Environment.DIRECTORY_MUSIC, Environment.DIRECTORY_PICTURES)
        if (children.isEmpty() && picked.substringAfter(':') !in shared + "") return picked
        val name = context.getString(R.string.app_name)
        // Creating never takes over an existing folder with other things in it.
        val free = if (children.none { it.name == name } || isLibrary(name)) name
        else generateSequence(2) { it + 1 }.map { "$name $it" }.first { n -> children.none { it.name == n } }
        top.makeFolder(free)
        return id(free)
    }

    /** For showing where the library is, such as `Documents/My notes`. */
    fun folderLabel(rootId: String?): String {
        val (volume, path) = (rootId ?: return "").let { it.substringBefore(':') to it.substringAfter(':') }
        return when (volume) {
            "primary" -> path.ifEmpty { "Internal storage" }
            "home" -> "Documents/$path" // Android 10
            else -> "Memory card/$path"
        }
    }

    // ---- songs ----

    /** Changes a song on screen now and in the folder right after. */
    fun updateSong(id: String, change: (SongFile) -> SongFile) {
        val song = ready?.song(id) ?: return
        if (song.readOnly) return say(READ_ONLY)
        replace(song.copy(data = change(song.data)))
        write("The change could not be saved.") { ready?.song(id)?.let(store::saveSong) }
    }

    private fun replace(song: Song) {
        _state.update { s ->
            if (s !is LibraryState.Ready) s
            else if (s.songs.none { it.id == song.id }) s.copy(songs = s.songs + song)
            else s.copy(songs = s.songs.map { if (it.id == song.id) song else it })
        }
        saveIndex()
    }

    /** Runs a folder change in the background. If it fails, the screen goes back to what is on disk. */
    private fun write(problem: String, block: suspend () -> Unit) = scope.launch(Dispatchers.IO) {
        val failed = writing.withLock {
            try { block(); false } catch (e: IOException) { say(explain(e, problem)); true }
        }
        if (failed) scan()
    }

    /**
     * Packs a song into one file that other apps may read. Only the last one is kept.
     * With [part] and its [name], only that goes along. The song's title is always inside, so the app that imports it knows where it belongs.
     */
    suspend fun exportSong(id: String, name: String = "", part: (SongFile) -> SongFile = { it }): Uri? {
        val song = ready?.song(id) ?: return null
        return copying("Exporting “${song.title}”") {
            if (song.readOnly) throw IOException(READ_ONLY)
            val file = exportFile("${song.title} $name", ".zip")
            file.outputStream().use { store.exportSong(song.copy(data = part(song.data)), it) }
            shared(file)
        }
    }

    /** Several songs in one file. A single one goes out as always, which older versions can read too. */
    suspend fun exportSongs(ids: List<String>): Uri? {
        ids.singleOrNull()?.let { return exportSong(it) }
        val songs = ids.mapNotNull { ready?.song(it) }
        return copying("Exporting ${songs.size} songs") {
            songs.find { it.readOnly }?.let { throw Told("“${it.title}” was made with a newer version of the app, so it can’t be exported. Take it out of the selection.") }
            val file = exportFile("${songs.size} songs", ".zip")
            file.outputStream().use { store.exportSongs(songs, it) }
            shared(file)
        }
    }

    private fun exportFile(name: String, ext: String) =
        File(File(context.cacheDir, "export").apply { deleteRecursively(); mkdirs() }, LibraryStore.safeName(name).ifEmpty { "Song" } + ext)

    private fun shared(file: File): Uri = FileProvider.getUriForFile(context, context.packageName + ".export", file)

    /** One page as the user sees it, with its edits and writing, as a picture other apps may read. */
    suspend fun exportPicture(id: String, page: Page): Uri? {
        val song = ready?.song(id) ?: return null
        return copying("Making the picture") {
            val picture = try { renderer.print(uri(song, page.file), page.pdfPage, page.edit) }
            catch (e: FileNotFoundException) { throw Told("“${page.file.leaf()}” is missing from this song’s folder, so there is nothing to share.", e) }
            catch (e: IllegalArgumentException) { throw IOException(e) }
            val file = exportFile("${song.title} ${song.pageNames()[page.id].orEmpty()}", ".jpg")
            file.outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            shared(file)
        }
    }

    /** All notes and lyrics, or [only] some of the pages, in the order of the song, as a PDF: a copy other apps may read, or written [to] the place the user chose. */
    suspend fun exportPdf(id: String, to: Uri? = null, only: (Page) -> Boolean = { true }): Uri? {
        val song = ready?.song(id) ?: return null
        val pages = song.pages.filter(only)
        return copying("Making the PDF") {
            try {
                val file = exportFile(song.title + if (pages.all { it.isLyrics }) " Lyrics" else "", ".pdf")
                file.outputStream().buffered().use { out ->
                    val pdf = PdfWriter(out)
                    fun add(picture: Bitmap) {
                        val jpeg = ByteArrayOutputStream().also { picture.compress(Bitmap.CompressFormat.JPEG, 88, it) }.toByteArray()
                        pdf.page(jpeg, picture.width, picture.height)
                    }
                    for (page in pages) try {
                        if (page.scrolls && page.written) { renderer.printLong(uri(song, page.file), page.edit!!.pen, ::add); continue }
                        val parts = if (page.scrolls) lyricPages(store.readLyrics(song, page.file)).indices.toList() else listOf(page.pdfPage)
                        for (part in parts) add(renderer.print(uri(song, page.file), part, page.edit))
                    } catch (e: FileNotFoundException) {
                        throw Told("“${page.file.leaf()}” is missing from this song’s folder, so no PDF was made.", e)
                    }
                    pdf.finish()
                }
                if (to == null) shared(file) else {
                    (context.contentResolver.openOutputStream(to, "wt") ?: throw IOException("No access")).use { out -> file.inputStream().use { it.copyTo(out) } }
                    file.delete()
                    say("The PDF is saved.")
                    to
                }
            } catch (e: Exception) {
                // Android made an empty file where the PDF should go.
                if (to != null) runCatching { DocumentsContract.deleteDocument(context.contentResolver, to) }
                throw if (e is IllegalArgumentException) IOException(e) else e
            }
        }
    }

    private val sentDir = File(context.cacheDir, "import")

    fun forgetSent() { scope.launch(Dispatchers.IO) { sentDir.deleteRecursively() } }

    private fun openSong(uri: Uri) = context.contentResolver.openInputStream(uri) ?: throw FileNotFoundException(uri.toString())

    /** Every song in an exported file, or null after saying why it cannot be imported. Songs that came together wait in the cache until [forgetSent]. */
    suspend fun sentSongs(uri: Uri): List<SentSong>? = withContext(Dispatchers.IO) {
        try {
            sentDir.deleteRecursively(); sentDir.mkdirs()
            val files = openSong(uri).use { store.splitSongs(it, sentDir) }
            if (files.isEmpty()) return@withContext listOf(SentSong(uri, openSong(uri).use(store::peekSong)))
            var problem: Told? = null
            val songs = files.mapNotNull { file -> try { SentSong(Uri.fromFile(file), file.inputStream().use(store::peekSong)) } catch (e: Told) { problem = e; null } }
            if (songs.isEmpty()) throw problem!!
            if (songs.size < files.size) say("${files.size - songs.size} of ${files.size} songs in this file can’t be read.")
            songs
        } catch (e: FileNotFoundException) { say("This file can’t be opened any more. Choose it again."); null
        } catch (e: IOException) { say(explain(e, "This file can’t be read.")); null
        } catch (_: SecurityException) { say("This file can’t be opened any more. Choose it again."); null }
    }

    /** Adds an exported song to the song with the id [into], or as a new one called [title]. Returns the song's id. */
    suspend fun importSong(uri: Uri, title: String, into: String?): String? = copying("Importing the song") {
        if (store.readOnly) throw IOException(READ_ONLY)
        val song = if (into == null) store.importSong(title) { openSong(uri) } else {
            val mine = ready?.song(into) ?: throw IOException("This song is no longer in the library.")
            if (mine.readOnly) throw IOException(READ_ONLY)
            store.importInto(mine, { ready?.song(into)?.data ?: mine.data }) { openSong(uri) }
        }
        replace(song)
        song.id
    }

    /** Returns the new song's id, or null when it could not be saved. */
    suspend fun createSong(title: String, tags: List<String>, pages: List<Incoming>): String? = copying("Adding “$title”") {
        val files = pages.distinctBy { it.uri }
        val song = store.createSong(title, tags, files.map(::newFile)) { names -> toPages(pages, files, names) }
        replace(song)
        song.id
    }

    suspend fun addPages(id: String, pages: List<Incoming>): Boolean = copying("Adding pages") {
        val files = pages.distinctBy { it.uri }
        change(id, "pages", files.map(::newFile)) { now, names -> now.copy(pages = now.pages + toPages(pages, files, names)) }
    } ?: false

    suspend fun addAudio(id: String, uris: List<Uri>): Boolean = copying("Adding recordings") {
        val files = uris.map { Incoming(newId(), it, nameOf(it)) }
        val lengths = files.map { duration(it.uri) }
        change(id, "audio", files.map(::newFile)) { now, names ->
            now.copy(audio = now.audio + names.mapIndexed { i, name ->
                AudioTrack(newId(), "audio/$name", files[i].name.substringBeforeLast('.'), System.currentTimeMillis(), lengths[i])
            })
        }
    } ?: false

    /** Copies a finished take from private storage into the song. */
    suspend fun addTake(id: String, take: File, durationMs: Long): Boolean = copying("Saving the recording") {
        change(id, "audio", listOf(NewFile(take.name) { take.inputStream() })) { now, names ->
            now.copy(audio = now.audio + AudioTrack(newId(), "audio/${names[0]}", names[0].substringBeforeLast('.'), System.currentTimeMillis(), durationMs))
        }
    } ?: false

    /** Copies a photo into the song as its cover, or goes back to the drawn cover when [uri] is null. */
    suspend fun setPicture(id: String, uri: Uri?): Boolean = copying(if (uri == null) "Removing the picture" else "Saving the picture") {
        val song = ready?.song(id) ?: throw IOException("This song is no longer in the library.")
        if (song.readOnly) throw IOException(READ_ONLY)
        // A new name each time, so an old picture with the same name is never shown from memory.
        val file = uri?.let {
            val type = context.contentResolver.getType(it)?.substringAfter('/')?.replace("jpeg", "jpg") ?: "jpg"
            newFile(Incoming(newId(), it, "${LibraryStore.PICTURE}${newId().take(8)}.$type"))
        }
        replace(store.savePicture(song, file) { ready?.song(id)?.data ?: song.data })
        true
    } ?: false

    /** Saves lyrics as pages, in place of the file [old] or after the last page. */
    suspend fun saveLyrics(id: String, old: String?, text: String, scroll: Boolean): Boolean = copying("Saving the lyrics") {
        val song = ready?.song(id) ?: throw IOException("This song is no longer in the library.")
        if (song.readOnly) throw IOException(READ_ONLY)
        replace(store.saveLyrics(song, old, text, scroll))
        true
    } ?: false

    fun scrollLyrics(id: String, file: String, scroll: Boolean) = edit(id) { store.scrollLyrics(it, file, scroll) }

    /** Null when the file is missing or cannot be read. */
    suspend fun lyrics(song: Song, file: String): String? = withContext(Dispatchers.IO) { runCatching { store.readLyrics(song, file) }.getOrNull() }

    /** The link is saved at once; its card follows when the internet has answered. */
    fun addLink(id: String, url: String) {
        val link = MusicLink(newId(), url, added = System.currentTimeMillis())
        if (ready?.song(id)?.links?.any { it.url == url } == true) return say("This link is already here.")
        updateSong(id) { it.copy(links = it.links + link) }
        loadCard(id, link)
    }

    /** The internet can be slow, so nothing else waits for it. */
    fun loadCard(id: String, link: MusicLink) = scope.launch {
        if (ready?.song(id)?.readOnly == true) return@launch
        val (card, picture) = fetchCard(link.url) ?: return@launch say("The card could not be loaded. The link still works.")
        val file = picture?.let { bytes ->
            // Only a real picture may land in the user's folder.
            val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, size)
            if (size.outWidth > 0) NewFile("${card.title.take(60)}.${size.outMimeType.substringAfter('/').replace("jpeg", "jpg")}") { bytes.inputStream() } else null
        }
        write("The card could not be saved.") { ready?.song(id)?.let { replace(store.saveCard(it, link.copy(title = card.title, artist = card.artist), file)) } }
    }

    fun removeLink(id: String, link: MusicLink) = edit(id) { store.removeLink(it, link) }

    private fun change(id: String, sub: String, files: List<NewFile>, change: (SongFile, List<String>) -> SongFile): Boolean {
        val song = ready?.song(id) ?: throw IOException("This song is no longer in the library.")
        if (song.readOnly) throw IOException(READ_ONLY)
        // Copying can take a while, so the change is applied to the song as it is afterwards.
        replace(store.addFiles(song, sub, files) { _, names -> change(ready?.song(id)?.data ?: song.data, names) })
        return true
    }

    private suspend fun <T> copying(what: String, block: suspend () -> T): T? = withContext(Dispatchers.IO) {
        writing.withLock {
            _busy.value = what
            try {
                block()
            } catch (e: IOException) {
                say(explain(e, "$what did not work. Nothing was changed."))
                null
            } catch (_: SecurityException) {
                say("Android no longer allows access to that file. Choose it again.")
                null
            } finally {
                _busy.value = null
            }
        }
    }

    private fun toPages(pages: List<Incoming>, files: List<Incoming>, names: List<String>): List<Page> {
        val byUri = files.indices.associate { files[it].uri to names[it] }
        return pages.map { Page(newId(), "pages/${byUri.getValue(it.uri)}", it.pdfPage) }
    }

    private fun newFile(item: Incoming) = NewFile(item.name) {
        context.contentResolver.openInputStream(item.uri) ?: throw FileNotFoundException(item.name)
    }

    fun removePages(id: String, pages: Set<String>) = edit(id) { store.removePages(it, pages) }
    fun removeAudio(id: String, track: AudioTrack) = edit(id) { store.removeAudio(it, track) }

    private fun edit(id: String, change: (Song) -> Song) {
        if (ready?.song(id)?.readOnly == true) return say(READ_ONLY)
        write("The change could not be saved.") { ready?.song(id)?.let { replace(change(it)) } }
    }

    fun deleteSong(id: String) = write("The song could not be moved to the trash.") {
        val song = ready?.song(id) ?: return@write
        store.trashSong(song)
        _state.update { (it as LibraryState.Ready).copy(songs = it.songs.filter { s -> s.id != id }) }
        saveIndex()
        say("“${song.title}” is in the trash for ${LibraryStore.TRASH_DAYS} days.")
    }

    // ---- setlists ----

    suspend fun createSetlist(title: String, songs: List<String>, shows: Map<String, Shows> = emptyMap()): String? = copying("Adding “$title”") {
        val made = store.createSetlist(SetlistFile(id = newId(), title = title, songs = songs, shows = shows))
        _state.update { (it as LibraryState.Ready).copy(setlists = it.setlists + made) }
        saveIndex()
        made.id
    }

    fun updateSetlist(id: String, change: (SetlistFile) -> SetlistFile) {
        val list = ready?.setlist(id) ?: return
        if (list.readOnly) return say(READ_ONLY)
        val next = list.copy(data = change(list.data))
        _state.update { s -> (s as LibraryState.Ready).copy(setlists = s.setlists.map { if (it.id == id) next else it }) }
        saveIndex()
        write("The change could not be saved.") { ready?.setlist(id)?.let(store::saveSetlist) }
    }

    fun deleteSetlist(id: String) = write("The setlist could not be moved to the trash.") {
        val list = ready?.setlist(id) ?: return@write
        store.trashSetlist(list)
        _state.update { (it as LibraryState.Ready).copy(setlists = it.setlists.filter { s -> s.id != id }) }
        saveIndex()
        say("“${list.title}” is in the trash. Its songs stay in the library.")
    }

    // ---- trash ----

    suspend fun trash(): List<Trashed> = withContext(Dispatchers.IO) { writing.withLock { store.listTrash() } }

    suspend fun restore(item: Trashed) {
        withContext(Dispatchers.IO) {
            writing.withLock {
                try { store.restore(item, ready?.songs.orEmpty()) } catch (e: IOException) { say(explain(e, "It could not be put back.")) }
            }
            scan()
        }
    }

    suspend fun deleteForever(items: List<Trashed>) = withContext(Dispatchers.IO) {
        writing.withLock { items.forEach(store::deleteForever) }
    }

    // ---- choosing files ----

    fun nameOf(uri: Uri): String =
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }
        }.getOrNull() ?: uri.lastPathSegment?.leaf() ?: "file"

    fun isAudio(uri: Uri) = context.contentResolver.getType(uri)?.startsWith("audio/") == true

    /** Turns chosen photos and PDFs into single pages, in the order they were chosen. */
    suspend fun incoming(uris: List<Uri>): List<Incoming> = withContext(Dispatchers.IO) {
        uris.flatMap { uri ->
            val type = context.contentResolver.getType(uri).orEmpty()
            val ext = when {
                type == "application/pdf" -> ".pdf"
                type == "image/jpeg" -> ".jpg"
                type.startsWith("image/") -> "." + type.substringAfter('/').substringBefore('+')
                else -> ""
            }
            var name = nameOf(uri)
            if (ext.isNotEmpty() && '.' !in name) name += ext
            if (type == "application/pdf" || name.endsWith(".pdf", true)) {
                if (!name.endsWith(".pdf", true)) name += ".pdf"
                try {
                    List(renderer.pageCount(uri)) { Incoming(newId(), uri, name, it) }
                } catch (_: SecurityException) {
                    say("“$name” has a password. Save a copy without one, then add that.")
                    emptyList()
                } catch (_: IOException) {
                    say("“$name” is damaged or is not a PDF, so it was not added.")
                    emptyList()
                }
            } else {
                listOf(Incoming(newId(), uri, name))
            }
        }
    }

    private fun duration(uri: Uri): Long = runCatching {
        android.media.MediaMetadataRetriever().use {
            it.setDataSource(context, uri)
            it.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong()
        }
    }.getOrNull() ?: 0

    private fun explain(e: Throwable, fallback: String): String {
        val full = generateSequence(e) { it.cause }.any {
            (it as? ErrnoException)?.errno == OsConstants.ENOSPC || it.message?.contains("ENOSPC") == true ||
                it.message?.contains("No space left") == true
        }
        return if (full) "The device is full. Free some space, then try again. Nothing was changed." else (e as? Told)?.message ?: fallback
    }

    private companion object {
        const val READ_ONLY = "This was made with a newer version of the app, so it can only be viewed here."
    }
}
