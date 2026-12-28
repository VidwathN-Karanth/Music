package io.github.vidwathnkaranth.songnotes.feature.song

import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import io.github.vidwathnkaranth.songnotes.core.model.namedIn
import androidx.compose.foundation.layout.RowScope
import io.github.vidwathnkaranth.songnotes.feature.library.arrange
import io.github.vidwathnkaranth.songnotes.core.settings.Sort
import io.github.vidwathnkaranth.songnotes.core.design.TickMark
import io.github.vidwathnkaranth.songnotes.core.design.Shapes
import io.github.vidwathnkaranth.songnotes.core.design.Section
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Icon
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import io.github.vidwathnkaranth.songnotes.core.design.contents
import io.github.vidwathnkaranth.songnotes.core.model.freeTitle
import io.github.vidwathnkaranth.songnotes.core.model.isCalled
import io.github.vidwathnkaranth.songnotes.core.storage.LibraryStore
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import io.github.vidwathnkaranth.songnotes.core.model.SongFile
import io.github.vidwathnkaranth.songnotes.core.storage.SentSong
import io.github.vidwathnkaranth.songnotes.core.design.summary
import io.github.vidwathnkaranth.songnotes.core.design.Cover
import androidx.compose.runtime.LaunchedEffect
import androidx.activity.compose.LocalActivity
import android.net.Uri
import android.content.Intent
import android.content.ClipData
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import io.github.vidwathnkaranth.songnotes.LocalApp
import io.github.vidwathnkaranth.songnotes.core.design.BottomBar
import io.github.vidwathnkaranth.songnotes.core.design.Dim
import io.github.vidwathnkaranth.songnotes.core.design.IconBtn
import io.github.vidwathnkaranth.songnotes.core.design.Icons
import io.github.vidwathnkaranth.songnotes.core.design.LineButton
import io.github.vidwathnkaranth.songnotes.core.design.MainButton
import io.github.vidwathnkaranth.songnotes.core.design.Medal
import io.github.vidwathnkaranth.songnotes.core.design.MenuItem
import io.github.vidwathnkaranth.songnotes.core.design.ScreenTitle
import io.github.vidwathnkaranth.songnotes.core.design.TextInput
import io.github.vidwathnkaranth.songnotes.core.design.Type
import io.github.vidwathnkaranth.songnotes.core.design.Ui
import io.github.vidwathnkaranth.songnotes.core.design.flushStart
import io.github.vidwathnkaranth.songnotes.core.design.pageSources
import io.github.vidwathnkaranth.songnotes.core.design.underline
import io.github.vidwathnkaranth.songnotes.core.model.Page
import io.github.vidwathnkaranth.songnotes.core.model.Song
import io.github.vidwathnkaranth.songnotes.core.model.pageNames
import io.github.vidwathnkaranth.songnotes.core.storage.Incoming
import kotlinx.coroutines.launch

@Composable
private fun Step(title: String, onBack: () -> Unit, bottom: @Composable () -> Unit, content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Dim.gutter, vertical = Dim.s), Arrangement.spacedBy(Dim.m)) {
            IconBtn(Icons.Back, "Back", onBack, flushStart)
            ScreenTitle(title)
            content()
        }
        BottomBar { bottom() }
    }

/** The first step of a new song: its name and tags. Going on makes the song. */
@Composable
fun NewSongScreen(onClose: () -> Unit, onMade: (String) -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var title by rememberSaveable { mutableStateOf("") }
    var tags by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    fun make() {
        if (busy) return
        busy = true
        scope.launch { app.library.createSong(title.trim(), tagsFrom(tags), emptyList())?.let(onMade); busy = false }
    }
    Step("New song", onClose, { MainButton("Next", ::make, Modifier.fillMaxWidth(), enabled = title.isNotBlank() && !busy) }) {
        TextInput(title, { title = it }, "Title", focus = true)
        TextInput(tags, { tags = it }, "Tags, separated by commas", capitals = KeyboardCapitalization.Words)
        Text("Tags can be the raga, tala, composer or anything you search for. You can leave them empty.", color = Ui.c.muted, style = Type.small)
    }
}

