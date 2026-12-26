package io.github.vidwathnkaranth.songnotes

import io.github.vidwathnkaranth.songnotes.feature.reader.PenScreen
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowCompat
import io.github.vidwathnkaranth.songnotes.feature.welcome.PermissionsScreen
import io.github.vidwathnkaranth.songnotes.feature.song.LyricsScreen
import io.github.vidwathnkaranth.songnotes.core.model.shownWith
import io.github.vidwathnkaranth.songnotes.core.model.Page
import io.github.vidwathnkaranth.songnotes.core.design.stageLight
import androidx.compose.ui.platform.LocalConfiguration
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import io.github.vidwathnkaranth.songnotes.core.design.AppTheme
import io.github.vidwathnkaranth.songnotes.core.design.Dim
import io.github.vidwathnkaranth.songnotes.core.design.flushStart
import io.github.vidwathnkaranth.songnotes.core.design.IconBtn
import io.github.vidwathnkaranth.songnotes.core.design.Icons
import io.github.vidwathnkaranth.songnotes.core.design.MainButton
import io.github.vidwathnkaranth.songnotes.core.design.Motion
import io.github.vidwathnkaranth.songnotes.core.design.ScreenTitle
import io.github.vidwathnkaranth.songnotes.core.design.Type
import io.github.vidwathnkaranth.songnotes.core.design.Ui
import io.github.vidwathnkaranth.songnotes.core.design.isDark
import io.github.vidwathnkaranth.songnotes.core.design.summary
import io.github.vidwathnkaranth.songnotes.core.design.underline
import io.github.vidwathnkaranth.songnotes.core.model.FileJson
import io.github.vidwathnkaranth.songnotes.core.model.Song
import io.github.vidwathnkaranth.songnotes.core.storage.Incoming
import io.github.vidwathnkaranth.songnotes.core.storage.LibraryState
import io.github.vidwathnkaranth.songnotes.feature.editor.EditorScreen
import io.github.vidwathnkaranth.songnotes.feature.library.HomeScreen
import io.github.vidwathnkaranth.songnotes.feature.reader.ReaderScreen
import io.github.vidwathnkaranth.songnotes.core.quiet.openQuietPermission
import io.github.vidwathnkaranth.songnotes.feature.setlist.PickSongsScreen
import io.github.vidwathnkaranth.songnotes.feature.setlist.SetlistScreen
import io.github.vidwathnkaranth.songnotes.feature.settings.LicencesScreen
import io.github.vidwathnkaranth.songnotes.feature.settings.SettingsScreen
import io.github.vidwathnkaranth.songnotes.feature.settings.TrashScreen
import io.github.vidwathnkaranth.songnotes.feature.song.ImportScreen
import io.github.vidwathnkaranth.songnotes.feature.song.FillSongScreen
import io.github.vidwathnkaranth.songnotes.feature.song.ImportSongScreen
import io.github.vidwathnkaranth.songnotes.feature.song.NewSongScreen
import io.github.vidwathnkaranth.songnotes.feature.song.SongScreen
import io.github.vidwathnkaranth.songnotes.feature.welcome.WelcomeScreen
import io.github.vidwathnkaranth.songnotes.feature.welcome.rememberFolderPicker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/** Every screen. The list of open ones is the back stack. */
@Serializable
sealed interface Route : NavKey {
    @Serializable data object Home : Route
    @Serializable data class SongPage(val id: String, val listen: Boolean = false) : Route
    /** A new song: first its name and tags, then what to put in it. */
    @Serializable data object NewSong : Route
    /** A song somebody exported, before it is added. */
    @Serializable data class ImportSong(val uri: String) : Route
    @Serializable data class FillSong(val song: String) : Route
    @Serializable data class SetlistPage(val id: String) : Route
    @Serializable data class PickSongs(val setlist: String? = null) : Route
    @Serializable data class Import(val song: String? = null) : Route
    @Serializable data class Reader(val song: String? = null, val setlist: String? = null, val page: String? = null, val place: Int = 0) : Route
    /** Lyrics in [file], or new ones, from a website when [web]. */
    @Serializable data class Lyrics(val song: String, val file: String? = null, val web: Boolean = false) : Route
    /** Writing on a page. [share] is how far down a long page is. */
    @Serializable data class Pen(val song: String, val page: String, val share: Float = 0f) : Route
    @Serializable data class Editor(val song: String, val page: String) : Route
    @Serializable data object Settings : Route
    @Serializable data object Trash : Route
    @Serializable data object Licences : Route
    /** Something arrived through Android's Share menu. */
    @Serializable data object Shared : Route
}

