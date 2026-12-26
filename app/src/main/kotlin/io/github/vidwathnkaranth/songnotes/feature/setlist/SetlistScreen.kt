package io.github.vidwathnkaranth.songnotes.feature.setlist

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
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
import io.github.vidwathnkaranth.songnotes.core.design.count
import io.github.vidwathnkaranth.songnotes.core.design.setlistDate
import io.github.vidwathnkaranth.songnotes.core.design.summary
import io.github.vidwathnkaranth.songnotes.core.design.underline
import io.github.vidwathnkaranth.songnotes.core.model.Setlist
import io.github.vidwathnkaranth.songnotes.core.model.Song
import io.github.vidwathnkaranth.songnotes.core.settings.Settings
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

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
    onSong: (String) -> Unit, onAdd: () -> Unit, onDeleted: () -> Unit, onCopied: (String) -> Unit,
) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val settings = app.settings.state.collectAsStateWithLifecycle().value ?: Settings()
    var renaming by rememberSaveable { mutableStateOf(false) }
    var dating by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val byId = remember(songs) { songs.associateBy { it.id } }

    var order by remember(setlist.data.songs) { mutableStateOf(places(setlist.data.songs)) }
    fun save(next: List<Place>) { order = next; app.library.updateSetlist(setlist.id) { it.copy(songs = next.map { p -> p.songId }) } }
    fun move(from: Int, to: Int) { if (from in order.indices && to in order.indices) order = order.toMutableList().apply { add(to, removeAt(from)) } }

    val list = rememberLazyListState()
    val drag = rememberReorderableLazyListState(list) { from, to -> move(order.indexOfFirst { it.key == from.key }, order.indexOfFirst { it.key == to.key }) }
    val menu = listOf(
        MenuItem("Rename") { renaming = true },
        MenuItem(if (setlist.data.date == null) "Set a date" else "Change the date") { dating = true },
        MenuItem("Duplicate") {
            scope.launch { app.library.createSetlist("${setlist.title} copy", null, setlist.data.songs)?.let(onCopied) }
        },
        MenuItem("Delete setlist") { deleting = true },
    )
    val playable = order.any { byId[it.songId]?.pages?.isNotEmpty() == true }

    Column(Modifier.fillMaxSize().then(if (wide) Modifier else Modifier.statusBarsPadding()).navigationBarsPadding()) {
        LazyColumn(Modifier.weight(1f), list, PaddingValues(if (wide) Dim.xxl else Dim.gutter, Dim.s)) {
            item(contentType = "head") {
                Column(Modifier.padding(bottom = Dim.l)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        if (onBack != null) IconBtn(Icons.Back, "Back to setlists", onBack, flushStart) else Text("")
                        MenuHost(menu) { IconBtn(Icons.More, "More options", it, flushEnd) }
                    }
                    ScreenTitle(setlist.title)
                    Text(listOfNotNull(setlistDate(setlist.data.date), count(order.size, "song")).joinToString(", "), color = Ui.c.muted, style = Type.body)
                }
            }
            if (order.isEmpty()) item { EmptyNote("No songs yet", "Add songs from your library, then drag them into concert order.") }
            itemsIndexed(order, { _, p -> p.key }, { _, _ -> "song" }) { i, place ->
                val song = byId[place.songId]
                ReorderableItem(drag, place.key) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = Dim.row).underline().longPressDraggableHandle(onDragStopped = { save(order) })
                            .clickable(enabled = song != null, onClickLabel = "Open song", role = Role.Button) { onSong(place.songId) },
                        Arrangement.spacedBy(Dim.dot), Alignment.CenterVertically,
                    ) {
                        Text("${i + 1}", Modifier.widthIn(min = Dim.xl), color = Ui.c.accent, style = Type.number, textAlign = TextAlign.End)
                        Column(Modifier.weight(1f)) {
                            Text(song?.title ?: "Missing song", color = if (song != null) Ui.c.text else Ui.c.muted, style = Type.song, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (song != null) count(song.pages.size, "page") else "Not in the library. It will be skipped.", color = Ui.c.muted, style = Type.small)
                        }
                        MenuHost(
                            listOfNotNull(
                                MenuItem("Move earlier") { move(i, i - 1); save(order) }.takeIf { i > 0 },
                                MenuItem("Move later") { move(i, i + 1); save(order) }.takeIf { i < order.lastIndex },
                                MenuItem("Take out of setlist") { save(order - place) },
                            ),
                        ) { open -> IconBtn(Icons.Handle, "Move or take out ${song?.title ?: "missing song"}", open, Modifier.draggableHandle(onDragStopped = { save(order) }), tint = Ui.c.muted) }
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

    if (renaming) {
        var text by rememberSaveable { mutableStateOf(setlist.title) }
        Ask("Rename setlist", "", "Save", { renaming = false; app.library.updateSetlist(setlist.id) { it.copy(title = text.trim()) } }, { renaming = false },
            canConfirm = text.isNotBlank(), body = { TextInput(text, { text = it }, "Name", fill = Ui.c.background, focus = true) })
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

/** Tick songs from the library. They are added in the order they were ticked. */
@Composable
fun PickSongsScreen(setlist: Setlist, songs: List<Song>, onClose: () -> Unit) {
    val app = LocalApp.current
    var query by rememberSaveable { mutableStateOf("") }
    var ticked by rememberSaveable { mutableStateOf(listOf<String>()) }
    val shown = remember(songs, query) {
        val q = query.trim().lowercase()
        songs.filter { s -> q.isEmpty() || q in s.title.lowercase() || s.data.tags.any { q in it.lowercase() } }.sortedBy { it.title.lowercase() }
    }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.padding(horizontal = Dim.gutter), Arrangement.spacedBy(Dim.m)) {
            IconBtn(Icons.Back, "Cancel", onClose, flushStart)
            ScreenTitle("Add to ${setlist.title}")
            TextInput(query, { query = it }, "Search songs and tags", icon = Icons.Search)
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(Dim.gutter, Dim.s)) {
            if (songs.isEmpty()) item { EmptyNote("Your library is empty", "Add a song to the library first.") }
            items(shown, { it.id }, { 0 }) { song ->
                val place = ticked.indexOf(song.id)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = Dim.row).toggleable(place >= 0, role = Role.Checkbox) { ticked = if (it) ticked + song.id else ticked - song.id }.underline(),
                    Arrangement.spacedBy(Dim.dot), Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(song.title, color = Ui.c.text, style = Type.song, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(song.summary() + if (song.id in setlist.data.songs) ", already in this setlist" else "", color = Ui.c.muted, style = Type.small)
                    }
                    if (place >= 0) {
                        Text("${place + 1}", color = Ui.c.accent, style = Type.number)
                        Icon(Icons.Check, null, Modifier.size(Dim.icon), Ui.c.accent)
                    }
                }
            }
        }
        BottomBar {
            MainButton(if (ticked.isEmpty()) "Add songs" else "Add ${count(ticked.size, "song")}", {
                app.library.updateSetlist(setlist.id) { it.copy(songs = it.songs + ticked) }
                onClose()
            }, Modifier.fillMaxWidth(), enabled = ticked.isNotEmpty())
        }
    }
}
