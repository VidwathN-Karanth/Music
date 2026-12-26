package io.github.vidwathnkaranth.songnotes.feature.reader

import android.graphics.Matrix
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.compose.LifecycleStartEffect
import io.github.vidwathnkaranth.songnotes.LocalApp
import io.github.vidwathnkaranth.songnotes.core.design.Ask
import io.github.vidwathnkaranth.songnotes.core.design.Dim
import io.github.vidwathnkaranth.songnotes.core.design.IconBtn
import io.github.vidwathnkaranth.songnotes.core.design.Icons
import io.github.vidwathnkaranth.songnotes.core.design.Shapes
import io.github.vidwathnkaranth.songnotes.core.design.Stage
import io.github.vidwathnkaranth.songnotes.core.design.Type
import io.github.vidwathnkaranth.songnotes.core.model.Edit
import io.github.vidwathnkaranth.songnotes.core.model.Page
import io.github.vidwathnkaranth.songnotes.core.model.PenColor
import io.github.vidwathnkaranth.songnotes.core.model.PenStroke
import io.github.vidwathnkaranth.songnotes.core.model.Song
import io.github.vidwathnkaranth.songnotes.core.model.pageNames
import io.github.vidwathnkaranth.songnotes.core.render.Geometry
import io.github.vidwathnkaranth.songnotes.core.render.Ink
import io.github.vidwathnkaranth.songnotes.core.render.LongPage
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** How thick the pencil is, as a share of the page's width on the screen. */
private val WIDTHS = listOf(.0015f, .003f, .006f, .012f)
private val WIDTH_NAMES = listOf("Extra thin", "Thin", "Medium", "Thick")
/** The same four on their buttons. */
private val LINE_SIZES = listOf(Dim.hair, Dim.stroke, Dim.tab, Dim.s)
private const val MOST_PIXELS = 3000f

/**
 * The page being written on. The original is [w] by [h], and [toScreen] says where each of its points is shown.
 * It is a picture, or a long page of lyrics that moves up and down.
 */
private class Desk(val w: Float, val h: Float, val toScreen: Matrix, val shown: Size, val image: ImageBitmap? = null, val long: LongPage? = null)

private fun Matrix.at(p: Offset) = floatArrayOf(p.x, p.y).also { mapPoints(it) }.let { Offset(it[0], it[1]) }

