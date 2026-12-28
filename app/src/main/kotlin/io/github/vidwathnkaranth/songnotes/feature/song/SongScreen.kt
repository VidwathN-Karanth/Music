package io.github.vidwathnkaranth.songnotes.feature.song

import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Dp
import io.github.vidwathnkaranth.songnotes.core.design.LocalStillMotion
import sh.calvin.reorderable.ReorderableLazyGridState
import io.github.vidwathnkaranth.songnotes.core.storage.newId
import io.github.vidwathnkaranth.songnotes.core.quiet.openLink
import io.github.vidwathnkaranth.songnotes.core.model.youtubeLink
import io.github.vidwathnkaranth.songnotes.core.model.pageNames
import io.github.vidwathnkaranth.songnotes.core.model.Video
import io.github.vidwathnkaranth.songnotes.core.model.MusicLink
import io.github.vidwathnkaranth.songnotes.core.model.MusicService
import io.github.vidwathnkaranth.songnotes.core.model.musicLink
import io.github.vidwathnkaranth.songnotes.core.design.PageThumb
import io.github.vidwathnkaranth.songnotes.core.design.meltDown
import io.github.vidwathnkaranth.songnotes.core.design.bleed
import io.github.vidwathnkaranth.songnotes.core.design.Shapes
import io.github.vidwathnkaranth.songnotes.core.design.Section
import io.github.vidwathnkaranth.songnotes.core.design.CoverInk
import io.github.vidwathnkaranth.songnotes.core.design.Cover
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.background
import android.Manifest
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.material3.TextButton
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.vidwathnkaranth.songnotes.LocalApp
import io.github.vidwathnkaranth.songnotes.core.design.Ask
import io.github.vidwathnkaranth.songnotes.core.design.BottomBar
import io.github.vidwathnkaranth.songnotes.core.design.Dim
import io.github.vidwathnkaranth.songnotes.core.design.flushEnd
import io.github.vidwathnkaranth.songnotes.core.design.flushStart
import io.github.vidwathnkaranth.songnotes.core.design.IconBtn
import io.github.vidwathnkaranth.songnotes.core.design.Icons
import io.github.vidwathnkaranth.songnotes.core.design.LineButton
import io.github.vidwathnkaranth.songnotes.core.design.MainButton
import io.github.vidwathnkaranth.songnotes.core.design.MenuHost
import io.github.vidwathnkaranth.songnotes.core.design.MenuItem
import io.github.vidwathnkaranth.songnotes.core.design.ProgressLine
import io.github.vidwathnkaranth.songnotes.core.design.RecordDot
import io.github.vidwathnkaranth.songnotes.core.design.ScreenTitle
import io.github.vidwathnkaranth.songnotes.core.design.Stage
import io.github.vidwathnkaranth.songnotes.core.design.Tabs
import io.github.vidwathnkaranth.songnotes.core.design.Tags
import io.github.vidwathnkaranth.songnotes.core.design.TextInput
import io.github.vidwathnkaranth.songnotes.core.design.Type
import io.github.vidwathnkaranth.songnotes.core.design.Ui
import io.github.vidwathnkaranth.songnotes.core.design.clock
import io.github.vidwathnkaranth.songnotes.core.design.day
import io.github.vidwathnkaranth.songnotes.core.design.pageSources
import io.github.vidwathnkaranth.songnotes.core.design.underline
import io.github.vidwathnkaranth.songnotes.core.model.AudioTrack
import io.github.vidwathnkaranth.songnotes.core.model.Page
import io.github.vidwathnkaranth.songnotes.core.model.Song
import io.github.vidwathnkaranth.songnotes.core.storage.Incoming
import io.github.vidwathnkaranth.songnotes.core.storage.LibraryStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableCollectionItemScope
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState

