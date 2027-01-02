package io.github.vidwathnkaranth.songnotes.feature.reader

import io.github.vidwathnkaranth.songnotes.core.design.MenuItem
import io.github.vidwathnkaranth.songnotes.feature.song.shareMenu
import io.github.vidwathnkaranth.songnotes.core.design.MenuHost
import io.github.vidwathnkaranth.songnotes.core.render.LongPage
import androidx.compose.runtime.derivedStateOf
import io.github.vidwathnkaranth.songnotes.core.quiet.openLink
import io.github.vidwathnkaranth.songnotes.core.design.CoverInk
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.items
import android.app.Activity
import android.content.pm.ActivityInfo
import android.os.SystemClock
import android.view.Surface
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.vidwathnkaranth.songnotes.LocalApp
import io.github.vidwathnkaranth.songnotes.MainActivity
import io.github.vidwathnkaranth.songnotes.core.design.Dim
import io.github.vidwathnkaranth.songnotes.core.design.IconBtn
import io.github.vidwathnkaranth.songnotes.core.design.Icons
import io.github.vidwathnkaranth.songnotes.core.design.LocalStillMotion
import io.github.vidwathnkaranth.songnotes.core.design.Motion
import io.github.vidwathnkaranth.songnotes.core.design.ProgressLine
import io.github.vidwathnkaranth.songnotes.core.design.RecordDot
import io.github.vidwathnkaranth.songnotes.core.design.Segments
import io.github.vidwathnkaranth.songnotes.core.design.Shapes
import io.github.vidwathnkaranth.songnotes.core.design.Stage
import io.github.vidwathnkaranth.songnotes.core.design.SwitchMark
import io.github.vidwathnkaranth.songnotes.core.design.Type
import io.github.vidwathnkaranth.songnotes.core.design.clock
import io.github.vidwathnkaranth.songnotes.core.design.underline
import io.github.vidwathnkaranth.songnotes.core.model.CleanMode
import io.github.vidwathnkaranth.songnotes.core.model.Page
import io.github.vidwathnkaranth.songnotes.core.model.Song
import io.github.vidwathnkaranth.songnotes.core.model.SongFile
import io.github.vidwathnkaranth.songnotes.core.settings.Animation
import io.github.vidwathnkaranth.songnotes.core.settings.Settings
import io.github.vidwathnkaranth.songnotes.core.settings.Turning
import io.github.vidwathnkaranth.songnotes.core.sound.NowPlaying
import io.github.vidwathnkaranth.songnotes.core.sound.NowRecording
import io.github.vidwathnkaranth.songnotes.core.design.THUMB_WIDTH
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt

private enum class Panel { Brightness, Listen, Turning, Rotation, Songs }

