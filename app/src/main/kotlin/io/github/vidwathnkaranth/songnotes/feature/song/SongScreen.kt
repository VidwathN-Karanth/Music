package io.github.vidwathnkaranth.songnotes.feature.song

import android.Manifest
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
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
    onEditPage: (String) -> Unit, onImport: (List<Incoming>) -> Unit, onDeleted: () -> Unit,
) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    LaunchedEffect(song.id) { app.sound.openedSong(song.id) }
    var recordings by rememberSaveable(song.id) { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var removing by remember { mutableStateOf<Page?>(null) }
    var renaming by remember { mutableStateOf<AudioTrack?>(null) }
    var dropping by remember { mutableStateOf<AudioTrack?>(null) }

    // Dragging changes these copies; letting go saves them.
    var pages by remember(song.pages) { mutableStateOf(song.pages) }
    var tracks by remember(song.audio) { mutableStateOf(song.audio) }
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

    val sources = pageSources(onImport)
    val addAudio = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) scope.launch { app.library.addAudio(song.id, uris) }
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

    val grid = rememberLazyGridState()
    val drag = rememberReorderableLazyGridState(grid) { from, to ->
        val a = pages.indexOfFirst { it.id == from.key }; val b = pages.indexOfFirst { it.id == to.key }
        if (a >= 0) { if (b >= 0) pages = pages.moved(a, b) }
        else tracks = tracks.moved(tracks.indexOfFirst { it.id == from.key }, tracks.indexOfFirst { it.id == to.key })
    }
    val columns = if (wide) 4 else 2
    val pageHeight = if (wide) Dim.pageCardWide else Dim.pageCard
    val menu = listOf(MenuItem("Title and tags") { editing = true }, MenuItem("Delete song") { deleting = true })
    val locked = song.readOnly

    Column(Modifier.fillMaxSize().then(if (wide) Modifier else Modifier.statusBarsPadding()).navigationBarsPadding()) {
        LazyVerticalGrid(
            GridCells.Fixed(columns), Modifier.weight(1f), grid,
            PaddingValues(if (wide) Dim.xxl else Dim.gutter, if (wide) Dim.xl else Dim.s, if (wide) Dim.xxl else Dim.gutter, Dim.xl),
            horizontalArrangement = Arrangement.spacedBy(Dim.l), verticalArrangement = Arrangement.spacedBy(Dim.s),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }, contentType = "head") {
                Column {
                    if (!wide) Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        if (onBack != null) IconBtn(Icons.Back, "Back to library", onBack, flushStart)
                        MenuHost(menu) { IconBtn(Icons.More, "More options", it, flushEnd) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ScreenTitle(song.title, Modifier.weight(1f))
                        if (wide) {
                            MenuHost(menu) { IconBtn(Icons.More, "More options", it, flushEnd) }
                            MainButton("Open notes", { onRead(null) }, Modifier.padding(start = Dim.m), enabled = pages.isNotEmpty())
                        }
                    }
                    if (song.data.tags.isNotEmpty()) Tags(song.data.tags, Modifier.padding(top = Dim.s))
                    if (locked) Text("Made with a newer version of the app, so it can only be viewed.", Modifier.padding(top = Dim.s), color = Ui.c.accent, style = Type.small)
                    if (!wide) Tabs(listOf(false to "Notes", true to "Recordings"), recordings, { recordings = it }, Modifier.padding(top = Dim.m))
                    if (wide) Heading("Notes")
                    if ((wide || !recordings) && pages.size > 1) Text("Hold and drag a page to change its place.", Modifier.padding(vertical = Dim.s), color = Ui.c.muted, style = Type.small)
                }
            }
            if (wide || !recordings) {
                itemsIndexed(pages, { _, p -> p.id }, contentType = { _, _ -> "page" }) { i, page ->
                    PageCell(
                        drag, page.id, i + 1, pages.size, pageHeight, app.library.uri(song, page.file), page.pdfPage, page.edit, note = null,
                        menu = listOf(MenuItem("Edit page") { onEditPage(page.id) }, MenuItem("Remove page") { removing = page }),
                        onOpen = { onRead(page.id) }, onMove = { by -> savePages(pages.moved(i, i + by)) }, onDropped = { savePages(pages) },
                    )
                }
                item(contentType = "add") { AddCell("Add page", pageHeight, sources) }
            }
            if (wide || recordings) {
                if (wide) item(span = { GridItemSpan(maxLineSpan) }, contentType = "h2") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dim.m)) {
                        Box(Modifier.weight(1f)) { Heading("Recordings") }
                        RecordButton(nowRecording?.songId == song.id, nowRecording?.startedAt, Modifier, true, ::record)
                        AddFile(Modifier, true) { addAudio.launch(arrayOf("audio/*")) }
                    }
                }
                itemsIndexed(tracks, { _, t -> t.id }, { _, _ -> GridItemSpan(maxLineSpan) }, { _, _ -> "track" }) { i, track ->
                    ReorderableItem(drag, track.id) {
                        TrackRow(
                            song, track, i, tracks.size,
                            onMove = { by -> saveTracks(tracks.moved(i, i + by)) }, onDropped = { saveTracks(tracks) },
                            onRename = { renaming = track }, onDelete = { dropping = track },
                        )
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }, contentType = "foot") {
                    Column(Modifier.padding(top = Dim.l), Arrangement.spacedBy(Dim.l)) {
                        if (!wide) Row(horizontalArrangement = Arrangement.spacedBy(Dim.m)) {
                            RecordButton(nowRecording?.songId == song.id, nowRecording?.startedAt, Modifier.weight(1f), false, ::record)
                            AddFile(Modifier.weight(1f), false) { addAudio.launch(arrayOf("audio/*")) }
                        }
                        Text("A recording plays only when you press play. It keeps going when you open the notes.", color = Ui.c.muted, style = Type.small)
                    }
                }
            }
        }
        if (!wide) BottomBar { MainButton("Open notes", { onRead(null) }, Modifier.fillMaxWidth(), enabled = pages.isNotEmpty()) }
    }

    if (editing) DetailsDialog(song, { editing = false }) { title, tags ->
        editing = false
        app.library.updateSong(song.id) { it.copy(title = title, tags = tags) }
    }
    if (deleting) Ask(
        "Delete “${song.title}”?", "The song, its pages and its recordings go to the trash for ${LibraryStore.TRASH_DAYS} days. Setlists skip it.",
        "Delete", { deleting = false; onDeleted(); app.library.deleteSong(song.id) }, { deleting = false },
    )
    removing?.let { page ->
        Ask("Remove this page?", "Its file goes to the trash for ${LibraryStore.TRASH_DAYS} days, unless another page still uses it.", "Remove", {
            removing = null; app.library.removePages(song.id, setOf(page.id))
        }, { removing = null })
    }
    dropping?.let { track ->
        Ask("Delete “${track.label}”?", "The recording goes to the trash for ${LibraryStore.TRASH_DAYS} days.", "Delete", {
            dropping = null
            app.sound.stopPlaying()
            app.library.removeAudio(song.id, track)
        }, { dropping = null })
    }
    renaming?.let { track ->
        var text by rememberSaveable(track.id) { mutableStateOf(track.label) }
        Ask("Rename recording", "", "Save", {
            renaming = null
            app.library.updateSong(song.id) { s -> s.copy(audio = s.audio.map { if (it.id == track.id) it.copy(label = text.trim()) else it }) }
        }, { renaming = null }, canConfirm = text.isNotBlank(), body = { TextInput(text, { text = it }, "Name", fill = Ui.c.background, focus = true) })
    }
}