/** The second step: what to put in the song. It is already saved, so skipping leaves it empty. */
@Composable
fun FillSongScreen(song: Song, onSkip: () -> Unit, onImport: (List<Incoming>) -> Unit, onLyrics: (web: Boolean) -> Unit, onListen: () -> Unit) {
    val choices = pageSources(onImport) +
        MenuItem("Lyrics from a website", Icons.Link) { onLyrics(true) } +
        MenuItem("Type or paste lyrics", Icons.Edit) { onLyrics(false) } +
        MenuItem("Recording, YouTube or music link", Icons.Mic, onListen)
    Step("Add to ${song.title}", onSkip, { LineButton("Skip for now", onSkip, Modifier.fillMaxWidth()) }) {
        Text("Choose what to start with. You can add more later.", color = Ui.c.muted, style = Type.small)
        Column {
            choices.forEach { item ->
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = item.onClick).underline().heightIn(min = Dim.row).padding(vertical = Dim.s),
                    Arrangement.spacedBy(Dim.m), Alignment.CenterVertically,
                ) {
                    item.icon?.let { Medal(it) }
                    Text(item.label, color = Ui.c.text, style = Type.row)
                }
            }
        }
    }
}

/** Makes a file and lets Android ask which app it should go to, such as WhatsApp. */
@Composable
private fun rememberSend(): (title: String, type: String, make: suspend () -> Uri?) -> Unit {
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    return { title, type, make ->
        scope.launch {
            val file = make() ?: return@launch
            val send = Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, file).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            send.clipData = ClipData.newRawUri(title, file)
            if (activity == null) return@launch
            // This app takes such files too, but sending something to itself would do nothing.
            activity.startActivity(Intent.createChooser(send, title).putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(activity.componentName)))
        }
    }
}

/** Packs songs into one file for this app and sends it. [onMade] is called once the file is there. */
@Composable
fun rememberSongsExport(): (songs: List<Song>, onMade: () -> Unit) -> Unit {
    val library = LocalApp.current.library
    val send = rememberSend()
    return { songs, onMade ->
        send("Export ${songs.singleOrNull()?.title ?: "${songs.size} songs"}", "application/zip") { library.exportSongs(songs.map { it.id })?.also { onMade() } }
    }
}

/** Packs a song into a file for this app, or its notes into a [pdf], and sends it. */
@Composable
fun rememberExport(pdf: Boolean = false): (Song) -> Unit {
    val library = LocalApp.current.library
    val send = rememberSend()
    return { song ->
        if (pdf) send("Send ${song.title}", "application/pdf") { library.exportPdf(song.id) }
        else send("Export ${song.title}", "application/zip") { library.exportSong(song.id) }
    }
}

/** A page is shared as a picture. Lyrics and imported PDFs can also go as one whole PDF, which is the only way for lyrics that scroll down: they are too long for a picture. */
@Composable
fun rememberPageShare(song: Song): (Page) -> List<MenuItem> {
    val library = LocalApp.current.library
    val send = rememberSend()
    return { page ->
        val title = "Share ${song.pageNames()[page.id].orEmpty()}"
        listOfNotNull(
            MenuItem("Share as picture") { send(title, "image/jpeg") { library.exportPicture(song.id, page) } }.takeIf { !page.scrolls },
            MenuItem(if (page.isLyrics) "Share as PDF" else "Share whole PDF") {
                send("Share PDF", "application/pdf") { library.exportPdf(song.id) { it.file == page.file } }
            }.takeIf { page.isLyrics || page.pdfPage != null },
        )
    }
}

/** Sharing from the open notes: the [pages] on screen as an image, or everything in the song as one PDF. Lyrics that scroll down are too long for an image. */
@Composable
fun shareMenu(song: Song, pages: List<Page>): List<MenuItem> {
    val library = LocalApp.current.library
    val send = rememberSend()
    val names = song.pageNames()
    val one = song.pages.size == 1
    return pages.filter { !it.scrolls }.map { page ->
        val name = names[page.id].orEmpty()
        MenuItem(if (one) "As image" else "As image ($name)") { send("Share $name", "image/jpeg") { library.exportPicture(song.id, page) } }
    } + MenuItem(if (one) "As PDF" else "As PDF (all pages)") { send("Share ${song.title}", "application/pdf") { library.exportPdf(song.id) } }
}

/** All notes and lyrics of a song as one PDF, to keep on the phone or to send. The song itself does not change. */
@Composable
fun pdfMenu(song: Song): List<MenuItem> {
    val library = LocalApp.current.library
    val scope = rememberCoroutineScope()
    val send = rememberExport(pdf = true)
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) scope.launch { library.exportPdf(song.id, uri) }
    }
    return if (song.pages.isEmpty()) emptyList() else listOf(
        MenuItem("Save as PDF") { save.launch(LibraryStore.safeName(song.title).ifEmpty { "Song" } + ".pdf") },
        MenuItem("Send as PDF") { send(song) },
    )
}

