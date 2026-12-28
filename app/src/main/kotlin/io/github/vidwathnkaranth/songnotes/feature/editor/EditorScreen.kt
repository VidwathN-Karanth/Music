package io.github.vidwathnkaranth.songnotes.feature.editor

import io.github.vidwathnkaranth.songnotes.core.render.Ink
import android.graphics.Canvas
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import io.github.vidwathnkaranth.songnotes.LocalApp
import io.github.vidwathnkaranth.songnotes.core.design.Ask
import io.github.vidwathnkaranth.songnotes.core.design.Dim
import io.github.vidwathnkaranth.songnotes.core.design.IconBtn
import io.github.vidwathnkaranth.songnotes.core.design.Icons
import io.github.vidwathnkaranth.songnotes.core.design.LineButton
import io.github.vidwathnkaranth.songnotes.core.design.LineSlider
import io.github.vidwathnkaranth.songnotes.core.design.Shapes
import io.github.vidwathnkaranth.songnotes.core.design.Stage
import io.github.vidwathnkaranth.songnotes.core.design.Tabs
import io.github.vidwathnkaranth.songnotes.core.design.Type
import io.github.vidwathnkaranth.songnotes.core.design.Ui
import io.github.vidwathnkaranth.songnotes.core.model.CleanMode
import io.github.vidwathnkaranth.songnotes.core.model.Edit
import io.github.vidwathnkaranth.songnotes.core.model.FileJson
import io.github.vidwathnkaranth.songnotes.core.model.Page
import io.github.vidwathnkaranth.songnotes.core.model.Song
import io.github.vidwathnkaranth.songnotes.core.render.Flat
import io.github.vidwathnkaranth.songnotes.core.render.Geometry
import io.github.vidwathnkaranth.songnotes.core.render.PageRenderer.Companion.pixels
import io.github.vidwathnkaranth.songnotes.core.render.applyLevels
import io.github.vidwathnkaranth.songnotes.core.render.findPaper
import io.github.vidwathnkaranth.songnotes.core.render.finish
import io.github.vidwathnkaranth.songnotes.core.render.flatten
import io.github.vidwathnkaranth.songnotes.core.render.inkMask
import io.github.vidwathnkaranth.songnotes.core.render.removedMarks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private enum class Tool { Crop, Rotate, Contrast }

/** The preview is worked out on a smaller copy; the reader renders the full page later. */
private const val PREVIEW = 1300
private const val BRUSH = .012f
private const val MAX_BLACK = .45f
private const val MIN_WHITE = .5f

/** A page after cropping, and what cleaning needs. Kept so the sliders stay quick. */
private class Prepared(val key: Any, val page: Bitmap, val flat: Flat?, val mask: ByteArray?)

