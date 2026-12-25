package io.github.vidwathnkaranth.songnotes

import io.github.vidwathnkaranth.songnotes.core.model.CleanMode
import io.github.vidwathnkaranth.songnotes.core.render.findPaper
import io.github.vidwathnkaranth.songnotes.core.render.finish
import io.github.vidwathnkaranth.songnotes.core.render.flatten
import io.github.vidwathnkaranth.songnotes.core.render.inkMask
import io.github.vidwathnkaranth.songnotes.core.render.removedMarks
import io.github.vidwathnkaranth.songnotes.core.render.touchesEdge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Color
import java.awt.Polygon
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs

class CleanupTest {
    private fun BufferedImage.pixels() = getRGB(0, 0, width, height, null, 0, width)
    private fun sample(name: String) = ImageIO.read(File("../samples/$name"))

    @Test fun `clean matches the tested reference on the sample page`() {
        val photo = sample("kannada_notation_page.jpg")
        val flat = flatten(photo.width, photo.height, photo.pixels())
        val mask = inkMask(flat)
        val mine = finish(flat, CleanMode.clean, CleanMode.clean.black, CleanMode.clean.white, mask, null)
        val wanted = ImageIO.read(File("src/test/resources/clean_reference.png")).pixels()
        assertEquals(wanted.size, mine.size)
        var off = 0L; var lost = 0; var ink = 0; var extra = 0
        for (i in mine.indices) {
            val a = (mine[i] shr 8) and 0xFF; val b = (wanted[i] shr 8) and 0xFF
            off += abs(a - b)
            if (b < 110) { ink++; if (a > 200) lost++ }
            if (b > 245 && a < 110) extra++
        }
        val mean = off.toDouble() / mine.size
        println("clean: mean difference $mean, ink $ink, lost $lost, extra $extra")
        File("build/clean_check.png").let { f ->
            val img = BufferedImage(photo.width, photo.height, BufferedImage.TYPE_INT_RGB)
            img.setRGB(0, 0, photo.width, photo.height, mine, 0, photo.width); ImageIO.write(img, "png", f)
            val marks = removedMarks(flat, mask, null, 0xFFE0457B.toInt())
            img.setRGB(0, 0, photo.width, photo.height, IntArray(mine.size) { if (marks[it] != 0) marks[it] else mine[it] }, 0, photo.width)
            ImageIO.write(img, "png", File("build/clean_removed.png"))
        }
        assertTrue("mean difference $mean", mean < 2.0)
        assertTrue("lost $lost of $ink ink pixels", lost < ink * .002)
        assertTrue("$extra extra dark pixels", extra < ink * .002)
    }

    @Test fun `the restore brush brings back what was removed`() {
        val photo = sample("kannada_notation_page.jpg")
        val flat = flatten(photo.width, photo.height, photo.pixels())
        val mask = inkMask(flat)
        assertTrue(removedMarks(flat, mask, null, 1).any { it != 0 })
        assertTrue(removedMarks(flat, mask, ByteArray(mask.size) { -1 }, 1).none { it != 0 })
    }

    private fun desk(paper: Polygon?) = BufferedImage(800, 1000, BufferedImage.TYPE_INT_RGB).apply {
        createGraphics().run {
            color = Color(70, 50, 38); fillRect(0, 0, width, height)
            if (paper != null) {
                color = Color(225, 218, 200); fill(paper)
                color = Color(40, 40, 90)
                for (y in 300..700 step 50) fillRect(250, y, 300, 6)
            }
            dispose()
        }
    }

    @Test fun `edges are found on a tilted sheet`() {
        val img = desk(Polygon(intArrayOf(130, 700, 660, 90), intArrayOf(60, 110, 930, 880), 4))
        val found = findPaper(img.width, img.height, img.pixels())
        assertNotNull(found)
        val wanted = listOf(130f to 60f, 700f to 110f, 660f to 930f, 90f to 880f)
        found!!.zip(wanted).forEach { (p, w) ->
            assertEquals(w.first / 800, p[0], .02f); assertEquals(w.second / 1000, p[1], .02f)
        }
    }

    @Test fun `no edges means the whole picture is kept`() {
        val photo = sample("kannada_notation_page.jpg")
        assertNull(findPaper(photo.width, photo.height, photo.pixels()))
        assertTrue("writing runs off the right side", touchesEdge(flatten(photo.width, photo.height, photo.pixels())))
        val plain = desk(null)
        assertNull(findPaper(plain.width, plain.height, plain.pixels()))
    }
}