/** The full-screen notes. [songs] is one song, or a whole setlist in concert order. Notes opened from a setlist have no [onEdit] and no [onPen], which gets how far down a long page is. */
@Composable
fun ReaderScreen(songs: List<Song>, isSetlist: Boolean, startSong: Int, startPage: String?, onClose: () -> Unit, onEdit: ((Song, Page) -> Unit)?, onPen: ((Song, Page, Float) -> Unit)?) {
    val app = LocalApp.current
    val activity = LocalActivity.current as MainActivity
    val view = LocalView.current
    val settings = (app.settings.state.collectAsStateWithLifecycle().value ?: Settings())
    val config = LocalConfiguration.current
    val tablet = config.smallestScreenWidthDp >= Dim.medium.value
    val systemStill = LocalStillMotion.current
    val scope = rememberCoroutineScope()

    var size by remember { mutableStateOf(IntSize.Zero) }
    // A phone held wide has little height, so the bars get slim and leave it to the notes.
    val slim = size.width > size.height && with(LocalDensity.current) { size.height.toDp() } < Dim.medium
    val barHeight = if (slim) Dim.touch else Dim.readerBar
    val toolsHeight = if (slim) Dim.touch else Dim.readerTools
    val twoPages = settings.twoPages && size.width > size.height
    val sheets = remember(songs, twoPages) { sheetsOf(songs, twoPages) }

    // The place is remembered by page, so reordering, editing or turning the screen never moves it.
    // The song's number comes with it, because a setlist may play the same song twice.
    var placeId by rememberSaveable { mutableStateOf(startPage ?: songs.getOrNull(startSong)?.pages?.firstOrNull()?.id ?: "") }
    var placeSong by rememberSaveable { mutableIntStateOf(startSong) }
    // How far down a long page was when the user left it to write on it.
    var placeDown by rememberSaveable { mutableFloatStateOf(0f) }
    val book = remember { Book(scope, sheets.indexOfPage(placeSong, placeId)) }
    book.count = sheets.size
    book.halfSteps = settings.halfPage
    book.animated = settings.animation != Animation.None && !systemStill
    remember(sheets) { book.jump(sheets.indexOfPage(placeSong, placeId)) }

    val zoom = remember { Zoom() }
    val sheetIndex = book.sheet.coerceIn(0, max(0, sheets.lastIndex))
    val sheet = sheets.getOrNull(sheetIndex)
    LaunchedEffect(sheet) { sheet?.let { placeId = it.pages.first().id; placeSong = it.songIndex }; zoom.reset() }
    // A turned phone has another shape, and the old zoom could point beside the page.
    LaunchedEffect(size) { zoom.reset() }

    var locked by rememberSaveable { mutableStateOf(isSetlist && settings.lockSetlists) }
    var controls by rememberSaveable { mutableStateOf(false) }
    var panel by rememberSaveable { mutableStateOf<Panel?>(null) }
    var timerPaused by rememberSaveable { mutableStateOf(false) }
    val timerShare = remember { mutableFloatStateOf(0f) }
    val guard = remember { TurnGuard() }
    val gap = (settings.lockGapSeconds * 1000).toLong()

    // Each long page keeps its own place while the notes are open.
    val scrollers = remember { mutableMapOf<String, Scroller>() }
    val density = LocalDensity.current
    fun scrollerOf(s: Sheet) = if (s.scrolls) scrollers.getOrPut("${s.songIndex}|${s.pages[0].id}") { Scroller(scope, density) } else null
    val scroller = sheet?.let(::scrollerOf)
    val more by remember(scroller) { derivedStateOf { scroller?.canStep(1) == true } }

    fun mayTurn() = !locked || guard.allows(SystemClock.uptimeMillis(), gap)
    fun turn(dir: Int) {
        if (!mayTurn()) return
        panel = null
        // A long page first moves by most of a screen, and turns at its end.
        if (book.target == sheetIndex.toFloat() && scroller?.step(dir, size.height * .85f / zoom.scale, book.animated) == true) return guard.turned(SystemClock.uptimeMillis())
        zoom.reset()
        if (book.turn(dir)) guard.turned(SystemClock.uptimeMillis())
    }

    // ---- the window ----

    val songId = sheet?.song?.id
    LaunchedEffect(songId) {
        if (songId != null) {
            // A concert is no place for recordings, wherever they were started.
            if (isSetlist) app.sound.stopPlaying() else app.sound.openedSong(songId)
            app.settings.update { it.copy(opened = it.opened + (songId to System.currentTimeMillis())) }
        }
    }
    val wanted = when (sheet?.song?.data?.orientation) {
        "auto" -> Turning.Auto
        "portrait" -> Turning.Portrait
        "landscape" -> Turning.Landscape
        else -> settings.turning
    }
    SideEffect {
        // Android ignores this on tablets, which is why the page itself is turned below.
        activity.requestedOrientation = when {
            tablet || wanted == Turning.Auto -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            wanted == Turning.Portrait -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            else -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }
    val windowWide = config.screenWidthDp > config.screenHeightDp
    val turns = when {
        !tablet || wanted == Turning.Auto || windowWide == (wanted == Turning.Landscape) -> 0
        view.display?.rotation == Surface.ROTATION_90 -> 3  // keeps the page still while the tablet turns
        else -> 1
    }
    DisposableEffect(Unit) {
        onDispose { activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }
    DisposableEffect(settings.keepScreenOn) {
        view.keepScreenOn = settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }
    DisposableEffect(settings.brightness) {
        activity.setWindow { screenBrightness = settings.brightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE }
        onDispose { activity.setWindow { screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE } }
    }
    LifecycleStartEffect(settings.quiet, settings.allowAlarms, settings.allowStarred) {
        if (settings.quiet) app.quiet.on(settings.allowAlarms, settings.allowStarred)
        onStopOrDispose { app.quiet.off() }
    }
    val silent by remember { app.quiet.silent }.collectAsStateWithLifecycle(false)

    // Battery saver: once the page is still, ask for the slowest refresh rate. Android decides.
    val still = book.pos == book.target
    LaunchedEffect(settings.batterySaver, still, controls) {
        activity.setWindow { preferredRefreshRate = 0f }
        if (settings.batterySaver && still && !controls) {
            delay(1200)
            val slowest = view.display?.supportedModes?.minOfOrNull { it.refreshRate } ?: 0f
            activity.setWindow { preferredRefreshRate = slowest }
        }
    }
    DisposableEffect(Unit) { onDispose { activity.setWindow { preferredRefreshRate = 0f } } }

    // ---- pedal and back ----

    val onKey by rememberUpdatedState { key: Int, pressed: Boolean ->
        val dir = when {
            !settings.pedal -> 0
            key in settings.nextKeys -> 1
            key in settings.previousKeys -> -1
            else -> 0
        }
        if (dir != 0 && pressed) { timerPaused = true; turn(dir) }
        dir != 0
    }
    DisposableEffect(Unit) {
        val handler = { key: Int, pressed: Boolean -> onKey(key, pressed) }
        activity.keyHandler = handler
        onDispose { if (activity.keyHandler === handler) activity.keyHandler = null }
    }
    BackHandler {
        when {
            locked -> Unit  // Stage lock: a stray Back gesture must not close the notes
            panel != null -> panel = null
            zoom.on -> zoom.reset()
            else -> onClose()
        }
    }

    // ---- pictures ----

    val pictures = remember { mutableStateMapOf<String, ImageBitmap>() }
    val loading = remember { mutableMapOf<String, Job>() }
    val slotW = if (twoPages) size.width / 2 else size.width
    val longs = remember { mutableStateMapOf<String, LongPage>() }
    fun keyOf(page: Page) = "${page.id}|${page.file}|${page.pdfPage}|${page.edit.hashCode()}|$slotW|${size.height}"
    fun longKey(page: Page) = "${page.id}|${page.file}|${page.edit.hashCode()}|$size"
    LaunchedEffect(sheetIndex, sheets, size) {
        if (size == IntSize.Zero) return@LaunchedEffect
        val near = listOf(sheetIndex, sheetIndex + 1, sheetIndex - 1).mapNotNull(sheets::getOrNull).filter { it.scrolls }
        near.forEach { s ->
            val page = s.pages[0]
            val long = longs[longKey(page)] ?: app.renderer.long(app.library.uri(s.song, page.file), size.width, size.height, page.edit?.pen.orEmpty())
            scrollerOf(s)?.let { if (it.max != (long.height - size.height).coerceAtLeast(0f)) it.fit(long.height - size.height)
                if (page.id == placeId && placeDown > 0) { it.by(placeDown * it.max); placeDown = 0f }
            }
            longs[longKey(page)] = long
        }
        delay(Motion.PAGE + 100L)
        longs.keys.retainAll(near.map { longKey(it.pages[0]) }.toSet())
    }
    LaunchedEffect(sheetIndex, sheets, size, settings.batterySaver) {
        if (size == IntSize.Zero) return@LaunchedEffect
        val order = listOfNotNull(sheetIndex, sheetIndex + 1, (sheetIndex - 1).takeIf { !settings.batterySaver })
        val near = order.mapNotNull { sheets.getOrNull(it) }.filter { !it.scrolls }.flatMap { s -> s.pages.map { s.song to it } }
        val keep = near.map { keyOf(it.second) }.toSet()
        loading.keys.filter { it !in keep }.forEach { loading.remove(it)?.cancel() }
        near.forEach { (song, page) ->
            val key = keyOf(page)
            if (key !in pictures && loading[key]?.isActive != true) loading[key] = scope.launch {
                pictures[key] = app.renderer.page(app.library.uri(song, page.file), page.pdfPage, page.edit, slotW, size.height).asImageBitmap()
            }
        }
        // The page being left stays until the turn is over.
        delay(Motion.PAGE + 100L)
        pictures.keys.filter { it !in keep }.forEach { pictures.remove(it) }
    }
    // After zooming, one sharper picture of this page only.
    var sharp by remember { mutableStateOf<Pair<String, ImageBitmap>?>(null) }
    LaunchedEffect(zoom.scale, sheet, size) {
        if (!zoom.on || sheet == null || sheet.scrolls || sheet.pages.size > 1) { sharp = null; return@LaunchedEffect }
        delay(250)
        val page = sheet.pages[0]
        val k = zoom.scale.coerceAtMost(4096f / max(slotW, size.height))
        if (k > 1.2f) sharp = keyOf(page) to
            app.renderer.page(app.library.uri(sheet.song, page.file), page.pdfPage, page.edit, (slotW * k).toInt(), (size.height * k).toInt()).asImageBitmap()
    }
    fun picture(s: Sheet, i: Int): Picture? {
        val page = s.pages[i]
        if (s.scrolls) return Picture(long = longs[longKey(page)], scroll = scrollerOf(s)?.y ?: 0f)
        val key = keyOf(page)
        val image = sharp?.takeIf { it.first == key }?.second ?: pictures[key]
            ?: app.renderer.cachedThumb(app.library.uri(s.song, page.file), page.pdfPage, page.edit, THUMB_WIDTH)?.asImageBitmap()
        return image?.let { Picture(it) }
    }

    // ---- timer ----

    val seconds = sheet?.song?.data?.timerSeconds ?: 60
    val timerRuns = settings.timer && !timerPaused && panel == null && still &&
        (more || !(isSetlist && sheet?.endsSong == true) && book.canTurn(1))
    LaunchedEffect(timerRuns, book.target, seconds, scroller?.goal) {
        timerShare.floatValue = 0f
        if (!timerRuns) return@LaunchedEffect
        val ticks = seconds * 4 / if (settings.halfPage) 2 else 1
        for (i in 1..ticks) { delay(250); timerShare.floatValue = i / ticks.toFloat() }
        turn(1)
    }

    // ---- the screen ----

    val rules by rememberUpdatedState(
        TouchRules(
            locked, !locked || settings.lockedZoom, settings.swipe, settings.edgeTaps, mayTurn = ::mayTurn, scroll = scroller,
            turned = { guard.turned(SystemClock.uptimeMillis()); panel = null }, turn = ::turn,
            touched = { if (settings.timer && !controls) timerPaused = true },
            centreTap = { if (panel != null) panel = null else controls = !controls },
            doubleTap = { at ->
                if (zoom.on) zoom.reset() else zoom.change(2.5f, Offset.Zero, at, Size(size.width.toFloat(), size.height.toFloat()))
            },
        ),
    )
    val number = (sheet?.first ?: 0) + 1
    val total = sheet?.song?.pages?.size ?: 0
    Box(Modifier.fillMaxSize().background(Stage.background).quarterTurns(turns)) {
        Box(
            Modifier.fillMaxSize().onSizeChanged { size = it }.systemGestureExclusion()
                .pointerInput(book) { readerTouch(book, zoom) { rules } }
                .drawBehind { drawBook(book, sheets, settings.animation, settings.darkPages, zoom, ::picture) }
                .semantics {
                    contentDescription = "${sheet?.song?.title.orEmpty()}, page $number of $total"
                    liveRegion = LiveRegionMode.Polite
                    onClick("Show or hide controls") { if (!locked) controls = !controls; true }
                    customActions = listOf(
                        CustomAccessibilityAction("Next page") { turn(1); true },
                        CustomAccessibilityAction("Previous page") { turn(-1); true },
                    )
                },
        )
        if (sheet == null) Text("This song has no pages yet.", Modifier.align(Alignment.Center), color = Stage.muted, style = Type.body)

        val recording by app.sound.recording.collectAsStateWithLifecycle()
        val playing by app.sound.playing.collectAsStateWithLifecycle()
        val next = if (isSetlist && sheet?.endsSong == true && !more) sheets.getOrNull(sheetIndex + 1)?.song?.title else null

        if (settings.timer) ProgressLine({ timerShare.floatValue }, Modifier.align(Alignment.BottomCenter), Stage.background, Stage.accent, Dim.timerLine)

        // The bars take this place while they are open.
        val arrows = !controls && sheet != null
        if (arrows) StageFooter(
            size.width > size.height, if (next != null) "Next: $next" else if (locked) "$number of $total" else null,
            canTurn = { dir -> scroller?.canStep(dir) == true || book.canTurn(dir) }, onTurn = { dir -> timerPaused = true; turn(dir) },
            onUnlock = if (locked) { { locked = false; controls = true } } else null,
        )
        if (settings.timer && timerPaused) {
            Text(
                "Timer paused. Tap to go on",
                Modifier.align(Alignment.BottomCenter).padding(bottom = if (arrows) Dim.stageArrow + Dim.xl + Dim.s else if (controls) toolsHeight + Dim.s else Dim.huge).clip(Shapes.pill)
                    .background(Stage.panel).clickable(role = Role.Button) { timerPaused = false }.padding(horizontal = Dim.l, vertical = Dim.m),
                color = Stage.text, style = Type.small,
            )
        }
        // Two pages side by side ask which one.
        val writeOn = sheet?.takeIf { onPen != null && !it.song.readOnly }?.pages.orEmpty().mapIndexed { i, page ->
            MenuItem(if (i == 0) "Write on the left page" else "Write on the right page") {
                placeDown = scroller?.let { if (it.max > 0) it.y / it.max else 0f } ?: 0f
                onPen?.invoke(sheet!!.song, page, placeDown)
            }
        }
        val pencil = @Composable {
            if (writeOn.isNotEmpty()) MenuHost(writeOn) { open -> IconBtn(Icons.Edit, "Write on this page", { if (writeOn.size == 1) writeOn[0].onClick() else open() }, tint = Stage.text) }
        }
        if (recording != null && !controls) Box(Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.displayCutout).padding(Dim.l)) { RecordDot(Stage.record) }

        val quick = tween<Float>(if (systemStill) 0 else Motion.QUICK)
        AnimatedVisibility(controls && !locked, Modifier.align(Alignment.TopCenter), fadeIn(quick), fadeOut(quick)) {
            TopBar(
                slim,
                title = sheet?.song?.title.orEmpty(), detail = "Page $number of $total" + if (silent) ", silent" else "", silent = silent,
                song = sheet?.song, playing = playing, recording = recording, brightnessOpen = panel == Panel.Brightness,
                onClose = onClose, onBrightness = { panel = if (panel == Panel.Brightness) null else Panel.Brightness },
                onListen = { panel = if (panel == Panel.Listen) null else Panel.Listen }, pencil = pencil,
            )
        }
        AnimatedVisibility(controls && !locked, Modifier.align(Alignment.BottomCenter), fadeIn(quick), fadeOut(quick)) {
            Row(Modifier.fillMaxWidth().background(Stage.background).padding(horizontal = Dim.s, vertical = if (slim) Dim.none else Dim.s), Arrangement.SpaceEvenly) {
                if (isSetlist) Tool(slim, "Setlist", Icons.Setlists) { panel = if (panel == Panel.Songs) null else Panel.Songs }
                Tool(slim, "Stage lock", Icons.Lock) { locked = true; controls = false; panel = null; if (!settings.lockedZoom) zoom.reset() }
                Tool(slim, "Turning", Icons.Turning) { panel = if (panel == Panel.Turning) null else Panel.Turning }
                Tool(slim, "Rotation", Icons.Rotation) { panel = if (panel == Panel.Rotation) null else Panel.Rotation }
                if (!isSetlist && sheet != null) MenuHost(shareMenu(sheet.song, sheet.pages)) { open -> Tool(slim, "Share", Icons.Share, open) }
                if (onEdit != null && sheet != null) Tool(slim, if (sheet.pages.first().isLyrics) "Edit lyrics" else "Edit page", Icons.Gear) { onEdit(sheet.song, sheet.pages.first()) }
            }
        }
        val size2 = tween<androidx.compose.ui.unit.IntSize>(if (systemStill) 0 else Motion.QUICK)
        val fromTop = panel == Panel.Brightness || panel == Panel.Listen
        listOf(true, false).forEach { top ->
            AnimatedVisibility(
                controls && !locked && panel != null && fromTop == top,
                Modifier.align(if (top) Alignment.TopCenter else Alignment.BottomCenter)
                    .windowInsetsPadding(if (top) WindowInsets.displayCutout else WindowInsets(0, 0, 0, 0))
                    .padding(top = if (top) barHeight + Dim.s else Dim.xs, bottom = if (top) Dim.xs else toolsHeight + Dim.s),
                fadeIn(quick) + expandVertically(size2, if (top) Alignment.Top else Alignment.Bottom),
                fadeOut(quick) + shrinkVertically(size2, if (top) Alignment.Top else Alignment.Bottom),
            ) {
                // Keeps showing the last panel while it closes.
                val shown = remember { mutableStateOf(panel) }
                if (panel != null) shown.value = panel
                Column(
                    Modifier.padding(horizontal = Dim.m).widthIn(max = Dim.panelMax).clip(Shapes.panel).background(Stage.panel)
                        .clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) {}.padding(Dim.l),
                    Arrangement.spacedBy(Dim.l),
                ) {
                    when (shown.value) {
                        Panel.Brightness -> BrightnessPanel(
                            settings,
                            onClean = sheet?.takeIf { s -> onEdit != null && !s.pages[0].isLyrics && s.pages[0].pdfPage == null && (s.pages[0].edit?.mode ?: CleanMode.original) == CleanMode.original }
                                ?.let { s -> { onEdit?.invoke(s.song, s.pages[0]) } },
                        )
                        Panel.Listen -> ListenPanel(sheet?.song, playing)
                        Panel.Turning -> TurningPanel(settings, sheet?.song, tablet)
                        Panel.Rotation -> RotationPanel(sheet?.song)
                        Panel.Songs -> SongsPanel(songs, sheet?.songIndex) { i -> sheets.indexOfFirst { it.songIndex == i }.takeIf { it >= 0 }?.let { to -> scrollers.values.forEach { it.top() }; book.jump(to) }; panel = null }
                        null -> Unit
                    }
                }
            }
        }
    }
}

