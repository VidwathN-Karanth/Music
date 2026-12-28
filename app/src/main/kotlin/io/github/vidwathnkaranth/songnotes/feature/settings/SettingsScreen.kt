package io.github.vidwathnkaranth.songnotes.feature.settings

import android.content.Context
import android.hardware.input.InputManager
import android.view.InputDevice
import android.view.KeyEvent
import androidx.activity.compose.LocalActivity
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.vidwathnkaranth.songnotes.BuildConfig
import io.github.vidwathnkaranth.songnotes.LocalApp
import io.github.vidwathnkaranth.songnotes.MainActivity
import io.github.vidwathnkaranth.songnotes.core.design.ActionRow
import io.github.vidwathnkaranth.songnotes.core.design.Ask
import io.github.vidwathnkaranth.songnotes.core.design.Dim
import io.github.vidwathnkaranth.songnotes.core.design.flushStart
import io.github.vidwathnkaranth.songnotes.core.design.EmptyNote
import io.github.vidwathnkaranth.songnotes.core.design.IconBtn
import io.github.vidwathnkaranth.songnotes.core.design.Icons
import io.github.vidwathnkaranth.songnotes.core.design.LineButton
import io.github.vidwathnkaranth.songnotes.core.design.LineSlider
import io.github.vidwathnkaranth.songnotes.core.design.ScreenTitle
import io.github.vidwathnkaranth.songnotes.core.design.Section
import io.github.vidwathnkaranth.songnotes.core.design.Segments
import io.github.vidwathnkaranth.songnotes.core.design.SwitchRow
import io.github.vidwathnkaranth.songnotes.core.design.Type
import io.github.vidwathnkaranth.songnotes.core.design.Ui
import io.github.vidwathnkaranth.songnotes.core.design.day
import io.github.vidwathnkaranth.songnotes.core.design.underline
import io.github.vidwathnkaranth.songnotes.core.settings.Animation
import io.github.vidwathnkaranth.songnotes.core.settings.Look
import io.github.vidwathnkaranth.songnotes.core.settings.Settings
import io.github.vidwathnkaranth.songnotes.core.settings.Turning
import io.github.vidwathnkaranth.songnotes.core.storage.LibraryState
import io.github.vidwathnkaranth.songnotes.core.storage.LibraryStore
import io.github.vidwathnkaranth.songnotes.core.storage.Trashed
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
private fun Screen(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().statusBarsPadding(), Alignment.TopCenter) {
        Column(Modifier.widthIn(max = Dim.contentMax).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = Dim.gutter).padding(top = Dim.s, bottom = Dim.huge)) {
            IconBtn(Icons.Back, "Back", onBack, flushStart)
            ScreenTitle(title)
            content()
        }
    }
}

/**
 * [pickFolder] opens the folder picker, passed in because this screen may not reach another feature.
 * [askQuiet] opens Android's Do Not Disturb permission list.
 */
