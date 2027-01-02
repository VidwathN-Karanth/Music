package io.github.vidwathnkaranth.songnotes.feature.library

import sh.calvin.reorderable.rememberReorderableLazyListState
import sh.calvin.reorderable.rememberReorderableLazyGridState
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.ReorderableCollectionItemScope
import kotlinx.coroutines.launch
import io.github.vidwathnkaranth.songnotes.feature.song.moved
import io.github.vidwathnkaranth.songnotes.core.storage.Library
import io.github.vidwathnkaranth.songnotes.core.design.Motion
import io.github.vidwathnkaranth.songnotes.core.design.LocalStillMotion
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.SideEffect
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.MutableState
import io.github.vidwathnkaranth.songnotes.core.quiet.rememberNeeds
import io.github.vidwathnkaranth.songnotes.core.quiet.Need
import io.github.vidwathnkaranth.songnotes.core.design.Staff
import io.github.vidwathnkaranth.songnotes.core.design.Medal
import io.github.vidwathnkaranth.songnotes.core.design.Cover
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.foundation.shape.CircleShape
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.semantics.selected
import io.github.vidwathnkaranth.songnotes.feature.song.rememberSongsExport
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.TextButton
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import io.github.vidwathnkaranth.songnotes.core.design.BottomBar
import io.github.vidwathnkaranth.songnotes.core.design.TickMark
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import io.github.vidwathnkaranth.songnotes.feature.listen.ListenList
import io.github.vidwathnkaranth.songnotes.feature.listen.MiniPlayer
import io.github.vidwathnkaranth.songnotes.feature.listen.PlayerScreen
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.vidwathnkaranth.songnotes.LocalApp
import io.github.vidwathnkaranth.songnotes.R
import io.github.vidwathnkaranth.songnotes.core.design.Dim
import io.github.vidwathnkaranth.songnotes.core.design.flushEnd
import io.github.vidwathnkaranth.songnotes.core.design.EmptyNote
import io.github.vidwathnkaranth.songnotes.core.design.IconBtn
import io.github.vidwathnkaranth.songnotes.core.design.Icons
import io.github.vidwathnkaranth.songnotes.core.design.MainButton
import io.github.vidwathnkaranth.songnotes.core.design.MenuHost
import io.github.vidwathnkaranth.songnotes.core.design.MenuItem
import io.github.vidwathnkaranth.songnotes.core.design.Segments
import io.github.vidwathnkaranth.songnotes.core.design.Shapes
import io.github.vidwathnkaranth.songnotes.core.design.TextInput
import io.github.vidwathnkaranth.songnotes.core.design.Type
import io.github.vidwathnkaranth.songnotes.core.design.Ui
import io.github.vidwathnkaranth.songnotes.core.design.scrollBar
import io.github.vidwathnkaranth.songnotes.core.design.VerticalLine
import io.github.vidwathnkaranth.songnotes.core.design.count
import io.github.vidwathnkaranth.songnotes.core.design.overline
import io.github.vidwathnkaranth.songnotes.core.design.SCAN_PAGE
import io.github.vidwathnkaranth.songnotes.core.design.pageSources
import io.github.vidwathnkaranth.songnotes.core.design.setlistDate
import io.github.vidwathnkaranth.songnotes.core.design.summary
import io.github.vidwathnkaranth.songnotes.core.model.Setlist
import io.github.vidwathnkaranth.songnotes.core.model.Song
import io.github.vidwathnkaranth.songnotes.core.settings.Settings
import io.github.vidwathnkaranth.songnotes.core.settings.Sort
import io.github.vidwathnkaranth.songnotes.core.storage.Incoming
import io.github.vidwathnkaranth.songnotes.core.storage.LibraryState