/** Writing on one page with a finger or a pen. The original file is never touched: the strokes are saved in the song and drawn over the page. */
@Composable
fun PenScreen(song: Song, page: Page, share: Float, onClose: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val latest by rememberUpdatedState(page)
    var pen by remember { mutableStateOf(page.edit?.pen.orEmpty()) }
    var past by remember { mutableStateOf(listOf<List<PenStroke>>()) }
    var future by remember { mutableStateOf(listOf<List<PenStroke>>()) }
    var color by rememberSaveable { mutableStateOf(PenColor.red) }
    var width by rememberSaveable { mutableIntStateOf(2) }
    var erasing by rememberSaveable { mutableStateOf(false) }
    var clearing by rememberSaveable { mutableStateOf(false) }
    var started by rememberSaveable { mutableStateOf(false) }

    /** One step that Undo takes back. [before] is what was there when the finger came down. */
    fun keep(before: List<PenStroke>, next: List<PenStroke>) { if (next != before) { past = past + listOf(before); future = emptyList() }; pen = next }
    fun undo() { if (past.isNotEmpty()) { future = future + listOf(pen); pen = past.last(); past = past.dropLast(1) } }
    fun redo() { if (future.isNotEmpty()) { past = past + listOf(pen); pen = future.last(); future = future.dropLast(1) } }

    // Saved by itself: after a short rest, when the app goes away, and on leaving.
    fun save(what: List<PenStroke>) {
        if (what != latest.edit?.pen.orEmpty()) app.library.updateSong(song.id) { s -> s.copy(pages = s.pages.map { if (it.id == page.id) it.with(what) else it }) }
    }
    var holding by remember { mutableStateOf<List<PenStroke>?>(null) }  // the state before an eraser swipe that is not over
    LaunchedEffect(pen, holding == null) { if (holding == null) { delay(1500); save(pen) } }
    LifecycleStartEffect(Unit) { onStopOrDispose { save(holding ?: pen) } }
    fun close() { save(holding ?: pen); onClose() }
    BackHandler(onBack = ::close)

    // ---- the page ----

    var size by remember { mutableStateOf(IntSize.Zero) }
    val zoom = remember { Zoom() }
    val scroller = remember { Scroller(scope, density).takeIf { page.scrolls } }
    var desk by remember { mutableStateOf<Desk?>(null) }
    val bare = remember { (page.edit ?: Edit()).copy(pen = emptyList()) }
    LaunchedEffect(size) {
        if (size == IntSize.Zero) return@LaunchedEffect
        zoom.reset()
        val uri = app.library.uri(song, page.file)
        val area = Size(size.width.toFloat(), size.height.toFloat())
        if (scroller != null) {
            val long = app.renderer.long(uri, size.width, size.height, fixed = true)
            val first = desk == null
            scroller.fit(long.height - area.height)
            if (first) scroller.by(share * scroller.max)
            desk = Desk(LongPage.WIDTH, LongPage.WIDTH, Matrix().apply { setScale(long.k, long.k) }, area, long = long)
            return@LaunchedEffect
        }
        // Bigger than the screen, so it stays sharp when it is magnified.
        val more = (MOST_PIXELS / max(size.width, size.height)).coerceIn(1f, 2f)
        val image = app.renderer.page(uri, page.pdfPage, bare, (size.width * more).toInt(), (size.height * more).toInt()).asImageBitmap()
        val k = min(area.width / image.width, area.height / image.height)
        val shown = Size(image.width * k, image.height * k)
        // Without its size the file is missing, and the picture says so. Then there is nothing to write on.
        val original = runCatching { app.renderer.sizeOf(uri, page.pdfPage) }.getOrNull()
        if (original == null) { app.library.say("This page can’t be written on, because its file can’t be read."); onClose(); return@LaunchedEffect }
        val (w, h) = original
        val place = Geometry(w, h, bare, shown.width.roundToInt(), shown.height.roundToInt()).matrix
        place.postTranslate((area.width - shown.width) / 2, (area.height - shown.height) / 2)
        desk = Desk(w.toFloat(), h.toFloat(), place, shown, image)
    }
    /** From the original to the screen, as it is scrolled and magnified right now. */
    fun toScreen(on: Desk) = Matrix(on.toScreen).apply {
        postTranslate(0f, -(scroller?.y ?: 0f))
        postScale(zoom.scale, zoom.scale)
        postTranslate(zoom.offset.x, zoom.offset.y)
    }

    // ponytail: every change prepares all strokes again. Fine for hundreds; keep the old ones prepared if pages ever hold thousands.
    val ink = remember(pen, desk) { desk?.let { Ink(pen, it.w, it.h) } }
    var live by remember { mutableStateOf<Ink.Line?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    var penSeen by remember { mutableStateOf(false) }
    /** Where the page is on the screen right now. Nothing is written beside it. */
    fun paper(on: Desk, area: Size): Rect {
        val corner = Offset((area.width - on.shown.width) / 2, (area.height - on.shown.height) / 2)
        return Rect(zoom.offset + corner * zoom.scale, on.shown * zoom.scale)
    }
    fun DrawScope.over(on: Desk, draw: (android.graphics.Canvas) -> Unit) = drawIntoCanvas {
        it.save(); it.clipRect(paper(on, this.size)); it.nativeCanvas.concat(toScreen(on)); draw(it.nativeCanvas); it.restore()
    }

    val board = @Composable { modifier: Modifier ->
        Box(modifier.fillMaxWidth().clipToBounds()) {
            Box(
                Modifier.fillMaxSize().onSizeChanged { size = it }.drawBehind {
                    drawRect(Stage.background)
                    val on = desk ?: return@drawBehind
                    drawIntoCanvas { canvas ->
                        canvas.save()
                        canvas.translate(zoom.offset.x, zoom.offset.y)
                        canvas.scale(zoom.scale, zoom.scale)
                        on.image?.let {
                            drawImage(
                                it, dstOffset = IntOffset(((this.size.width - on.shown.width) / 2).roundToInt(), ((this.size.height - on.shown.height) / 2).roundToInt()),
                                dstSize = IntSize(on.shown.width.roundToInt(), on.shown.height.roundToInt()),
                            )
                        }
                        on.long?.let { drawRect(Stage.lyricPaper); canvas.translate(0f, -scroller!!.y); it.draw(canvas.nativeCanvas) }
                        canvas.restore()
                    }
                    ink?.let { over(on, it::draw) }
                },
            )
            Box(
                Modifier.fillMaxSize().systemGestureExclusion()
                    .semantics { contentDescription = "Page to write on. One finger writes, two fingers move and zoom" }
                    .drawBehind { tick; val line = live; val on = desk; if (line != null && on != null) over(on, line::draw) }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            var main = awaitFirstDown()
                            main.consume()
                            val on = desk ?: return@awaitEachGesture
                            val area = Size(this.size.width.toFloat(), this.size.height.toFloat())
                            val before = pen
                            val back = Matrix()
                            val xy = mutableListOf<Float>()
                            var last = Offset.Unspecified
                            var rubs = false; var reach = 0f; var thick = 0f; var onPaper = false
                            fun take(at: Offset) {
                                // Closer points only make the file bigger.
                                if (last != Offset.Unspecified && (at - last).getDistance() < Dim.hair.toPx()) return
                                val p = back.at(at)
                                if (at in paper(on, area)) onPaper = true
                                if (rubs) {
                                    // Quick swipes skip places, so the way between two of them is rubbed too.
                                    val from = if (last == Offset.Unspecified) p else back.at(last)
                                    val steps = max(1, (hypot(p.x - from.x, p.y - from.y) / reach).toInt())
                                    for (i in 1..steps) {
                                        val gone = Ink(pen, on.w, on.h).touching(from.x + (p.x - from.x) * i / steps, from.y + (p.y - from.y) * i / steps, reach)
                                        if (gone.isNotEmpty()) pen = pen.filterIndexed { n, _ -> n !in gone }
                                    }
                                } else { live?.add(p.x, p.y); xy += p.x / on.w; xy += p.y / on.h; tick++ }
                                last = at
                            }
                            fun begin(c: PointerInputChange): Boolean {
                                main = c
                                if (!toScreen(on).invert(back)) return false
                                started = true
                                rubs = erasing || c.type == PointerType.Eraser
                                // One screen pixel in the middle of the page, measured on the original.
                                val mid = Offset(area.width / 2, area.height / 2)
                                val pixel = (back.at(mid + Offset(1f, 0f)) - back.at(mid)).getDistance()
                                reach = Dim.m.toPx() * pixel
                                thick = WIDTHS[width] * on.shown.width * zoom.scale * pixel
                                last = Offset.Unspecified; xy.clear(); onPaper = false
                                if (rubs) holding = before else live = Ink.Line(color, thick)
                                take(c.position)
                                return true
                            }
                            fun drop() { live = null; pen = before; holding = null }
                            if (main.type != PointerType.Touch) penSeen = true
                            // Once a pen was used, fingers only move the page. So a resting hand never writes.
                            var moving = main.type == PointerType.Touch && penSeen || !begin(main)
                            try {
                                while (true) {
                                    val e = awaitPointerEvent()
                                    val tip = e.changes.find { it.pressed && !it.previousPressed && it.type != PointerType.Touch }
                                    if (tip != null && main.type == PointerType.Touch) { drop(); penSeen = true; moving = !begin(tip) }
                                    if (!moving && main.type == PointerType.Touch && e.changes.count { it.pressed } > 1) { drop(); moving = true }
                                    if (moving) {
                                        val by = e.calculateZoom()
                                        if (by != 1f) zoom.change(by, Offset.Zero, e.calculateCentroid(), area)
                                        val pan = e.calculatePan(); val y = zoom.offset.y
                                        zoom.change(1f, pan, Offset.Zero, area)
                                        // At the edge of the magnified screen, a long page goes on moving.
                                        scroller?.by((zoom.offset.y - y - pan.y) / zoom.scale)
                                    } else e.changes.find { it.id == main.id }?.let { c ->
                                        c.historical.forEach { take(it.position) }
                                        take(c.position)
                                    }
                                    e.changes.forEach { it.consume() }
                                    if (e.changes.none { it.pressed } || !moving && e.changes.none { it.id == main.id && it.pressed }) break
                                }
                                if (!moving) {
                                    if (rubs) keep(before, pen)
                                    else if (onPaper) keep(before, before + PenStroke.of(color, thick / max(on.w, on.h), xy))
                                }
                                live = null; holding = null
                            } catch (e: kotlinx.coroutines.CancellationException) { drop(); throw e }
                        }
                    },
            )
            if (!started) Text(
                "Write with one finger. Move and zoom with two.",
                Modifier.align(Alignment.BottomCenter).padding(Dim.m).background(Stage.veil, Shapes.pill).padding(horizontal = Dim.l, vertical = Dim.s),
                color = Stage.text, style = Type.small,
            )
        }
    }

    // ---- the bars ----

    val tools = @Composable {
        PenColor.entries.forEach { c ->
            val on = !erasing && color == c
            Box(
                Modifier.size(Dim.touch).clip(CircleShape).clickable(role = Role.RadioButton) { color = c; erasing = false }.semantics { contentDescription = "${c.name} pencil"; selected = on },
                Alignment.Center,
            ) { Box(Modifier.size(Dim.xxl).border(Dim.tab, if (on) Stage.accent else Stage.track, CircleShape).padding(Dim.xs).background(Stage.paper, CircleShape).padding(Dim.xs).background(Stage.inkOf(c), CircleShape)) }
        }
        IconBtn(Icons.Eraser, if (erasing) "Eraser, on" else "Eraser", { erasing = !erasing }, tint = if (erasing) Stage.onAccent else Stage.text, fill = if (erasing) Stage.accent else Stage.background)
    }
    // Each thickness is drawn as a line of that thickness, so nobody takes it for a colour.
    val lines = @Composable { words: Boolean ->
        WIDTH_NAMES.forEachIndexed { i, name ->
            val on = !erasing && width == i
            Column(
                Modifier.widthIn(min = Dim.touch).clip(Shapes.field).clickable(role = Role.RadioButton) { width = i; erasing = false }
                    .clearAndSetSemantics { contentDescription = "$name line"; role = Role.RadioButton; selected = on; onClick { width = i; erasing = false; true } }
                    .heightIn(min = Dim.touch).padding(Dim.xs),
                Arrangement.spacedBy(Dim.xs, Alignment.CenterVertically), Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(Dim.touch, Dim.xxl).background(Stage.panel, Shapes.field).border(Dim.tab, if (on) Stage.accent else Stage.panel, Shapes.field).drawBehind {
                    val w = this.size.width; val h = this.size.height
                    val wave = Path().apply { moveTo(w * .22f, h * .6f); cubicTo(w * .4f, h * .1f, w * .6f, h * .9f, w * .78f, h * .4f) }
                    drawPath(wave, Stage.text, style = Stroke(LINE_SIZES[i].toPx(), cap = StrokeCap.Round))
                })
                if (words) Text(name, color = if (on) Stage.accent else Stage.text, style = Type.small)
            }
        }
    }
    val steps = @Composable {
        IconBtn(Icons.Undo, "Undo", ::undo, tint = Stage.text, enabled = past.isNotEmpty())
        IconBtn(Icons.Redo, "Redo", ::redo, tint = Stage.text, enabled = future.isNotEmpty())
        IconBtn(Icons.Trash, "Remove all writing", { clearing = true }, tint = Stage.text, enabled = pen.isNotEmpty())
        Box(
            Modifier.heightIn(min = Dim.touch).clip(Shapes.field).clickable(role = Role.Button, onClick = ::close).padding(horizontal = Dim.m), Alignment.Center,
        ) { Text("Done", color = Stage.accent, style = Type.tab) }
    }
    val config = LocalConfiguration.current
    // A phone held wide has little height, so everything goes into one bar.
    val slim = config.screenWidthDp > config.screenHeightDp && config.screenHeightDp < Dim.medium.value
    Column(Modifier.fillMaxSize().background(Stage.background).windowInsetsPadding(WindowInsets.displayCutout)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = Dim.s), verticalAlignment = Alignment.CenterVertically) {
            if (slim) Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) { lines(false); tools() } else Text(song.pageNames()[page.id].orEmpty(), Modifier.padding(start = Dim.s), color = Stage.text, style = Type.song, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!slim) Box(Modifier.weight(1f))
            steps()
        }
        board(Modifier.weight(1f))
        if (!slim) Column(Modifier.fillMaxWidth().padding(Dim.s)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) { lines(true) }
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) { tools() }
        }
    }
    if (clearing) Ask(
        "Remove all writing?", "Everything written on this page goes. The page itself stays.", "Remove",
        { clearing = false; keep(pen, emptyList()) }, { clearing = false },
    )
}