@Composable
fun SettingsScreen(onBack: () -> Unit, onTrash: () -> Unit, onLicences: () -> Unit, pickFolder: () -> Unit, askQuiet: () -> Unit) {
    val app = LocalApp.current
    val s = app.settings.state.collectAsStateWithLifecycle().value ?: return
    val library by app.library.state.collectAsStateWithLifecycle()
    fun set(change: (Settings) -> Settings) = app.settings.update(change)
    var learning by rememberSaveable { mutableStateOf(false) }
    var allowed by remember { mutableStateOf(app.quiet.allowed) }
    LifecycleResumeEffect(Unit) { allowed = app.quiet.allowed; onPauseOrDispose { } }
    val pedal = pedalName()
    val tablet = LocalConfiguration.current.smallestScreenWidthDp >= Dim.medium.value

    Screen("Settings", onBack) {
        Choice("Look", listOf(Look.Dark to "Concert hall", Look.Paper to "Manuscript", Look.Phone to "Follow phone"), s.look) { v -> set { it.copy(look = v) } }
        Choice("Note pages", listOf(false to "Light pages", true to "Dark pages"), s.darkPages) { v -> set { it.copy(darkPages = v) } }
        Choice("Rotation", listOf(Turning.Auto to "Auto", Turning.Portrait to "Portrait", Turning.Landscape to "Landscape"), s.turning) { v -> set { it.copy(turning = v) } }
        Choice("Page turn", listOf(Animation.Curl to "Curl", Animation.Slide to "Slide", Animation.None to "None"), s.animation) { v -> set { it.copy(animation = v) } }

        Section("Battery")
        SwitchRow("Battery saver", "Saves power, animations stay on", s.batterySaver, { v -> set { it.copy(batterySaver = v) } })

        Section("On stage")
        SwitchRow("Do Not Disturb", "While a song or setlist is open", s.quiet, { v -> set { it.copy(quiet = v) }; if (v && !allowed) askQuiet() })
        if (s.quiet && !allowed) ActionRow("Android’s permission is missing", "Without it, calls and alarms can ring. Tap to allow", askQuiet)
        SwitchRow("Let alarms ring", "Off means every alarm is silent, medicine alarms too", s.allowAlarms, { v -> set { it.copy(allowAlarms = v) } }, s.quiet)
        SwitchRow("Let starred contacts call", "Off means every call is silent", s.allowStarred, { v -> set { it.copy(allowStarred = v) } }, s.quiet)
        SwitchRow("Stage lock", "Starts when a setlist opens", s.lockSetlists, { v -> set { it.copy(lockSetlists = v) } })
        SwitchRow("Zoom while locked", "Pinch or double tap, even with Stage lock on", s.lockedZoom, { v -> set { it.copy(lockedZoom = v) } })
        var gap by remember(s.lockGapSeconds) { mutableFloatStateOf(s.lockGapSeconds) }
        Column(Modifier.fillMaxWidth().underline().padding(vertical = Dim.s)) {
            Text("Shortest time between turns", color = Ui.c.text, style = Type.row)
            Text("${String.format(Locale.getDefault(), "%.1f", gap)} seconds, while Stage lock is on", color = Ui.c.muted, style = Type.small)
            LineSlider("Shortest time between turns", gap, 0f..3f, { gap = Math.round(it * 10) / 10f }, { set { it.copy(lockGapSeconds = gap) } })
        }
        SwitchRow("Keep screen on", "While notes are open", s.keepScreenOn, { v -> set { it.copy(keepScreenOn = v) } })

        Section("Turning pages")
        SwitchRow("Swipe", "Right to left for the next page", s.swipe, { v -> set { it.copy(swipe = v) } })
        SwitchRow("Tap the edges", "Left goes back, right goes on", s.edgeTaps, { v -> set { it.copy(edgeTaps = v) } })
        SwitchRow("Half-page turn", "See the next page early", s.halfPage, { v -> set { it.copy(halfPage = v) } })
        if (tablet) SwitchRow("Two pages side by side", "When the tablet is held wide", s.twoPages, { v -> set { it.copy(twoPages = v) } })
        SwitchRow("Turn by timer", "Set the seconds in each song", s.timer, { v -> set { it.copy(timer = v) } })
        SwitchRow("Bluetooth pedal", pedal ?: "No pedal connected", s.pedal, { v -> set { it.copy(pedal = v) } })
        if (s.pedal) ActionRow("Teach the pedal", "Only needed if a pedal turns the wrong way or not at all", { learning = true })

        Section("Library folder")
        ActionRow(app.library.folderLabel(s.rootId), "Your songs, pages and recordings", pickFolder) { LineButton("Change", pickFolder, small = true) }
        val checking = (library as? LibraryState.Ready)?.checking == true
        ActionRow("Check the folder again", if (checking) "Checking…" else "After changing files outside the app", { app.library.rescan() })
        ActionRow("Trash", "Deleted things stay for ${LibraryStore.TRASH_DAYS} days", onTrash)

        Section("About")
        ActionRow("Open-source licences", "Version ${BuildConfig.VERSION_NAME}", onLicences)
    }
    if (learning) LearnPedal { learning = false }
}

@Composable
private fun <T> Choice(title: String, options: List<Pair<T, String>>, value: T, onSelect: (T) -> Unit) =
    Column(Modifier.padding(top = Dim.dot), Arrangement.spacedBy(Dim.s)) {
        Text(title, color = Ui.c.text, style = Type.row)
        Segments(options, value, onSelect)
    }

/** The first connected device that types like a keyboard, which is how nearly all pedals work. */
@Composable
private fun pedalName(): String? {
    val context = LocalContext.current
    val manager = remember { context.getSystemService(Context.INPUT_SERVICE) as InputManager }
    fun find() = manager.inputDeviceIds.toList().mapNotNull(manager::getInputDevice)
        .firstOrNull { !it.isVirtual && it.isExternal && it.supportsSource(InputDevice.SOURCE_KEYBOARD) }?.let { "Connected: ${it.name}" }
    var name by remember { mutableStateOf(find()) }
    DisposableEffect(Unit) {
        val listener = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(id: Int) { name = find() }
            override fun onInputDeviceRemoved(id: Int) { name = find() }
            override fun onInputDeviceChanged(id: Int) { name = find() }
        }
        manager.registerInputDeviceListener(listener, null)
        onDispose { manager.unregisterInputDeviceListener(listener) }
    }
    return name
}