/** Recordings and links to send without the notes. The file knows its song, so on the other phone they join the song with the same name. */
@Composable
fun rememberMusicExport(song: Song): (name: String, part: (SongFile) -> SongFile) -> Unit {
    val library = LocalApp.current.library
    val send = rememberSend()
    return { name, part ->
        send("Export $name", "application/zip") {
            library.exportSong(song.id, name) { part(it.copy(pages = emptyList(), audio = emptyList(), videos = emptyList(), links = emptyList(), picture = null)) }
        }
    }
}

/** Where an import goes when it becomes a song of its own. Any other choice is the id of a song. */
private const val NEW = ""

/** Asks where an exported song goes. Nothing is added before the user chooses and presses the button. */
@Composable
fun ImportSongScreen(uri: Uri, songs: List<Song>, onClose: () -> Unit, onAdded: (String) -> Unit) {
    val library = LocalApp.current.library
    val scope = rememberCoroutineScope()
    var sent by remember { mutableStateOf<List<SentSong>?>(null) }
    val found = sent?.get(0)?.data
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(uri) { sent = library.sentSongs(uri); if (sent == null) onClose() }
    sent?.takeIf { it.size > 1 }?.let { return ImportSongsScreen(it, songs) { library.forgetSent(); onClose() } }
    var typed by rememberSaveable { mutableStateOf<String?>(null) }
    val free = found?.let { songs.freeTitle(typed.orEmpty().trim().take(200).ifEmpty { it.title }) }.orEmpty()
    fun add(into: Song?) {
        if (busy) return
        busy = true
        scope.launch {
            val id = library.importSong(sent?.get(0)?.uri ?: uri, free, into?.id)
            if (id != null && into != null) {
                val now = library.ready?.song(id)?.data ?: into.data
                val new = now.copy(pages = now.pages - into.pages.toSet(), audio = now.audio - into.audio.toSet(), videos = now.videos - into.videos.toSet(), links = now.links - into.links.toSet()).contents()
                library.say(if (new.isEmpty()) "“${into.title}” already has all of this." else "Added to “${into.title}”: $new.")
            }
            id?.let(onAdded)
            busy = false
        }
    }
    // A song without notes is recordings and links that were sent alone, so they are added rather than merged.
    val whole = found?.pages?.isNotEmpty() == true
    WhereScreen(
        "Import song", songs, songs.find { !it.readOnly && it.isCalled(found?.title.orEmpty()) }, if (whole) "Merge with" else "Add to", "It will be called “$free”",
        "Only what it doesn’t have yet is added, at the end. Your own pages and recordings stay as they are.", found != null, busy, onClose,
        // Not ::add. Compose takes two of those for the same even after “free” has changed, and the song was then saved without its name.
        { add(it) }, typed ?: found?.title, { typed = it },
    ) {
        val data = found ?: return@WhereScreen
        Cover(data.id, data.title, Modifier.size(Dim.coverWide, Dim.coverTall), Shapes.coverSmall)
        Column(Modifier.weight(1f)) {
            Text(data.title, color = Ui.c.text, style = Type.section)
            Text(data.contents().ifEmpty { "Empty song" } + if (data.picture != null) ", own picture" else "", color = Ui.c.muted, style = Type.body)
        }
    }
}

