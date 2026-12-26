package io.github.vidwathnkaranth.songnotes.feature.library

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
import androidx.compose.foundation.lazy.grid.items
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
import io.github.vidwathnkaranth.songnotes.feature.song.rememberExport
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
            Sort.Title -> byTitle
            Sort.Added -> compareByDescending<Song> { it.data.added }.then(byTitle)
            Sort.Opened -> compareByDescending<Song> { maxOf(opened[it.id] ?: 0, it.data.added) }.then(byTitle)
        },
    )
}

/**
 * Library and Setlists. On a wide tablet the list stays on the left and [detail] fills the right side;
 * otherwise [onSong] and [onSetlist] open their own screens.
 */
@Composable
fun HomeScreen(
    library: LibraryState.Ready, onSong: (String) -> Unit, onSetlist: (String) -> Unit, onSettings: () -> Unit,
    onImport: (List<Incoming>) -> Unit, onNewSong: () -> Unit, onImportSong: (Uri) -> Unit, onNewSetlist: () -> Unit, made: MutableState<String?>, detail: @Composable (song: String?, setlist: String?) -> Unit,
) {
    val app = LocalApp.current
    val settings = app.settings.state.collectAsStateWithLifecycle().value ?: return
    var onSetlists by rememberSaveable { mutableStateOf(false) }
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf(settings.query) }
    val expanded = LocalConfiguration.current.screenWidthDp >= Dim.expanded.value
    val songs = remember(library.songs, query, settings.sort, settings.opened) { arrange(library.songs, query, settings.sort, settings.opened) }
    val setlists = remember(library.setlists) { library.setlists.sortedWith(compareBy(nullsLast()) { it.data.date }) }
    // A setlist that was just made is the one to look at.
    LaunchedEffect(made.value) { made.value?.let { onSetlists = true; picked = it; made.value = null } }
    fun search(text: String) { query = text; app.settings.update { it.copy(query = text) } }
    val pickSong = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) onImportSong(uri) }
    val export = rememberExport()
    val sources = pageSources(onImport).filter { it.label == SCAN_PAGE } + MenuItem("Add song", onClick = onNewSong) + MenuItem("Import song") { pickSong.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) }

    if (expanded) {
        val shownSong = if (onSetlists) null else picked?.takeIf { library.song(it) != null } ?: songs.firstOrNull()?.id
        val shownSetlist = if (onSetlists) picked?.takeIf { library.setlist(it) != null } ?: setlists.firstOrNull()?.id else null
        Row(Modifier.fillMaxSize().statusBarsPadding()) {
            Column(Modifier.width(Dim.listPane).fillMaxHeight().padding(horizontal = Dim.xl).navigationBarsPadding().padding(top = Dim.l, bottom = Dim.xl)) {
                Header(onSettings)
                Segments(listOf(false to "Library", true to "Setlists"), onSetlists, { onSetlists = it; picked = null }, Modifier.padding(vertical = Dim.m))
                PermissionCard(settings)
                if (!onSetlists) TextInput(query, ::search, "Search songs and tags", Modifier.padding(top = Dim.s), icon = Icons.Search, shape = Shapes.pill)
                LazyColumn(Modifier.weight(1f).padding(vertical = Dim.m)) {
                    if (onSetlists) {
                        items(setlists, { it.id }, { 1 }) { s -> PaneRow(null, s.title, setlistLine(s), s.id == shownSetlist) { picked = s.id } }
                    } else {
                        items(songs, { it.id }, { 0 }) { s -> MenuHost(songMenu(s, export)) { hold -> PaneRow(s, s.title, s.summary(), s.id == shownSong, hold) { picked = s.id } } }
                    }
                    if (!onSetlists && songs.isEmpty()) item { NoSongs(query) }
                    if (onSetlists && setlists.isEmpty()) item { NoSetlists() }
                }
                if (onSetlists) MainButton("New setlist", onNewSetlist, Modifier.fillMaxWidth(), Icons.Add)
                else MenuHost(sources, Modifier.align(Alignment.End)) { AddSong(it) }
            }
            VerticalLine()
            Box(Modifier.weight(1f).fillMaxHeight()) { detail(shownSong, shownSetlist) }
        }
    } else {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Box(Modifier.weight(1f)) {
                Column(Modifier.fillMaxSize().padding(top = Dim.s)) {
                    Box(Modifier.padding(horizontal = Dim.gutter)) { Header(onSettings) }
                    Staff(Modifier.fillMaxWidth().height(Dim.staffHead))
                    if (onSetlists) SetlistList(setlists, onSetlist)
                    else SongGrid(songs, library.songs.size, query, ::search, settings, export, onSong)
                }
                val fab = Modifier.align(Alignment.BottomEnd).padding(Dim.gutter)
                if (onSetlists) Fab("New setlist", fab, onNewSetlist)
                else MenuHost(sources, fab) { AddSong(it) }
            }
            Row(Modifier.fillMaxWidth().background(Ui.c.card.copy(alpha = .6f)).overline().navigationBarsPadding().height(Dim.navBar)) {
                NavItem("Library", Icons.Library, !onSetlists, Modifier.weight(1f)) { onSetlists = false }
                NavItem("Setlists", Icons.Setlists, onSetlists, Modifier.weight(1f)) { onSetlists = true }
            }
        }
    }

}