@Composable
private fun LearnPedal(onDone: () -> Unit) {
    val app = LocalApp.current
    val activity = LocalActivity.current as MainActivity
    var next by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) {
        val handler = handler@{ key: Int, pressed: Boolean ->
            if (key in listOf(KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_POWER)) return@handler false
            if (pressed) {
                if (next == 0) next = key
                else if (key != next) {
                    val forward = next; val back = key
                    app.settings.update { it.copy(nextKeys = it.nextKeys + forward - back, previousKeys = it.previousKeys + back - forward) }
                    app.library.say("Pedal learned.")
                    onDone()
                }
            }
            true
        }
        activity.keyHandler = handler
        onDispose { if (activity.keyHandler === handler) activity.keyHandler = null }
    }
    Ask(
        "Teach the pedal", if (next == 0) "Press the pedal for the NEXT page now." else "Good. Now press the pedal for the PREVIOUS page.",
        "Standard buttons", { app.settings.update { it.copy(nextKeys = Settings.NEXT_KEYS, previousKeys = Settings.PREVIOUS_KEYS) }; onDone() }, onDone,
    )
}

@Composable
fun TrashScreen(onBack: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<Trashed>?>(null) }
    var forever by remember { mutableStateOf<List<Trashed>?>(null) }
    LaunchedEffect(Unit) { items = app.library.trash() }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = Dim.gutter)) {
        IconBtn(Icons.Back, "Back", onBack, flushStart)
        ScreenTitle("Trash")
        val list = items ?: return@Column
        if (list.isEmpty()) return@Column EmptyNote("Nothing here", "Deleted songs, setlists, pages and recordings wait here for ${LibraryStore.TRASH_DAYS} days.")
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = Dim.m)) {
            items(list, { it.name }, { 0 }) { item ->
                Row(Modifier.fillMaxWidth().heightIn(min = Dim.row).underline(), Arrangement.spacedBy(Dim.s), Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(item.title, color = Ui.c.text, style = Type.song)
                        val kind = when (item.kind) { Trashed.Kind.song -> "Song"; Trashed.Kind.setlist -> "Setlist"; Trashed.Kind.page -> "Page"; Trashed.Kind.audio -> "Recording"; Trashed.Kind.picture -> "Picture" }
                        Text("$kind, deleted ${day(item.deletedAt)}", color = Ui.c.muted, style = Type.small)
                    }
                    LineButton("Put back", { scope.launch { app.library.restore(item); items = app.library.trash() } }, small = true)
                    IconBtn(Icons.Close, "Delete ${item.title} forever", { forever = listOf(item) }, tint = Ui.c.muted)
                }
            }
        }
        LineButton("Empty the trash", { forever = list }, Modifier.fillMaxWidth().padding(bottom = Dim.l))
    }
    forever?.let { gone ->
        Ask(
            if (gone.size == 1) "Delete “${gone[0].title}” forever?" else "Delete ${gone.size} things forever?", "The files are removed from the device. This cannot be undone.", "Delete forever",
            { forever = null; scope.launch { app.library.deleteForever(gone); items = app.library.trash() } }, { forever = null },
        )
    }
}

@Composable
fun LicencesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val fonts = remember {
        listOf("OFL-playfair.txt", "OFL-figtree.txt", "OFL-kalam.txt", "OFL-noto-music.txt").joinToString("\n\n――――\n\n") { name ->
            context.assets.open("licences/$name").use { it.readBytes().decodeToString() }
        }
    }
    Screen("Licences", onBack) {
        Text(
            "Apache License 2.0: Kotlin and its libraries, AndroidX, Jetpack Compose, Media3 and Reorderable by Calvin Liang.\nhttps://www.apache.org/licenses/LICENSE-2.0\n\n" +
                "MIT License: jsoup by Jonathan Hedley, which reads lyrics from web pages.\nhttps://jsoup.org/license\n\n" +
                "Scan page uses Google’s ML Kit document scanner under the ML Kit terms. The check for updates uses Google’s Play Core library under the Play Core terms.\n\n" +
                "Fonts under the SIL Open Font License: Playfair Display, Figtree and Kalam. The treble clef comes from Noto Music.",
            Modifier.padding(vertical = Dim.l), color = Ui.c.text, style = Type.body,
        )
        Text(fonts, color = Ui.c.muted, style = Type.small)
    }
}
