package io.github.vidwathnkaranth.songnotes.feature.song

import io.github.vidwathnkaranth.songnotes.core.design.contents
import io.github.vidwathnkaranth.songnotes.core.model.freeTitle
import io.github.vidwathnkaranth.songnotes.core.model.isCalled
import io.github.vidwathnkaranth.songnotes.core.storage.LibraryStore
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import io.github.vidwathnkaranth.songnotes.core.model.SongFile
import io.github.vidwathnkaranth.songnotes.core.design.summary
import io.github.vidwathnkaranth.songnotes.core.design.Tags
import io.github.vidwathnkaranth.songnotes.core.design.Cover
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.height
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
                send("Share PDF", "application/pdf") { library.exportPdf(song.id, only = page.file) }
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

/**
 * Shows what an exported song holds. Nothing is added before the user says so.
 * When a song with this name is already here, it goes into that one, or becomes a new song called “name (1)”.
 */
@Composable
fun ImportSongScreen(uri: Uri, songs: List<Song>, onClose: () -> Unit, onAdded: (String) -> Unit) {
    val library = LocalApp.current.library
    val scope = rememberCoroutineScope()
    var found by remember { mutableStateOf<SongFile?>(null) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(uri) { found = library.peekSong(uri); if (found == null) onClose() }
    val mine = found?.let { data -> songs.find { !it.readOnly && it.isCalled(data.title) } }
    val free = found?.let { songs.freeTitle(it.title) }.orEmpty()
    fun add(into: Song?) {
        if (busy) return
        busy = true
        scope.launch {
            val id = library.importSong(uri, free, into?.id)
            if (id != null && into != null) {
                val now = library.ready?.song(id)?.data ?: into.data
                val new = now.copy(pages = now.pages - into.pages.toSet(), audio = now.audio - into.audio.toSet(), videos = now.videos - into.videos.toSet(), links = now.links - into.links.toSet()).contents()
                library.say(if (new.isEmpty()) "“${into.title}” already has all of this." else "Added to “${into.title}”: $new.")
            }
            id?.let(onAdded)
            busy = false
        }
    }
    Step("Import song", onClose, {
        val ready = found != null && !busy
        Column(verticalArrangement = Arrangement.spacedBy(Dim.s)) {
            MainButton(if (busy) "Importing" else if (mine != null) "Add to my song" else "Add to my library", { add(mine) }, Modifier.fillMaxWidth(), enabled = ready)
            if (mine != null) LineButton("Keep as a new song, “$free”", { add(null) }, Modifier.fillMaxWidth(), enabled = ready)
        }
    }) {
        found?.let { data ->
            Cover(data.id, data.title, Modifier.fillMaxWidth().height(Dim.songCard))
            Text(data.title, color = Ui.c.text, style = Type.section)
            Text(data.contents().ifEmpty { "Empty song" } + if (data.picture != null) ", own picture" else "", color = Ui.c.muted, style = Type.body)
            if (data.tags.isNotEmpty()) Tags(data.tags)
            if (mine != null) Text(
                "You already have this song. Adding puts in only what yours doesn’t have yet, after your own pages and recordings. Nothing of yours changes.",
                color = Ui.c.accent, style = Type.small,
            )
        }
    }
}
