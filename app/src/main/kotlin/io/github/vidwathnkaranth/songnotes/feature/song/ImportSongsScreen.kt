package io.github.vidwathnkaranth.songnotes.feature.song

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import io.github.vidwathnkaranth.songnotes.LocalApp
import io.github.vidwathnkaranth.songnotes.core.design.BottomBar
import io.github.vidwathnkaranth.songnotes.core.design.Cover
import io.github.vidwathnkaranth.songnotes.core.design.Dim
import io.github.vidwathnkaranth.songnotes.core.design.IconBtn
import io.github.vidwathnkaranth.songnotes.core.design.Icons
import io.github.vidwathnkaranth.songnotes.core.design.LineButton
import io.github.vidwathnkaranth.songnotes.core.design.MainButton
import io.github.vidwathnkaranth.songnotes.core.design.ScreenTitle
import io.github.vidwathnkaranth.songnotes.core.design.Shapes
import io.github.vidwathnkaranth.songnotes.core.design.TextInput
import io.github.vidwathnkaranth.songnotes.core.design.Type
import io.github.vidwathnkaranth.songnotes.core.design.Ui
import io.github.vidwathnkaranth.songnotes.core.design.contents
import io.github.vidwathnkaranth.songnotes.core.design.count
import io.github.vidwathnkaranth.songnotes.core.design.flushStart
import io.github.vidwathnkaranth.songnotes.core.design.summary
import io.github.vidwathnkaranth.songnotes.core.model.Song
import io.github.vidwathnkaranth.songnotes.core.model.freeTitles
import io.github.vidwathnkaranth.songnotes.core.model.isCalled
import io.github.vidwathnkaranth.songnotes.core.settings.Sort
import io.github.vidwathnkaranth.songnotes.core.storage.SentSong
import io.github.vidwathnkaranth.songnotes.feature.library.arrange
import kotlinx.coroutines.launch

private const val NEW = "new"
private const val LEAVE_OUT = "leave out"

/** What the user wants for one song of the file. */
private class Choice(val sent: SentSong, val mine: Song?) {
    val title = sent.data.title
    /** [NEW], [LEAVE_OUT] or the id of the song it is added to. Null until the user says it, because only they know whether a song with the same name is the same song. */
    var goes by mutableStateOf(NEW.takeIf { mine == null })
    var name by mutableStateOf(title)
}

/** A file with several songs: how many there are, and for each one its name, or the song it is added to. */
@Composable
fun ImportSongsScreen(sent: List<SentSong>, songs: List<Song>, onClose: () -> Unit) {
    val library = LocalApp.current.library
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    var left by remember { mutableStateOf(sent.map { s -> Choice(s, songs.find { !it.readOnly && it.isCalled(s.data.title) }) }) }
    var finding by remember { mutableStateOf<Choice?>(null) }
    /** The number of the song being imported, from 1. */
    var now by remember { mutableStateOf<Int?>(null) }
    val busy = now != null
    BackHandler(busy) { }

    val open = left.filter { it.goes == null }
    val going = left.filter { it.goes != null && it.goes != LEAVE_OUT }
    val new = left.filter { it.goes == NEW }
    // Two songs never get the same name, neither here nor in the library.
    val names = new.zip(songs.freeTitles(new.map { it.name.trim().take(200).ifEmpty { it.title } })).toMap()

    fun start() {
        if (busy) return
        now = 1
        scope.launch {
            val done = mutableListOf<Choice>()
            going.forEachIndexed { i, choice ->
                now = i + 1
                if (library.importSong(choice.sent.uri, names[choice] ?: choice.title, choice.goes.takeIf { it != NEW }) != null) done += choice
            }
            now = null
            library.say(if (done.size == going.size) "${count(done.size, "song")} imported." else "${done.size} of ${count(going.size, "song")} imported. The others are still in the list.")
            // What did not work stays here to try again, and nothing is imported twice.
            if (done.size == going.size) onClose() else left = left - done.toSet()
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        LazyColumn(Modifier.weight(1f), list, PaddingValues(horizontal = Dim.gutter, vertical = Dim.s), verticalArrangement = Arrangement.spacedBy(Dim.m)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Dim.m)) {
                    IconBtn(Icons.Back, "Back", { if (!busy) onClose() }, flushStart)
                    ScreenTitle("Import ${count(left.size, "song")}")
                    Text("Check the name of each song, or add it to a song you already have.", color = Ui.c.muted, style = Type.body)
                    val twins = left.filter { it.mine != null }
                    if (twins.size > 1) Column(Modifier.fillMaxWidth().background(Ui.c.card, Shapes.card).padding(Dim.l), Arrangement.spacedBy(Dim.m)) {
                        Text("You already have ${twins.size} of these songs", color = Ui.c.text, style = Type.song)
                        Row(horizontalArrangement = Arrangement.spacedBy(Dim.s)) {
                            LineButton("Merge all ${twins.size}", { if (!busy) twins.forEach { it.goes = it.mine?.id } }, Modifier.weight(1f), true, twins.all { it.goes == it.mine?.id })
                            LineButton("Keep all as new", { if (!busy) twins.forEach { it.goes = NEW } }, Modifier.weight(1f), true, twins.all { it.goes == NEW })
                        }
                    }
                }
            }
            itemsIndexed(left, { _, c -> c.sent.data.id }) { i, choice ->
                ChoiceCard(choice, i + 1, left.size, songs, names[choice].takeIf { !busy }, busy) { finding = choice }
            }
        }
        BottomBar {
            Column(verticalArrangement = Arrangement.spacedBy(Dim.s)) {
                if (open.isEmpty() && going.any { it.goes != NEW }) Text("Adding to a song only brings what it doesn’t have yet, at the end. Your own pages and recordings stay as they are.", color = Ui.c.muted, style = Type.small)
                MainButton(
                    when {
                        busy -> "Importing $now of ${going.size}"
                        open.isNotEmpty() -> "Choose for “${open[0].title}”" + if (open.size > 1) " and ${open.size - 1} more" else ""
                        going.isEmpty() -> "Nothing to import"
                        else -> "Import ${count(going.size, "song")}"
                    },
                    // The first item is the head of the screen.
                    { if (open.isEmpty()) start() else scope.launch { list.animateScrollToItem(left.indexOf(open[0]) + 1) } },
                    Modifier.fillMaxWidth(), enabled = !busy && (open.isNotEmpty() || going.isNotEmpty()),
                )
            }
        }
    }
    finding?.let { choice ->
        FindSong(choice.title, songs.filter { !it.readOnly }, { finding = null }) { choice.goes = it.id; finding = null }
    }
}

