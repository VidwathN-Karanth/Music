package io.github.vidwathnkaranth.songnotes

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
        val newer = songJson().readText().replace("\"schemaVersion\": 1", "\"schemaVersion\": 2")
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

    @Test fun names() {
        assertEquals("ವಾತಾಪಿ ಗಣಪತಿಂ", LibraryStore.safeName("ವಾತಾಪಿ ಗಣಪತಿಂ"))
        assertEquals("a b c", LibraryStore.safeName(" ../a/b:c. ".replace("..", "")))
        assertEquals(80, LibraryStore.safeName("x".repeat(200) + ".jpg").length)
        assertTrue(LibraryStore.safeName("x".repeat(200) + ".jpg").endsWith(".jpg"))
        assertEquals(listOf("p1", "p2", "p10"), listOf("p10", "p2", "p1").sortedWith(NaturalOrder))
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
