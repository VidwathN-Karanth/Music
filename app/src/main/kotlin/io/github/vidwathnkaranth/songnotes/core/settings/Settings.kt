package io.github.vidwathnkaranth.songnotes.core.settings

import android.content.Context
import android.view.KeyEvent
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStore
import io.github.vidwathnkaranth.songnotes.core.model.FileJson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import java.io.InputStream
import java.io.OutputStream

enum class Look { Dark, Paper, Phone }
enum class Turning { Auto, Portrait, Landscape }
enum class Animation { Curl, Slide, None }
enum class Sort(val label: String) { Opened("Recently opened"), Title("Title"), Added("Recently added") }

@Serializable
data class Settings(
    // Where the library is. Lost on uninstall, which is why the folder is picked once more.
    val treeUri: String? = null,
    val rootId: String? = null,

    val look: Look = Look.Dark,
    val darkPages: Boolean = false,
    val turning: Turning = Turning.Auto,
    val animation: Animation = Animation.Curl,
    val batterySaver: Boolean = false,

    val quiet: Boolean = true,
    /** The permission screen has been seen once. */
    val setupDone: Boolean = false,
    val allowAlarms: Boolean = false,
    val allowStarred: Boolean = false,
    val lockSetlists: Boolean = true,
    /** Zoom with two fingers or a double tap while Stage lock is on. */
    val lockedZoom: Boolean = true,
    val lockGapSeconds: Float = .6f,
    val keepScreenOn: Boolean = true,

    val swipe: Boolean = true,
    val edgeTaps: Boolean = true,
    val halfPage: Boolean = false,
    val timer: Boolean = false,
    val twoPages: Boolean = false,
    val pedal: Boolean = true,
    val nextKeys: Set<Int> = NEXT_KEYS,
    val previousKeys: Set<Int> = PREVIOUS_KEYS,

    /** Null means the phone's own brightness. */
    val brightness: Float? = null,

    // The library remembers its place.
    val sort: Sort = Sort.Opened,
    val query: String = "",
    val scrollItem: Int = 0,
    val scrollOffset: Int = 0,
    val opened: Map<String, Long> = emptyMap(),
) {
    companion object {
        val NEXT_KEYS = setOf(
            KeyEvent.KEYCODE_PAGE_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_ENTER,
        )
        val PREVIOUS_KEYS = setOf(KeyEvent.KEYCODE_PAGE_UP, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_UP)
    }
}

private object SettingsFormat : Serializer<Settings> {
    override val defaultValue = Settings()
    override suspend fun readFrom(input: InputStream): Settings = try {
        FileJson.decodeFromString(Settings.serializer(), input.readBytes().decodeToString())
    } catch (e: SerializationException) {
        throw CorruptionException("Settings could not be read", e)
    }
    override suspend fun writeTo(t: Settings, output: OutputStream) =
        output.write(FileJson.encodeToString(Settings.serializer(), t).encodeToByteArray())
}

private val Context.store: DataStore<Settings> by dataStore(
    "settings.json", SettingsFormat, ReplaceFileCorruptionHandler { Settings() },
)

class SettingsStore(context: Context, private val scope: CoroutineScope) {
    private val store = context.store

    /** Null only for the first moment after launch, before the file has been read. */
    val state: StateFlow<Settings?> = store.data.stateIn(scope, SharingStarted.Eagerly, null)
    val now: Settings get() = state.value ?: Settings()

    fun update(change: (Settings) -> Settings) {
        scope.launch { store.updateData { change(it) } }
    }
}