@Composable
private fun Header(onSettings: () -> Unit) = Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
    Text(stringResource(R.string.app_name), Modifier.weight(1f).semantics { heading() }, color = Ui.c.text, style = Type.app, maxLines = 1, overflow = TextOverflow.Ellipsis)
    IconBtn(Icons.Settings, "Settings", onSettings, flushEnd)
}

private fun songMenu(song: Song, export: (Song) -> Unit) = listOf(MenuItem("Export song") { export(song) })

@Composable
private fun SongGrid(songs: List<Song>, total: Int, query: String, onQuery: (String) -> Unit, settings: Settings, export: (Song) -> Unit, onSong: (String) -> Unit) {
    val app = LocalApp.current
    val state = rememberLazyGridState(settings.scrollItem, settings.scrollOffset)
    // Remembers the place even after the app was closed.
    val save = { app.settings.update { it.copy(scrollItem = state.firstVisibleItemIndex, scrollOffset = state.firstVisibleItemScrollOffset) } }
    LifecycleStartEffect(Unit) { onStopOrDispose { save() } }
    val columns = if (LocalConfiguration.current.screenWidthDp >= Dim.medium.value) 3 else 2
    if (total > 0) {
        Column(Modifier.padding(horizontal = Dim.gutter).padding(top = Dim.xs), Arrangement.spacedBy(Dim.m)) {
            TextInput(query, onQuery, "Search songs and tags", icon = Icons.Search, shape = Shapes.pill)
            PermissionCard(settings)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = Dim.gutter), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(if (songs.size == total) count(total, "song") else "${songs.size} of ${count(total, "song")}", color = Ui.c.muted, style = Type.small)
            MenuHost(Sort.entries.map { s -> MenuItem(s.label) { app.settings.update { it.copy(sort = s) } } }) { open ->
                Row(Modifier.heightIn(min = Dim.touch).clip(Shapes.row).clickable(onClickLabel = "Change the order", role = Role.Button, onClick = open).padding(horizontal = Dim.xs), Arrangement.spacedBy(Dim.xs), Alignment.CenterVertically) {
                    Text(settings.sort.label, color = Ui.c.text, style = Type.small)
                    Icon(Icons.Down, null, Modifier.size(Dim.dot), Ui.c.text)
                }
            }
        }
    }
    LazyVerticalGrid(
        GridCells.Fixed(columns), Modifier.fillMaxSize(), state, PaddingValues(Dim.gutter, Dim.xs, Dim.gutter, Dim.huge * 2),
        horizontalArrangement = Arrangement.spacedBy(Dim.m), verticalArrangement = Arrangement.spacedBy(Dim.gutter),
    ) {
        if (songs.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { NoSongs(query) }
        items(songs, { it.id }, contentType = { 0 }) { song ->
            MenuHost(songMenu(song, export)) { hold ->
                Column(
                    Modifier.fillMaxWidth().clip(Shapes.page).combinedClickable(role = Role.Button, onLongClickLabel = "Export song", onLongClick = hold) { onSong(song.id) }.padding(bottom = Dim.xs),
                ) {
                    Cover(song, Modifier.fillMaxWidth().height(Dim.songCard))
                    Spacer(Modifier.height(Dim.s))
                    Text(song.title, color = Ui.c.text, style = Type.song, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(song.summary(), color = Ui.c.muted, style = Type.small)
                }
            }
        }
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
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(Dim.gutter, Dim.m, Dim.gutter, Dim.huge * 2)) {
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
private fun PaneRow(song: Song?, title: String, detail: String, on: Boolean, onHold: (() -> Unit)? = null, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(Shapes.cover).background(if (on) Ui.c.card else Color.Transparent).semantics { selected = on }
        .combinedClickable(onLongClickLabel = "Export song".takeIf { onHold != null }, onLongClick = onHold, onClick = onClick).padding(Dim.s),
    Arrangement.spacedBy(Dim.m), Alignment.CenterVertically,
) {
    if (song != null) Cover(song, Modifier.size(Dim.coverWide, Dim.coverTall), Shapes.coverSmall) else Medal(Icons.Setlists)
    Column {
        Text(title, color = Ui.c.text, style = Type.song, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(detail, color = Ui.c.muted, style = Type.small, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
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