/** The page itself, or else the nearest place that still exists. */
private fun List<Sheet>.indexOfPage(song: Int, id: String) =
    listOf(indexOfFirst { s -> s.songIndex == song && s.pages.any { it.id == id } }, indexOfFirst { it.songIndex >= song }).firstOrNull { it >= 0 } ?: 0

private fun Activity.setWindow(change: WindowManager.LayoutParams.() -> Unit) {
    window.attributes = window.attributes.apply(change)
}

@Composable
private fun TopBar(
    slim: Boolean, title: String, detail: String, silent: Boolean, song: Song?, playing: NowPlaying?, recording: NowRecording?,
    brightnessOpen: Boolean, onClose: () -> Unit, onBrightness: () -> Unit, onListen: () -> Unit, pencil: @Composable () -> Unit,
) {
    val app = LocalApp.current
    Row(
        Modifier.fillMaxWidth().background(Stage.background).windowInsetsPadding(WindowInsets.displayCutout).heightIn(min = if (slim) Dim.touch else Dim.readerBar).padding(horizontal = Dim.s),
        Arrangement.spacedBy(Dim.xs), Alignment.CenterVertically,
    ) {
        IconBtn(Icons.Back, "Close notes", onClose, tint = Stage.text)
        val name = @Composable { modifier: Modifier -> Text(title, modifier, color = Stage.text, style = Type.song, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        val place = @Composable {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dim.xs)) {
                if (silent) Icon(Icons.Moon, null, Modifier.size(Dim.l), Stage.muted)
                Text(detail, color = Stage.muted, style = Type.small, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (slim) Row(Modifier.weight(1f), Arrangement.spacedBy(Dim.l), Alignment.CenterVertically) { name(Modifier.weight(1f, fill = false)); place() }
        else Column(Modifier.weight(1f)) { name(Modifier); place() }
        if (recording != null) {
            var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
            LaunchedEffect(recording) { while (true) { now = SystemClock.elapsedRealtime(); delay(500) } }
            Pill("Stop recording", { app.sound.stopRecording() }) { RecordDot(Stage.record); Text(clock(now - recording.startedAt), color = Stage.text, style = Type.small) }
        } else {
            // While something plays, one tap stops it. Otherwise the pill opens the list.
            val on = playing?.takeIf { it.playing && it.songId == song?.id }?.track
            if (song != null && on != null) Pill("Pause ${on.label}", { app.sound.toggle(song, on) }, Stage.accent) {
                Icon(Icons.Pause, null, Modifier.size(Dim.iconSmall), Stage.onAccent)
                Text("Pause", color = Stage.onAccent, style = Type.segment)
            } else if (song != null && (song.audio.isNotEmpty() || song.videos.isNotEmpty())) Pill("Recordings and videos", onListen, Stage.accent) {
                Icon(Icons.Play, null, Modifier.size(Dim.iconSmall), Stage.onAccent)
                Text("Listen", color = Stage.onAccent, style = Type.segment)
            }
        }
        pencil()
        IconBtn(Icons.Sun, "Brightness", onBrightness, tint = if (brightnessOpen) Stage.onAccent else Stage.text, fill = if (brightnessOpen) Stage.accent else Stage.background)
    }
}

/** The recordings and videos of this song that may be heard here. */
@Composable
private fun ListenPanel(song: Song?, playing: NowPlaying?) {
    val app = LocalApp.current
    val context = LocalContext.current
    @Composable
    fun Line(name: String, detail: String, icon: ImageVector, fill: Color, ink: Color, onClick: () -> Unit) = Row(
        Modifier.fillMaxWidth().heightIn(min = Dim.row).clickable(role = Role.Button, onClick = onClick), Arrangement.spacedBy(Dim.l), Alignment.CenterVertically,
    ) {
        Box(Modifier.size(Dim.buttonSmall).background(fill, CircleShape), Alignment.Center) { Icon(icon, null, Modifier.size(Dim.iconSmall), ink) }
        Column(Modifier.weight(1f)) {
            Text(name, color = Stage.text, style = Type.row, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, color = Stage.muted, style = Type.small)
        }
    }
    LazyColumn(Modifier.heightIn(max = Dim.welcomeArt)) {
        items(song?.audio.orEmpty(), { it.id }) { track ->
            val on = playing?.playing == true && playing.track.id == track.id
            Line(track.label, if (on) "Playing" else if (track.durationMs > 0) clock(track.durationMs) else "Recording", if (on) Icons.Pause else Icons.Play, Stage.accent, Stage.onAccent) { app.sound.toggle(song!!, track) }
        }
        items(song?.videos.orEmpty(), { it.id }) { video ->
            Line(video.label, "Opens in YouTube", Icons.Play, Stage.redPen, CoverInk.cream) { openLink(context, video.url) }
        }
    }
}

@Composable
private fun Pill(label: String, onClick: () -> Unit, fill: Color = Stage.panel, content: @Composable () -> Unit) = Row(
    Modifier.heightIn(min = Dim.touch).clip(Shapes.pill).background(fill).clickable(role = Role.Button, onClick = onClick)
        .clearAndSetSemantics { contentDescription = label; onClick { onClick(); true } }.padding(horizontal = Dim.m),
    Arrangement.spacedBy(Dim.s), Alignment.CenterVertically,
) { content() }

@Composable
private fun Tool(slim: Boolean, label: String, icon: ImageVector, onClick: () -> Unit) {
    val press = Modifier.clip(Shapes.field).clickable(role = Role.Button, onClick = onClick)
    if (slim) Row(press.heightIn(min = Dim.touch).padding(horizontal = Dim.m), Arrangement.spacedBy(Dim.s), Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(Dim.iconSmall), Stage.text)
        Text(label, color = Stage.text, style = Type.small)
    } else Column(press.heightIn(min = Dim.brightness).padding(horizontal = Dim.s, vertical = Dim.m), Arrangement.spacedBy(Dim.xs), Alignment.CenterHorizontally) {
        Icon(icon, null, Modifier.size(Dim.icon), Stage.text)
        Text(label, color = Stage.text, style = Type.small, textAlign = TextAlign.Center)
    }
}

/**
 * What lies over the notes, on stage and in the library: a big arrow in each bottom corner, and between them the place and, while Stage lock is on, the unlock button.
 * [onUnlock] is null while it is off. [wide] puts it all in one line.
 */
@Composable
private fun BoxScope.StageFooter(wide: Boolean, place: String?, canTurn: (dir: Int) -> Boolean, onTurn: (dir: Int) -> Unit, onUnlock: (() -> Unit)?) = Row(
    Modifier.align(Alignment.BottomCenter).fillMaxWidth().windowInsetsPadding(WindowInsets.displayCutout).padding(Dim.m),
    Arrangement.spacedBy(Dim.s), Alignment.CenterVertically,
) {
    val label = @Composable {
        if (place != null) Text(
            place, Modifier.background(Stage.veil, Shapes.pill).padding(horizontal = Dim.m, vertical = Dim.xs),
            color = Stage.muted, style = Type.body, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
    StageArrow(Icons.Previous, "Previous page", canTurn(-1)) { onTurn(-1) }
    if (wide) {
        if (onUnlock != null) Unlock(onUnlock)
        Box(Modifier.weight(1f), Alignment.CenterEnd) { label() }
    } else Column(Modifier.weight(1f), Arrangement.spacedBy(Dim.xs), Alignment.CenterHorizontally) {
        label()
        if (onUnlock != null) Unlock(onUnlock)
    }
    StageArrow(Icons.Next, "Next page", canTurn(1)) { onTurn(1) }
}

/** Pale where the notes begin or end. It still takes the tap there, so nothing under it reacts. */
@Composable
private fun StageArrow(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) = Box(
    Modifier.size(Dim.stageArrow).alpha(if (enabled) 1f else .35f).clip(CircleShape).background(Stage.veil).border(Dim.stroke, Stage.accent, CircleShape)
        .clickable(enabled, role = Role.Button, onClick = onClick).semantics { contentDescription = label },
    Alignment.Center,
) { Icon(icon, null, Modifier.size(Dim.stageArrowIcon), Stage.accent) }

/** Hold for one second to unlock. */
@Composable
private fun Unlock(onUnlock: () -> Unit) {
    val held = remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    Row(
        Modifier.heightIn(min = Dim.touch).clip(Shapes.pill).background(Stage.veil)
            .drawBehind { drawRect(Stage.accent.copy(alpha = .35f), size = size.copy(width = size.width * held.floatValue)) }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    val job = scope.launch {
                        for (i in 1..50) { delay(20); held.floatValue = i / 50f }
                        onUnlock()
                    }
                    do { val e = awaitPointerEvent(); e.changes.forEach { it.consume() } } while (e.changes.any { it.pressed })
                    job.cancel(); held.floatValue = 0f
                }
            }
            .clearAndSetSemantics { contentDescription = "Stage lock is on. Unlock"; onClick { onUnlock(); true } }
            .padding(horizontal = Dim.m),
        Arrangement.spacedBy(Dim.s), Alignment.CenterVertically,
    ) {
        Icon(Icons.Lock, null, Modifier.size(Dim.iconSmall), Stage.accent)
        Text("Hold to unlock", color = Stage.accent, style = Type.body)
    }
}

// ---- panels ----

@Composable
private fun StageSegments(options: List<Pair<Any?, String>>, selected: Any?, onSelect: (Any?) -> Unit) =
    Segments(options, selected, onSelect, track = Stage.panelInset, accent = Stage.accent, onAccent = Stage.onAccent, text = Stage.text)

/** Below this a page can no longer be read, so the bar never goes lower. */
private const val DIMMEST = .06f

@Composable
private fun BrightnessPanel(settings: Settings, onClean: (() -> Unit)?) {
    val app = LocalApp.current
    val context = LocalActivity.current
    val phone = remember {
        runCatching { android.provider.Settings.System.getInt(context!!.contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS) / 255f }.getOrDefault(.5f)
    }
    val shown = (settings.brightness ?: phone).coerceIn(DIMMEST, 1f)
    // One copy for the whole panel: the finger below keeps hold of the first one it was given.
    var live by remember { mutableFloatStateOf(shown) }
    LaunchedEffect(shown) { live = shown }
    val activity = LocalActivity.current
    fun set(share: Float, save: Boolean) {
        live = (DIMMEST + share * (1 - DIMMEST)).coerceIn(DIMMEST, 1f)
        activity?.setWindow { screenBrightness = live }
        if (save) app.settings.update { it.copy(brightness = live) }
    }
    Box(
        Modifier.fillMaxWidth().heightIn(min = Dim.brightness).clip(Shapes.field).background(Stage.track)
            .drawBehind { drawRect(Stage.accent, size = size.copy(width = size.width * (.16f + .84f * (live - DIMMEST) / (1 - DIMMEST)))) }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    set(down.position.x / size.width, false)
                    var x = down.position.x
                    do {
                        val e = awaitPointerEvent()
                        e.changes.forEach { it.consume() }
                        x = e.changes[0].position.x
                        set(x / size.width, false)
                    } while (e.changes.any { it.pressed })
                    set(x / size.width, true)
                }
            }
            .semantics {
                contentDescription = "Brightness"
                progressBarRangeInfo = ProgressBarRangeInfo(live, DIMMEST..1f)
                setProgress { set((it - DIMMEST) / (1 - DIMMEST), true); true }
            },
        Alignment.CenterStart,
    ) { Icon(Icons.Sun, null, Modifier.padding(start = Dim.gutter).size(Dim.icon), Stage.onAccent) }
    StageSegments(listOf(false to "Light pages", true to "Dark pages"), settings.darkPages) { v -> app.settings.update { it.copy(darkPages = v as Boolean) } }
    if (settings.darkPages && onClean != null) Text(
        "Shadows on this photo show as grey. Clean the page first",
        Modifier.fillMaxWidth().clip(Shapes.field).clickable(role = Role.Button, onClick = onClean).padding(Dim.m),
        color = Stage.accent, style = Type.small, textAlign = TextAlign.Center,
    )
    Text(
        "Use phone brightness",
        Modifier.fillMaxWidth().clip(Shapes.field).clickable(role = Role.Button) { app.settings.update { it.copy(brightness = null) } }.padding(Dim.m),
        color = Stage.text, style = Type.body, textAlign = TextAlign.Center,
    )
}