@Composable
private fun Heading(text: String) = Text(text, Modifier.padding(vertical = Dim.s).semantics { heading() }, color = Ui.c.text, style = Type.tab)

@Composable
private fun RecordButton(on: Boolean, startedAt: Long?, modifier: Modifier, small: Boolean, onClick: () -> Unit) {
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(on) { while (on) { now = SystemClock.elapsedRealtime(); delay(500) } }
    LineButton(if (on) "Stop, ${clock((now - (startedAt ?: now)).coerceAtLeast(0))}" else "Record", onClick, modifier, small, leading = { RecordDot() })
}

@Composable
private fun AddFile(modifier: Modifier, small: Boolean, onClick: () -> Unit) =
    LineButton("Add file", onClick, modifier, small, leading = { Icon(Icons.Add, null, Modifier.size(Dim.iconSmall), Ui.c.text) })

@Composable
private fun ReorderableCollectionItemScope.TrackRow(
    song: Song, track: AudioTrack, index: Int, count: Int,
    onMove: (Int) -> Unit, onDropped: () -> Unit, onRename: () -> Unit, onDelete: () -> Unit,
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
                MenuItem("Rename", onRename),
                MenuItem("Move earlier") { onMove(-1) }.takeIf { index > 0 },
                MenuItem("Move later") { onMove(1) }.takeIf { index < count - 1 },
                MenuItem("Delete", onDelete),
            ),
        ) { IconBtn(Icons.More, "Options for ${track.label}", it) }
    }
}

@Composable
private fun DetailsDialog(song: Song, onDismiss: () -> Unit, onSave: (String, List<String>) -> Unit) {
    var title by rememberSaveable { mutableStateOf(song.title) }
    var tags by rememberSaveable { mutableStateOf(song.data.tags.joinToString(", ")) }
    Ask("Title and tags", "", "Save", { onSave(title.trim(), tagsFrom(tags)) }, onDismiss, canConfirm = title.isNotBlank(), body = {
        TextInput(title, { title = it }, "Title", fill = Ui.c.background)
        TextInput(tags, { tags = it }, "Tags, separated by commas", fill = Ui.c.background, capitals = KeyboardCapitalization.Words)
    })
}
