package io.github.vidwathnkaranth.songnotes.feature.reader

import io.github.vidwathnkaranth.songnotes.core.render.LongPage
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.Paint
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.vidwathnkaranth.songnotes.core.design.Dim
import io.github.vidwathnkaranth.songnotes.core.design.Stage
import io.github.vidwathnkaranth.songnotes.core.settings.Animation
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Rotates content in quarter turns and swaps its width and height. Touches rotate with it. */
fun Modifier.quarterTurns(turns: Int): Modifier = if (turns == 0) this else layout { content, limits ->
    val placed = content.measure(Constraints.fixed(limits.maxHeight, limits.maxWidth))
    layout(limits.maxWidth, limits.maxHeight) {
        placed.placeWithLayer((limits.maxWidth - placed.width) / 2, (limits.maxHeight - placed.height) / 2) { rotationZ = 90f * turns }
    }
}

/** How far the page is magnified. */
class Zoom {
    var scale by mutableFloatStateOf(1f); private set
    var offset by mutableStateOf(Offset.Zero); private set
    val on get() = scale > 1.01f

    fun reset() { scale = 1f; offset = Offset.Zero }

    fun change(by: Float, pan: Offset, around: Offset, size: Size) {
        val next = (scale * by).coerceIn(1f, 6f)
        val k = next / scale
        val moved = around - (around - offset) * k + pan
        scale = next
        offset = Offset(moved.x.coerceIn(size.width * (1 - next), 0f), moved.y.coerceIn(size.height * (1 - next), 0f))
        if (next <= 1.01f) reset()
    }
}

// ---- drawing ----

/** An [image], or a [long] page of lyrics moved up by [scroll] pixels. */
class Picture(val image: ImageBitmap? = null, val long: LongPage? = null, val scroll: Float = 0f)

/**
 * Draws the pages of [sheet] inside the surface and returns the area they cover.
 * [picture] gives the best picture available right now, or null while the first one is prepared.
 */
private fun DrawScope.drawSheet(sheet: Sheet, night: Boolean, ghost: Boolean, picture: (Sheet, Int) -> Picture?): Rect {
    if (sheet.scrolls) return drawLong(picture(sheet, 0), night, ghost)
    var area: Rect? = null
    val slots = sheet.pages.size
    val slot = Size(size.width / slots, size.height)
    sheet.pages.indices.forEach { i ->
        val image = picture(sheet, i)?.image
        val r = if (image == null) Rect(Offset(slot.width * i, 0f), slot) else {
            val k = min(slot.width / image.width, slot.height / image.height)
            val w = image.width * k; val h = image.height * k
            // Two pages meet in the middle like an open book.
            val x = when { slots == 1 -> (slot.width - w) / 2; i == 0 -> slot.width - w; else -> slot.width }
            Rect(Offset(x, (slot.height - h) / 2), Size(w, h))
        }
        if (image == null) {
            if (!ghost) drawRect(if (night) Stage.nightPaper else Stage.paper, r.topLeft, r.size)
        } else {
            drawImage(
                image, dstOffset = IntOffset(r.left.roundToInt(), r.top.roundToInt()),
                dstSize = IntSize(r.width.roundToInt(), r.height.roundToInt()),
                alpha = if (ghost) .07f else 1f, colorFilter = if (night) Stage.nightFilter else null,
            )
        }
        area = area?.let { Rect(min(it.left, r.left), min(it.top, r.top), maxOf(it.right, r.right), maxOf(it.bottom, r.bottom)) } ?: r
    }
    return area ?: Rect(Offset.Zero, size)
}

/** The part of a long page that is on the screen. It fills the whole surface. */
private fun DrawScope.drawLong(page: Picture?, night: Boolean, ghost: Boolean): Rect {
    val area = Rect(Offset.Zero, size)
    drawIntoCanvas { canvas ->
        // Colours change for all of it at once: the paper and the letters.
        val layer = night || ghost
        if (layer) canvas.saveLayer(area, Paint().apply { if (night) colorFilter = Stage.nightFilter; if (ghost) alpha = .07f })
        canvas.save()
        canvas.clipRect(area)
        canvas.drawRect(area, Paint().apply { color = Stage.lyricPaper })
        canvas.translate(0f, -(page?.scroll ?: 0f))
        page?.long?.draw(canvas.nativeCanvas)
        canvas.restore()
        if (layer) canvas.restore()
    }
    return area
}

