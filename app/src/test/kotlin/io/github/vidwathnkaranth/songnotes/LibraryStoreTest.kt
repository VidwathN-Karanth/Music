package io.github.vidwathnkaranth.songnotes

import io.github.vidwathnkaranth.songnotes.core.model.namedIn
import io.github.vidwathnkaranth.songnotes.core.model.SongFile
import io.github.vidwathnkaranth.songnotes.core.model.freeTitle
import io.github.vidwathnkaranth.songnotes.core.model.freeTitles
import io.github.vidwathnkaranth.songnotes.core.model.Song
import io.github.vidwathnkaranth.songnotes.core.model.PenStroke
import io.github.vidwathnkaranth.songnotes.core.model.PenColor
import io.github.vidwathnkaranth.songnotes.core.storage.PdfWriter
import io.github.vidwathnkaranth.songnotes.core.storage.SafTree
import io.github.vidwathnkaranth.songnotes.core.model.PLAIN_VERSION
import io.github.vidwathnkaranth.songnotes.core.storage.Told
import io.github.vidwathnkaranth.songnotes.core.model.MusicLink
import io.github.vidwathnkaranth.songnotes.core.model.shownWith
import io.github.vidwathnkaranth.songnotes.core.model.Video
import io.github.vidwathnkaranth.songnotes.core.model.Shows
import io.github.vidwathnkaranth.songnotes.core.model.SCHEMA_VERSION
import io.github.vidwathnkaranth.songnotes.core.model.AudioTrack
import io.github.vidwathnkaranth.songnotes.core.model.CleanMode
import io.github.vidwathnkaranth.songnotes.core.model.Edit
import io.github.vidwathnkaranth.songnotes.core.model.Page
import io.github.vidwathnkaranth.songnotes.core.model.SetlistFile
import io.github.vidwathnkaranth.songnotes.core.storage.FileTree
import io.github.vidwathnkaranth.songnotes.core.storage.LibraryStore
import io.github.vidwathnkaranth.songnotes.core.storage.NaturalOrder
import io.github.vidwathnkaranth.songnotes.core.storage.NewFile
import io.github.vidwathnkaranth.songnotes.core.storage.Tree
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.io.OutputStream

class LibraryStoreTest {
    @get:Rule val temp = TemporaryFolder()
    private lateinit var root: File
    private lateinit var store: LibraryStore
    private var clock = 1_000_000L

    @Before fun setUp() {
        root = temp.newFolder("library")
        store = storeOn(FileTree(root))
        store.openOrCreate()
    }

    private fun storeOn(tree: Tree) = LibraryStore(tree, pdfPageCount = { 3 }, now = { clock++ })
    private fun file(name: String, text: String = name) = NewFile(name) { text.byteInputStream() }
    private fun newSong(title: String = "Vatapi", vararg files: String = arrayOf("b.jpg", "a.jpg")) =
        store.createSong(title, listOf("Adi"), files.map { file(it) }) { names -> names.map { Page("id-$it", "pages/$it") } }
    private fun songJson(folder: String = "Vatapi") = File(root, "Songs/$folder/song.json")

    @Test fun `a new app on the same folder finds everything`() {
        var song = newSong()
        song = store.addFiles(song, "audio", listOf(file("class.m4a"))) { data, names ->
            data.copy(audio = names.map { AudioTrack("a1", "audio/$it", "Class") })
        }
        song = song.copy(data = song.data.copy(pages = song.pages.map { it.copy(edit = Edit(rotation = 90f, mode = CleanMode.clean)) }))
        store.saveSong(song)
        store.createSetlist(SetlistFile(id = "s1", title = "Temple concert", songs = listOf(song.id)))

        val reinstalled = storeOn(FileTree(root))
        assertTrue(reinstalled.isLibrary())
        reinstalled.openOrCreate()
        assertEquals(song, reinstalled.loadSong("Vatapi"))
        assertEquals(listOf(song.id), reinstalled.loadSetlists().single().data.songs)
    }

    @Test fun `pages keep the order they were given, not their names`() {
        newSong()
        assertEquals(listOf("pages/b.jpg", "pages/a.jpg"), store.loadSong("Vatapi")!!.pages.map { it.file })
    }

    @Test fun `a save cut off halfway falls back to the backup`() {
        val song = newSong()
        store.saveSong(song.copy(data = song.data.copy(title = "Second")))
        songJson().writeText(songJson().readText().take(40))
        val told = mutableListOf<String>()
        assertEquals("Vatapi", store.loadSong("Vatapi", told::add)!!.title)
        assertEquals(1, told.size)
        assertEquals("repaired on disk", "Vatapi", store.loadSong("Vatapi")!!.title)
    }