/** Songs matching every word of [query] in the title or a tag, in the chosen order. */
fun arrange(songs: List<Song>, query: String, sort: Sort, opened: Map<String, Long>): List<Song> {
    val words = query.lowercase().split(' ').filter { it.isNotBlank() }
    val found = songs.filter { s ->
        val text = (listOf(s.title) + s.data.tags).joinToString("\n").lowercase()
        words.all { it in text }
    }
    val byTitle = compareBy<Song> { it.title.lowercase() }
    return found.sortedWith(
        when (sort) {
            // The library keeps its songs in the user's own order, and sorting equals changes nothing.
            Sort.Custom -> Comparator { _, _ -> 0 }
            Sort.Title -> byTitle
            Sort.Added -> compareByDescending<Song> { it.data.added }.then(byTitle)
            Sort.Opened -> compareByDescending<Song> { maxOf(opened[it.id] ?: 0, it.data.added) }.then(byTitle)
        },
    )
}

/** The three lists, in the order they lie side by side. */
private const val LIBRARY = 0
private const val SETLISTS = 1
private const val LISTEN = 2

/**
 * Library, Setlists and Listen. On a wide tablet the list stays on the left and [detail] fills the right side;
 * otherwise [onSong] and [onSetlist] open their own screens.
 */
@Composable
fun HomeScreen(
    library: LibraryState.Ready, onSong: (String) -> Unit, onSetlist: (String) -> Unit, onSettings: () -> Unit,
    onImport: (List<Incoming>) -> Unit, onNewSong: () -> Unit, onImportSong: (Uri) -> Unit, onNewSetlist: () -> Unit, onPlayer: () -> Unit, onNotes: (String) -> Unit, made: MutableState<String?>, detail: @Composable (song: String?, setlist: String?) -> Unit,
) {
    val app = LocalApp.current
    val settings = app.settings.state.collectAsStateWithLifecycle().value ?: return
    var section by rememberSaveable { mutableIntStateOf(LIBRARY) }
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf(settings.query) }
    // Every start of the app begins with the user's own order. Only a library that is still empty shows the newest song first.
    var sort by rememberSaveable { mutableStateOf(if (library.songs.isEmpty()) Sort.Added else Sort.Custom) }
    val scope = rememberCoroutineScope()
    // On a phone the lists lie side by side, and a swipe or a tab slides from one to the next.
    val sections = rememberPagerState { 3 }
    val still = LocalStillMotion.current
    fun show(section: Int) { scope.launch { if (still) sections.scrollToPage(section) else sections.animateScrollToPage(section) } }
    val expanded = LocalConfiguration.current.screenWidthDp >= Dim.expanded.value
    val songs = remember(library.songs, query, sort, settings.opened) { arrange(library.songs, query, sort, settings.opened) }
    val holding = rememberHolding(songs, movable = sort == Sort.Custom && query.isBlank())
    val setlists = remember(library.setlists) { library.setlists.sortedWith(compareBy(nullsLast()) { it.data.date }) }
    val now by app.sound.playing.collectAsStateWithLifecycle()
    val nowSong = now?.let { library.song(it.songId) }
    val tracks = remember(library.songs, sort, settings.opened) { arrange(library.songs, "", sort, settings.opened).flatMap { s -> s.audio.map { s to it } } }
    // A setlist that was just made is the one to look at.
    LaunchedEffect(made.value) { made.value?.let { section = SETLISTS; picked = it; made.value = null; if (!expanded) show(SETLISTS) } }
    fun search(text: String) { query = text; app.settings.update { it.copy(query = text) } }
    val pickSong = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) onImportSong(uri) }
    val export = rememberSongsExport()
    val chosen = library.songs.filter { it.id in holding.chosen }
    val exportButton = @Composable { modifier: Modifier ->
        MainButton(if (chosen.isEmpty()) "Tap the songs to export" else "Export ${count(chosen.size, "song")}", { export(chosen) { holding.done() } }, modifier.fillMaxWidth(), Icons.Share.takeIf { chosen.isNotEmpty() }, chosen.isNotEmpty())
    }
    BackHandler(holding.choosing) { holding.done() }
    LaunchedEffect(section) { if (section != LIBRARY) holding.done() }
    val sources = pageSources(onImport).filter { it.label == SCAN_PAGE } + MenuItem("Add song", onClick = onNewSong) + MenuItem("Import song") { pickSong.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) }

    if (expanded) {
        val shownSong = if (section != LIBRARY) null else picked?.takeIf { library.song(it) != null } ?: songs.firstOrNull()?.id
        val shownSetlist = if (section == SETLISTS) picked?.takeIf { library.setlist(it) != null } ?: setlists.firstOrNull()?.id else null
        Row(Modifier.fillMaxSize().statusBarsPadding()) {
            Column(Modifier.width(Dim.listPane).fillMaxHeight().padding(horizontal = Dim.xl).navigationBarsPadding().padding(top = Dim.l, bottom = Dim.xl)) {
                Header(onSettings)
                val top = @Composable {
                    Column {
                        Segments(listOf(LIBRARY to "Library", SETLISTS to "Setlists", LISTEN to "Listen"), section, { section = it; picked = null }, Modifier.padding(vertical = Dim.m))
                        PermissionCard(settings)
                        if (section == LIBRARY) TextInput(query, ::search, "Search songs and tags", Modifier.padding(top = Dim.s), icon = Icons.Search, shape = Shapes.pill)
                    }
                }
                // A phone held wide has no room for this and the songs, so there it scrolls away with them.
                val short = LocalConfiguration.current.screenHeightDp < Dim.medium.value
                if (!short) top()
                if (section == LIBRARY && songs.isNotEmpty()) CountRow(holding, library.songs.size) { }
                if (section == LISTEN) ListenList(tracks, Modifier.weight(1f).padding(top = Dim.m), PaddingValues(end = Dim.m), if (short) top else null, {}) { picked = it; section = LIBRARY }
                val list = rememberLazyListState()
                val drag = rememberReorderableLazyListState(list) { from, to -> holding.move(from.key, to.key) }
                if (section != LISTEN) LazyColumn(Modifier.weight(1f).padding(vertical = Dim.m).scrollBar(list), list) {
                    if (short) item("top") { top() }
                    if (section == SETLISTS) {
                        items(setlists, { it.id }, { 1 }) { s -> PaneRow(null, s.title, setlistLine(s), s.id == shownSetlist, Modifier.clickable(role = Role.Button) { picked = s.id }) }
                    } else {
                        itemsIndexed(holding.songs, { _, s -> s.id }, { _, _ -> 0 }) { i, s ->
                            ReorderableItem(drag, s.id) { HoldSong(holding, s, i, { picked = s.id }) { PaneRow(s, s.title, s.summary(), s.id == shownSong, it, (s.id in holding.chosen).takeIf { holding.choosing }) } }
                        }
                    }
                    if (section == LIBRARY && songs.isEmpty()) item { NoSongs(query) }
                    if (section == SETLISTS && setlists.isEmpty()) item { NoSetlists() }
                }
                // In the Listen section the big player is beside the list.
                val mini: @Composable (Modifier) -> Unit = { m -> now?.let { n -> nowSong?.let { MiniPlayer(n, it, { section = LISTEN; picked = null }, m.clip(Shapes.card)) } } }
                if (section != LISTEN && !short) mini(Modifier.padding(bottom = Dim.m))
                if (section == LISTEN) Unit
                else if (section == SETLISTS) MainButton("New setlist", onNewSetlist, Modifier.fillMaxWidth(), Icons.Add)
                else if (holding.choosing) exportButton(Modifier)
                // A phone held wide has no height to spare, so the slim player shares the line of the plus.
                else if (short && now != null) Row(horizontalArrangement = Arrangement.spacedBy(Dim.s), verticalAlignment = Alignment.CenterVertically) {
                    mini(Modifier.weight(1f))
                    MenuHost(sources) { AddSong(it) }
                }
                else MenuHost(sources, Modifier.align(Alignment.End)) { AddSong(it) }
            }
            VerticalLine()
            Box(Modifier.weight(1f).fillMaxHeight()) { if (section == LISTEN) PlayerScreen(library.songs, null, onNotes) else detail(shownSong, shownSetlist) }
        }
    } else {
        // The phone may have been turned while another section was open beside the list.
        LaunchedEffect(Unit) { sections.scrollToPage(section); snapshotFlow { sections.settledPage }.collect { section = it } }
        val open = sections.currentPage
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Box(Modifier.weight(1f)) {
                Column(Modifier.fillMaxSize().padding(top = Dim.s)) {
                    Box(Modifier.padding(horizontal = Dim.gutter)) { Header(onSettings) }
                    Staff(Modifier.fillMaxWidth().height(Dim.staffHead))
                    HorizontalPager(sections, Modifier.weight(1f), beyondViewportPageCount = 1) { at ->
                        Column(Modifier.fillMaxSize()) {
                            if (at == SETLISTS) SetlistList(setlists, onSetlist)
                            else if (at == LISTEN) ListenList(tracks, Modifier.fillMaxSize(), PaddingValues(Dim.gutter, Dim.xs, Dim.gutter, Dim.xl), null, onPlayer, onSong)
                            else SongGrid(holding, library.songs.size, query, ::search, sort, { sort = it }, settings, onSong)
                        }
                    }
                }
                val fab = Modifier.align(Alignment.BottomEnd).padding(Dim.gutter)
                if (open == SETLISTS) Fab("New setlist", fab, onNewSetlist)
                else if (open == LIBRARY && !holding.choosing) MenuHost(sources, fab) { AddSong(it) }
            }
            if (!holding.choosing) now?.let { n -> nowSong?.let { MiniPlayer(n, it, onPlayer) } }
            if (holding.choosing) Box(Modifier.background(Ui.c.background).navigationBarsPadding()) { BottomBar { exportButton(Modifier) } }
            else Row(Modifier.fillMaxWidth().background(Ui.c.card.copy(alpha = .6f)).overline().navigationBarsPadding().height(Dim.navBar)) {
                NavItem("Library", Icons.Library, open == LIBRARY, Modifier.weight(1f)) { show(LIBRARY) }
                NavItem("Setlists", Icons.Setlists, open == SETLISTS, Modifier.weight(1f)) { show(SETLISTS) }
                NavItem("Listen", Icons.Note, open == LISTEN, Modifier.weight(1f)) { show(LISTEN) }
            }
        }
    }

}