@Composable
private fun PanelSwitch(title: String, on: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = Dim.touch).clip(Shapes.field)
        .clickable(role = Role.Switch) { onChange(!on) }.semantics { contentDescription = title + if (on) ", on" else ", off" },
    Arrangement.SpaceBetween, Alignment.CenterVertically,
) {
    Text(title, Modifier.weight(1f), color = Stage.text, style = Type.body)
    SwitchMark(on, Stage.accent, Stage.onAccent, Stage.muted)
}

@Composable
private fun TurningPanel(settings: Settings, song: Song?, tablet: Boolean) {
    val app = LocalApp.current
    fun set(change: (Settings) -> Settings) = app.settings.update(change)
    StageSegments(listOf(Animation.Curl to "Curl", Animation.Slide to "Slide", Animation.None to "None"), settings.animation) { v -> set { it.copy(animation = v as Animation) } }
    PanelSwitch("Half-page turn", settings.halfPage) { v -> set { it.copy(halfPage = v) } }
    if (tablet) PanelSwitch("Two pages when wide", settings.twoPages) { v -> set { it.copy(twoPages = v) } }
    PanelSwitch("Turn by timer", settings.timer) { v -> set { it.copy(timer = v) } }
    if (settings.timer && song != null) {
        var seconds by remember(song.id) { mutableIntStateOf(song.data.timerSeconds) }
        fun change(by: Int) {
            seconds = (seconds + by).coerceIn(5, 600)
            app.library.updateSong(song.id) { it.copy(timerSeconds = seconds) }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("Seconds per page, this song", Modifier.weight(1f), color = Stage.muted, style = Type.small)
            Step("−", "5 seconds less") { change(-5) }
            Text("$seconds", Modifier.widthIn(min = Dim.huge), color = Stage.text, style = Type.tab, textAlign = TextAlign.Center)
            Step("+", "5 seconds more") { change(5) }
        }
    }
}

