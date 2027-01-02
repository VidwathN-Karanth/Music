package io.github.vidwathnkaranth.songnotes.core.design

import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/** The treble clef of the Noto Music font (SIL Open Font License), 35.3 wide and 100 high. */
private const val CLEF =
    "M15.2 30.8Q14.4 27.7 13.9 24.7Q13.4 21.7 13.4 18.6Q13.4 15.9 13.8 13.5Q14.1 11.1 14.8 9.1Q15.6 6.8 16.8 4.7Q18 2.7 19.4 1.3Q20.7 0 21.8 0Q23.2 0 25.6 4.9" +
        "Q26.8 7.4 27.4 10.3Q27.9 13.2 27.9 16.5Q27.9 20.6 26.8 24.6Q25.8 28.7 23.6 32.3Q21.5 35.9 18.6 38.6L20.6 48.3Q21.5 48.2 22.1 48.1Q22.6 48 22.9 48Q26.4 48 29.2 50" +
        "Q32 52 33.6 55.3Q35.3 58.5 35.3 62.4Q35.3 66.8 33 70.4Q30.7 73.9 26.2 75.6Q26.4 76.6 27.8 83.8Q28.2 85.5 28.3 86.5Q28.5 87.5 28.6 88.3Q28.6 89 28.6 90" +
        "Q28.6 92.9 27.2 95.2Q25.8 97.5 23.4 98.7Q21 100 18.1 100Q15.1 100 12.8 98.9Q10.5 97.7 9.1 95.8Q7.8 93.8 7.8 91.2Q7.8 88.4 9.3 86.5Q10.9 84.7 13.7 84.7" +
        "Q16.1 84.7 17.6 86.5Q19.2 88.2 19.2 90.6Q19.2 92.7 17.7 94.3Q16.3 95.8 14 95.8H13.4Q14.9 98.1 18.1 98.1Q22.1 98.1 24.4 95.5Q26.6 92.9 26.6 88.9" +
        "Q26.6 87.9 26.4 86.2Q26.2 84.6 25.6 82.3Q25 80 24.7 78.5Q24.4 77 24.2 76.3Q22.3 76.9 19.6 76.9Q14.7 76.9 9.9 74Q5.3 71.1 2.7 66.4Q0 61.7 0 56.2" +
        "Q0 51 2.4 46.4Q4.7 41.9 8.2 38Q11.7 34.2 15.2 30.8ZM16.8 29.3Q18.1 28.6 19.6 26.8Q21.1 24.9 22.5 22.5Q23.9 20 24.8 17.6Q25.6 15.1 25.6 13.2Q25.6 11.1 25 9.9" +
        "Q24.4 8.7 22.8 8.7Q21.4 8.7 20.1 9.9Q18.8 11.2 17.8 13.3Q16.8 15.4 16.2 18Q15.6 20.6 15.6 23.3Q15.6 25.2 16 26.7Q16.4 28.2 16.8 29.3ZM25.7 73.8Q31.4 71.4 31.4 63.9" +
        "Q31.4 61.4 30.1 59.4Q28.8 57.3 26.7 56.1Q24.5 54.9 21.9 54.9ZM20.1 55.1Q18.5 55.5 17.1 56.6Q15.8 57.7 14.9 59.3Q14.1 60.9 14.1 62.7Q14.1 64.1 14.8 65.7" +
        "Q15.6 67.2 16.7 68.1Q17.4 68.8 18.2 69.2Q19.1 69.6 19.1 69.9Q19.1 70.1 18.5 70.3Q16.3 69.7 14.5 68.3Q12.8 66.9 11.7 64.8Q10.7 62.8 10.7 60.5Q10.7 58 11.7 55.7" +
        "Q12.8 53.3 14.6 51.5Q16.4 49.7 18.7 48.7L17 40Q10.3 45.4 7.2 50.7Q4 55.9 4 61Q4 64.8 6 68Q8 71.2 11.4 73.2Q14.8 75.2 19.1 75.2Q20.2 75.2 21.4 75Q22.6 74.8 23.9 74.4Z"

enum class Tail { Quarter, Eighth, Beam }