@Composable
private fun ChoiceCard(choice: Choice, number: Int, total: Int, songs: List<Song>, name: String?, busy: Boolean, onFind: () -> Unit) {
    val data = choice.sent.data
    val goes = choice.goes
    val other = songs.find { it.id == goes && it.id != choice.mine?.id }
    Column(
        Modifier.fillMaxWidth().background(Ui.c.card, Shapes.card).border(Dim.stroke, if (goes == null) Ui.c.accent else Ui.c.card, Shapes.card).padding(Dim.m),
        Arrangement.spacedBy(Dim.m),
    ) {
        Row(Modifier.alpha(if (goes == LEAVE_OUT) .45f else 1f), Arrangement.spacedBy(Dim.m), Alignment.CenterVertically) {
            Cover(data.id, data.title, Modifier.size(Dim.coverWide, Dim.coverTall), Shapes.coverSmall)
            Column(Modifier.weight(1f)) {
                Text(data.title, color = Ui.c.text, style = Type.song)
                Text("$number of $total. ${data.contents().ifEmpty { "Empty song" }}", color = Ui.c.muted, style = Type.small)
            }
        }
        if (goes == null) Text("You already have “${choice.mine?.title}”, with ${choice.mine?.summary()}. Is this the same song?", color = Ui.c.accent, style = Type.small)
        fun set(to: String) { if (!busy) choice.goes = to }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Dim.s), verticalArrangement = Arrangement.spacedBy(Dim.s)) {
            choice.mine?.let { mine -> LineButton(if (data.pages.isEmpty()) "Add to mine" else "Merge with mine", { set(mine.id) }, small = true, selected = goes == mine.id) }
            LineButton("New song", { set(NEW) }, small = true, selected = goes == NEW)
            LineButton(if (other == null) "Add to a song" else "Add to “${other.title}”", { if (!busy) onFind() }, small = true, selected = other != null)
            LineButton("Leave out", { set(LEAVE_OUT) }, small = true, selected = goes == LEAVE_OUT)
        }
        if (goes == NEW) {
            TextInput(choice.name, { if (!busy) choice.name = it }, "Name of the song", fill = Ui.c.background)
            if (name != null && !name.equals(choice.name.trim(), true)) Text(if (choice.name.isBlank()) "It will be called “$name”." else "That name is taken, so it will be called “$name”.", color = Ui.c.muted, style = Type.small)
        }
    }
}

/** The user's own songs, to pick the one that [title] is added to. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FindSong(title: String, songs: List<Song>, onClose: () -> Unit, onPick: (Song) -> Unit) {
    var query by remember { mutableStateOf("") }
    val shown = remember(songs, query) { arrange(songs, query, Sort.Title, emptyMap()) }
    ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Ui.c.background, contentColor = Ui.c.text) {
        LazyColumn(Modifier.imePadding(), contentPadding = PaddingValues(horizontal = Dim.gutter, vertical = Dim.m), verticalArrangement = Arrangement.spacedBy(Dim.s)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Dim.m)) {
                    ScreenTitle("Add “$title” to")
                    TextInput(query, { query = it }, "Search songs and tags", icon = Icons.Search, shape = Shapes.pill)
                }
            }
            items(shown, { it.id }) { song -> Target(song.title, song.summary(), null, { onPick(song) }) { Cover(song, Modifier.size(Dim.coverWide, Dim.coverTall), Shapes.coverSmall) } }
            if (shown.isEmpty()) item { Text("No song matches.", color = Ui.c.muted, style = Type.body) }
        }
    }
}