class MainActivity : ComponentActivity() {
    /**
     * The reader listens here, so a pedal works wherever the focus is.
     * Gets the key, and whether this is a new press and not a repeat or a release. Returns true to use it up.
     */
    var keyHandler: ((key: Int, pressed: Boolean) -> Boolean)? = null
        set(value) { field = value; listeningSince = SystemClock.uptimeMillis() }
    private var listeningSince = 0L
    private var lastPress = 0L
    val shared = MutableStateFlow<List<Uri>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) take(intent)
        val app = application as App
        setContent { CompositionLocalProvider(LocalApp provides app) { Root(this) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        take(intent)
    }

    /** What the sending app says the shared files are. */
    var sharedType: String? = null
        private set

    private fun take(intent: Intent) {
        // Opening the app again from the recent apps repeats the old intent, whose files can no longer be read.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        val uris = when (intent.action) {
            Intent.ACTION_VIEW -> listOfNotNull(intent.data)
            Intent.ACTION_SEND -> listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
            Intent.ACTION_SEND_MULTIPLE -> IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            else -> return
        }
        sharedType = intent.type
        // Only files another app offers. A file:// address could point into this app's own storage.
        shared.value = uris.filter { it.scheme == "content" && it.authority?.startsWith(packageName) != true }
    }

    /**
     * After a touch, Android keeps the first arrow or page key for itself and only its repeat or release arrives here.
     * So a press counts the first time its start time is seen, whichever part of it comes first.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val handler = keyHandler ?: return super.dispatchKeyEvent(event)
        val pressed = event.downTime != lastPress && event.downTime > listeningSince
        lastPress = event.downTime
        return handler(event.keyCode, pressed) || super.dispatchKeyEvent(event)
    }
}

private val stackSaver = listSaver<SnapshotStateList<Route>, String>(
    save = { list -> list.map { FileJson.encodeToString(Route.serializer(), it) } },
    restore = { list -> mutableStateListOf<Route>().apply { addAll(list.map { FileJson.decodeFromString(Route.serializer(), it) }) } },
)

@Composable
private fun Root(activity: MainActivity) {
    val app = LocalApp.current
    val settings = app.settings.state.collectAsStateWithLifecycle().value ?: return
    val dark = isDark(settings.look)
    val state by app.library.state.collectAsStateWithLifecycle()
    val stack = rememberSaveable(saver = stackSaver) { mutableStateListOf<Route>(Route.Home) }
    val full = stack.lastOrNull().let { it is Route.Reader || it is Route.Pen }
    val lightIcons = dark || full
    // Decided in one place, because two full screens replacing each other would switch the bars on and off in the wrong order.
    LaunchedEffect(full) {
        WindowCompat.getInsetsController(activity.window, activity.window.decorView).run {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (full) hide(WindowInsetsCompat.Type.systemBars()) else show(WindowInsetsCompat.Type.systemBars())
        }
    }
    // Again after every turn of the phone, because Android then goes back to its own colour for the clock.
    LaunchedEffect(lightIcons, LocalConfiguration.current) {
        val clear = Color.Transparent.toArgb()
        val style = if (lightIcons) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
        activity.enableEdgeToEdge(style, style)
    }
    AppTheme(dark) {
        Box(Modifier.fillMaxSize().stageLight()) {
            when (val now = state) {
                LibraryState.Starting -> Unit
                is LibraryState.NoFolder -> WelcomeScreen(now.lost)
                is LibraryState.Ready -> if (settings.setupDone) Screens(activity, now, stack) else PermissionsScreen { app.settings.update { it.copy(setupDone = true) } }
            }
            val busy by app.library.busy.collectAsStateWithLifecycle()
            AnimatedVisibility(busy != null, Modifier.align(Alignment.TopCenter).statusBarsPadding(), fadeIn(), fadeOut()) {
                LinearProgressIndicator(Modifier.fillMaxWidth(), Ui.c.accent, Ui.c.line)
            }
            val messages = remember { SnackbarHostState() }
            LaunchedEffect(Unit) { app.library.messages.collect { messages.showSnackbar(it) } }
            SnackbarHost(messages, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = Dim.navBar)) {
                Snackbar(it, containerColor = Ui.c.text, contentColor = Ui.c.background)
            }
        }
    }
}

@Composable
private fun Screens(activity: MainActivity, library: LibraryState.Ready, stack: SnapshotStateList<Route>) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    fun open(route: Route) { if (stack.lastOrNull() != route) stack.add(route) }
    // Never empties the list, however quickly Back is pressed twice.
    fun back(from: Route) { if (stack.size > 1 && stack.last() == from) stack.removeAt(stack.lastIndex) }

    val shared by activity.shared.collectAsStateWithLifecycle()
    // Never over the notes: what arrives during a song opens after it.
    val reading = stack.last().let { it is Route.Reader || it is Route.Pen }
    LaunchedEffect(shared, reading) {
        if (shared.isEmpty() || reading) return@LaunchedEffect
        val song = shared.singleOrNull()?.takeIf { "zip" in "${activity.sharedType} ${activity.contentResolver.getType(it)}" }
        if (song != null) { activity.shared.value = emptyList(); open(Route.ImportSong(song.toString())) } else open(Route.Shared)
    }

    fun edit(song: Song, page: Page) = open(if (page.isLyrics) Route.Lyrics(song.id, page.file) else Route.Editor(song.id, page.id))
    val made = rememberSaveable { mutableStateOf<String?>(null) }
    val expanded = LocalConfiguration.current.screenWidthDp >= Dim.expanded.value

    @Composable
    fun Song(song: Song, wide: Boolean, listen: Boolean = false, onBack: (() -> Unit)?) = SongScreen(
        song, wide, onBack,
        onRead = { page -> open(Route.Reader(song = song.id, page = page)) },
        onEditPage = { page -> edit(song, page) },
        onLyrics = { web -> open(Route.Lyrics(song.id, web = web)) },
        onImport = { app.draft = it; open(Route.Import(song.id)) },
        onDeleted = { onBack?.invoke() }, listen = listen,
    )

    @Composable
    fun Setlist(id: String, wide: Boolean, onBack: (() -> Unit)?) = library.setlist(id)?.let { list ->
        SetlistScreen(
            list, library.songs, wide, onBack, onStart = { open(Route.Reader(setlist = id)) }, onSong = { open(Route.Reader(setlist = id, place = it)) },
            onAdd = { open(Route.PickSongs(id)) }, onDeleted = { onBack?.invoke() },
            onCopied = { copy -> if (!wide) { onBack?.invoke(); open(Route.SetlistPage(copy)) } },
        )
    }

    val move = tween<androidx.compose.ui.unit.IntOffset>(Motion.SCREEN)
    val fade = tween<Float>(Motion.SCREEN)
    NavDisplay(
        backStack = stack,
        onBack = { if (stack.size > 1) stack.removeAt(stack.lastIndex) },
        transitionSpec = { (slideInHorizontally(move) { it / 8 } + fadeIn(fade)) togetherWith fadeOut(fade) },
        popTransitionSpec = { fadeIn(fade) togetherWith (slideOutHorizontally(move) { it / 8 } + fadeOut(fade)) },
        predictivePopTransitionSpec = { fadeIn(fade) togetherWith (slideOutHorizontally(move) { it / 8 } + fadeOut(fade)) },
        entryProvider = entryProvider {
            entry<Route.Home> {
                HomeScreen(
                    library, onSong = { open(Route.SongPage(it)) }, onSetlist = { open(Route.SetlistPage(it)) }, onSettings = { open(Route.Settings) },
                    onImport = { app.draft = it; open(Route.Import()) }, onNewSong = { open(Route.NewSong) }, onImportSong = { open(Route.ImportSong(it.toString())) }, onNewSetlist = { open(Route.PickSongs()) }, made = made,
                    detail = { song, setlist ->
                        if (song != null) library.song(song)?.let { Song(it, true, onBack = null) }
                        if (setlist != null) Setlist(setlist, true, null)
                    },
                )
            }
            entry<Route.SongPage> { r -> library.song(r.id)?.let { Song(it, false, r.listen) { back(r) } } ?: Gone { back(r) } }
            entry<Route.NewSong> { r -> NewSongScreen({ back(r) }) { id -> back(r); open(Route.SongPage(id)); open(Route.FillSong(id)) } }
            entry<Route.ImportSong> { r -> ImportSongScreen(r.uri.toUri(), library.songs, { back(r) }) { id -> back(r); open(Route.SongPage(id)) } }
            // The song page waits underneath, so skipping, saving and Back all end up there.
            entry<Route.FillSong> { r ->
                library.song(r.song)?.let { song ->
                    FillSongScreen(
                        song, onSkip = { back(r) },
                        onImport = { app.draft = it; back(r); open(Route.Import(song.id)) },
                        onLyrics = { web -> back(r); open(Route.Lyrics(song.id, web = web)) },
                        onListen = { back(r); back(Route.SongPage(song.id)); open(Route.SongPage(song.id, listen = true)) },
                    )
                } ?: Gone { back(r) }
            }
            entry<Route.SetlistPage> { r -> Setlist(r.id, false) { back(r) } ?: Gone { back(r) } }
            entry<Route.PickSongs> { r ->
                val list = r.setlist?.let(library::setlist)
                if (r.setlist != null && list == null) Gone { back(r) } else PickSongsScreen(list, library.songs, { back(r) }) { id ->
                    back(r)
                    if (list == null) if (expanded) made.value = id else open(Route.SetlistPage(id))
                }
            }
            entry<Route.Lyrics> { r -> library.song(r.song)?.let { LyricsScreen(it, r.file, r.web) { back(r) } } ?: Gone { back(r) } }
            entry<Route.Import> { r ->
                ImportScreen(r.song?.let(library::song), onClose = { back(r) }, onSaved = { id ->
                    app.draft = emptyList()
                    back(r)
                    if (r.song == null) open(Route.SongPage(id))
                })
            }
            entry<Route.Reader> { r ->
                val list = r.setlist?.let(library::setlist)
                // Places of missing songs are skipped, so the place that was tapped is counted without them.
                val songs = remember(library, r) {
                    if (r.setlist != null) list?.data?.songs.orEmpty().mapNotNull { id -> library.song(id)?.shownWith(list?.data?.shows?.get(id)) } else listOfNotNull(r.song?.let(library::song))
                }
                val start = list?.data?.songs.orEmpty().take(r.place).count { library.song(it) != null }
                ReaderScreen(songs, r.setlist != null, start, r.page, { back(r) }, onEdit = if (r.setlist == null) ::edit else null,
                    onPen = if (r.setlist == null) { song, page, share -> open(Route.Pen(song.id, page.id, share)) } else null)
            }
            entry<Route.Pen> { r ->
                val song = library.song(r.song)
                val page = song?.pages?.find { it.id == r.page }
                if (song != null && page != null) PenScreen(song, page, r.share) { back(r) } else Gone { back(r) }
            }
            entry<Route.Editor> { r ->
                val song = library.song(r.song)
                val index = song?.pages?.indexOfFirst { it.id == r.page } ?: -1
                if (song != null && index >= 0) EditorScreen(song, song.pages[index], index + 1) { back(r) } else Gone { back(r) }
            }
            entry<Route.Settings> { r ->
                val pick = rememberFolderPicker(create = false) { problem -> if (problem != null) app.library.say(problem) }
                SettingsScreen({ back(r) }, { open(Route.Trash) }, { open(Route.Licences) }, pick) { openQuietPermission(activity) }
            }
            entry<Route.Trash> { r -> TrashScreen { back(r) } }
            entry<Route.Licences> { r -> LicencesScreen { back(r) } }
            entry<Route.Shared> { r ->
                fun finish() { activity.shared.value = emptyList(); back(r) }
                SharedScreen(shared, library.songs, onClose = ::finish) { song ->
                    val audio = shared.filter { activity.contentResolver.getType(it)?.startsWith("audio/") == true }
                    val rest = shared - audio.toSet()
                    scope.launch {
                        val pages: List<Incoming> = app.library.incoming(rest)
                        finish()
                        if (song != null && audio.isNotEmpty()) app.library.addAudio(song.id, audio)
                        if (pages.isNotEmpty()) { app.draft = pages; open(Route.Import(song?.id)) } else if (song != null) open(Route.SongPage(song.id))
                    }
                }
            }
        },
    )
}

/** A screen whose song or setlist was deleted meanwhile simply closes. */
@Composable
private fun Gone(close: () -> Unit) = LaunchedEffect(Unit) { close() }