/** Changes how a page is shown. The original file is never touched: only instructions are saved. */
@Composable
fun EditorScreen(song: Song, page: Page, number: Int, onClose: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var json by rememberSaveable { mutableStateOf(FileJson.encodeToString(Edit.serializer(), (page.edit ?: Edit()).copy(pen = emptyList()))) }
    var edit by remember { mutableStateOf(FileJson.decodeFromString(Edit.serializer(), json)) }
    var history by remember { mutableStateOf(listOf<Edit>()) }
    var tool by rememberSaveable { mutableStateOf(Tool.Crop) }
    var useOnAll by rememberSaveable { mutableStateOf(false) }
    var showRemoved by rememberSaveable { mutableStateOf(false) }
    var brush by rememberSaveable { mutableStateOf(false) }
    var comparing by remember { mutableStateOf(false) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    // The writing is only shown here. It can be long, and Android limits what a screen may remember.
    val pen = page.edit?.pen.orEmpty()
    val original = (page.edit ?: Edit()).copy(pen = emptyList())

    fun change(next: Edit) { if (next != edit) { history = history + edit; edit = next } }
    LaunchedEffect(edit) { json = FileJson.encodeToString(Edit.serializer(), edit) }
    fun close() { if (edit != original || useOnAll) leaving = true else onClose() }
    BackHandler(onBack = ::close)

    var source by remember { mutableStateOf<Bitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(page.id) {
        source = runCatching { app.renderer.original(app.library.uri(song, page.file), page.pdfPage, PREVIEW) }.getOrNull()
        failed = source == null
    }

    // The result shown under Rotate and Contrast.
    var prepared by remember { mutableStateOf<Prepared?>(null) }
    var result by remember { mutableStateOf<Bitmap?>(null) }
    var marks by remember { mutableStateOf<Bitmap?>(null) }
    val markColor = Stage.removed.toArgb()
    LaunchedEffect(source, tool, showRemoved) {
        val src = source ?: return@LaunchedEffect
        if (tool == Tool.Crop) return@LaunchedEffect
        // One at a time: while a slider moves, only the newest position is worked out next.
        snapshotFlow { edit }.conflate().collect { edit -> withContext(Dispatchers.Default) {
            val cleaning = edit.mode != CleanMode.original
            val key = Triple(edit.corners, edit.rotation, cleaning)
            val p = prepared?.takeIf { it.key == key } ?: run {
                val warped = app.renderer.warp(src, edit, PREVIEW, PREVIEW)
                val flat = if (cleaning) flatten(warped.width, warped.height, warped.pixels()) else null
                Prepared(key, warped, flat, flat?.let(::inkMask))
            }.also { prepared = it }
            val restore = app.renderer.strokes(src, edit, PREVIEW, PREVIEW)
            val px = if (p.flat == null) p.page.pixels().also { applyLevels(it, edit.black, edit.white) }
            else finish(p.flat, edit.mode, edit.black, edit.white, p.mask.takeIf { edit.mode != CleanMode.gentle }, restore)
            result = Bitmap.createBitmap(p.page.width, p.page.height, Bitmap.Config.ARGB_8888).apply {
                setPixels(px, 0, width, 0, 0, width, height)
                if (pen.isNotEmpty()) Canvas(this).run { setMatrix(Geometry(src.width, src.height, edit, PREVIEW, PREVIEW).matrix); Ink(pen, src.width.toFloat(), src.height.toFloat()).draw(this) }
            }
            marks = if (showRemoved && p.flat != null && p.mask != null && edit.mode != CleanMode.gentle) {
                Bitmap.createBitmap(removedMarks(p.flat, p.mask, restore, markColor), p.page.width, p.page.height, Bitmap.Config.ARGB_8888)
            } else null
        } }
    }

    fun save() {
        val clean = edit.takeIf { !it.isNothing }
        app.library.updateSong(song.id) { s ->
            s.copy(pages = s.pages.map { p ->
                when {
                    p.id == page.id -> p.copy(edit = clean).with(pen)
                    // Copies contrast only. Crop, rotation and brush strokes belong to one page.
                    useOnAll && !p.isLyrics -> (p.edit ?: Edit()).copy(mode = edit.mode, black = edit.black, white = edit.white).let { e -> p.copy(edit = e.takeIf { !it.isNothing }) }
                    else -> p
                }
            })
        }
        onClose()
    }

    val picture = @Composable { modifier: Modifier ->
        Box(modifier.fillMaxSize().background(Stage.desk).clipToBounds(), Alignment.Center) {
            val src = source
            when {
                failed -> Text("This page’s file is missing or damaged.", color = Stage.text, style = Type.body)
                src == null -> Unit
                tool == Tool.Crop -> CropView(src, edit, remember(src) { Ink(pen, src.width.toFloat(), src.height.toFloat()) }) { change(edit.copy(corners = it)) }
                else -> ResultView(
                    if (comparing) prepared?.page else result, marks.takeIf { !comparing && tool == Tool.Contrast },
                    brushing = brush && tool == Tool.Contrast && edit.mode in listOf(CleanMode.clean, CleanMode.bw),
                    onHold = { comparing = it },
                    onStroke = { points ->
                        val back = Matrix()
                        if (Geometry(src.width, src.height, edit, PREVIEW, PREVIEW).matrix.invert(back)) {
                            val xy = points.flatMap { listOf(it.x, it.y) }.toFloatArray()
                            back.mapPoints(xy)
                            val stroke = listOf(BRUSH) + xy.mapIndexed { i, v -> v / if (i % 2 == 0) src.width else src.height }
                            change(edit.copy(restore = edit.restore + listOf(stroke)))
                        }
                    },
                )
            }
        }
    }
    val panel = @Composable { modifier: Modifier ->
        Column(modifier.background(Ui.c.background)) {
            Tabs(Tool.entries.map { it to it.name }, tool, { tool = it })
            Column(Modifier.verticalScroll(rememberScrollState()).padding(Dim.gutter), Arrangement.spacedBy(Dim.l)) {
                when (tool) {
                    Tool.Crop -> {
                        Text("Drag the four corners onto the edges of the paper. A page photographed at an angle is straightened when you save.", color = Ui.c.muted, style = Type.body)
                        Pair2(
                            { LineButton("Find edges", {
                                scope.launch {
                                    val src = source ?: return@launch
                                    val found = withContext(Dispatchers.Default) { findPaper(src.width, src.height, src.pixels()) }
                                    if (found != null) change(edit.copy(corners = found))
                                    else app.library.say("No paper edges are visible, so the whole picture is kept.")
                                }
                            }, it) },
                            { LineButton("Reset", { change(edit.copy(corners = null)) }, it) },
                        )
                    }
                    Tool.Rotate -> {
                        val quarter = (edit.rotation / 90f).roundToInt() * 90f
                        fun turn(by: Float) { var r = edit.rotation + by; if (r > 225) r -= 360; if (r < -225) r += 360; change(edit.copy(rotation = r)) }
                        Pair2({ LineButton("Turn left", { turn(-90f) }, it) }, { LineButton("Turn right", { turn(90f) }, it) })
                        SliderRow("Straighten", edit.rotation - quarter, -10f..10f) { v, first ->
                            val next = edit.copy(rotation = quarter + v)
                            if (first) change(next) else edit = next
                        }
                        LineButton("Reset", { change(edit.copy(rotation = 0f)) }, Modifier.fillMaxWidth(), small = true)
                    }
                    Tool.Contrast -> {
                        val names = listOf(CleanMode.original to "Original", CleanMode.gentle to "Gentle", CleanMode.clean to "Clean", CleanMode.bw to "Black and white")
                        names.chunked(2).forEach { two ->
                            Row(horizontalArrangement = Arrangement.spacedBy(Dim.s)) {
                                two.forEach { (mode, name) ->
                                    LineButton(name, { change(edit.copy(mode = mode, black = mode.black, white = mode.white)) }, Modifier.weight(1f), small = true, selected = edit.mode == mode)
                                }
                            }
                        }
                        if (edit.mode == CleanMode.clean || edit.mode == CleanMode.bw) {
                            Text("Clean can take out faint pencil. Check what was removed, then rub over a place to bring it back.", color = Ui.c.muted, style = Type.small)
                            Pair2(
                                { LineButton("Check removed marks", { showRemoved = !showRemoved }, it, small = true, selected = showRemoved) },
                                { LineButton("Bring back brush", { brush = !brush; if (brush) showRemoved = true }, it, small = true, selected = brush) },
                            )
                        }
                        SliderRow("Darker ink", edit.black / MAX_BLACK, 0f..1f) { v, first ->
                            val next = edit.copy(black = v * MAX_BLACK); if (first) change(next) else edit = next
                        }
                        SliderRow("Whiter paper", (1 - edit.white) / (1 - MIN_WHITE), 0f..1f) { v, first ->
                            val next = edit.copy(white = 1 - v * (1 - MIN_WHITE)); if (first) change(next) else edit = next
                        }
                        if (song.pages.size > 1) LineButton("Use on all pages", { useOnAll = !useOnAll }, Modifier.fillMaxWidth(), small = true, selected = useOnAll)
                        if (!brush) Text("Hold the picture to see the original.", color = Ui.c.muted, style = Type.small)
                    }
                }
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Ui.c.background).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().heightIn(min = Dim.button).padding(horizontal = Dim.s), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            TextAction("Cancel", false, { close() })
            Text("Edit page $number", Modifier.weight(1f), color = Ui.c.text, style = Type.tab, textAlign = TextAlign.Center)
            IconBtn(Icons.Undo, "Undo", { edit = history.last(); history = history.dropLast(1) }, enabled = history.isNotEmpty())
            TextAction("Save", true, { save() })
        }
        val config = LocalConfiguration.current
        if (config.screenWidthDp > config.screenHeightDp) {
            Row(Modifier.fillMaxSize()) { picture(Modifier.weight(1f)); panel(Modifier.widthIn(max = Dim.listPane).fillMaxHeight()) }
        } else {
            picture(Modifier.weight(1f))
            panel(Modifier.fillMaxWidth().heightIn(max = Dim.editorPanel + Dim.button))
        }
    }
    if (leaving) Ask("Leave without saving?", "The changes to this page will be lost.", "Leave", onClose, { leaving = false }, dismiss = "Keep editing")
}

@Composable
private fun TextAction(text: String, strong: Boolean, onClick: () -> Unit) = Box(
    Modifier.heightIn(min = Dim.touch).clip(Shapes.field).clickable(role = Role.Button, onClick = onClick).padding(horizontal = Dim.m), Alignment.Center,
) { Text(text, color = if (strong) Ui.c.accent else Ui.c.text, style = if (strong) Type.tab else Type.row) }

@Composable
private fun Pair2(first: @Composable RowScope.(Modifier) -> Unit, second: @Composable RowScope.(Modifier) -> Unit) =
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Dim.m)) { first(Modifier.weight(1f)); second(Modifier.weight(1f)) }

