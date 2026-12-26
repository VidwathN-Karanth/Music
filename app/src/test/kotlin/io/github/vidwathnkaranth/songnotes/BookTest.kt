package io.github.vidwathnkaranth.songnotes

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