    @Test fun `a damaged main file never replaces a good backup`() {
        val song = newSong()
        store.saveSong(song.copy(data = song.data.copy(title = "Second")))
        songJson().writeText("{")
        store.saveSong(song.copy(data = song.data.copy(title = "Third")))
        assertTrue(File(root, "Songs/Vatapi/song.json.bak").readText().contains("Vatapi"))
    }

    @Test fun `with both files damaged the song is rebuilt in natural order and the damaged file is kept`() {
        newSong(files = arrayOf("page10.jpg", "page2.jpg", "notes.pdf"))
        songJson().writeText("not json")
        val told = mutableListOf<String>()
        val song = store.loadSong("Vatapi", told::add)!!
        assertEquals(listOf("notes.pdf", "notes.pdf", "notes.pdf", "page2.jpg", "page10.jpg"), song.pages.map { it.file.removePrefix("pages/") })
        assertEquals(listOf(0, 1, 2, null, null), song.pages.map { it.pdfPage })
        assertEquals(1, told.size)
        assertTrue(File(root, "Songs/Vatapi").list()!!.any { it.startsWith("song.damaged") })
    }

    @Test fun `a song folder without song json is rebuilt`() {
        File(root, "Songs/From computer/pages").mkdirs()
        File(root, "Songs/From computer/pages/1.jpg").writeText("x")
        assertEquals(1, store.loadSong("From computer")!!.pages.size)
        File(root, "Songs/Empty").mkdirs()
        assertNull(store.loadSong("Empty"))
    }

    @Test fun `a newer file opens read-only and is never overwritten`() {
        val song = newSong()
        val newer = songJson().readText().replace("\"schemaVersion\": $PLAIN_VERSION", "\"schemaVersion\": ${SCHEMA_VERSION + 1}")
        songJson().writeText(newer)
        assertTrue(store.loadSong("Vatapi")!!.readOnly)
        assertThrows(IllegalStateException::class.java) { store.saveSong(store.loadSong("Vatapi")!!) }
        assertThrows(IOException::class.java) { store.saveSong(song) }
        assertEquals(newer, songJson().readText())
    }

    @Test fun `a newer library is read-only as a whole`() {
        newSong()
        File(root, "library.json").writeText("""{"schemaVersion": 9, "id": "x"}""")
        store.openOrCreate()
        assertTrue(store.loadSong("Vatapi")!!.readOnly)
    }

    @Test fun `storage full during import leaves no half-made song`() {
        val full = storeOn(FullAfter(FileTree(root), writes = 1))
        assertThrows(IOException::class.java) {
            full.createSong("Endaro", emptyList(), listOf(file("1.jpg"), file("2.jpg"))) { emptyList() }
        }
        assertFalse(File(root, "Songs/Endaro").exists())
    }

    @Test fun `storage full while adding pages leaves the song as it was`() {
        val song = newSong()
        val full = storeOn(FullAfter(FileTree(root), writes = 1))
        assertThrows(IOException::class.java) {
            full.addFiles(song, "pages", listOf(file("c.jpg"), file("d.jpg"))) { data, _ -> data }
        }
        assertEquals(song, store.loadSong("Vatapi"))
        assertEquals(setOf("a.jpg", "b.jpg"), File(root, "Songs/Vatapi/pages").list()!!.toSet())
    }

    @Test fun `same title and same file names never overwrite each other`() {
        val a = newSong(files = arrayOf("x.jpg", "x.jpg"))
        val b = newSong()
        assertEquals("Vatapi", a.folder)
        assertEquals("Vatapi 2", b.folder)
        assertEquals(setOf("x.jpg", "x 2.jpg"), File(root, "Songs/Vatapi/pages").list()!!.toSet())
    }

    @Test fun `songs, setlists, pages and recordings come back from the trash`() {
        var song = newSong()
        song = store.addFiles(song, "audio", listOf(file("class.m4a"))) { d, n -> d.copy(audio = n.map { AudioTrack("a", "audio/$it", "Class") }) }
        song = store.removePages(song, setOf("id-b.jpg"))
        song = store.removeAudio(song, song.audio.single())
        assertFalse(File(root, "Songs/Vatapi/pages/b.jpg").exists())
        store.listTrash().forEach { store.restore(it, listOf(store.loadSong("Vatapi")!!)) }
        song = store.loadSong("Vatapi")!!
        assertEquals(listOf("pages/a.jpg", "pages/b.jpg"), song.pages.map { it.file })
        assertEquals(1, song.audio.size)

        val list = store.createSetlist(SetlistFile(id = "s", title = "Temple"))
        store.trashSong(song)
        store.trashSetlist(list)
        assertEquals(emptyList<String>(), store.songFolders())
        assertEquals(0, store.loadSetlists().size)
        store.listTrash().forEach { store.restore(it, emptyList()) }
        assertEquals(song, store.loadSong("Vatapi"))
        assertEquals("Temple", store.loadSetlists().single().title)
    }