/** [onChange] gets `true` for the first move only, so one slide is one step to undo. */
@Composable
private fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float, Boolean) -> Unit) {
    var moving by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Dim.m), Alignment.CenterVertically) {
        Text(label, Modifier.weight(.42f), color = Ui.c.text, style = Type.body)
        LineSlider(label, value.coerceIn(range), range, { onChange(it, !moving); moving = true }, { moving = false }, Modifier.weight(1f))
    }
}

// ---- the picture ----

private val picturePaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

private fun DrawScope.bitmap(b: Bitmap, m: Matrix) = drawIntoCanvas { it.nativeCanvas.drawBitmap(b, m, picturePaint) }

private fun Matrix.at(p: Offset) = floatArrayOf(p.x, p.y).also { mapPoints(it) }.let { Offset(it[0], it[1]) }

/** The original with four corners to drag, turned the way the page will be shown. */
@Composable
private fun CropView(source: Bitmap, edit: Edit, ink: Ink, onChange: (List<List<Float>>) -> Unit) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val quarter = (edit.rotation / 90f).roundToInt()
    val toView = remember(source, size, quarter) {
        Matrix().apply {
            val flipped = quarter % 2 != 0
            val w = if (flipped) source.height else source.width; val h = if (flipped) source.width else source.height
            val pad = size.width * .09f
            val k = min((size.width - 2 * pad) / w, (size.height - 2 * pad) / h).coerceAtLeast(.001f)
            postTranslate(-source.width / 2f, -source.height / 2f)
            postRotate(quarter * 90f)
            postScale(k, k)
            postTranslate(size.width / 2f, size.height / 2f)
        }
    }
    val toSource = remember(toView) { Matrix().also { toView.invert(it) } }
    var corners by remember(edit.corners) { mutableStateOf(edit.corners ?: Geometry.WHOLE) }
    var held by remember { mutableStateOf(-1) }
    fun view(c: List<Float>) = toView.at(Offset(c[0] * source.width, c[1] * source.height))
    val done by rememberUpdatedState(onChange)
    val density = LocalDensity.current
    // Android allows only a short stretch of each side to be kept from its Back swipe, so ask for the corners alone.
    val noBackSwipe = corners.fold(Modifier as Modifier) { m, c -> m.systemGestureExclusion { Rect(view(c), with(density) { Dim.cropReach.toPx() }) } }
    Box(
        Modifier.fillMaxSize().onSizeChanged { size = it }.then(noBackSwipe)
            .semantics { contentDescription = "Crop corners. Drag to fit the page, or use Find edges" }
            // Starts again after each change, because `corners` is a new copy then. Without it the next drag would move the old copy.
            .pointerInput(toView, edit.corners) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val near = corners.indices.minBy { (view(corners[it]) - down.position).getDistance() }
                    if ((view(corners[near]) - down.position).getDistance() > Dim.cropReach.toPx()) return@awaitEachGesture
                    down.consume()
                    held = near
                    val grab = view(corners[near]) - down.position
                    do {
                        val e = awaitPointerEvent()
                        e.changes.forEach { it.consume() }
                        val p = toSource.at(e.changes[0].position + grab)
                        val next = corners.toMutableList()
                        next[near] = listOf((p.x / source.width).coerceIn(0f, 1f), (p.y / source.height).coerceIn(0f, 1f))
                        if (isConvex(next)) corners = next
                    } while (e.changes.any { it.pressed })
                    held = -1
                    done(corners)
                }
            }
            .drawBehind {
                bitmap(source, toView)
                drawIntoCanvas { it.save(); it.nativeCanvas.concat(toView); it.clipRect(0f, 0f, source.width.toFloat(), source.height.toFloat()); ink.draw(it.nativeCanvas); it.restore() }
                val p = corners.map(::view)
                val quad = Path().apply { moveTo(p[0].x, p[0].y); p.drop(1).forEach { lineTo(it.x, it.y) }; close() }
                drawPath(Path().apply { fillType = PathFillType.EvenOdd; addRect(Rect(Offset.Zero, this@drawBehind.size)); addPath(quad) }, Stage.shade.copy(alpha = .45f))
                drawPath(quad, Stage.cropHandle, style = Stroke(Dim.stroke.toPx()))
                p.forEach { drawCircle(Stage.cropEdge, Dim.cropDot.toPx() + Dim.hair.toPx() * 2, it); drawCircle(Stage.cropHandle, Dim.cropDot.toPx(), it) }
                if (held >= 0) {
                    // Shows what the finger is covering, in the corner furthest from it.
                    val r = Dim.magnifier.toPx() / 2; val at = p[held]
                    val c = Offset(if (at.x > this.size.width / 2) r + Dim.m.toPx() else this.size.width - r - Dim.m.toPx(), r + Dim.m.toPx())
                    val circle = Path().apply { addOval(Rect(c, r)) }
                    clipPath(circle) {
                        drawRect(Stage.desk)
                        bitmap(source, Matrix(toView).apply { postTranslate(-at.x, -at.y); postScale(3f, 3f); postTranslate(c.x, c.y) })
                        drawLine(Stage.cropHandle, c - Offset(r, 0f), c + Offset(r, 0f), Dim.hair.toPx())
                        drawLine(Stage.cropHandle, c - Offset(0f, r), c + Offset(0f, r), Dim.hair.toPx())
                    }
                    drawCircle(Stage.cropHandle, r, c, style = Stroke(Dim.stroke.toPx()))
                }
            },
    )
}