/** [at] runs from 0 to 1 along the staff, [step] counts half gaps down from the middle line. */
data class Note(val at: Float, val step: Int, val tail: Tail = Tail.Quarter)

/** The tune over the library, the setlists and the first screens. */
val Overture = listOf(
    Note(.24f, 2, Tail.Beam), Note(.32f, 0), Note(.44f, -2), Note(.55f, 1, Tail.Beam), Note(.63f, -1), Note(.75f, -3, Tail.Eighth), Note(.88f, 0),
)

/** A song's title plays its own little tune: every letter is a note. */
fun tuneOf(title: String): List<Note> {
    val letters = title.lowercase().filter { it.isLetterOrDigit() }.ifEmpty { "song" }
    return List(6) { i ->
        val step = (letters[i % letters.length].code - 'a'.code).mod(8) * 5 % 8 - 3
        Note(.3f + i * .115f, step, if (i % 3 == 0 && i < 5) Tail.Beam else Tail.Quarter)
    }
}

/** Five staff lines bending like a ribbon, with [notes] on them. Paths are worked out once per size, then only drawn. */
private class Ribbon(val size: Size, notes: List<Note>, gap: Float, wave: Float, phase: Float, middle: Float, clefAt: Float?) {
    val lines = Path()
    val ink = Path()
    val clef = Path()

    init {
        fun y(x: Float) = middle + wave * sin(x / size.width * 2 * PI.toFloat() + phase)
        for (i in -2..2) {
            var x = 0f
            lines.moveTo(0f, y(0f) + i * gap)
            while (x < size.width) { x += gap; lines.lineTo(x, y(x) + i * gap) }
        }
        val heads = notes.map { Offset(it.at * size.width, y(it.at * size.width) + it.step * gap / 2) }
        val stem = gap * .16f
        var beamed = false
        notes.forEachIndexed { i, note ->
            val head = heads[i]
            ink.addPath(Path().apply {
                addOval(Rect(-gap * .66f, -gap * .47f, gap * .66f, gap * .47f))
                transform(Matrix().apply { translate(head.x, head.y); rotateZ(-20f) })
            })
            val x = head.x + gap * .52f
            fun post(at: Float, from: Float, to: Float) = ink.addRect(Rect(at, to, at + stem, from))
            if (beamed) { beamed = false; return@forEachIndexed }
            val other = heads.getOrNull(i + 1)
            if (note.tail == Tail.Beam && other != null) {
                val x2 = other.x + gap * .52f
                val top = min(head.y, other.y) - gap * 3.1f
                val lean = (other.y - head.y) * .25f
                post(x, head.y, top - lean); post(x2, other.y, top + lean)
                ink.moveTo(x, top - lean); ink.lineTo(x2 + stem, top + lean); ink.lineTo(x2 + stem, top + lean + gap * .5f); ink.lineTo(x, top - lean + gap * .5f); ink.close()
                beamed = true
            } else {
                val top = head.y - gap * 3.3f
                post(x, head.y, top)
                if (note.tail == Tail.Eighth) {
                    ink.moveTo(x, top)
                    ink.relativeCubicTo(gap * .1f, gap, gap * 1.2f, gap * 1.1f, gap * .7f, gap * 2.2f)
                    ink.relativeCubicTo(gap * .1f, -gap * .8f, -gap * .5f, -gap * 1.1f, -gap * .7f, -gap * 1.2f)
                    ink.close()
                }
            }
        }
        if (clefAt != null) {
            val h = gap * 7.4f
            clef.addPath(PathParser().parsePathString(CLEF).toPath())
            clef.transform(Matrix().apply { translate(clefAt, y(clefAt + h * .18f) - h / 2); scale(h / 100, h / 100) })
        }
    }

    fun DrawScope.draw(line: Brush, note: Color, clefColor: Color) {
        drawPath(lines, line, style = Stroke(Dim.hair.toPx()))
        drawPath(ink, note)
        drawPath(clef, clefColor)
    }
}

