package io.github.vidwathnkaranth.songnotes.feature.setlist

import io.github.vidwathnkaranth.songnotes.feature.library.arrange
import io.github.vidwathnkaranth.songnotes.core.settings.Sort
import io.github.vidwathnkaranth.songnotes.core.model.shownWith
import io.github.vidwathnkaranth.songnotes.core.model.SetlistFile
import io.github.vidwathnkaranth.songnotes.core.design.Tail
import io.github.vidwathnkaranth.songnotes.core.design.Staff
import io.github.vidwathnkaranth.songnotes.core.design.Shapes
import io.github.vidwathnkaranth.songnotes.core.design.Section
import io.github.vidwathnkaranth.songnotes.core.design.NoteNumber
import io.github.vidwathnkaranth.songnotes.core.design.Note
import io.github.vidwathnkaranth.songnotes.core.design.Cover
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.vidwathnkaranth.songnotes.LocalApp
import io.github.vidwathnkaranth.songnotes.core.design.Ask
import io.github.vidwathnkaranth.songnotes.core.design.BottomBar
import io.github.vidwathnkaranth.songnotes.core.design.Dim
import io.github.vidwathnkaranth.songnotes.core.design.flushEnd
import io.github.vidwathnkaranth.songnotes.core.design.flushStart
import io.github.vidwathnkaranth.songnotes.core.design.EmptyNote
import io.github.vidwathnkaranth.songnotes.core.design.IconBtn
import io.github.vidwathnkaranth.songnotes.core.design.Icons
import io.github.vidwathnkaranth.songnotes.core.design.LineButton
import io.github.vidwathnkaranth.songnotes.core.design.MainButton
import io.github.vidwathnkaranth.songnotes.core.design.MenuHost
import io.github.vidwathnkaranth.songnotes.core.design.MenuItem
import io.github.vidwathnkaranth.songnotes.core.design.ScreenTitle
import io.github.vidwathnkaranth.songnotes.core.design.TextInput
import io.github.vidwathnkaranth.songnotes.core.design.Type
import io.github.vidwathnkaranth.songnotes.core.design.Ui
import io.github.vidwathnkaranth.songnotes.core.design.scrollBar
import io.github.vidwathnkaranth.songnotes.core.design.count
import io.github.vidwathnkaranth.songnotes.core.design.setlistDate
import io.github.vidwathnkaranth.songnotes.core.design.summary
import io.github.vidwathnkaranth.songnotes.core.model.Setlist
import io.github.vidwathnkaranth.songnotes.core.model.Song
import io.github.vidwathnkaranth.songnotes.core.settings.Settings
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private val SetlistTune = listOf(Note(.35f, 1, Tail.Beam), Note(.52f, -1), Note(.72f, 0))

/** One place in the running order. The same song may appear twice, so the place needs its own key. */
private data class Place(val key: String, val songId: String)