@Composable
private fun Header(onSettings: () -> Unit) = Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
    Text(stringResource(R.string.app_name), Modifier.weight(1f).semantics { heading() }, color = Ui.c.text, style = Type.app, maxLines = 1, overflow = TextOverflow.Ellipsis)
    IconBtn(Icons.Settings, "Settings", onSettings, flushEnd)
}

/** The songs on screen while a finger moves them. Every card sways until the finger lifts. */
private class Holding(private val library: Library) {
    var songs by mutableStateOf(emptyList<Song>())
    var movable by mutableStateOf(false)
    var held by mutableStateOf<String?>(null)
    val sway = Animatable(0f)
    /** Songs are being selected for export. A tap then selects instead of opening. */
    var choosing by mutableStateOf(false)
    var chosen by mutableStateOf(emptySet<String>())
    private var moved = false

    fun choose(id: String) { choosing = true; chosen = chosen + id }
    fun toggle(id: String) { chosen = if (id in chosen) chosen - id else chosen + id }
    fun done() { choosing = false; chosen = emptySet() }

    fun start(id: String) { held = id; moved = false }
    fun move(from: Any, to: Any) {
        songs = songs.moved(songs.indexOfFirst { it.id == from }, songs.indexOfFirst { it.id == to })
        moved = true
    }
    /** A song that never left its place was held to select it. */
    fun drop() { val id = held; held = null; if (moved) save() else if (id != null) choose(id) }
    fun step(at: Int, by: Int) { songs = songs.moved(at, at + by); save() }
    private fun save() = library.reorder(songs.map { it.id })
}