    @Test fun `a PDF stays while one of its pages is still used`() {
        val song = store.createSong("Pdf", emptyList(), listOf(file("n.pdf"))) { n -> List(2) { Page("p$it", "pages/${n[0]}", it) } }
        val next = store.removePages(song, setOf("p0"))
        assertTrue(File(root, "Songs/Pdf/pages/n.pdf").exists())
        store.removePages(next, setOf("p1"))
        assertFalse(File(root, "Songs/Pdf/pages/n.pdf").exists())
    }

    @Test fun `one page of long lyrics can go, and the others keep their words and writing`() {
        val text = (1..40).joinToString("\n") { "line $it" }
        var song = store.saveLyrics(newSong(), null, text)
        val (first, second, third) = song.pages.filter { it.isLyrics }
        val ink = listOf(PenStroke.of(PenColor.red, .01f, listOf(.1f, .2f)))
        song = song.copy(data = song.data.copy(pages = song.pages.map { if (it.id == third.id) it.with(ink) else it })).also(store::saveSong)
        assertThrows(IOException::class.java) { storeOn(FullAfter(FileTree(root), writes = 0)).removePages(song, setOf(second.id)) }
        assertEquals(song.pages, store.loadSong("Vatapi")!!.pages)
        song = store.removePages(song, setOf(second.id))
        assertEquals(song.pages, storeOn(FileTree(root)).loadSong("Vatapi")!!.pages)
        assertEquals(text, store.readLyrics(song, first.file))
        // A correction on the first page does not bring the second one back, and the writing stays on the third.
        song = store.saveLyrics(song, first.file, text.replace("line 1\n", "line one\n"))
        val left = song.pages.filter { it.isLyrics }
        assertEquals(listOf(first.id to 0, third.id to 2), left.map { it.id to it.pdfPage })
        assertTrue(left.last().written)
        // New words on it do show.
        song = store.saveLyrics(song, left[0].file, text.replace("line 20", "line twenty"))
        assertEquals(listOf<Int?>(0, 1, 2), song.pages.filter { it.isLyrics }.map { it.pdfPage })
    }

    @Test fun `trash is emptied after 30 days only`() {
        store.trashSong(newSong())
        clock += 29L * 24 * 60 * 60 * 1000
        store.purgeTrash()
        assertEquals(1, store.listTrash().size)
        clock += 2L * 24 * 60 * 60 * 1000
        store.purgeTrash()
        assertEquals(0, store.listTrash().size)
    }

    @Test fun `a setlist cut off during a save comes back from its backup`() {
        val list = store.createSetlist(SetlistFile(id = "s", title = "Temple", songs = listOf("1")))
        store.saveSetlist(list.copy(data = list.data.copy(songs = listOf("1", "2"))))
        File(root, "Setlists/Temple.json").writeText("")
        assertEquals(listOf("1"), store.loadSetlists().single().data.songs)
        File(root, "Setlists/Temple.json").delete()
        assertEquals(1, store.loadSetlists().size)
    }

    @Test fun `ticks, video links and lyrics survive a new app and a cut-off save`() {
        var song = store.saveLyrics(newSong(), null, "Pallavi\nla la la")
        val lyrics = song.pages.last()
        assertTrue(lyrics.isLyrics)
        song = song.copy(data = song.data.copy(videos = listOf(Video("v1", "https://youtu.be/x", "Concert")), hidden = setOf("id-b.jpg", "v1")))
        store.saveSong(song)
        assertEquals(song, storeOn(FileTree(root)).loadSong("Vatapi"))
        store.saveSong(song.copy(data = song.data.copy(title = "Later")))
        songJson().writeText(songJson().readText().take(60))
        assertEquals(song, store.loadSong("Vatapi"))
        assertEquals("Pallavi\nla la la", store.readLyrics(song, lyrics.file))
    }

    @Test fun `what a setlist shows survives a new app and a cut-off save`() {
        val shows = mapOf("song" to Shows(listOf("p2", "p1"), setOf("p3")))
        val list = store.createSetlist(SetlistFile(id = "s", title = "Temple", songs = listOf("song"), shows = shows))
        assertEquals(shows, storeOn(FileTree(root)).loadSetlists().single().data.shows)
        store.saveSetlist(list.copy(data = list.data.copy(shows = emptyMap())))
        File(root, "Setlists/Temple.json").writeText("{\"id\":")
        assertEquals(shows, store.loadSetlists().single().data.shows)
    }

    @Test fun `files of the first version open with everything ticked and are saved as the new version`() {
        val song = newSong()
        songJson().writeText("""{"schemaVersion": 1, "id": "old", "title": "Vatapi", "pages": [{"id": "p", "file": "pages/a.jpg"}]}""")
        val old = store.loadSong("Vatapi")!!
        assertFalse(old.readOnly)
        assertEquals(old, old.shownWith(null))
        store.saveSong(old)
        assertTrue(songJson().readText().contains("\"schemaVersion\": $PLAIN_VERSION"))
        assertEquals("old", store.loadSong(song.folder)!!.id)
    }

