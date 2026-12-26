package io.github.vidwathnkaranth.songnotes

import io.github.vidwathnkaranth.songnotes.core.render.distance
import io.github.vidwathnkaranth.songnotes.core.model.PenStroke
import io.github.vidwathnkaranth.songnotes.core.model.PenColor
import androidx.compose.ui.unit.Density
import io.github.vidwathnkaranth.songnotes.feature.reader.Scroller
import androidx.compose.ui.geometry.Offset
import io.github.vidwathnkaranth.songnotes.core.design.ConcertHall
import io.github.vidwathnkaranth.songnotes.core.design.Manuscript
import io.github.vidwathnkaranth.songnotes.core.design.Stage
import io.github.vidwathnkaranth.songnotes.core.model.Page
import io.github.vidwathnkaranth.songnotes.core.model.Song
import io.github.vidwathnkaranth.songnotes.core.model.SongFile
import io.github.vidwathnkaranth.songnotes.feature.reader.Book
import io.github.vidwathnkaranth.songnotes.feature.reader.TurnGuard
import io.github.vidwathnkaranth.songnotes.feature.reader.cut
import io.github.vidwathnkaranth.songnotes.feature.reader.sheetsOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookTest {
    @Test fun `a pencil stroke is saved small and comes back in the same place`() {
        val xy = listOf(.1f, .2f, .1234f, .1999f, 0f, 1f)
        val saved = PenStroke.of(PenColor.red, .005f, xy)
        assertEquals("1000 2000 234 -1 -1234 8001", saved.points)
        saved.xy().forEachIndexed { i, v -> assertEquals(xy[i], v, .0001f) }
        assertEquals(0, saved.copy(points = "7 x").xy().size)  // a damaged file
        // The eraser reaches the middle of a line, not only its points.
        assertEquals(1f, distance(floatArrayOf(0f, 0f, 10f, 0f), 5f, 1f), .001f)
        assertEquals(5f, distance(floatArrayOf(0f, 0f), 3f, 4f), .001f)
    }

    private fun song(id: String, pages: Int) = Song(id, SongFile(id = id, title = id, pages = List(pages) { Page("$id$it", "pages/$it.jpg") }))

    @Test fun `a setlist is one book and empty songs are skipped`() {
        val sheets = sheetsOf(listOf(song("a", 3), song("b", 0), song("c", 1)), twoPages = false)
        assertEquals(listOf("a0", "a1", "a2", "c0"), sheets.map { it.pages.single().id })
        assertEquals(listOf(false, false, true, true), sheets.map { it.endsSong })
    }

    @Test fun `two pages never mix songs`() {
        val sheets = sheetsOf(listOf(song("a", 3), song("c", 2)), twoPages = true)
        assertEquals(listOf(listOf("a0", "a1"), listOf("a2"), listOf("c0", "c1")), sheets.map { s -> s.pages.map { it.id } })
    }

    @Test fun `a long page of lyrics is alone, also with two pages side by side`() {
        val pages = listOf(Page("p0", "pages/0.jpg"), Page("p1", "pages/1.jpg"), Page("p2", "pages/2.jpg"), Page("long", "pages/l.txt"), Page("p3", "pages/3.jpg"), Page("l0", "pages/k.txt", 0))
        val sheets = sheetsOf(listOf(Song("a", SongFile(id = "a", title = "a", pages = pages))), twoPages = true)
        assertEquals(listOf(listOf("p0", "p1"), listOf("p2"), listOf("long"), listOf("p3", "l0")), sheets.map { s -> s.pages.map { it.id } })
        assertEquals(listOf(false, false, true, false), sheets.map { it.scrolls })
    }

    @Test fun `a long page moves screen by screen and stops at both ends`() {
        val s = Scroller(CoroutineScope(Dispatchers.Unconfined), Density(1f))
        s.fit(250f)
        assertFalse(s.step(-1, 100f, false))
        assertEquals(listOf(100f, 200f, 250f), List(3) { assertTrue(s.step(1, 100f, false)); s.y })
        assertFalse(s.step(1, 100f, false))
        s.fit(500f); assertEquals(500f, s.y)
        s.by(-900f); assertEquals(0f, s.y)
        s.fit(-10f); assertFalse(s.canStep(1))
    }

    private fun book(count: Int) = Book(CoroutineScope(Dispatchers.Unconfined), 0).also { it.count = count; it.animated = false }

    @Test fun `turning stops at both ends`() {
        val b = book(3)
        assertFalse(b.turn(-1))
        repeat(2) { assertTrue(b.turn(1)) }
        assertFalse(b.turn(1))
        assertEquals(2, b.sheet)
    }

    @Test fun `half-page turn takes two steps for each page`() {
        val b = book(3).also { it.halfSteps = true }
        b.turn(1); assertEquals(.5f, b.pos); assertEquals(0, b.sheet)
        b.turn(1); assertEquals(1f, b.pos); assertEquals(1, b.sheet)
    }

    @Test fun `stage lock ignores a second turn that comes too soon`() {
        val g = TurnGuard()
        assertTrue(g.allows(0, 600)); g.turned(0)
        assertFalse(g.allows(599, 600))
        assertTrue(g.allows(600, 600))
    }

    @Test fun `folding cuts a page in two`() {
        val page = listOf(Offset(0f, 0f), Offset(10f, 0f), Offset(10f, 20f), Offset(0f, 20f))
        val right = cut(page, Offset(6f, 0f), Offset(1f, 0f), front = true)
        assertEquals(setOf(6f, 10f), right.map { it.x }.toSet())
        assertEquals(setOf(0f, 6f), cut(page, Offset(6f, 0f), Offset(1f, 0f), front = false).map { it.x }.toSet())
    }

    @Test fun `every text colour is readable`() {
        fun contrast(a: Color, b: Color): Float { val (x, y) = listOf(a.luminance(), b.luminance()).sortedDescending(); return (x + .05f) / (y + .05f) }
        for (p in listOf(ConcertHall, Manuscript)) for ((name, pair) in mapOf(
            "text" to (p.text to p.background), "text on card" to (p.text to p.card), "muted" to (p.muted to p.background),
            "muted on card" to (p.muted to p.card), "accent" to (p.accent to p.background), "button" to (p.onAccent to p.accent),
        )) assertTrue("$name in ${if (p.dark) "dark" else "light"}: ${contrast(pair.first, pair.second)}", contrast(pair.first, pair.second) >= 4.5f)
        assertTrue(contrast(Stage.muted, Stage.background) >= 4.5f && contrast(Stage.onAccent, Stage.accent) >= 4.5f)
    }
}
