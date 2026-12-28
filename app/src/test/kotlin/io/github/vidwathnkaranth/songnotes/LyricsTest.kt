package io.github.vidwathnkaranth.songnotes

import io.github.vidwathnkaranth.songnotes.core.model.AudioTrack
import io.github.vidwathnkaranth.songnotes.core.model.LYRICS_LINES
import io.github.vidwathnkaranth.songnotes.core.model.Page
import io.github.vidwathnkaranth.songnotes.core.model.Shows
import io.github.vidwathnkaranth.songnotes.core.model.Song
import io.github.vidwathnkaranth.songnotes.core.model.SongFile
import io.github.vidwathnkaranth.songnotes.core.model.copyOf
import io.github.vidwathnkaranth.songnotes.core.model.isPartName
import io.github.vidwathnkaranth.songnotes.core.model.looksExtra
import io.github.vidwathnkaranth.songnotes.core.model.lyricPages
import io.github.vidwathnkaranth.songnotes.core.model.lyricsFrom
import io.github.vidwathnkaranth.songnotes.core.model.pageNames
import io.github.vidwathnkaranth.songnotes.core.model.pagesFor
import io.github.vidwathnkaranth.songnotes.core.model.shownWith
import io.github.vidwathnkaranth.songnotes.core.model.webLink
import io.github.vidwathnkaranth.songnotes.core.model.youtubeLink
import io.github.vidwathnkaranth.songnotes.core.web.isNewer
import io.github.vidwathnkaranth.songnotes.core.model.MusicCard
import io.github.vidwathnkaranth.songnotes.core.model.MusicLink
import io.github.vidwathnkaranth.songnotes.core.model.MusicService
import io.github.vidwathnkaranth.songnotes.core.model.Video
import io.github.vidwathnkaranth.songnotes.core.model.musicCard
import io.github.vidwathnkaranth.songnotes.core.model.musicLink
import io.github.vidwathnkaranth.songnotes.feature.setlist.showing
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsTest {
    private val song = Song(
        "Vatapi",
        SongFile(
            id = "s", title = "Vatapi", audio = listOf(AudioTrack("a", "audio/a.m4a", "Class")), hidden = setOf("3"),
            pages = listOf(Page("1", "pages/1.jpg"), Page("L", "pages/Lyrics.txt", 0), Page("2", "pages/2.jpg"), Page("3", "pages/3.jpg")),
        ),
    )
    private fun Song.ids(shows: Shows?) = shownWith(shows).pages.map { it.id }

    @Test fun `a setlist follows the library until it has its own choice`() {
        assertEquals(listOf("1", "L", "2"), song.ids(null))
        val own = song.copyOf(null).copy(order = listOf("2", "1", "L", "3"), hidden = setOf("L"))
        assertEquals(listOf("2", "1", "3"), song.ids(own))
        assertEquals("the library is not touched", listOf("1", "L", "2"), song.ids(null))
    }

    @Test fun `recordings and videos never reach a setlist, not even one that ticked them before`() {
        val full = song.copy(data = song.data.copy(videos = listOf(Video("v", "https://youtu.be/x", "Concert"))))
        for (shows in listOf(null, full.copyOf(null), Shows(listOf("1", "L", "2", "3", "a", "v")))) {
            val shown = full.shownWith(shows)
            assertTrue(shown.audio.isEmpty() && shown.videos.isEmpty())
        }
        assertEquals("the library keeps them", 2, full.audio.size + full.videos.size)
    }

    @Test fun `new and removed pages never break a setlist's choice`() {
        val own = Shows(listOf("gone", "2", "1"), setOf("1"))
        assertEquals("unknown parts come last and follow the library", listOf("2", "L"), song.ids(own))
        assertEquals(4, song.pagesFor(own).size)
    }

    @Test fun `lyrics that grow by a page stay together, shown or not`() {
        val grown = song.copy(data = song.data.copy(pages = song.pages.toMutableList().apply { add(2, Page("L2", "pages/Lyrics.txt", 1)) }))
        assertEquals(listOf("L", "L2", "2", "1"), grown.ids(Shows(listOf("L", "2", "1", "3"), setOf("3"))))
        assertEquals(listOf("2", "1"), grown.ids(Shows(listOf("L", "2", "1", "3"), setOf("3", "L"))))
    }

    @Test fun `parts are named and summed up`() {
        assertEquals(listOf("Page 1", "Lyrics", "Page 2", "Page 3"), song.pageNames().values.toList())
        assertEquals("Page 1, Lyrics, Page 2", song.showing(null))
        assertEquals("All notes show", song.showing(song.copyOf(null).copy(hidden = emptySet())))
        assertEquals("Page 2", song.showing(Shows(listOf("1", "L", "2", "3", "a"), setOf("1", "L", "3", "a"))))
    }

    @Test fun `long lyrics are split between verses and nothing is lost`() {
        val verses = (1..9).map { v -> (1..4).joinToString("\n") { "verse $v line $it" } }
        val pages = lyricPages(verses.joinToString("\n\n"))
        assertEquals(verses, pages.flatMap { it.split("\n\n") })
        assertTrue(pages.all { it.lines().size <= LYRICS_LINES })
        assertEquals((1..50).map { "l$it" }, lyricPages((1..50).joinToString("\n") { "l$it" }).flatMap { it.lines() })
        assertEquals(listOf(""), lyricPages(" \n "))
    }

    @Test fun `the song is found between menus and links`() {
        val html = """<html><head><title>x</title><style>.a{}</style></head><body><nav><ul><li><a href="/">Home</a></li><li><a href="/b">Songs</a></li></ul></nav>
            <div id="page"><h1>My song</h1><div class="post"><p>Pallavi<br>red&nbsp;river runs<br>over the hill</p><p>Charanam 1<br>blue bird sings<br>under the moon</p></div>
            <div class="links"><a href="1">One</a><br><a href="2">Two</a><br><a href="3">Three</a><br><a href="4">Four</a><br><a href="5">Five</a><br><a href="6">Six</a></div></div>
            <footer>Copyright</footer><script>var a = 1;</script></body></html>"""
        val text = lyricsFrom(Jsoup.parse(html))
        assertTrue(text, text.contains("Pallavi\nred river runs\nover the hill\n\nCharanam 1\nblue bird sings\nunder the moon"))
        for (other in listOf("Home", "Copyright", "var a", "Five")) assertFalse(text, text.contains(other))
    }

    @Test fun `a box named lyrics wins, even one line per box`() {
        val html = "<div>" + "<p>story story</p>".repeat(20) + "</div><div class='song-lyrics'><div>a one</div><div>b two</div><div>c three</div><div>d four</div></div>"
        assertEquals("a one\nb two\nc three\nd four", lyricsFrom(Jsoup.parse(html)))
    }

    @Test fun `notation hidden in a page is read, broken at the bars, with the words under their svaras`() {
        val raw = "# My so\u0304ng\n\n*Ragam:* Test   \n\n### Arohana\n\n    tala pattern = ,\n    aksharas = 4\n    S r g S+\n\n## Pallavi\n\n" +
            "    tala pattern = || ,, ,, ,, ,, | ,, ,, | ,, ,, ||\n    aksharas per line = 16\n    \n" +
            "    > 1.\n    a1 a2 a3 a4 a5 a6 a7 a8 b1 b2 b3 b4 c1 c2 c3 c4\n    r1 r2 r3 r4 r5 r6 r7 r8 s1 s2 s3 s4 t1 t2 t3 t4\n    \n    too short\n"
        val hidden = java.util.Base64.getEncoder().encodeToString(java.net.URLEncoder.encode(raw, "UTF-8").replace("+", "%20").toByteArray())
        val html = "<div><p>Show as .</p></div><script type='text/plain' id='notation'>$hidden</script>"
        assertEquals(
            "My s\u014Dng\n\nRagam: Test\n\nArohana\nS r g S+\n\nPallavi\n1.\n" +
                "a1 a2 a3 a4 a5 a6 a7 a8 |\nr1 r2 r3 r4 r5 r6 r7 r8\nb1 b2 b3 b4 | c1 c2 c3 c4 ||\ns1 s2 s3 s4 t1 t2 t3 t4\n\ntoo short",
            lyricsFrom(Jsoup.parse(html)),
        )
        assertTrue("a page that hides something else is read as before", lyricsFrom(Jsoup.parse("<p>one</p><script type='text/plain' id='notation'>%%%</script>")).contains("one"))
    }

    @Test fun `parts and leftovers of the website are recognised`() {
        for (s in listOf("Pallavi", "anupallavi:", "Charanam 2", "[Chorus]", "(Charana)", "Chitte Swara", "Caranam", "Muktayisvaram", "Cittasvaram", "Avarohana")) assertTrue(s, isPartName(s))
        for (s in listOf("pallavi begins here", "", "river")) assertFalse(s, isPartName(s))
        for (s in listOf("Share this page  Print", "© 2024 Someone", "www.example.org", " Home")) assertTrue(s, looksExtra(s))
        assertFalse(looksExtra("red river runs over the hill"))
    }

    @Test fun links() {
        assertEquals("https://youtu.be/abc?si=1", youtubeLink("Watch this https://youtu.be/abc?si=1"))
        assertEquals("https://www.youtube.com/watch?v=abc", youtubeLink("www.youtube.com/watch?v=abc"))
        for (bad in listOf("", "abc", "https://music.youtube.com/watch?v=abc", "https://youtube.com.example.org/x", "https://example.org/youtube.com", "intent://youtube.com/x")) assertNull(bad, youtubeLink(bad))
        assertEquals("https://example.org/a", webLink(" http://example.org/a "))
        assertNull(webLink("file:///etc/hosts.txt"))
        assertNull(webLink("just words"))
    }

    @Test fun `only links to the three music apps are music links`() {
        assertEquals(MusicService.Spotify, MusicService.of(musicLink("open.spotify.com/intl-de/track/1?si=2")!!))
        assertEquals(MusicService.AppleMusic, MusicService.of(musicLink("https://music.apple.com/in/album/a/1?i=2")!!))
        assertEquals(MusicService.YouTubeMusic, MusicService.of(musicLink("https://music.youtube.com/watch?v=abc")!!))
        for (bad in listOf("", "https://youtu.be/abc", "https://open.spotify.com.example.org/x", "https://example.org/music.apple.com")) assertNull(bad, musicLink(bad))
    }

    @Test fun `cards are read from what each music app says`() {
        fun page(vararg meta: Pair<String, String>) = musicCard(Jsoup.parse(meta.joinToString("") { "<meta property='${it.first}' content='${it.second}'>" }))
        assertEquals(MusicCard("Blue Hill", "Ana", "https://i.example.org/a"), page("og:title" to "Blue Hill", "og:description" to "Ana · Hills · Song · 1987", "og:image" to "https://i.example.org/a"))
        assertEquals(MusicCard("Hills", "Ana", null), page("og:title" to "Listen to Hills - Album by Ana | Spotify", "og:description" to "Ana · Album · 1987 · 10 songs"))
        assertEquals(MusicCard("Ana", "", null), page("og:title" to "Ana", "og:description" to "Artist · 7M monthly listeners."))
        assertEquals(
            MusicCard("Song by Night", "Ana", "https://i.example.org/x.jpg/400x400cc.jpg"),
            page("apple:title" to "Song by Night", "og:title" to "Song by Night by Ana on Apple\u00a0Music", "og:image" to "https://i.example.org/x.jpg/1200x630wp-60.jpg"),
        )
        assertNull(page())
        assertEquals(
            MusicCard("Blue Hill", "Ana", "https://i.ytimg.com/vi/x/mqdefault.jpg"),
            musicCard("""{"title":"Blue Hill","author_name":"Ana - Topic","thumbnail_url":"https://i.ytimg.com/vi/x/hqdefault.jpg","height":113}"""),
        )
        assertNull(musicCard("Not Found"))
    }

    @Test fun `music links never reach a setlist`() {
        val with = song.copy(data = song.data.copy(links = listOf(MusicLink("m", "https://open.spotify.com/track/1"))))
        assertEquals(song.copyOf(null), with.copyOf(null))
        assertEquals(emptyList<MusicLink>(), with.shownWith(null).links)
    }

    @Test
    fun `only a higher version number is an update`() {
        for (tag in listOf("v1.0.10", "v1.1", "v2.0.0", "1.0.9.1")) assertTrue(tag, isNewer(tag, "1.0.9"))
        for (tag in listOf("v1.0.9", "1.0.9.0", "v1.0.8", "v0.9.10", "latest", "")) assertFalse(tag, isNewer(tag, "1.0.9"))
    }
}
