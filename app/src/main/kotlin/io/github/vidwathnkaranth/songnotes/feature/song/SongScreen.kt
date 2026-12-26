package io.github.vidwathnkaranth.songnotes.feature.song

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
import io.github.vidwathnkaranth.songnotes.core.design.Tick
import io.github.vidwathnkaranth.songnotes.core.design.Shapes
import io.github.vidwathnkaranth.songnotes.core.design.Section
import io.github.vidwathnkaranth.songnotes.core.design.CoverInk
import io.github.vidwathnkaranth.songnotes.core.design.Cover
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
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
    onEditPage: (Page) -> Unit, onLyrics: (web: Boolean) -> Unit, onImport: (List<Incoming>) -> Unit, onDeleted: () -> Unit,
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
    // The link being added or renamed. A new one has no address yet.
    var linking by remember { mutableStateOf<Video?>(null) }
    var unlinking by remember { mutableStateOf<Video?>(null) }
    var addingMusic by rememberSaveable { mutableStateOf(false) }

    // Dragging changes these copies; letting go saves them.
    var pages by remember(song.pages) { mutableStateOf(song.pages) }
    var tracks by remember(song.audio) { mutableStateOf(song.audio) }
    var videos by remember(song.videos) { mutableStateOf(song.videos) }
    val names = remember(pages) { song.copy(data = song.data.copy(pages = pages)).pageNames() }
    fun show(id: String, on: Boolean) = app.library.updateSong(song.id) { it.copy(hidden = if (on) it.hidden - id else it.hidden + id) }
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
        else {
            tracks = tracks.moved(tracks.indexOfFirst { it.id == from.key }, tracks.indexOfFirst { it.id == to.key })
            videos = videos.moved(videos.indexOfFirst { it.id == from.key }, videos.indexOfFirst { it.id == to.key })
        }
    }
    val columns = if (wide) 4 else 3
    val pageHeight = if (wide) Dim.pageCardWide else Dim.pageCardSmall
    val edge = if (wide) Dim.xxl else Dim.gutter
    val menu = listOf(MenuItem("Title and tags") { editing = true }, MenuItem("Delete song") { deleting = true })
    val locked = song.readOnly

    // The dark cover reaches up behind the clock. Dark clock digits could not be read on it, so in the light look it starts lower.
    val behindClock = !wide && Ui.c.dark
    Box {
        Column(Modifier.fillMaxSize().then(if (wide || behindClock) Modifier else Modifier.statusBarsPadding()).navigationBarsPadding()) {
            LazyVerticalGrid(
                GridCells.Fixed(columns), Modifier.weight(1f), grid,
                PaddingValues(edge, if (wide) Dim.xl else Dim.none, edge, Dim.xl),
                horizontalArrangement = Arrangement.spacedBy(if (wide) Dim.l else Dim.dot), verticalArrangement = Arrangement.spacedBy(Dim.s),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }, contentType = "head") {
                    Column {
                        if (!wide) Box(Modifier.bleed(edge).heightIn(min = Dim.songHead)) {
                            Cover(song.id, song.title, Modifier.matchParentSize().meltDown(), RectangleShape)
                            Column(Modifier.padding(horizontal = edge)) {
                                Row(Modifier.fillMaxWidth().then(if (behindClock) Modifier.statusBarsPadding() else Modifier), Arrangement.SpaceBetween) {
                                    if (onBack != null) IconBtn(Icons.Back, "Back to library", onBack, flushStart, CoverInk.cream)
                                    MenuHost(menu) { IconBtn(Icons.More, "More options", it, flushEnd, CoverInk.cream) }
                                }
                            }
                            ScreenTitle(song.title, Modifier.align(Alignment.BottomStart).padding(start = edge, end = edge, top = Dim.titleDrop))
                        } else {
                            Cover(song.id, song.title, Modifier.fillMaxWidth().height(Dim.songCard))
                            Row(Modifier.padding(top = Dim.m), verticalAlignment = Alignment.CenterVertically) {
                                ScreenTitle(song.title, Modifier.weight(1f))
                                MenuHost(menu) { IconBtn(Icons.More, "More options", it, flushEnd) }
                                MainButton("Open notes", { onRead(null) }, Modifier.padding(start = Dim.m), enabled = pages.isNotEmpty())
                            }
                        }
                        if (song.data.tags.isNotEmpty()) Tags(song.data.tags, Modifier.padding(top = Dim.s))
                        if (locked) Text("Made with a newer version of the app, so it can only be viewed.", Modifier.padding(top = Dim.s), color = Ui.c.accent, style = Type.small)
                        if (!wide) Tabs(listOf(false to "Notes", true to "Listen"), recordings, { recordings = it }, Modifier.padding(top = Dim.m))
                        if (wide) Heading("Notes")
                        if ((wide || !recordings) && pages.isNotEmpty()) Text("Ticked parts show in setlists. Hold and drag to reorder.", Modifier.padding(vertical = Dim.m), color = Ui.c.muted, style = Type.small)
                    }
                }
                if (wide || !recordings) {
                    itemsIndexed(pages, { _, p -> p.id }, contentType = { _, _ -> "page" }) { i, page ->
                        PageCell(
                            drag, page.id, i + 1, pages.size, pageHeight, app.library.uri(song, page.file), page.pdfPage, page.edit, note = null,
                            menu = listOf(
                                MenuItem(if (page.isLyrics) "Edit lyrics" else "Edit page") { onEditPage(page) },
                                MenuItem(if (page.isLyrics) "Remove lyrics" else "Remove page") { removing = page },
                            ),
                            onOpen = { onRead(page.id) }, onMove = { by -> savePages(pages.moved(i, i + by)) }, onDropped = { savePages(pages) },
                            name = names[page.id].orEmpty(), shown = page.id !in song.data.hidden, onShown = { show(page.id, it) },
                        )
                    }
                    item(contentType = "add") { AddCell("Add page\nor lyrics", pageHeight, sources) }
                }
                if (wide || recordings) {
                    if (!wide) item(span = { GridItemSpan(maxLineSpan) }, contentType = "h2") { Section("Recordings") }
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
                                song, track, i, tracks.size, track.id !in song.data.hidden, { show(track.id, it) },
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
                            if (wide) Heading("YouTube videos") else Section("YouTube videos")
                        }
                    }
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
                                Tick(video.id !in song.data.hidden, "${video.label} shows in setlists", { show(video.id, it) })
                                MenuHost(
                                    listOfNotNull(
                                        MenuItem("Change name or link") { linking = video },
                                        MenuItem("Move earlier") { saveVideos(videos.moved(i, i - 1)) }.takeIf { i > 0 },
                                        MenuItem("Move later") { saveVideos(videos.moved(i, i + 1)) }.takeIf { i < videos.lastIndex },
                                        MenuItem("Remove link") { unlinking = video },
                                    ),
                                ) { IconBtn(Icons.More, "Options for ${video.label}", it, flushEnd) }
                            }
                        }
                    }
                    item(span = { GridItemSpan(maxLineSpan) }, contentType = "link") {
                        LineButton(
                            "Add YouTube link", { linking = Video(newId(), "", "") }, Modifier.fillMaxWidth().padding(top = Dim.l),
                            leading = { Icon(Icons.Link, null, Modifier.size(Dim.iconSmall), Ui.c.text) },
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }, contentType = "foot") {
                        Column(Modifier.padding(top = Dim.xl)) {
                            if (wide) Heading("Music apps") else Section("Music apps")
                            Text("Only here in the library, never in setlists or on stage.", color = Ui.c.muted, style = Type.small)
                        }
                    }
                    items(song.links, { it.id }, { GridItemSpan(maxLineSpan) }, { "music" }) { link ->
                        MusicCardRow(song, link, { openLink(context, link.url) }, { app.library.loadCard(song.id, link) }, { app.library.removeLink(song.id, link) })
                    }
                    item(span = { GridItemSpan(maxLineSpan) }, contentType = "link") {
                        LineButton(
                            "Add music link", { addingMusic = true }, Modifier.fillMaxWidth().padding(top = Dim.s),
                            leading = { Icon(Icons.Link, null, Modifier.size(Dim.iconSmall), Ui.c.text) },
                        )
                    }
                }
            }
            if (!wide) BottomBar { MainButton("Open notes", { onRead(null) }, Modifier.fillMaxWidth(), enabled = pages.isNotEmpty()) }
        }
        // Keeps the clock readable once the list has moved under it.
        val moved by remember { derivedStateOf { grid.firstVisibleItemIndex > 0 || grid.firstVisibleItemScrollOffset > 0 } }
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
    removing?.let { page ->
        // Long lyrics are several pages of one text, so they go together.
        val gone = if (page.isLyrics) song.pages.filter { it.file == page.file }.map { it.id }.toSet() else setOf(page.id)
        val text = if (page.isLyrics) "They go to the trash for ${LibraryStore.TRASH_DAYS} days."
        else "Its file goes to the trash for ${LibraryStore.TRASH_DAYS} days, unless another page still uses it."
        Ask(if (page.isLyrics) "Remove these lyrics?" else "Remove this page?", text, "Remove", {
            removing = null; app.library.removePages(song.id, gone)
        }, { removing = null })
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
            app.library.updateSong(song.id) { s -> s.copy(videos = s.videos.filter { it.id != video.id }, hidden = s.hidden - video.id) }
        }, { unlinking = null })
    }
    linking?.let { video ->
        var url by rememberSaveable(video.id) { mutableStateOf(video.url) }
        var name by rememberSaveable(video.id) { mutableStateOf(video.label) }
        val link = youtubeLink(url)
        Ask(if (video.url.isEmpty()) "Add YouTube link" else "Change video", "", "Save", {
            linking = null
            if (link != null) app.library.updateSong(song.id) { s ->
                val new = video.copy(url = link, label = name.trim().ifEmpty { "YouTube video" }, added = if (video.added == 0L) System.currentTimeMillis() else video.added)
                s.copy(videos = if (s.videos.any { it.id == new.id }) s.videos.map { if (it.id == new.id) new else it } else s.videos + new)
            }
        }, { linking = null }, canConfirm = link != null, body = {
            TextInput(url, { url = it }, "Link from YouTube", icon = Icons.Link, keyboard = KeyboardType.Uri, capitals = KeyboardCapitalization.None, focus = video.url.isEmpty())
            TextInput(name, { name = it }, "Name, for example Concert version")
            if (url.isNotBlank() && link == null) Text(if (musicLink(url) != null) "This belongs under Music apps, further down." else "This is not a YouTube link. In YouTube, press Share, then Copy link.", color = Ui.c.muted, style = Type.small)
        })
    }
    if (addingMusic) {
        var url by rememberSaveable { mutableStateOf("") }
        val link = musicLink(url)
        Ask("Add music link", "", "Save", { addingMusic = false; if (link != null) app.library.addLink(song.id, link) }, { addingMusic = false }, canConfirm = link != null, body = {
            TextInput(url, { url = it }, "Link to the song", icon = Icons.Link, keyboard = KeyboardType.Uri, capitals = KeyboardCapitalization.None, focus = true)
            Text(
                if (link != null) "${MusicService.of(link)?.label}. The title and cover load by themselves."
                else "Works with Spotify, Apple Music and YouTube Music. In the music app press Share, then Copy link.",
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

/** A song in a music app, as a card with its cover. The app's own cover stands in until the real one is there. */
@Composable
private fun MusicCardRow(song: Song, link: MusicLink, onOpen: () -> Unit, onLoad: () -> Unit, onRemove: () -> Unit) {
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
        MenuHost(listOf(MenuItem("Load card again", onLoad), MenuItem("Remove link", onRemove))) { IconBtn(Icons.More, "Options for $title", it) }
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
private fun AddFile(modifier: Modifier, small: Boolean, onClick: () -> Unit) =
    LineButton("Add file", onClick, modifier, small, leading = { Icon(Icons.Add, null, Modifier.size(Dim.iconSmall), Ui.c.text) })

@Composable
private fun ReorderableCollectionItemScope.TrackRow(
    song: Song, track: AudioTrack, index: Int, count: Int, shown: Boolean, onShown: (Boolean) -> Unit,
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
        Tick(shown, "${track.label} shows in setlists", onShown)
        MenuHost(
            listOfNotNull(
                MenuItem("Rename", onRename),
                MenuItem("Move earlier") { onMove(-1) }.takeIf { index > 0 },
                MenuItem("Move later") { onMove(1) }.takeIf { index < count - 1 },
                MenuItem("Delete", onDelete),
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