/** Staff lines, notes and a treble clef flowing across the screen behind a title. */
@Composable
fun Staff(modifier: Modifier = Modifier, notes: List<Note> = Overture, clefAt: Dp? = Dim.gutter, gap: Dp = 9.dp) {
    val c = Ui.c
    Box(modifier.clearAndSetSemantics { }.drawWithCache {
        val g = gap.toPx()
        val ribbon = Ribbon(size, notes, g, g * .78f, .4f, size.height * .54f, clefAt?.toPx())
        val brush = Brush.horizontalGradient(listOf(c.staff.copy(alpha = if (clefAt == null) 0f else .55f), c.staff.copy(alpha = .7f), c.staff.copy(alpha = .15f)))
        onDrawBehind { with(ribbon) { draw(brush, c.staff, c.accent) } }
    })
}

/** The colour a song keeps, whatever its title becomes. */
fun clothOf(id: String) = CoverInk.cloths[id.hashCode().mod(CoverInk.cloths.size)]

/** A song's drawn cover at one size, ready to be drawn again and again. */
private class DrawnCover(id: String, title: String, size: Size, density: Density) {
    private val ribbon = with(density) {
        val gap = min(size.height * .09f, (if (size.width > Dim.welcomeArt.toPx() / 2) 13 else 10).dp.toPx())
        Ribbon(size, tuneOf(title), gap, size.height * .07f, id.hashCode().mod(6).toFloat(), size.height * .56f, size.width * .06f)
    }
    private val cloth = Brush.linearGradient(clothOf(id).toList(), Offset.Zero, Offset(size.width, size.height))
    private val lamp = Brush.radialGradient(listOf(CoverInk.light, CoverInk.light.copy(alpha = 0f)), Offset(size.width * .28f, 0f), size.width * .7f)
    private val ruled = Brush.linearGradient(listOf(CoverInk.lines, CoverInk.lines))

    fun DrawScope.draw() {
        drawRect(cloth); drawRect(lamp)
        with(ribbon) { draw(ruled, CoverInk.cream, CoverInk.cream) }
    }
}

/** A song's drawn cover. */
@Composable
fun Cover(id: String, title: String, modifier: Modifier = Modifier, shape: Shape = Shapes.cover) =
    Box(modifier.clearAndSetSemantics { }.clip(shape).drawWithCache {
        val cover = DrawnCover(id, title, size, this)
        onDrawBehind { with(cover) { draw() } }
    })

/** The same cover as a picture, for Android's lock screen. */
fun drawnCover(id: String, title: String, side: Int): Bitmap {
    val picture = ImageBitmap(side, side)
    val size = Size(side.toFloat(), side.toFloat())
    val density = Density(side / (Dim.welcomeArt.value / 2))
    CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(picture), size) { with(DrawnCover(id, title, size, density)) { draw() } }
    return picture.asAndroidBitmap()
}

/** The background of the whole app: a stage light from above. */
@Composable
fun Modifier.stageLight(): Modifier {
    val c = Ui.c
    return background(c.background).drawWithCache {
        val r = size.maxDimension * .5f
        val light = Brush.radialGradient(listOf(c.glow, c.glow.copy(alpha = 0f)), Offset(size.width / 2, 0f), r)
        onDrawBehind { drawRect(light, size = size.copy(height = r)) }
    }
}

/** Lets a picture melt into whatever is behind it. */
fun Modifier.meltDown() = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
    drawContent()
    drawRect(Brush.verticalGradient(.45f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
}

/** Makes an item of a padded list as wide as the list. */
fun Modifier.bleed(padding: Dp) = layout { item, room ->
    val extra = padding.roundToPx()
    val wide = room.maxWidth + extra * 2
    val placed = item.measure(room.copy(minWidth = wide, maxWidth = wide))
    layout(room.maxWidth, placed.height) { placed.place(-extra, 0) }
}

/** A place in the running order, written in a note head. */
@Composable
fun NoteNumber(number: Int, modifier: Modifier = Modifier, fill: Color = Ui.c.accent, ink: Color = Ui.c.onAccent) = Box(modifier.size(Dim.noteWide, Dim.noteTall), Alignment.Center) {
    Box(Modifier.size(Dim.noteWide, Dim.noteTall).rotate(-16f).drawBehind {
        val inset = Offset(size.width * .05f, size.height * .09f)
        drawOval(fill, inset, Size(size.width - inset.x * 2, size.height - inset.y * 2))
    })
    Text("$number", color = ink, style = Type.number, maxLines = 1)
}