fun DrawScope.drawBook(book: Book, sheets: List<Sheet>, style: Animation, night: Boolean, zoom: Zoom, picture: (Sheet, Int) -> Picture?) {
    drawRect(Stage.background)
    if (sheets.isEmpty()) return
    val pos = book.pos.coerceIn(0f, sheets.size - 1f)
    val low = floor(pos).toInt()
    val part = pos - low
    val top = sheets[low]
    if (part < .0005f || low == sheets.lastIndex) {
        if (zoom.on) withTransform({ translate(zoom.offset.x, zoom.offset.y); scale(zoom.scale, zoom.scale, Offset.Zero) }) { drawSheet(top, night, false, picture) }
        else drawSheet(top, night, false, picture)
        return
    }
    val under = sheets[low + 1]
    when {
        book.halfSteps -> {
            // The next page arrives from the top. At the half step the line rests in the middle.
            val y = size.height * part
            clipRect(top = y) { drawSheet(top, night, false, picture) }
            clipRect(bottom = y) { drawRect(Stage.background); drawSheet(under, night, false, picture) }
            drawLine(Stage.accent, Offset(0f, y), Offset(size.width, y), Dim.stroke.toPx())
        }
        style == Animation.Curl -> drawCurl(part, book, top, under, night, picture)
        else -> {
            translate(size.width * (1 - part)) { drawSheet(under, night, false, picture) }
            translate(-size.width * part) { drawRect(Stage.background); drawSheet(top, night, false, picture) }
        }
    }
}

/**
 * Folds the page along a straight line. The corner is pulled from the right edge across to the left;
 * the fold is always halfway between where the corner was and where it is now.
 */
private fun DrawScope.drawCurl(part: Float, book: Book, top: Sheet, under: Sheet, night: Boolean, picture: (Sheet, Int) -> Picture?) {
    val all = listOf(Offset.Zero, Offset(size.width, 0f), Offset(size.width, size.height), Offset(0f, size.height))
    var page = Rect.Zero
    clipRect(0f, 0f, 0f, 0f) { page = drawSheet(top, night, false, picture) }  // measured only, nothing is drawn
    val w = page.width
    val corner = Offset(page.right, if (book.fromBottom) page.bottom else page.top)
    val x = w * (1 - 2 * part)
    // The page is attached at its left edge, so the corner can never be further than its width.
    val reach = sqrt((w * w - x * x).coerceAtLeast(0f))
    val rise = (abs(book.lift) * page.height * sin(PI.toFloat() * part)).coerceAtMost(reach * .9f)
    val now = Offset(page.left + x, corner.y + if (book.fromBottom) -rise else rise)
    val pull = corner - now
    val length = pull.getDistance()
    if (length < 1f) { drawSheet(top, night, false, picture); return }
    val normal = pull / length
    val fold = (corner + now) / 2f

    val flat = pathOf(cut(all, fold, normal, front = false))
    val open = pathOf(cut(all, fold, normal, front = true))
    val lifted = cut(listOf(page.topLeft, page.topRight, page.bottomRight, page.bottomLeft), fold, normal, front = true)
    val flap = pathOf(lifted.map { mirror(it, fold, normal) })
    val deep = (length / 2).coerceAtLeast(1f)

    clipPath(open) {
        drawRect(Stage.background)
        drawSheet(under, night, false, picture)
        val shadow = min(deep, w * .16f)
        drawRect(Brush.linearGradient(listOf(Stage.shade.copy(alpha = .5f), Stage.shade.copy(alpha = 0f)), fold, fold + normal * shadow))
    }
    clipPath(flat) {
        drawRect(Stage.background)
        drawSheet(top, night, false, picture)
        for (i in 1..4) drawPath(flap, Stage.shade.copy(alpha = .07f), style = Stroke(w * .014f * i))
    }
    val paper = if (night) Stage.nightPaper else Stage.foldLight
    drawPath(flap, paper)
    clipPath(flap) {
        val m = Matrix()
        val d = 2 * (fold.x * normal.x + fold.y * normal.y)
        m[0, 0] = 1 - 2 * normal.x * normal.x; m[1, 0] = -2 * normal.x * normal.y
        m[0, 1] = -2 * normal.x * normal.y; m[1, 1] = 1 - 2 * normal.y * normal.y
        m[3, 0] = d * normal.x; m[3, 1] = d * normal.y
        withTransform({ transform(m) }) { drawSheet(top, night, true, picture) }
    }
    // The bend: dark where it leaves the page, a soft shine, then flat paper.
    drawPath(
        flap,
        Brush.linearGradient(
            0f to Stage.shade.copy(alpha = .34f), .10f to Stage.shade.copy(alpha = .10f), .26f to Stage.shine.copy(alpha = if (night) .10f else .55f),
            .55f to Stage.shine.copy(alpha = 0f), 1f to Stage.shade.copy(alpha = .10f),
            start = fold, end = fold - normal * deep,
        ),
    )
}