/** One song: its pages and its recordings. [wide] shows both together, as on a tablet in landscape. */
@Composable
fun SongScreen(
    song: Song, wide: Boolean, onBack: (() -> Unit)?, onRead: (pageId: String?) -> Unit,
    onEditPage: (Page) -> Unit, onLyrics: (web: Boolean) -> Unit, onImport: (List<Incoming>) -> Unit, onDeleted: () -> Unit, listen: Boolean = false,
) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    LaunchedEffect(song.id) { app.sound.openedSong(song.id) }
    // Notes and Listen lie side by side, and a swipe or a tab slides from one to the other.
    val sections = key(song.id) { rememberPagerState(if (listen) 1 else 0) { 2 } }
    val still = LocalStillMotion.current
    // Holding a page selects it. The buttons at the bottom then act on every selected page.
    var picked by rememberSaveable(song.id) { mutableStateOf(emptySet<String>()) }
    val chosen = song.pages.filter { it.id in picked }
    val choosing = chosen.isNotEmpty()
    // What was selected before the finger went down, for when it moves the page instead.
    var beforeHold by remember { mutableStateOf(emptySet<String>()) }
    BackHandler(choosing) { picked = emptySet() }
    LaunchedEffect(sections.settledPage) { if (sections.settledPage == 1) picked = emptySet() }
    fun open(section: Int) { scope.launch { if (still) sections.scrollToPage(section) else sections.animateScrollToPage(section) } }
    var editing by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var removing by remember { mutableStateOf(emptySet<String>()) }
    var reshaping by remember { mutableStateOf<Page?>(null) }
    var renaming by remember { mutableStateOf<AudioTrack?>(null) }
    var dropping by remember { mutableStateOf<AudioTrack?>(null) }
    // The link being added or renamed. A new one has no address yet.
    var linking by remember { mutableStateOf<Video?>(null) }
    var unlinking by remember { mutableStateOf<Video?>(null) }

    // Dragging changes these copies; letting go saves them.
    var pages by remember(song.pages) { mutableStateOf(song.pages) }
    var tracks by remember(song.audio) { mutableStateOf(song.audio) }
    var videos by remember(song.videos) { mutableStateOf(song.videos) }
    val names = remember(pages) { song.copy(data = song.data.copy(pages = pages)).pageNames() }
    fun showChosen(on: Boolean) {
        val ids = chosen.map { it.id }.toSet()
        picked = emptySet()
        app.library.updateSong(song.id) { it.copy(hidden = if (on) it.hidden - ids else it.hidden + ids) }
    }
    fun savePages(next: List<Page>) {
        pages = next
        val order = next.map { it.id }
        app.library.updateSong(song.id) { s -> s.copy(pages = s.pages.sortedBy { p -> order.indexOf(p.id).let { if (it < 0) Int.MAX_VALUE else it } }) }
    }
    fun saveTracks(next: List<AudioTrack>) {
        tracks = next
        val order = next.map { it.id }
        app.library.updateSong(song.id) { s -> s.copy(audio = s.audio.sortedBy { a -> order.indexOf(a.id).let { if (it < 0) Int.MAX_VALUE else it } }) }
    }

    fun saveVideos(next: List<Video>) {
        videos = next
        val order = next.map { it.id }
        app.library.updateSong(song.id) { s -> s.copy(videos = s.videos.sortedBy { v -> order.indexOf(v.id).let { if (it < 0) Int.MAX_VALUE else it } }) }
    }

    val sources = pageSources(onImport) + MenuItem("Lyrics from a website") { onLyrics(true) } + MenuItem("Type or paste lyrics") { onLyrics(false) }
    val addAudio = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) scope.launch { app.library.addAudio(song.id, uris) }
    }
    val pickPicture = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { app.library.setPicture(song.id, uri) }
    }
    // Cancelling keeps the pages selected.
    val savePdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val ids = picked
        if (uri != null) { picked = emptySet(); scope.launch { app.library.exportPdf(song.id, uri) { it.id in ids } } }
    }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) app.sound.startRecording(song.id) else app.library.say("Recording needs the microphone. You can allow it in the phone’s app settings.")
    }
    val nowRecording by app.sound.recording.collectAsStateWithLifecycle()
    fun record() {
        when {
            nowRecording != null -> app.sound.stopRecording()
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED -> app.sound.startRecording(song.id)
            else -> askMic.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    @Composable
    fun reorder(grid: LazyGridState) = rememberReorderableLazyGridState(grid) { from, to ->
        val a = pages.indexOfFirst { it.id == from.key }; val b = pages.indexOfFirst { it.id == to.key }
        if (a >= 0) { if (b >= 0) pages = pages.moved(a, b) }
        else {
            tracks = tracks.moved(tracks.indexOfFirst { it.id == from.key }, tracks.indexOfFirst { it.id == to.key })
            videos = videos.moved(videos.indexOfFirst { it.id == from.key }, videos.indexOfFirst { it.id == to.key })
        }
    }
    val notesList = rememberLazyGridState()
    val listenList = rememberLazyGridState()
    val notesDrag = reorder(notesList)
    val listenDrag = reorder(listenList)
    val columns = if (wide) 4 else 3
    val pageHeight = if (wide) Dim.pageCardWide else Dim.pageCardSmall
    val edge = if (wide) Dim.xxl else Dim.gutter
    val export = rememberExport()
    val sharing = rememberPageShare(song)
    val sendMusic = rememberMusicExport(song)
    val locked = song.readOnly
    val choosePicture = { pickPicture.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    val menu = listOfNotNull(
        MenuItem("Title and tags") { editing = true },
        MenuItem(if (song.data.picture == null) "Add song picture" else "Change song picture", onClick = choosePicture).takeIf { !locked },
        MenuItem("Remove song picture") { scope.launch { app.library.setPicture(song.id, null) } }.takeIf { !locked && song.data.picture != null },
    ) + pdfMenu(song) + MenuItem("Export song") { export(song) } + listOfNotNull(
        MenuItem("Export recordings and links") { sendMusic("music") { it.copy(audio = song.audio, videos = song.videos, links = song.links) } }
            .takeIf { song.audio.isNotEmpty() || song.videos.isNotEmpty() || song.links.isNotEmpty() },
    ) + MenuItem("Delete song") { deleting = true }

    // The dark cover reaches up behind the clock. Dark clock digits could not be read on it, so in the light look it starts lower.
    val behindClock = !wide && Ui.c.dark
    // The head lies over both lists, so it stays still while they slide sideways. Each list keeps this much room for it.
    var headHeight by rememberSaveable(song.id) { mutableIntStateOf(0) }
    fun along() = (sections.currentPage + sections.currentPageOffsetFraction).coerceIn(0f, 1f)
    fun scrolled(list: LazyGridState) = if (list.firstVisibleItemIndex == 0) list.firstVisibleItemScrollOffset.coerceAtMost(headHeight) else headHeight
    /** How far the head has moved up. Halfway between two lists it is halfway between their places. */
    fun lifted() = scrolled(notesList) + (scrolled(listenList) - scrolled(notesList)) * along()

    @Composable
    fun Head() = Column {
        if (!wide) Box(Modifier.bleed(edge).heightIn(min = Dim.songHead)) {
            Cover(song, Modifier.matchParentSize().meltDown(), RectangleShape, head = true)
            Column(Modifier.padding(horizontal = edge)) {
                Row(Modifier.fillMaxWidth().then(if (behindClock) Modifier.statusBarsPadding() else Modifier), Arrangement.SpaceBetween) {
                    if (onBack != null) IconBtn(Icons.Back, "Back to library", onBack, tint = CoverInk.cream, fill = Stage.background.copy(alpha = .4f))
                    // Dark behind the buttons, because a note or a bright picture can lie right under them.
                    val dim = Stage.background.copy(alpha = .4f)
                    MenuHost(menu) { IconBtn(Icons.More, "More options", it, tint = CoverInk.cream, fill = dim) }
                }
            }
            ScreenTitle(song.title, Modifier.align(Alignment.BottomStart).padding(start = edge, end = edge, top = Dim.titleDrop))
        } else {
            Cover(song, Modifier.fillMaxWidth().height(Dim.songCard), head = true)
            Row(Modifier.padding(top = Dim.m), verticalAlignment = Alignment.CenterVertically) {
                ScreenTitle(song.title, Modifier.weight(1f))
                MenuHost(menu) { IconBtn(Icons.More, "More options", it, flushEnd) }
                MainButton("Open notes", { onRead(null) }, Modifier.padding(start = Dim.m), enabled = pages.isNotEmpty())
            }
        }
        if (song.data.tags.isNotEmpty()) Tags(song.data.tags, Modifier.padding(top = Dim.s))
        if (locked) Text("Made with a newer version of the app, so it can only be viewed.", Modifier.padding(top = Dim.s), color = Ui.c.accent, style = Type.small)
        if (!wide) Tabs(listOf(0 to "Notes", 1 to "Listen"), sections.currentPage, ::open, Modifier.padding(top = Dim.m), at = ::along)
    }

    fun LazyGridScope.notes(drag: ReorderableLazyGridState, top: Dp) {
        item(span = { GridItemSpan(maxLineSpan) }, contentType = "h1") {
            Column(Modifier.padding(top = top)) {
                if (wide) Heading("Notes")
                if (pages.isNotEmpty()) {
                    // The same height with and without the button, or the page would slip away under the finger that holds it.
                    Row(Modifier.fillMaxWidth().heightIn(min = Dim.touch), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (choosing) "${chosen.size} selected" else "Hold a page to select it, or hold and drag to move it. A red dot means it shows in setlists.", Modifier.weight(1f), color = if (choosing) Ui.c.text else Ui.c.muted, style = Type.small)
                        if (choosing) {
                            if (chosen.size < song.pages.size) TextButton({ picked = song.pages.map { it.id }.toSet() }) { Text("Select all", color = Ui.c.accent, style = Type.tab) }
                            TextButton({ picked = emptySet() }) { Text("Done", color = Ui.c.accent, style = Type.tab) }
                        }
                    }
                }
            }
        }
        itemsIndexed(pages, { _, p -> p.id }, contentType = { _, _ -> "page" }) { i, page ->
            PageCell(
                drag, page.id, i + 1, pages.size, pageHeight, app.library.uri(song, page.file), page.pdfPage, page.edit, note = if (page.scrolls) "Scrolls down" else null,
                // Lyrics that scroll down are called a PDF everywhere in the app.
                pdf = page.scrolls || !page.isLyrics && page.pdfPage != null,
                menu = listOfNotNull(
                    MenuItem(if (page.isLyrics) "Edit lyrics" else "Edit page") { onEditPage(page) },
                    *sharing(page).toTypedArray(),
                    MenuItem(if (page.scrolls) "Split into pages" else "Make a scroll-down PDF") {
                        if (pages.any { it.file == page.file && it.written }) reshaping = page else app.library.scrollLyrics(song.id, page.file, !page.scrolls)
                    }.takeIf { page.isLyrics },
                    MenuItem(if (page.scrolls) "Delete lyrics" else "Delete page") { removing = setOf(page.id) },
                ),
                onOpen = { onRead(page.id) }, onMove = { by -> savePages(pages.moved(i, i + by)) }, onDropped = {
                    if (pages.map { it.id } != song.pages.map { it.id }) { picked = beforeHold; savePages(pages) }
                },
                name = names[page.id].orEmpty(), shown = page.id !in song.data.hidden, picked = (page.id in picked).takeIf { choosing },
                onPick = { picked = if (page.id in picked) picked - page.id else picked + page.id }, onHold = { beforeHold = picked; picked = picked + page.id },
            )
        }
        item(contentType = "add") { AddCell("Add page\nor lyrics", pageHeight, sources) }
    }

    // An empty Listen shows big buttons to add something. Once there is music it comes first,
    // and on a phone the buttons become a slim bar below the list that never scrolls away.
    val hasMusic = tracks.isNotEmpty() || videos.isNotEmpty() || song.links.isNotEmpty()
    val addFile = { addAudio.launch(arrayOf("audio/*")) }
    val addLink = { linking = Video(newId(), "", "") }

    @Composable
    fun AddBar() = Row(Modifier.fillMaxWidth().background(Ui.c.background).padding(horizontal = edge, vertical = Dim.s), Arrangement.spacedBy(Dim.s)) {
        val recordingHere = nowRecording?.songId == song.id
        RecordButton(recordingHere, nowRecording?.startedAt, Modifier.weight(if (recordingHere) 1.6f else 1f), true, ::record)
        AddButton("File", Icons.Add, Modifier.weight(1f).semantics { contentDescription = "Add file" }, true, addFile)
        AddButton("Link", Icons.Link, Modifier.weight(1f).semantics { contentDescription = "Add link" }, true, addLink)
    }

    fun LazyGridScope.listen(drag: ReorderableLazyGridState, top: Dp) {
        if (wide || !hasMusic) item(span = { GridItemSpan(maxLineSpan) }, contentType = "adds") {
            Column(Modifier.padding(top = if (wide) Dim.l else top + Dim.xl), Arrangement.spacedBy(Dim.m)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Dim.m), verticalAlignment = Alignment.CenterVertically) {
                    if (wide) Box(Modifier.weight(1f)) { Heading("Listen") }
                    val each = if (wide) Modifier else Modifier.weight(1f)
                    RecordButton(nowRecording?.songId == song.id, nowRecording?.startedAt, each, wide, ::record)
                    AddButton("Add file", Icons.Add, each, wide, addFile)
                    if (wide) AddButton("Add link", Icons.Link, each, true, addLink)
                }
                if (!wide) AddButton("Add link", Icons.Link, Modifier.fillMaxWidth(), false, addLink)
                Text("YouTube, Spotify, Apple Music, YouTube Music", Modifier.fillMaxWidth(), color = Ui.c.muted, style = Type.small, textAlign = if (wide) TextAlign.End else TextAlign.Center)
            }
        } else item(span = { GridItemSpan(maxLineSpan) }, contentType = "room") { Spacer(Modifier.height(top)) }
        if (tracks.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }, contentType = "h2") { ListHead("Recordings", "They play only when you press play. Setlists never show them.", wide) }
        itemsIndexed(tracks, { _, t -> t.id }, { _, _ -> GridItemSpan(maxLineSpan) }, { _, _ -> "track" }) { i, track ->
            ReorderableItem(drag, track.id) {
                TrackRow(
                    song, track, i, tracks.size,
                    onMove = { by -> saveTracks(tracks.moved(i, i + by)) }, onDropped = { saveTracks(tracks) },
                    onRename = { renaming = track }, onExport = { sendMusic(track.label) { it.copy(audio = listOf(track)) } }, onDelete = { dropping = track },
                )
            }
        }
        if (videos.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }, contentType = "h2") { ListHead("YouTube videos", "Setlists never show them.", wide) }
        itemsIndexed(videos, { _, v -> v.id }, { _, _ -> GridItemSpan(maxLineSpan) }, { _, _ -> "video" }) { i, video ->
            ReorderableItem(drag, video.id) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = Dim.navBar).underline().longPressDraggableHandle(onDragStopped = { saveVideos(videos) })
                        .clickable(onClickLabel = "Open in YouTube", role = Role.Button) { openLink(context, video.url) },
                    Arrangement.spacedBy(Dim.m), Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(Dim.coverWide, Dim.touch).clip(Shapes.coverSmall).background(Brush.linearGradient(CoverInk.video)), Alignment.Center) {
                        Icon(Icons.Play, null, Modifier.size(Dim.iconSmall), CoverInk.cream)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(video.label, color = Ui.c.text, style = Type.row, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Opens in YouTube", color = Ui.c.muted, style = Type.small)
                    }
                    MenuHost(
                        listOfNotNull(
                            MenuItem("Change name or link") { linking = video },
                            MenuItem("Export") { sendMusic(video.label) { it.copy(videos = listOf(video)) } },
                            MenuItem("Move earlier") { saveVideos(videos.moved(i, i - 1)) }.takeIf { i > 0 },
                            MenuItem("Move later") { saveVideos(videos.moved(i, i + 1)) }.takeIf { i < videos.lastIndex },
                            MenuItem("Remove link") { unlinking = video },
                        ),
                    ) { IconBtn(Icons.More, "Options for ${video.label}", it, flushEnd) }
                }
            }
        }
        if (song.links.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }, contentType = "h2") { ListHead("Music apps", "Only here in the library, never in setlists or on stage.", wide) }
        items(song.links, { it.id }, { GridItemSpan(maxLineSpan) }, { "music" }) { link ->
            MusicCardRow(song, link, { openLink(context, link.url) }, { app.library.loadCard(song.id, link) }, { sendMusic(link.title.ifEmpty { "music link" }) { it.copy(links = listOf(link)) } }, { app.library.removeLink(song.id, link) })
        }
    }

    @Composable
    fun Items(list: LazyGridState, modifier: Modifier, content: LazyGridScope.() -> Unit) = LazyVerticalGrid(
        GridCells.Fixed(columns),
        // A tap beside the pages ends selecting and changes nothing. Pages and buttons take their own taps first.
        modifier.pointerInput(song.id, choosing) { if (choosing) detectTapGestures { picked = emptySet() } }, list, PaddingValues(edge, if (wide) Dim.xl else Dim.none, edge, Dim.xl),
        horizontalArrangement = Arrangement.spacedBy(if (wide) Dim.l else Dim.dot), verticalArrangement = Arrangement.spacedBy(Dim.s), content = content,
    )

    Box {
        Column(Modifier.fillMaxSize().then(if (wide || behindClock) Modifier else Modifier.statusBarsPadding()).navigationBarsPadding()) {
            if (wide) Items(notesList, Modifier.weight(1f)) {
                item(span = { GridItemSpan(maxLineSpan) }, contentType = "head") { Head() }
                notes(notesDrag, Dim.none)
                listen(notesDrag, Dim.none)
            } else Box(Modifier.weight(1f).clipToBounds()) {
                val top = with(LocalDensity.current) { headHeight.toDp() }
                // Listen is ready before the first swipe, so it never slides in empty.
                if (headHeight > 0) HorizontalPager(sections, Modifier.fillMaxSize(), beyondViewportPageCount = 1) { section ->
                    val list = if (section == 0) notesList else listenList
                    // Keeps each list right under the head when the two are scrolled to different places.
                    Column(Modifier.fillMaxSize()) {
                        Items(list, Modifier.weight(1f).graphicsLayer { translationY = scrolled(list) - lifted() }) {
                            if (section == 0) notes(notesDrag, top) else listen(listenDrag, top)
                        }
                        if (section == 1 && hasMusic) AddBar()
                    }
                }
                Box(Modifier.graphicsLayer { translationY = -lifted() }.onSizeChanged { headHeight = it.height }.then(ShareTouch).padding(horizontal = edge)) { Head() }
            }
            if (choosing) BottomBar {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(Dim.s)) {
                    PickedButton("Show in setlists", Icons.Setlists, chosen.any { it.id in song.data.hidden }) { showChosen(true) }
                    PickedButton("Hide from setlists", Icons.HideFromSetlists, chosen.any { it.id !in song.data.hidden }) { showChosen(false) }
                    PickedButton("Save as PDF", Icons.Pdf, true) {
                        val what = chosen.singleOrNull()?.let { names[it.id] } ?: "${chosen.size} pages"
                        savePdf.launch(LibraryStore.safeName("${song.title} $what").ifEmpty { "Song" } + ".pdf")
                    }
                    PickedButton("Delete", Icons.Trash, true, Ui.c.record) { removing = chosen.map { it.id }.toSet() }
                }
            } else if (!wide) BottomBar { MainButton("Open notes", { onRead(null) }, Modifier.fillMaxWidth(), enabled = pages.isNotEmpty()) }
        }
        // Keeps the clock readable once the list has moved under it.
        val moved by remember(song.id) { derivedStateOf { lifted() > 0 } }
        if (behindClock && moved) Box(Modifier.fillMaxWidth().background(Ui.c.background.copy(alpha = .9f)).statusBarsPadding())
    }

    if (editing) DetailsDialog(song, { editing = false }) { title, tags ->
        editing = false
        app.library.updateSong(song.id) { it.copy(title = title, tags = tags) }
    }
    if (deleting) Ask(
        "Delete “${song.title}”?", "The song, its pages and its recordings go to the trash for ${LibraryStore.TRASH_DAYS} days. Setlists skip it.",
        "Delete", { deleting = false; onDeleted(); app.library.deleteSong(song.id) }, { deleting = false },
    )
    reshaping?.let { page ->
        Ask("Remove your writing?", "The lines move to other places, so what you wrote on these lyrics with the pencil can’t stay.", "Go on", {
            reshaping = null; app.library.scrollLyrics(song.id, page.file, !page.scrolls)
        }, { reshaping = null })
    }
    if (removing.isNotEmpty()) {
        val (gone, kept) = song.pages.partition { it.id in removing }
        // A file goes to the trash with its last page, so one page of a longer file has no way back.
        val parts = gone.count { page -> kept.any { it.file == page.file } }
        val days = LibraryStore.TRASH_DAYS
        val text = when (parts) {
            0 -> "You can restore from the trash for $days days."
            gone.size -> "The other pages of this PDF or lyrics stay, so this can’t be undone."
            else -> "You can restore from the trash for $days days, except $parts from a PDF or lyrics whose other pages stay."
        }
        val ink = if (gone.any { it.written }) " What you wrote with the pencil can’t be brought back." else ""
        Ask(if (gone.size > 1) "Delete ${gone.size} pages?" else "Delete “${names[gone.firstOrNull()?.id] ?: "page"}”?", text + ink, "Delete", {
            app.library.removePages(song.id, removing); removing = emptySet(); picked = emptySet()
        }, { removing = emptySet() })
    }
    dropping?.let { track ->
        Ask("Delete “${track.label}”?", "The recording goes to the trash for ${LibraryStore.TRASH_DAYS} days.", "Delete", {
            dropping = null
            app.sound.stopPlaying()
            app.library.removeAudio(song.id, track)
        }, { dropping = null })
    }
    unlinking?.let { video ->
        Ask("Remove “${video.label}”?", "Only the link is removed. The video stays on YouTube.", "Remove", {
            unlinking = null
            app.library.updateSong(song.id) { s -> s.copy(videos = s.videos.filter { it.id != video.id }) }
        }, { unlinking = null })
    }
    linking?.let { video ->
        var url by rememberSaveable(video.id) { mutableStateOf(video.url) }
        var name by rememberSaveable(video.id) { mutableStateOf(video.label) }
        val adding = video.url.isEmpty()
        val link = youtubeLink(url)
        val music = musicLink(url).takeIf { adding }
        Ask(if (adding) "Add link" else "Change video", "", "Save", {
            linking = null
            if (music != null) app.library.addLink(song.id, music)
            if (link != null) app.library.updateSong(song.id) { s ->
                val new = video.copy(url = link, label = name.trim().ifEmpty { "YouTube video" }, added = if (video.added == 0L) System.currentTimeMillis() else video.added)
                s.copy(videos = if (s.videos.any { it.id == new.id }) s.videos.map { if (it.id == new.id) new else it } else s.videos + new)
            }
        }, { linking = null }, canConfirm = link != null || music != null, body = {
            TextInput(url, { url = it }, "Paste the link", icon = Icons.Link, keyboard = KeyboardType.Uri, capitals = KeyboardCapitalization.None, focus = adding)
            // Music apps say the title themselves.
            if (link != null) TextInput(name, { name = it }, "Name, for example Concert version")
            Text(
                when {
                    music != null -> "${MusicService.of(music)?.label}. The title and cover load by themselves. Shows only in the library."
                    link != null -> "YouTube video. Shows only in the library."
                    adding -> "Works with YouTube, Spotify, Apple Music and YouTube Music. There, press Share, then Copy link."
                    else -> "This is not a YouTube link. In YouTube, press Share, then Copy link."
                },
                color = Ui.c.muted, style = Type.small,
            )
        })
    }
    renaming?.let { track ->
        var text by rememberSaveable(track.id) { mutableStateOf(track.label) }
        Ask("Rename recording", "", "Save", {
            renaming = null
            app.library.updateSong(song.id) { s -> s.copy(audio = s.audio.map { if (it.id == track.id) it.copy(label = text.trim()) else it }) }
        }, { renaming = null }, canConfirm = text.isNotBlank(), body = { TextInput(text, { text = it }, "Name", focus = true) })
    }
}