    @Test fun `lyrics keep their place and page when they change, and the old text goes to the trash`() {
        var song = store.saveLyrics(newSong(), null, "one")
        song = song.copy(data = song.data.copy(pages = song.pages.reversed()))
        val before = song.pages.first()
        song = store.saveLyrics(song, before.file, (1..40).joinToString("\n") { "line $it" })
        assertEquals(before.id, song.pages.first().id)
        assertEquals(3, song.pages.count { it.isLyrics })
        assertEquals(listOf(0, 1, 2), song.pages.take(3).map { it.pdfPage })
        assertFalse(File(root, "Songs/Vatapi/${before.file}").exists())
        store.restore(store.listTrash().single(), listOf(song))
        assertEquals("one", store.readLyrics(store.loadSong("Vatapi")!!, store.loadSong("Vatapi")!!.pages.last().file))
    }

    @Test fun `storage full while saving lyrics keeps the old ones`() {
        val song = store.saveLyrics(newSong(), null, "one")
        val full = storeOn(FullAfter(FileTree(root), writes = 0))
        assertThrows(IOException::class.java) { full.saveLyrics(song, song.pages.last().file, "two") }
        assertEquals(song, store.loadSong("Vatapi"))
        assertEquals("one", store.readLyrics(song, song.pages.last().file))
    }

    @Test fun `long lyrics keep their page, tick and text through a new app, a cut-off save and a full disk`() {
        val text = (1..40).joinToString("\n") { "line $it" }
        val plain = newSong()
        assertEquals(PLAIN_VERSION, Regex("schemaVersion\": (\\d+)").find(songJson().readText())!!.groupValues[1].toInt())
        assertThrows(IOException::class.java) { storeOn(FullAfter(FileTree(root), writes = 0)).saveLyrics(plain, null, text, scroll = true) }
        assertEquals(plain, store.loadSong("Vatapi"))

        val long = store.saveLyrics(plain, null, text, scroll = true)
        val page = long.pages.last()
        assertTrue(page.scrolls)
        assertEquals(4, long.data.needs)
        assertEquals(long.pages, storeOn(FileTree(root)).loadSong("Vatapi")!!.pages)

        // Splitting and joining keeps the text file, and a part that shows keeps all of it showing.
        val split = store.scrollLyrics(long, page.file, false)
        assertEquals(3, split.pages.count { it.isLyrics })
        assertEquals(page.id, split.pages.first { it.isLyrics }.id)
        val hidden = split.copy(data = split.data.copy(hidden = setOf(page.id)))
        assertThrows(IOException::class.java) { storeOn(FullAfter(FileTree(root), writes = 0)).scrollLyrics(hidden, page.file, true) }
        val joined = store.scrollLyrics(hidden, page.file, true)
        assertEquals(listOf(page), joined.pages.filter { it.isLyrics })
        assertEquals(emptySet<String>(), joined.data.hidden)
        assertEquals(text, store.readLyrics(joined, page.file))

        songJson().writeText(songJson().readText().take(60))
        assertEquals(split.pages, store.loadSong("Vatapi")!!.pages)
    }

    @Test fun `writing on a page survives a new app, a cut-off save, a full disk and an export`() {
        val lines = listOf(PenStroke.of(PenColor.red, .004f, listOf(.1f, .2f, .15f, .25f)), PenStroke.of(PenColor.black, .008f, listOf(.5f, .5f)))
        fun Song.write(pen: List<PenStroke>) = copy(data = data.copy(pages = data.pages.map { if (it.id == data.pages[0].id) it.with(pen) else it }))
        val plain = newSong()
        val written = plain.write(lines)
        store.saveSong(written)
        assertEquals(5, written.data.needs)
        assertEquals(written.pages, storeOn(FileTree(root)).loadSong("Vatapi")!!.pages)
        assertThrows(IOException::class.java) { storeOn(FullAfter(FileTree(root), writes = 0)).saveSong(plain) }
        assertEquals(written.pages, store.loadSong("Vatapi")!!.pages)

        val zip = java.io.ByteArrayOutputStream().also { store.exportSong(written, it) }.toByteArray()
        assertEquals(lines, store.importSong { zip.inputStream() }.pages[0].edit?.pen)

        store.saveSong(written.write(lines.take(1)))
        songJson().writeText(songJson().readText().take(60))
        assertEquals(written.pages, store.loadSong("Vatapi")!!.pages)
        // Without writing, an older app may change the song again.
        assertEquals(plain.data.needs, written.write(emptyList()).data.needs)
        assertEquals(plain.pages, written.write(emptyList()).pages)
    }