private fun places(ids: List<String>): List<Place> {
    val seen = mutableMapOf<String, Int>()
    return ids.map { id -> Place("$id#${seen.merge(id, 1, Int::plus)}", id) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetlistScreen(
    setlist: Setlist, songs: List<Song>, wide: Boolean, onBack: (() -> Unit)?, onStart: () -> Unit,
    onSong: (Int) -> Unit, onAdd: () -> Unit, onDeleted: () -> Unit, onCopied: (String) -> Unit,
) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val settings = app.settings.state.collectAsStateWithLifecycle().value ?: Settings()
    var renaming by rememberSaveable { mutableStateOf(false) }
    var dating by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var choosing by rememberSaveable { mutableStateOf<String?>(null) }
    val byId = remember(songs) { songs.associateBy { it.id } }

    var order by remember(setlist.data.songs) { mutableStateOf(places(setlist.data.songs)) }
    fun save(next: List<Place>) { order = next; app.library.updateSetlist(setlist.id) { it.withSongs(next.map { p -> p.songId }) } }
    fun move(from: Int, to: Int) { if (from in order.indices && to in order.indices) order = order.toMutableList().apply { add(to, removeAt(from)) } }

    val list = rememberLazyListState()
    val drag = rememberReorderableLazyListState(list) { from, to -> move(order.indexOfFirst { it.key == from.key }, order.indexOfFirst { it.key == to.key }) }
    val menu = listOf(
        MenuItem("Rename") { renaming = true },
        MenuItem(if (setlist.data.date == null) "Set a date" else "Change the date") { dating = true },
        MenuItem("Duplicate") {
            scope.launch { app.library.createSetlist("${setlist.title} copy", setlist.data.songs, setlist.data.shows)?.let(onCopied) }
        },
        MenuItem("Delete setlist") { deleting = true },
    )
    val playable = order.any { byId[it.songId]?.shownWith(setlist.data.shows[it.songId])?.pages?.isNotEmpty() == true }

    Column(Modifier.fillMaxSize().then(if (wide) Modifier else Modifier.statusBarsPadding()).navigationBarsPadding()) {
        LazyColumn(Modifier.weight(1f).scrollBar(list), list, PaddingValues(if (wide) Dim.xxl else Dim.gutter, Dim.s)) {
            item(contentType = "head") {
                Box(Modifier.padding(bottom = Dim.l)) {
                    Staff(Modifier.align(Alignment.TopEnd).offset(x = if (wide) Dim.xxl else Dim.gutter).padding(top = Dim.m).size(Dim.pageCardWide + Dim.xl, Dim.staffHead), SetlistTune, clefAt = null)
                    Column {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                            if (onBack != null) IconBtn(Icons.Back, "Back to setlists", onBack, flushStart) else Text("")
                            MenuHost(menu) { IconBtn(Icons.More, "More options", it, flushEnd) }
                        }
                        ScreenTitle(setlist.title)
                        Text(listOfNotNull(setlistDate(setlist.data.date), count(order.size, "song")).joinToString(", "), color = Ui.c.muted, style = Type.body)
                    }
                }
            }
            if (order.isEmpty()) item { EmptyNote("No songs yet", "Add songs from your library, then drag them into concert order.") }
            itemsIndexed(order, { _, p -> p.key }, { _, _ -> "song" }) { i, place ->
                val song = byId[place.songId]
                ReorderableItem(drag, place.key) { lifted ->
                    Row(
                        Modifier.padding(bottom = Dim.m).fillMaxWidth().card(lifted).longPressDraggableHandle(onDragStopped = { save(order) })
                            .clickable(enabled = song != null, onClickLabel = "Open notes", role = Role.Button) { onSong(i) }.padding(start = Dim.l, top = Dim.m, bottom = Dim.s),
                        Arrangement.spacedBy(Dim.m),
                    ) {
                        NoteNumber(i + 1)
                        Column(Modifier.weight(1f)) {
                            Text(song?.title ?: "Missing song", color = if (song != null) Ui.c.text else Ui.c.muted, style = Type.song, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(song?.showing(setlist.data.shows[place.songId]) ?: "Not in the library. It will be skipped.", color = Ui.c.muted, style = Type.small)
                            if (song != null) Box(Modifier.heightIn(min = Dim.touch).clip(Shapes.pill).clickable(role = Role.Button) { choosing = song.id }, Alignment.CenterStart) {
                                Row(Modifier.background(Ui.c.accent.copy(alpha = .15f), Shapes.pill).padding(horizontal = Dim.m, vertical = Dim.xs), Arrangement.spacedBy(Dim.xs), Alignment.CenterVertically) {
                                    Icon(Icons.Check, null, Modifier.size(Dim.l), Ui.c.accent)
                                    Text("What shows", color = Ui.c.accent, style = Type.small)
                                }
                            }
                        }
                        Handle(
                            song?.title ?: "missing song", i, order.size, { from, to -> move(from, to); save(order) }, Modifier.draggableHandle(onDragStopped = { save(order) }), lifted,
                            listOf(MenuItem("Take out of setlist") { save(order - place) }),
                        )
                    }
                }
            }
            item(contentType = "add") {
                LineButton("Add songs", onAdd, Modifier.fillMaxWidth().padding(vertical = Dim.l), leading = { Icon(Icons.Add, null, Modifier.size(Dim.iconSmall), Ui.c.text) })
            }
        }
        BottomBar {
            Column(verticalArrangement = Arrangement.spacedBy(Dim.m)) {
                val on = settings.quiet && app.quiet.allowed
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Dim.s, Alignment.CenterHorizontally), Alignment.CenterVertically) {
                    if (on) Icon(Icons.Moon, null, Modifier.size(Dim.iconSmall), Ui.c.muted)
                    Text(
                        when {
                            on && settings.allowAlarms -> "Calls and sounds stay off. Alarms ring"
                            on -> "Calls, alarms and sounds stay off"
                            else -> "Do Not Disturb is off, so calls and alarms can ring"
                        },
                        color = Ui.c.muted, style = Type.small, textAlign = TextAlign.Center,
                    )
                }
                MainButton("Start concert", onStart, Modifier.fillMaxWidth(), enabled = playable)
            }
        }
    }

    choosing?.let(byId::get)?.let { song -> WhatShows(setlist, song) { choosing = null } }
    if (renaming) {
        var text by rememberSaveable { mutableStateOf(setlist.title) }
        Ask("Rename setlist", "", "Save", { renaming = false; app.library.updateSetlist(setlist.id) { it.copy(title = text.trim()) } }, { renaming = false },
            canConfirm = text.isNotBlank(), body = { TextInput(text, { text = it }, "Name", focus = true) })
    }
    if (deleting) Ask("Delete “${setlist.title}”?", "Its songs stay in the library. The setlist goes to the trash for 30 days.", "Delete",
        { deleting = false; onDeleted(); app.library.deleteSetlist(setlist.id) }, { deleting = false })
    if (dating) {
        val start = setlist.data.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: LocalDate.now()
        val state = rememberDatePickerState(start.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        fun set(date: String?) { dating = false; app.library.updateSetlist(setlist.id) { it.copy(date = date) } }
        DatePickerDialog(
            { dating = false },
            confirmButton = {
                TextButton({ set(state.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString() }) }) { Text("Save", color = Ui.c.accent, style = Type.tab) }
            },
            dismissButton = { TextButton({ set(null) }) { Text("No date", color = Ui.c.text, style = Type.row) } },
        ) { DatePicker(state) }
    }
}