@Composable
private fun rememberHolding(songs: List<Song>, movable: Boolean): Holding {
    val library = LocalApp.current.library
    // One object for as long as the screen lives: a finger that is down keeps the one it started with.
    val h = remember { Holding(library).also { it.songs = songs } }
    LaunchedEffect(songs) { h.songs = songs }
    SideEffect { h.movable = movable }
    val swaying = h.held != null && !LocalStillMotion.current
    LaunchedEffect(swaying) {
        val swing = tween<Float>(Motion.SWAY, easing = LinearEasing)
        if (swaying) while (true) { h.sway.animateTo(1f, swing); h.sway.animateTo(-1f, swing) } else h.sway.animateTo(0f, swing)
    }
    return h
}

/** Holding a song makes it a little smaller. Drag it to another place, or let go to select it. In the other orders holding only selects. */
@Composable
private fun ReorderableCollectionItemScope.HoldSong(h: Holding, song: Song, at: Int, onOpen: () -> Unit, card: @Composable (Modifier) -> Unit) {
    // Dragging needs eyes and a steady finger, so TalkBack offers the same as actions.
    val moves = listOfNotNull(
        CustomAccessibilityAction("Move earlier") { h.step(at, -1); true }.takeIf { h.movable && at > 0 },
        CustomAccessibilityAction("Move later") { h.step(at, 1); true }.takeIf { h.movable && at < h.songs.lastIndex },
    )
    val press by animateFloatAsState(if (h.held == song.id) 1f else 0f, tween(Motion.QUICK))
    val touch = LocalHapticFeedback.current
    // The finger that lifts after holding also counts as a tap, which must not open the song.
    val tap = if (h.choosing) Modifier.toggleable(song.id in h.chosen, role = Role.Checkbox) { if (h.held == null) h.toggle(song.id) }
    else if (h.movable) Modifier.clickable(role = Role.Button) { if (h.held == null) onOpen() }.semantics { onLongClick("Select") { h.choose(song.id); true } }
    else Modifier.combinedClickable(role = Role.Button, onLongClickLabel = "Select", onLongClick = { h.choose(song.id) }, onClick = onOpen)
    val drag = if (h.movable) Modifier.longPressDraggableHandle(
        onDragStarted = { touch.performHapticFeedback(HapticFeedbackType.LongPress); h.start(song.id) }, onDragStopped = { h.drop() },
    ) else Modifier
    card(Modifier.graphicsLayer {
        val small = 1 - 2 * Dim.shrink.toPx() * press / size.width
        scaleX = small; scaleY = small
        translationX = h.sway.value * Dim.sway.toPx() * (1 - press) * if (at % 2 == 0) 1 else -1
    }.clip(Shapes.page).then(drag).then(tap).semantics { customActions = moves })
}