    @Test fun `writing on lyrics stays when the words change, and only goes with the shape of the page`() {
        val line = listOf(PenStroke.of(PenColor.blue, .004f, listOf(.1f, 2.5f)))
        val long = store.saveLyrics(newSong(), null, "one\ntwo", scroll = true)
        val written = long.copy(data = long.data.copy(pages = long.pages.map { if (it.scrolls) it.with(line) else it }))
        store.saveSong(written)
        val changed = store.saveLyrics(written, written.pages.last().file, "one\nthree", scroll = true)
        assertEquals(line, changed.pages.last().edit?.pen)
        assertEquals(changed.pages, store.loadSong("Vatapi")!!.pages)
        assertFalse(store.scrollLyrics(changed, changed.pages.last().file, false).pages.last().written)
    }

    @Test fun `the order of the songs survives a new app, a cut-off save and a full disk`() {
        val a = newSong("A"); val b = newSong("B")
        store.saveOrder(listOf(b.id, a.id))
        assertEquals(listOf(b.id, a.id), storeOn(FileTree(root)).apply { openOrCreate() }.loadOrder())
        assertThrows(IOException::class.java) { storeOn(FullAfter(FileTree(root), writes = 0)).saveOrder(listOf(a.id, b.id)) }
        assertEquals(listOf(b.id, a.id), store.loadOrder())
        store.saveOrder(listOf(a.id, b.id))
        val file = File(root, "library.json")
        val id = Regex("\"id\": \"(.+?)\"").find(file.readText())!!.groupValues[1]
        file.writeText(file.readText().take(20))
        storeOn(FileTree(root)).openOrCreate()
        assertEquals(listOf(b.id, a.id), store.loadOrder())
        assertTrue(file.readText().contains(id))
    }

    @Test fun `a PDF says where each of its parts starts`() {
        val out = java.io.ByteArrayOutputStream()
        PdfWriter(out).apply { page(ByteArray(5) { -1 }, 100, 141); page(ByteArray(9), 200, 100); finish() }
        val pdf = out.toString("ISO-8859-1")
        val list = pdf.substringAfterLast("startxref\n").substringBefore("\n").toInt()
        assertTrue(pdf.startsWith("xref\n0 9\n", list))
        Regex("(\\d{10}) 00000 n").findAll(pdf).forEachIndexed { i, m -> assertTrue(pdf.startsWith("${i + 1} 0 obj", m.groupValues[1].toInt())) }
        assertTrue(pdf.contains("/Count 2"))
    }

    @Test fun `with song json lost, lyrics files become pages again`() {
        store.saveLyrics(newSong(files = arrayOf("a.jpg")), null, (1..20).joinToString("\n") { "line $it" })
        File(root, "Songs/Vatapi").listFiles()!!.filter { it.isFile }.forEach { it.delete() }
        assertEquals(2, store.loadSong("Vatapi")!!.pages.count { it.isLyrics })
    }

    @Test fun `a music link and its cover survive a new app, a cut-off save and a full disk`() {
        val link = MusicLink("m", "https://open.spotify.com/track/1")
        val plain = newSong().let { it.copy(data = it.data.copy(links = listOf(link))) }
        store.saveSong(plain)
        assertThrows(IOException::class.java) { storeOn(FullAfter(FileTree(root), writes = 0)).saveCard(plain, link.copy(title = "Hill"), file("Hill.jpg")) }
        assertEquals(plain, store.loadSong("Vatapi"))

        var song = store.saveCard(plain, link.copy(title = "Hill"), file("Hill.jpg"))
        assertEquals("covers/Hill.jpg", song.links.single().cover)
        assertEquals(song, storeOn(FileTree(root)).loadSong("Vatapi"))
        store.saveSong(song.copy(data = song.data.copy(title = "Later")))
        songJson().writeText(songJson().readText().take(60))
        assertEquals(song, store.loadSong("Vatapi"))

        song = store.saveCard(song, song.links.single(), file("Hill.jpg"))
        assertEquals(listOf(song.links.single().cover), File(root, "Songs/Vatapi/covers").list()!!.map { "covers/$it" })
        song = store.removeLink(song, song.links.single())
        assertEquals(0, File(root, "Songs/Vatapi/covers").list()!!.size)
        assertEquals(song, store.saveCard(song, link, file("Late.jpg")))
        assertEquals(song, store.loadSong("Vatapi"))
    }