/** Asks where recordings, pictures and PDFs from another app go. A song whose name is in a file name is suggested first. */
@Composable
fun ImportFilesScreen(uris: List<Uri>, songs: List<Song>, onClose: () -> Unit, onChosen: (into: Song?, newTitle: String) -> Unit) {
    val library = LocalApp.current.library
    var names by remember { mutableStateOf<List<String>?>(null) }
    var audio by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(uris) {
        withContext(Dispatchers.IO) { uris.map(library::nameOf) to uris.any(library::isAudio) }.let { audio = it.second; names = it.first }
    }
    val first = names?.firstOrNull().orEmpty()
    val plain = first.substringBeforeLast('.').trim().take(200).ifEmpty { "Song" }
    var typed by rememberSaveable { mutableStateOf<String?>(null) }
    val title = songs.freeTitle(typed.orEmpty().trim().take(200).ifEmpty { plain })
    WhereScreen(
        "Import", songs, songs.filter { !it.readOnly }.namedIn(names.orEmpty()), "Add to", if (audio) "It will be called “$title”" else "You give it a name next",
        "It is added at the end. Your own pages and recordings stay as they are.", names != null, busy, onClose, { if (!busy) { busy = true; onChosen(it, title) } },
        (typed ?: plain).takeIf { audio }, { typed = it },
    ) {
        Medal(if (audio) Icons.Play else Icons.Photos)
        Text(first + if (uris.size > 1) " and ${uris.size - 1} more" else "", Modifier.weight(1f), color = Ui.c.text, style = Type.song, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * “Where should it go?”: the song that matches ([mine]) if there is one, a new song, or any other song from the list.
 * With a match only the user knows what is right, so nothing is chosen for them. A new song can get another [name] here.
 */
@Composable
private fun WhereScreen(
    title: String, songs: List<Song>, mine: Song?, join: String, newSong: String, note: String, ready: Boolean, busy: Boolean,
    onClose: () -> Unit, onDone: (Song?) -> Unit, name: String?, onName: (String) -> Unit, what: @Composable RowScope.() -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val others = remember(songs, mine) { songs.filter { !it.readOnly && it.id != mine?.id } }
    val shown = remember(others, query) { arrange(others, query, Sort.Title, emptyMap()) }
    val choice = picked ?: NEW.takeIf { ready && mine == null }
    val into = songs.find { it.id == choice }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        LazyColumn(Modifier.weight(1f).selectableGroup(), contentPadding = PaddingValues(horizontal = Dim.gutter, vertical = Dim.s), verticalArrangement = Arrangement.spacedBy(Dim.s)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Dim.m)) {
                    IconBtn(Icons.Back, "Back", onClose, flushStart)
                    ScreenTitle(title)
                }
            }
            if (!ready) return@LazyColumn
            item { Row(Modifier.padding(vertical = Dim.s), Arrangement.spacedBy(Dim.m), Alignment.CenterVertically, what) }
            item { Section("Where should it go?") }
            if (mine != null) item { Target("$join “${mine.title}”", "You already have this song: ${mine.summary()}", choice == mine.id, { picked = mine.id }) { Cover(mine, Modifier.size(Dim.coverWide, Dim.coverTall), Shapes.coverSmall) } }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Dim.s)) {
                    Target("New song", newSong, choice == NEW, { picked = NEW }) {
                        Box(Modifier.size(Dim.coverWide, Dim.coverTall), Alignment.Center) { Icon(Icons.Add, null, Modifier.size(Dim.icon), Ui.c.accent) }
                    }
                    if (choice == NEW && name != null) TextInput(name, { if (!busy) onName(it) }, "Name of the song")
                }
            }
            if (others.isNotEmpty()) {
                item {
                    Column(Modifier.padding(top = Dim.m), Arrangement.spacedBy(Dim.m)) {
                        Section(if (mine == null) "Or add it to one of your songs" else "Or add it to another song")
                        TextInput(query, { query = it }, "Search songs and tags", icon = Icons.Search, shape = Shapes.pill)
                    }
                }
                items(shown, { it.id }) { song ->
                    Target(song.title, song.summary(), choice == song.id, { picked = song.id }) { Cover(song, Modifier.size(Dim.coverWide, Dim.coverTall), Shapes.coverSmall) }
                }
                if (shown.isEmpty()) item { Text("No song matches.", color = Ui.c.muted, style = Type.body) }
            }
        }
        BottomBar {
            Column(verticalArrangement = Arrangement.spacedBy(Dim.s)) {
                if (into != null) Text(note, color = Ui.c.muted, style = Type.small)
                MainButton(
                    when { busy -> "Importing"; into != null && into == mine -> "$join “${into.title}”"; into != null -> "Add to “${into.title}”"; choice == NEW -> "Add as a new song"; else -> "Choose where it goes" },
                    { onDone(into) }, Modifier.fillMaxWidth(), enabled = !busy && (into != null || choice == NEW),
                )
            }
        }
    }
}

/** One place an import can go. Without [on] a tap chooses it at once. */
@Composable
internal fun Target(title: String, about: String, on: Boolean?, onPick: () -> Unit, picture: @Composable () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(Shapes.card).background(Ui.c.card).border(Dim.stroke, if (on == true) Ui.c.accent else Ui.c.card, Shapes.card)
        .then(if (on == null) Modifier.clickable(role = Role.Button, onClick = onPick) else Modifier.selectable(on, role = Role.RadioButton, onClick = onPick)).padding(Dim.s),
    Arrangement.spacedBy(Dim.m), Alignment.CenterVertically,
) {
    picture()
    Column(Modifier.weight(1f)) {
        Text(title, color = Ui.c.text, style = Type.song, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(about, color = Ui.c.muted, style = Type.small, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    if (on != null) TickMark(on)
}