@Composable
private fun Step(sign: String, label: String, onClick: () -> Unit) = Box(
    Modifier.size(Dim.touch).clip(Shapes.pill).background(Stage.panelInset).clickable(role = Role.Button, onClick = onClick)
        .clearAndSetSemantics { contentDescription = label; onClick { onClick(); true } },
    Alignment.Center,
) { Text(sign, color = Stage.text, style = Type.button) }

@Composable
private fun RotationPanel(song: Song?) {
    val app = LocalApp.current
    if (song == null) return
    Text("Rotation for “${song.title}”", color = Stage.muted, style = Type.small)
    StageSegments(
        listOf(SongFile.INHERIT to "As in Settings", "auto" to "Auto", "portrait" to "Portrait", "landscape" to "Landscape"), song.data.orientation,
    ) { v -> app.library.updateSong(song.id) { it.copy(orientation = v as String) } }
}

@Composable
private fun SongsPanel(songs: List<Song>, current: Int?, onPick: (Int) -> Unit) {
    LazyColumn(Modifier.heightIn(max = Dim.welcomeArt)) {
        itemsIndexed(songs, key = { i, _ -> i }, contentType = { _, _ -> 0 }) { i, song ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = Dim.touch).clickable(enabled = song.pages.isNotEmpty(), role = Role.Button) { onPick(i) }.underline(Stage.track),
                Arrangement.spacedBy(Dim.m), Alignment.CenterVertically,
            ) {
                Text("${i + 1}", Modifier.widthIn(min = Dim.xl), color = Stage.accent, style = Type.number, textAlign = TextAlign.End)
                Text(song.title, Modifier.weight(1f), color = if (i == current) Stage.accent else Stage.text, style = Type.song, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (song.pages.isEmpty()) Text("no pages", color = Stage.muted, style = Type.small)
            }
        }
    }
}