/** One of the buttons for the selected pages. It is pale when it would change nothing. */
@Composable
private fun RowScope.PickedButton(text: String, icon: ImageVector, enabled: Boolean, tint: Color = Ui.c.text, onClick: () -> Unit) = Column(
    Modifier.weight(1f).fillMaxHeight().alpha(if (enabled) 1f else .45f).clip(Shapes.field).background(Ui.c.card).clickable(enabled, role = Role.Button, onClick = onClick).heightIn(min = Dim.button).padding(Dim.s),
    Arrangement.spacedBy(Dim.xs, Alignment.CenterVertically), Alignment.CenterHorizontally,
) {
    Icon(icon, null, Modifier.size(Dim.icon), tint)
    Text(text, color = Ui.c.text, style = Type.small, textAlign = TextAlign.Center)
}

/** Touches also reach what lies underneath, so the lists scroll and swipe from the head too. */
private object ShareTouch : ModifierNodeElement<ShareTouch.Node>() {
    class Node : Modifier.Node(), PointerInputModifierNode {
        override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) = Unit
        override fun onCancelPointerInput() = Unit
        override fun sharePointerInputWithSiblings() = true
    }
    override fun create() = Node()
    override fun update(node: Node) = Unit
    override fun hashCode() = 0
    override fun equals(other: Any?) = other === this
}