private fun pathOf(points: List<Offset>) = Path().apply {
    points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
    close()
}

// ---- touch ----

/** What the reader allows right now. Read at the start of each touch. */
class TouchRules(
    val locked: Boolean, val zoom: Boolean, val swipe: Boolean, val edgeTaps: Boolean,
    val mayTurn: () -> Boolean, val turned: () -> Unit, val turn: (dir: Int) -> Unit,
    /** Set while a long page is open. */
    val scroll: Scroller?,
    val touched: () -> Unit, val centreTap: () -> Unit, val doubleTap: (Offset) -> Unit,
)

suspend fun PointerInputScope.readerTouch(book: Book, zoom: Zoom, rules: () -> TouchRules) = awaitEachGesture {
    val down = awaitFirstDown()
    val r = rules()
    r.touched()
    val area = Size(size.width.toFloat(), size.height.toFloat())
    val slop = viewConfiguration.touchSlop
    val speed = VelocityTracker().apply { addPointerInputChange(down) }
    var dir = 0            // the turn being dragged, or 0
    var moved = false
    var pinched = false
    var refused = false
    val stopped = r.scroll?.hold() == true
    while (true) {
        val event = awaitPointerEvent()
        val fingers = event.changes.count { it.pressed }
        val main = event.changes.find { it.id == down.id }
        if (fingers >= 2 && r.zoom && dir == 0) {
            pinched = true
            zoom.change(event.calculateZoom(), event.calculatePan(), event.calculateCentroid(), area)
            event.changes.forEach { it.consume() }
            continue
        }
        if (main == null) break
        speed.addPointerInputChange(main)
        val dx = main.position.x - down.position.x
        val dy = main.position.y - down.position.y
        if (!moved && sqrt(dx * dx + dy * dy) > slop) {
            moved = true
            if (!pinched && !zoom.on && abs(dx) > abs(dy)) {
                val wanted = if (dx < 0) 1 else -1
                refused = !r.swipe || !r.mayTurn() || !book.canTurn(wanted)
                if (!refused) {
                    dir = wanted
                    book.fromBottom = down.position.y > area.height * .4f
                    if (book.halfSteps || !book.animated) { r.turn(dir); refused = true; dir = 0 }
                }
            }
        }
        if (dir != 0) {
            val span = (if (dir > 0) down.position.x else area.width - down.position.x).coerceAtLeast(area.width * .4f)
            book.lift = (.10f + abs(dy) / area.height).coerceAtMost(.5f)
            book.drag(dir, -dir * dx / span)
            main.consume()
        } else if (moved && zoom.on && r.zoom) {
            val before = zoom.offset.y
            zoom.change(1f, main.positionChange(), Offset.Zero, area)
            // At the edge of the magnified screen, a long page goes on moving.
            r.scroll?.by((zoom.offset.y - before - main.positionChange().y) / zoom.scale)
            main.consume()
        } else if (moved && !refused && !pinched) r.scroll?.let {
            it.by(-main.positionChange().y)
            main.consume()
        }
        // Checked last: when the phone stutters, the lift is the only event that knows how far the finger went.
        if (fingers == 0) break
    }
    when {
        dir != 0 -> {
            val v = speed.calculateVelocity().x * -dir / density
            val share = abs(book.pos - book.target)
            if (v > 350f || (share > .32f && v > -150f)) { book.turn(dir, fromGesture = true); r.turned() } else book.settle()
        }
        moved && !refused && !pinched && r.scroll != null -> r.scroll.fling(-speed.calculateVelocity().y / zoom.scale)
        moved || pinched || refused || stopped -> Unit
        else -> {
            val x = down.position.x / area.width
            when {
                r.edgeTaps && x > 1 - EDGE -> r.turn(1)
                r.edgeTaps && x < EDGE -> r.turn(-1)
                r.locked && !r.zoom -> Unit
                else -> {
                    val again = withTimeoutOrNull(DOUBLE_TAP_MS) { awaitFirstDown() }
                    if (again == null) { if (!r.locked) r.centreTap() } else {
                        do { val e = awaitPointerEvent(); e.changes.forEach { it.consume() } } while (e.changes.any { it.pressed })
                        r.doubleTap(down.position)
                    }
                }
            }
        }
    }
}

private const val EDGE = .22f
private const val DOUBLE_TAP_MS = 220L