/** Crossed or folded corners would turn the page inside out. */
private fun isConvex(c: List<List<Float>>): Boolean = c.indices.all { i ->
    val a = c[i]; val b = c[(i + 1) % 4]; val d = c[(i + 2) % 4]
    (b[0] - a[0]) * (d[1] - b[1]) - (b[1] - a[1]) * (d[0] - b[0]) > .004f
}

@Composable
private fun ResultView(page: Bitmap?, marks: Bitmap?, brushing: Boolean, onHold: (Boolean) -> Unit, onStroke: (List<Offset>) -> Unit) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    var stroke by remember { mutableStateOf(listOf<Offset>()) }
    val fit = remember(page?.width, page?.height, size) {
        Matrix().apply {
            if (page != null) {
                val pad = size.width * .05f
                val k = min((size.width - 2 * pad) / page.width, (size.height - 2 * pad) / page.height).coerceAtLeast(.001f)
                postScale(k, k)
                postTranslate((size.width - page.width * k) / 2, (size.height - page.height * k) / 2)
            }
        }
    }
    val hold by rememberUpdatedState(onHold)
    val finish by rememberUpdatedState(onStroke)
    Box(
        Modifier.fillMaxSize().onSizeChanged { size = it }.systemGestureExclusion().semantics { contentDescription = "Preview of the page" }
            .pointerInput(brushing, fit) {
                val back = Matrix().also { fit.invert(it) }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    if (brushing) stroke = listOf(down.position) else hold(true)
                    do {
                        val e = awaitPointerEvent()
                        e.changes.forEach { it.consume() }
                        if (brushing) stroke = stroke + e.changes[0].position
                    } while (e.changes.any { it.pressed })
                    if (brushing) { finish(stroke.map { back.at(it) }); stroke = emptyList() } else hold(false)
                }
            }
            .drawBehind {
                if (page == null) return@drawBehind
                bitmap(page, fit)
                if (marks != null) bitmap(marks, fit)
                if (stroke.isNotEmpty()) {
                    val k = FloatArray(9).also { fit.getValues(it) }[0]
                    val path = Path().apply { stroke.forEachIndexed { i, p -> if (i == 0) { moveTo(p.x, p.y); lineTo(p.x + .1f, p.y) } else lineTo(p.x, p.y) } }
                    drawPath(path, Stage.accent.copy(alpha = .5f), style = Stroke(BRUSH * 2 * max(page.width, page.height) * k, cap = StrokeCap.Round))
                }
            },
    )
}