@Composable
private fun SongGrid(holding: Holding, total: Int, query: String, onQuery: (String) -> Unit, sort: Sort, onSort: (Sort) -> Unit, settings: Settings, onSong: (String) -> Unit) {
    val app = LocalApp.current
    val songs = holding.songs
    val state = rememberLazyGridState(settings.scrollItem, settings.scrollOffset)
    val drag = rememberReorderableLazyGridState(state) { from, to -> holding.move(from.key, to.key) }
    // Remembers the place even after the app was closed.
    val save = { app.settings.update { it.copy(scrollItem = state.firstVisibleItemIndex, scrollOffset = state.firstVisibleItemScrollOffset) } }
    LifecycleStartEffect(Unit) { onStopOrDispose { save() } }
    val columns = if (LocalConfiguration.current.screenWidthDp >= Dim.medium.value) 3 else 2
    if (total > 0) {
        Column(Modifier.padding(horizontal = Dim.gutter).padding(top = Dim.xs), Arrangement.spacedBy(Dim.m)) {
            TextInput(query, onQuery, "Search songs and tags", icon = Icons.Search, shape = Shapes.pill)
            PermissionCard(settings)
        }
        CountRow(holding, total, Modifier.padding(horizontal = Dim.gutter)) {
            MenuHost(Sort.entries.map { s -> MenuItem(s.label) { onSort(s) } }) { open ->
                Row(Modifier.heightIn(min = Dim.touch).clip(Shapes.row).clickable(onClickLabel = "Change the order", role = Role.Button, onClick = open).padding(horizontal = Dim.xs), Arrangement.spacedBy(Dim.xs), Alignment.CenterVertically) {
                    Text(sort.label, color = Ui.c.text, style = Type.small)
                    Icon(Icons.Down, null, Modifier.size(Dim.dot), Ui.c.text)
                }
            }
        }
    }
    LazyVerticalGrid(
        GridCells.Fixed(columns),
        // A tap beside the songs ends selecting, as it does with pages.
        Modifier.fillMaxSize().scrollBar(state).pointerInput(holding.choosing) { if (holding.choosing) detectTapGestures { holding.done() } }, state, PaddingValues(Dim.gutter, Dim.xs, Dim.gutter, Dim.huge * 2),
        horizontalArrangement = Arrangement.spacedBy(Dim.m), verticalArrangement = Arrangement.spacedBy(Dim.gutter),
    ) {
        if (songs.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { NoSongs(query) }
        itemsIndexed(songs, { _, s -> s.id }, contentType = { _, _ -> 0 }) { i, song ->
            ReorderableItem(drag, song.id) {
                HoldSong(holding, song, i, { onSong(song.id) }) { hold ->
                    Column(hold.fillMaxWidth().padding(bottom = Dim.xs)) {
                        Box {
                            Cover(song, Modifier.fillMaxWidth().height(Dim.songCard))
                            if (holding.choosing) {
                                val on = song.id in holding.chosen
                                if (on) Box(Modifier.matchParentSize().border(Dim.tab, Ui.c.accent, Shapes.cover))
                                Box(Modifier.align(Alignment.TopEnd).padding(Dim.s)) { TickMark(on) }
                            }
                        }
                        Spacer(Modifier.height(Dim.s))
                        Text(song.title, color = Ui.c.text, style = Type.song, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(song.summary(), color = Ui.c.muted, style = Type.small)
                    }
                }
            }
        }
    }
}

/** How many songs there are, with [order] beside it. While songs are being selected: how many are, and the ways out. */
@Composable
private fun CountRow(h: Holding, total: Int, modifier: Modifier = Modifier, order: @Composable () -> Unit) =
    Row(modifier.fillMaxWidth().heightIn(min = Dim.touch), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(
            if (h.choosing) "${h.chosen.size} selected" else if (h.songs.size == total) count(total, "song") else "${h.songs.size} of ${count(total, "song")}",
            Modifier.weight(1f), color = if (h.choosing) Ui.c.text else Ui.c.muted, style = Type.small,
        )
        if (h.choosing) {
            if (h.songs.any { it.id !in h.chosen }) TextButton({ h.chosen = h.chosen + h.songs.map { it.id } }) { Text("Select all", color = Ui.c.accent, style = Type.tab) }
            TextButton({ h.done() }) { Text("Done", color = Ui.c.accent, style = Type.tab) }
        } else {
            if (h.songs.isNotEmpty()) TextButton({ h.choosing = true }) { Text("Select", color = Ui.c.accent, style = Type.small) }
            order()
        }
    }

@Composable
private fun NoSongs(query: String) =
    if (query.isBlank()) EmptyNote("Add your first song", "Tap the plus to scan a page, or to name a song and then add photos, a PDF or lyrics. Everything is copied into your library folder.")
    else EmptyNote("Nothing found", "No title or tag contains “$query”.")

@Composable
private fun NoSetlists() = EmptyNote("No setlists yet", "A setlist is the running order for one concert. It turns from song to song without leaving the notes.")

@Composable
private fun SetlistList(setlists: List<Setlist>, onSetlist: (String) -> Unit) {
    val list = rememberLazyListState()
    LazyColumn(Modifier.fillMaxSize().scrollBar(list), list, PaddingValues(Dim.gutter, Dim.m, Dim.gutter, Dim.huge * 2)) {
        if (setlists.isEmpty()) item { NoSetlists() }
        items(setlists, { it.id }, { 0 }) { s ->
            Row(
                Modifier.padding(bottom = Dim.m).fillMaxWidth().clip(Shapes.card).background(Ui.c.card).clickable(role = Role.Button) { onSetlist(s.id) }.padding(Dim.l),
                Arrangement.spacedBy(Dim.l), Alignment.CenterVertically,
            ) {
                Medal(Icons.Setlists)
                Column(Modifier.weight(1f)) {
                    Text(s.title, color = Ui.c.text, style = Type.song, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(setlistLine(s), color = Ui.c.muted, style = Type.small)
                }
            }
        }
    }
}

private fun setlistLine(s: Setlist) = listOfNotNull(setlistDate(s.data.date), count(s.data.songs.size, "song")).joinToString(", ")

@Composable
private fun PaneRow(song: Song?, title: String, detail: String, on: Boolean, touch: Modifier, ticked: Boolean? = null) = Row(
    Modifier.fillMaxWidth().clip(Shapes.cover).background(if (on) Ui.c.card else Color.Transparent).semantics { selected = on }.then(touch).padding(Dim.s),
    Arrangement.spacedBy(Dim.m), Alignment.CenterVertically,
) {
    if (song != null) Cover(song, Modifier.size(Dim.coverWide, Dim.coverTall), Shapes.coverSmall) else Medal(Icons.Setlists)
    Column(Modifier.weight(1f)) {
        Text(title, color = Ui.c.text, style = Type.song, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(detail, color = Ui.c.muted, style = Type.small, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    if (ticked != null) Box(Modifier.padding(end = Dim.s)) { TickMark(ticked) }  // clear of the scroll bar
}

/** One thing the phone does not allow yet, with the way to fix it. */
@Composable
private fun PermissionCard(settings: Settings) {
    val needs = rememberNeeds()
    val need = needs.missing.firstOrNull { it != Need.Quiet || settings.quiet } ?: return
    Row(
        Modifier.fillMaxWidth().background(Ui.c.alert, Shapes.card).border(Dim.hair, Ui.c.alertEdge, Shapes.card).padding(start = Dim.l, end = Dim.s, top = Dim.s, bottom = Dim.s),
        Arrangement.spacedBy(Dim.m), Alignment.CenterVertically,
    ) {
        Icon(need.icon, null, Modifier.size(Dim.icon), Ui.c.accent)
        Column(Modifier.weight(1f)) {
            Text(need.missing, color = Ui.c.text, style = Type.segment)
            Text(need.risk, color = Ui.c.text.copy(alpha = .8f), style = Type.small)
        }
        MainButton("Fix", { needs.ask(need) }, small = true)
    }
}

@Composable
private fun AddSong(onClick: () -> Unit) = Box(
    Modifier.shadow(Dim.s, CircleShape).size(Dim.button).background(Ui.c.accent, CircleShape).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = "Add a song" },
    Alignment.Center,
) { Icon(Icons.Add, null, Modifier.size(Dim.icon), Ui.c.onAccent) }

@Composable
private fun Fab(text: String, modifier: Modifier, onClick: () -> Unit) = Row(
    modifier.shadow(Dim.s, Shapes.pill).clip(Shapes.pill).background(Ui.c.accent).clickable(role = Role.Button, onClick = onClick)
        .heightIn(min = Dim.button).padding(horizontal = Dim.gutter),
    Arrangement.spacedBy(Dim.s), Alignment.CenterVertically,
) {
    Icon(Icons.Add, null, Modifier.size(Dim.iconSmall), Ui.c.onAccent)
    Text(text, color = Ui.c.onAccent, style = Type.tab)
}

@Composable
private fun NavItem(label: String, icon: ImageVector, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.fillMaxHeight().selectable(on, role = Role.Tab, onClick = onClick), Arrangement.spacedBy(Dim.xs, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        Box(Modifier.size(Dim.huge + Dim.l, Dim.xxl).background(if (on) Ui.c.accent else Color.Transparent, Shapes.pill), Alignment.Center) {
            Icon(icon, null, Modifier.size(Dim.icon), if (on) Ui.c.onAccent else Ui.c.muted)
        }
        Text(label, color = if (on) Ui.c.text else Ui.c.muted, style = Type.segment)
    }
}