/** A song in a music app, as a card with its cover. The app's own cover stands in until the real one is there. */
@Composable
private fun MusicCardRow(song: Song, link: MusicLink, onOpen: () -> Unit, onLoad: () -> Unit, onExport: () -> Unit, onRemove: () -> Unit) {
    val library = LocalApp.current.library
    val service = MusicService.of(link.url)?.label ?: "Music link"
    val title = link.title.ifEmpty { service }
    Row(
        Modifier.fillMaxWidth().clip(Shapes.card).background(Ui.c.card).clickable(onClickLabel = "Open in $service", role = Role.Button, onClick = onOpen).padding(start = Dim.m, top = Dim.m, bottom = Dim.m),
        Arrangement.spacedBy(Dim.m), Alignment.CenterVertically,
    ) {
        val cover = link.cover
        if (cover != null) PageThumb(library.uri(song, cover), null, null, Modifier.size(Dim.coverWide)) else Cover(link.id, title, Modifier.size(Dim.coverWide), Shapes.page)
        Column(Modifier.weight(1f)) {
            Text(title, color = Ui.c.text, style = Type.song, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (link.artist.isNotEmpty()) Text(link.artist, color = Ui.c.muted, style = Type.small, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("Opens in $service", color = Ui.c.accent, style = Type.small)
        }
        MenuHost(listOf(MenuItem("Load card again", onClick = onLoad), MenuItem("Export", onClick = onExport), MenuItem("Remove link", onClick = onRemove))) { IconBtn(Icons.More, "Options for $title", it) }
    }
}

@Composable
private fun Heading(text: String) = Text(text, Modifier.padding(vertical = Dim.s).semantics { heading() }, color = Ui.c.text, style = Type.tab)

@Composable
private fun RecordButton(on: Boolean, startedAt: Long?, modifier: Modifier, small: Boolean, onClick: () -> Unit) {
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(on) { while (on) { now = SystemClock.elapsedRealtime(); delay(500) } }
    LineButton(if (on) "Stop, ${clock((now - (startedAt ?: now)).coerceAtLeast(0))}" else "Record", onClick, modifier, small, leading = { if (on) RecordDot() else Icon(Icons.Mic, null, Modifier.size(Dim.iconSmall), Ui.c.text) })
}

@Composable
private fun AddButton(text: String, icon: ImageVector, modifier: Modifier, small: Boolean, onClick: () -> Unit) =
    LineButton(text, onClick, modifier, small, leading = { Icon(icon, null, Modifier.size(Dim.iconSmall), Ui.c.text) })

@Composable
private fun ListHead(title: String, note: String, wide: Boolean) = Column {
    if (wide) Heading(title) else Section(title)
    Text(note, color = Ui.c.muted, style = Type.small)
}

@Composable
private fun ReorderableCollectionItemScope.TrackRow(
    song: Song, track: AudioTrack, index: Int, count: Int,
    onMove: (Int) -> Unit, onDropped: () -> Unit, onRename: () -> Unit, onExport: () -> Unit, onDelete: () -> Unit,
) {
    val sound = LocalApp.current.sound
    val now by sound.playing.collectAsStateWithLifecycle()
    val loaded = now?.track?.id == track.id
    val on = loaded && now?.playing == true
    val share = remember { mutableFloatStateOf(0f) }
    var at by remember { mutableLongStateOf(0L) }
    fun read() { at = sound.position; share.floatValue = if (sound.duration > 0) at / sound.duration.toFloat() else 0f }
    LaunchedEffect(loaded, on) { while (loaded) { read(); if (!on) break; delay(300) } }
    Row(Modifier.fillMaxWidth().heightIn(min = Dim.navBar).underline().longPressDraggableHandle(onDragStopped = onDropped), Arrangement.spacedBy(Dim.m), Alignment.CenterVertically) {
        IconBtn(
            if (on) Icons.Pause else Icons.Play, (if (on) "Pause " else "Play ") + track.label, { sound.toggle(song, track) },
            tint = if (on) Ui.c.onAccent else Ui.c.text, fill = if (on) Ui.c.accent else Ui.c.card,
        )
        Column(Modifier.weight(1f)) {
            Text(track.label, color = Ui.c.text, style = Type.row, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val length = if (track.durationMs > 0) clock(track.durationMs) else null
            val place = if (loaded) listOfNotNull(clock(at), length).joinToString(" of ") else length
            Text(listOfNotNull(place, "added ${day(track.added)}").joinToString(", "), color = Ui.c.muted, style = Type.small, maxLines = 1)
            if (loaded) Box(
                Modifier.fillMaxWidth().heightIn(min = Dim.xl).pointerInput(track.id) { detectTapGestures { sound.seek(it.x / size.width); read() } }.semantics {
                    contentDescription = "Position in ${track.label}"
                    progressBarRangeInfo = ProgressBarRangeInfo(share.floatValue, 0f..1f)
                    setProgress { sound.seek(it); read(); true }
                },
                Alignment.Center,
            ) { ProgressLine({ share.floatValue }) }
        }
        MenuHost(
            listOfNotNull(
                MenuItem("Rename", onClick = onRename),
                MenuItem("Export", onClick = onExport),
                MenuItem("Move earlier") { onMove(-1) }.takeIf { index > 0 },
                MenuItem("Move later") { onMove(1) }.takeIf { index < count - 1 },
                MenuItem("Delete", onClick = onDelete),
            ),
        ) { IconBtn(Icons.More, "Options for ${track.label}", it, flushEnd) }
    }
}

@Composable
private fun DetailsDialog(song: Song, onDismiss: () -> Unit, onSave: (String, List<String>) -> Unit) {
    var title by rememberSaveable { mutableStateOf(song.title) }
    var tags by rememberSaveable { mutableStateOf(song.data.tags.joinToString(", ")) }
    Ask("Title and tags", "", "Save", { onSave(title.trim(), tagsFrom(tags)) }, onDismiss, canConfirm = title.isNotBlank(), body = {
        TextInput(title, { title = it }, "Title")
        TextInput(tags, { tags = it }, "Tags, separated by commas", capitals = KeyboardCapitalization.Words)
    })
}