@Composable
private fun SharedScreen(uris: List<Uri>, songs: List<Song>, onClose: () -> Unit, onChosen: (Song?) -> Unit) {
    val context = LocalApp.current
    val onlyAudio = remember(uris) { uris.isNotEmpty() && uris.all { context.contentResolver.getType(it)?.startsWith("audio/") == true } }
    var chosen by remember { mutableStateOf(false) }
    fun choose(song: Song?) { if (!chosen) { chosen = true; onChosen(song) } }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = Dim.gutter), Arrangement.spacedBy(Dim.m)) {
        IconBtn(Icons.Back, "Cancel", onClose, flushStart)
        ScreenTitle(if (onlyAudio) "Add recording to" else "Add to")
        if (!onlyAudio) MainButton("A new song", { choose(null) }, Modifier.fillMaxWidth(), Icons.Add)
        if (onlyAudio && songs.isEmpty()) Text("Add a song first. Recordings belong to a song.", color = Ui.c.muted, style = Type.body)
        LazyColumn(Modifier.weight(1f)) {
            items(songs.sortedBy { it.title.lowercase() }, { it.id }, { 0 }) { song ->
                Row(Modifier.fillMaxWidth().heightIn(min = Dim.row).clickable(role = Role.Button) { choose(song) }.underline(), verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(song.title, color = Ui.c.text, style = Type.song, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(song.summary(), color = Ui.c.muted, style = Type.small)
                    }
                }
            }
        }
    }
}