    @Test fun `a song's own picture survives a new app, a cut-off save, a full disk and a rebuild`() {
        val plain = newSong()
        val covers = File(root, "Songs/Vatapi/covers")
        assertThrows(IOException::class.java) { storeOn(FullAfter(FileTree(root), writes = 0)).savePicture(plain, file("Picture a.jpg")) }
        assertEquals(plain, store.loadSong("Vatapi"))

        val first = store.savePicture(plain, file("Picture a.jpg"))
        assertEquals("covers/Picture a.jpg", first.data.picture)
        assertEquals(first, storeOn(FileTree(root)).loadSong("Vatapi"))
        store.saveSong(first.copy(data = first.data.copy(title = "Later")))
        songJson().writeText(songJson().readText().take(60))
        assertEquals(first, store.loadSong("Vatapi"))

        // The old picture is in the trash, and putting it back swaps the two.
        val second = store.savePicture(first, file("Picture b.jpg"))
        assertEquals(listOf("Picture b.jpg"), covers.list()!!.toList())
        store.restore(store.listTrash().single(), listOf(second))
        assertEquals("covers/Picture a.jpg", store.loadSong("Vatapi")!!.data.picture)
        assertEquals("Picture b.jpg", store.listTrash().single().title)

        songJson().delete(); File(root, "Songs/Vatapi/song.json.bak").delete()
        val rebuilt = store.loadSong("Vatapi")!!
        assertEquals("covers/Picture a.jpg", rebuilt.data.picture)
        assertNull(store.savePicture(rebuilt, null).data.picture)
        assertEquals(0, covers.list()!!.size)
    }

    private fun zip(vararg entries: Pair<String, String>) = java.io.ByteArrayOutputStream().also { out ->
        java.util.zip.ZipOutputStream(out).use { z -> entries.forEach { (name, text) -> z.putNextEntry(java.util.zip.ZipEntry(name)); z.write(text.encodeToByteArray()) } }
    }.toByteArray()

    @Test fun `an exported song arrives whole, without the sender's setlist ticks`() {
        var song = store.savePicture(newSong(), file("Picture a.jpg"))
        song = store.addFiles(song, "audio", listOf(file("class.m4a"))) { data, names -> data.copy(audio = names.map { AudioTrack("a1", "audio/$it", "Class") }) }
        song = store.saveLyrics(song, null, "red river\nblue bird")
        song = song.copy(data = song.data.copy(
            hidden = setOf("id-a.jpg"), videos = listOf(Video("v", "https://youtu.be/abc", "First")), links = listOf(MusicLink("m", "https://open.spotify.com/track/1", "Hill")),
            pages = song.pages.map { if (it.id == "id-b.jpg") it.copy(edit = Edit(rotation = 90f, mode = CleanMode.clean)) else it },
        ))
        store.saveSong(song)
        val sent = java.io.ByteArrayOutputStream().also { store.exportSong(song, it) }.toByteArray()

        val otherRoot = temp.newFolder("other")
        val other = storeOn(FileTree(otherRoot)).apply { openOrCreate() }
        val got = other.importSong { sent.inputStream() }
        assertEquals(got, storeOn(FileTree(otherRoot)).loadSong("Vatapi"))
        assertEquals(emptySet<String>(), got.data.hidden)
        assertEquals(song.pages.map { it.file to it.edit }, got.pages.map { it.file to it.edit })
        assertEquals(listOf("Class", "First", "Hill", song.data.picture), listOf(got.audio[0].label, got.videos[0].label, got.links[0].title, got.data.picture))
        for (f in listOf("pages/b.jpg", "audio/class.m4a", got.data.picture!!)) assertEquals(File(root, "Songs/Vatapi/$f").readText(), File(otherRoot, "Songs/Vatapi/$f").readText())
        // An import never ends up without a name, and a song that 1.0.4 to 1.0.7 saved without one shows its folder's name.
        assertEquals("Vatapi", other.importSong("") { sent.inputStream() }.title)
        other.saveSong(got.copy(data = got.data.copy(title = "")))
        assertEquals(got, storeOn(FileTree(otherRoot)).loadSong("Vatapi"))
        // The sender importing it again gets a second song with ids of its own.
        val again = store.importSong { sent.inputStream() }
        assertEquals("Vatapi 2", again.folder)
        assertTrue((again.pages.map { it.id } + again.id).none { it in song.pages.map { p -> p.id } + song.id })
    }