/**
 * Makes a new setlist, or changes the songs of [setlist]: the playing order on top, the library below.
 * Nothing is saved before the button at the bottom.
 */
@Composable
fun PickSongsScreen(setlist: Setlist?, songs: List<Song>, onClose: () -> Unit, onSaved: (String) -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val before = setlist?.data?.songs.orEmpty()
    var name by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var ids by rememberSaveable { mutableStateOf(before) }
    var order by remember { mutableStateOf(places(ids)) }
    var saving by remember { mutableStateOf(false) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    val byId = remember(songs) { songs.associateBy { it.id } }
    // The keys stay with their rows while dragging; ids is the copy that survives turning the screen.
    fun set(next: List<Place>) { order = next; ids = next.map { it.songId } }
    fun move(from: Int, to: Int) { if (from in order.indices && to in order.indices) set(order.toMutableList().apply { add(to, removeAt(from)) }) }
    fun add(id: String) { var n = 1; while (order.any { it.key == "$id#$n" }) n++; set(order + Place("$id#$n", id)) }
    val shown = remember(songs, query) { arrange(songs, query, Sort.Title, emptyMap()) }
    fun leave() { if (ids != before || name.isNotBlank()) leaving = true else onClose() }
    BackHandler { leave() }
    fun save() {
        if (setlist != null) {
            app.library.updateSetlist(setlist.id) { it.withSongs(ids) }
            onSaved(setlist.id)
        } else if (!saving) {
            saving = true
            scope.launch { app.library.createSetlist(name.trim(), ids)?.let(onSaved); saving = false }
        }
    }

    val list = rememberLazyListState()
    val drag = rememberReorderableLazyListState(list) { from, to -> move(order.indexOfFirst { it.key == from.key }, order.indexOfFirst { it.key == to.key }) }
    Box(Modifier.fillMaxSize().safeDrawingPadding(), Alignment.TopCenter) {
        Column(Modifier.widthIn(max = Dim.contentMax).fillMaxSize()) {
            LazyColumn(Modifier.weight(1f), list, PaddingValues(Dim.gutter, Dim.none, Dim.gutter, Dim.l)) {
                item(contentType = "head") {
                    Column(verticalArrangement = Arrangement.spacedBy(Dim.s)) {
                        IconBtn(Icons.Back, "Cancel", ::leave, flushStart)
                        ScreenTitle(setlist?.let { "Songs in ${it.title}" } ?: "New setlist")
                        if (setlist == null) TextInput(name, { name = it }, "Name, for example Temple concert")
                        Row(Modifier.padding(bottom = Dim.s), verticalAlignment = Alignment.Bottom) {
                            Box(Modifier.weight(1f)) { Section("Playing order") }
                            if (order.size > 1) Text("Drag to arrange", color = Ui.c.muted, style = Type.small)
                        }
                        if (order.isEmpty()) Text("Press + beside a song below. The first one you add is played first.", color = Ui.c.muted, style = Type.body)
                    }
                }
                itemsIndexed(order, { _, p -> p.key }, { _, _ -> "place" }) { i, place ->
                    val title = byId[place.songId]?.title ?: "Missing song"
                    ReorderableItem(drag, place.key) { lifted ->
                        Row(
                            Modifier.padding(bottom = Dim.s).fillMaxWidth().card(lifted).longPressDraggableHandle().heightIn(min = Dim.row).padding(start = Dim.m),
                            Arrangement.spacedBy(Dim.xs), Alignment.CenterVertically,
                        ) {
                            NoteNumber(i + 1)
                            Text(title, Modifier.weight(1f).padding(start = Dim.s), color = Ui.c.text, style = Type.song, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            IconBtn(Icons.Close, "Take out $title", { set(order - place) }, tint = Ui.c.muted)
                            Handle(title, i, order.size, ::move, Modifier.draggableHandle(), lifted)
                        }
                    }
                }
                item(contentType = "search") {
                    Column(Modifier.padding(bottom = Dim.s), Arrangement.spacedBy(Dim.m)) {
                        Section("Add from your library")
                        TextInput(query, { query = it }, "Search songs and tags", icon = Icons.Search, shape = Shapes.pill)
                    }
                }
                if (songs.isEmpty()) item { EmptyNote("Your library is empty", "Add a song to the library first.") }
                items(shown, { it.id }, { "song" }) { song ->
                    Row(
                        Modifier.fillMaxWidth().clip(Shapes.cover).clickable(onClickLabel = "Add to the setlist", role = Role.Button) { add(song.id) }.padding(vertical = Dim.s),
                        Arrangement.spacedBy(Dim.m), Alignment.CenterVertically,
                    ) {
                        Cover(song, Modifier.size(Dim.coverWide, Dim.coverTall), Shapes.coverSmall)
                        Column(Modifier.weight(1f)) {
                            Text(song.title, color = Ui.c.text, style = Type.song, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (song.id in ids) "In the playing order" else song.shownWith(null).summary(), color = Ui.c.muted, style = Type.small, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Box(Modifier.size(Dim.xxl + Dim.xs).border(Dim.stroke, Ui.c.accent, CircleShape), Alignment.Center) { Icon(Icons.Add, null, Modifier.size(Dim.iconSmall), Ui.c.accent) }
                    }
                }
            }
            BottomBar {
                MainButton(
                    (if (setlist == null) "Save setlist" else "Save") + if (ids.isEmpty()) "" else ", ${count(ids.size, "song")}", ::save,
                    Modifier.fillMaxWidth(), enabled = if (setlist == null) name.isNotBlank() && !saving else ids != before,
                )
            }
        }
    }
    if (leaving) Ask("Leave without saving?", if (setlist == null) "This setlist is not saved yet." else "Your changes are not saved yet.", "Leave", { leaving = false; onClose() }, { leaving = false }, dismiss = "Stay")
}

/** What a setlist shows of a song goes when the song is taken out. */
private fun SetlistFile.withSongs(ids: List<String>) = copy(songs = ids, shows = shows.filterKeys { it in ids })

/** A row that stands out while it is being dragged. */
@Composable
private fun Modifier.card(lifted: Boolean) = clip(Shapes.card).background(if (lifted) Ui.c.line else Ui.c.card)
    .border(if (lifted) Dim.stroke else Dim.hair, if (lifted) Ui.c.accent else Ui.c.line, Shapes.card)

/** Drag it at once, without holding first. A tap opens the same moves as a list. */
@Composable
private fun Handle(title: String, index: Int, count: Int, onMove: (Int, Int) -> Unit, drag: Modifier, lifted: Boolean, more: List<MenuItem> = emptyList()) = MenuHost(
    listOfNotNull(
        MenuItem("Move earlier") { onMove(index, index - 1) }.takeIf { index > 0 },
        MenuItem("Move later") { onMove(index, index + 1) }.takeIf { index < count - 1 },
    ) + more,
) { open -> IconBtn(Icons.Handle, "Move $title", open, drag, tint = if (lifted) Ui.c.accent else Ui.c.text) }