    @Test fun `an import joins the song with the same name and brings only what is new`() {
        fun sent(song: Song) = java.io.ByteArrayOutputStream().also { store.exportSong(song, it) }.toByteArray()
        // The receiver has b.jpg, another picture that is also called a.jpg, a link, and an own tick.
        val otherRoot = temp.newFolder("other")
        val other = storeOn(FileTree(otherRoot)).apply { openOrCreate() }
        var mine = other.createSong("vatapi", listOf("Mine"), listOf(file("b.jpg"), file("a.jpg", "different"))) { names -> names.map { Page("my-$it", "pages/$it") } }
        mine = mine.copy(data = mine.data.copy(hidden = setOf("my-b.jpg"), videos = listOf(Video("v0", "https://youtu.be/abc", "Mine")))).also(other::saveSong)

        var song = store.savePicture(newSong(), file("Picture a.jpg"))
        song = store.addFiles(song, "audio", listOf(file("class.m4a"))) { data, names -> data.copy(audio = names.map { AudioTrack("a1", "audio/$it", "Class") }) }
        song = song.copy(data = song.data.copy(videos = listOf(Video("v1", "https://youtu.be/abc", "Same"), Video("v2", "https://youtu.be/new", "New"))))
        assertThrows(IOException::class.java) { storeOn(FullAfter(FileTree(otherRoot), writes = 1)).importInto(mine) { sent(song).inputStream() } }
        assertThrows(Told::class.java) { other.importInto(mine) { sent(song).copyOf(600).inputStream() } }
        assertEquals(mine, other.loadSong("vatapi"))
        assertEquals(setOf("a.jpg", "b.jpg"), File(otherRoot, "Songs/vatapi/pages").list()!!.toSet())

        val got = other.importInto(mine) { sent(song).inputStream() }
        assertEquals(got, storeOn(FileTree(otherRoot)).loadSong("vatapi"))
        assertEquals(listOf("pages/b.jpg", "pages/a.jpg", "pages/a 2.jpg"), got.pages.map { it.file })
        assertEquals("a.jpg", File(otherRoot, "Songs/vatapi/pages/a 2.jpg").readText())
        assertEquals(listOf("Class", "Mine", "New"), got.audio.map { it.label } + got.videos.map { it.label })
        assertEquals(listOf(mine.id, "vatapi", listOf("Mine"), setOf("my-b.jpg")), listOf(got.id, got.title, got.data.tags, got.data.hidden))
        assertTrue(File(otherRoot, "Songs/vatapi/${got.data.picture}").exists())

        // The same file again brings nothing and leaves nothing behind.
        assertEquals(got, other.importInto(got) { sent(song).inputStream() })
        assertEquals(setOf("a.jpg", "b.jpg", "a 2.jpg"), File(otherRoot, "Songs/vatapi/pages").list()!!.toSet())
        assertEquals(1, File(otherRoot, "Songs/vatapi/audio").list()!!.size)

        // New writing by the sender does come along. One recording alone finds its song too.
        val written = song.copy(data = song.data.copy(pages = song.pages.map { it.with(listOf(PenStroke.of(PenColor.red, .01f, listOf(.1f, .2f)))) }))
        assertEquals(5, other.importInto(got) { sent(written).inputStream() }.pages.size)
        val alone = sent(song.copy(data = song.data.copy(pages = emptyList(), videos = emptyList(), picture = null)))
        assertEquals("Vatapi", store.peekSong(alone.inputStream()).title)
        assertEquals(listOf("Class"), other.importSong("Vatapi (1)") { alone.inputStream() }.audio.map { it.label })
        assertTrue(File(otherRoot, "Songs/Vatapi (1)/audio/class.m4a").exists())
    }

    @Test fun `a second song with the same name gets a number`() {
        val songs = listOf("Vatapi", "Endaro", "endaro (1)").map { Song(it, SongFile(id = it, title = it)) }
        assertEquals(listOf("Nagumomu", "VATAPI (1)", "Endaro (2)"), listOf("Nagumomu", "VATAPI", "Endaro").map(songs::freeTitle))
    }

    @Test fun `a file finds the song whose name it carries`() {
        val songs = listOf("Vatapi", "Vatapi Ganapatim", "Raga", "...").map { Song(it, SongFile(id = it, title = it)) }
        fun found(vararg files: String) = songs.namedIn(files.toList())?.title
        assertEquals("Vatapi", found("vatapi_class.m4a"))
        assertEquals("Vatapi Ganapatim", found("AUD-1.opus", "Vatapi Ganapatim Page 1.jpg"))
        assertEquals(listOf(null, null), listOf(found("Ragamalika.mp3"), found("IMG-20261227-WA0001.jpg")))
    }

    @Test fun `several songs in one file come out as they went in`() {
        val one = newSong()
        val two = store.importSong("Endaro") { java.io.ByteArrayOutputStream().also { store.exportSong(one, it) }.toByteArray().inputStream() }
        val sent = java.io.ByteArrayOutputStream().also { store.exportSongs(listOf(two, one), it) }.toByteArray()
        val otherRoot = temp.newFolder("friend")
        val other = storeOn(FileTree(otherRoot)).apply { openOrCreate() }
        val files = other.splitSongs(sent.inputStream(), temp.newFolder())
        assertEquals(listOf("Endaro", "Vatapi"), files.map { other.peekSong(it.inputStream()).title })
        for (f in files) other.importSong { f.inputStream() }
        // Read again from the folder, as after a restart.
        val back = storeOn(FileTree(otherRoot))
        for (song in listOf(one, two)) {
            assertEquals(song.pages.map { it.file }, back.loadSong(song.folder)!!.pages.map { it.file })
            for (p in song.pages) assertEquals(File(root, "Songs/${song.folder}/${p.file}").readText(), File(otherRoot, "Songs/${song.folder}/${p.file}").readText())
        }
        // One song, or something else, is not taken apart. Half a file is refused, and no name in a file leads out of the folder.
        val single = java.io.ByteArrayOutputStream().also { store.exportSong(one, it) }.toByteArray()
        for (b in listOf(single, "text".encodeToByteArray(), zip("a.txt" to "x"))) assertEquals(emptyList<File>(), other.splitSongs(b.inputStream(), temp.newFolder()))
        assertThrows(Told::class.java) { other.splitSongs(sent.copyOf(sent.size / 2).inputStream(), temp.newFolder()) }
        val dir = temp.newFolder()
        assertEquals(listOf(File(dir, "0.zip")), other.splitSongs(zip("../../escape.zip" to "x", "__MACOSX/._1.zip" to "x").inputStream(), dir))
        assertEquals(listOf("Vatapi (1)", "Hari", "hari (1)", "Vatapi (2)"), listOf(one).freeTitles(listOf("Vatapi", "Hari", "hari", "vatapi")).map { it.replaceFirst("vatapi", "Vatapi") })
    }

    @Test fun `a bad song file adds nothing`() {
        val song = newSong()
        val whole = java.io.ByteArrayOutputStream().also { store.exportSong(song, it) }.toByteArray()
        val json = songJson().readText()
        val bad = listOf(
            "text".encodeToByteArray(), zip("other.txt" to "x"), zip("song.json" to "{"), whole.copyOf(whole.size / 2), zip("song.json" to json),
            zip("song.json" to json.replace("pages/a.jpg", "pages/../../../escape.jpg"), "pages/../../../escape.jpg" to "x", "pages/b.jpg" to "x"),
            zip("song.json" to json.replace("\"schemaVersion\": $PLAIN_VERSION", "\"schemaVersion\": 99")),
        )
        for (b in bad) assertThrows(Told::class.java) { store.importSong { b.inputStream() } }
        assertThrows(IOException::class.java) { storeOn(FullAfter(FileTree(root), writes = 1)).importSong { whole.inputStream() } }
        assertEquals(listOf("Vatapi"), File(root, "Songs").list()!!.toList())
        assertFalse(File(root, "escape.jpg").exists())

        val odd = json.replace("\"title\": \"Vatapi\"", "\"title\": \"../Up\", \"videos\": [{\"id\": \"v\", \"url\": \"https://bad.example/x\", \"label\": \"No\"}]")
        val got = store.importSong { zip("song.json" to odd, "pages/a.jpg" to "x", "pages/b.jpg" to "x", "pages/extra.jpg" to "x").inputStream() }
        assertEquals(0, got.videos.size)
        assertEquals(setOf("a.jpg", "b.jpg"), File(root, "Songs/${got.folder}/pages").list()!!.toSet())
    }

    @Test fun names() {
        assertEquals("वातापि गणपतिं", LibraryStore.safeName("वातापि गणपतिं"))
        assertEquals("a b c", LibraryStore.safeName(" ../a/b:c. ".replace("..", "")))
        assertEquals(80, LibraryStore.safeName("x".repeat(200) + ".jpg").length)
        assertTrue(LibraryStore.safeName("x".repeat(200) + ".jpg").endsWith(".jpg"))
        assertEquals(listOf("p1", "p2", "p10"), listOf("p10", "p2", "p1").sortedWith(NaturalOrder))
    }

    /** On Android 10 a new library could not be made in Documents, because the folder came back under another id. */
    @Test fun `a new folder counts as made whatever Android calls Documents`() {
        assertTrue(SafTree.isNamed("primary:Documents/Notes", "Notes"))
        assertTrue(SafTree.isNamed("home:Notes", "Notes"))
        assertTrue(SafTree.isNamed("home:Notes/Songs/Vatapi/song.json", "Songs/Vatapi/song.json"))
        assertTrue(SafTree.isNamed("1A2B-3C4D:Notes", "Notes"))
        assertFalse(SafTree.isNamed("home:Notes (1)", "Notes"))
        assertFalse(SafTree.isNamed("primary:Documents/Notes/song.json (1)", "song.json"))
    }

    private class FullAfter(private val tree: Tree, private var writes: Int) : Tree by tree {
        override fun write(path: String, block: (OutputStream) -> Unit) {
            tree.write(path, block)
            if (writes-- <= 0) throw IOException("No space left on device")
        }
        override fun writeText(path: String, text: String) = write(path) { it.write(text.encodeToByteArray()) }
        override fun readText(path: String) = tree.readText(path)
    }
}
