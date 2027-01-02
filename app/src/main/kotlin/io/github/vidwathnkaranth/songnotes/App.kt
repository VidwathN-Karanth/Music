package io.github.vidwathnkaranth.songnotes

import android.app.Application
import androidx.compose.runtime.staticCompositionLocalOf
import io.github.vidwathnkaranth.songnotes.core.quiet.Quiet
import io.github.vidwathnkaranth.songnotes.core.render.PageRenderer
import io.github.vidwathnkaranth.songnotes.core.settings.SettingsStore
import io.github.vidwathnkaranth.songnotes.core.sound.SongArt
import io.github.vidwathnkaranth.songnotes.core.sound.Sound
import io.github.vidwathnkaranth.songnotes.core.storage.Incoming
import io.github.vidwathnkaranth.songnotes.core.storage.Library
import io.github.vidwathnkaranth.songnotes.core.storage.LibraryState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Builds the few objects that live as long as the app. Screens reach them through [LocalApp]. */
class App : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    lateinit var settings: SettingsStore private set
    lateinit var renderer: PageRenderer private set
    lateinit var library: Library private set
    lateinit var sound: Sound private set
    lateinit var quiet: Quiet private set

    /** Pages chosen but not saved yet, on their way to the import screen. */
    var draft: List<Incoming> = emptyList()

    override fun onCreate() {
        super.onCreate()
        settings = SettingsStore(this, scope)
        renderer = PageRenderer(this)
        library = Library(this, scope, settings, renderer)
        sound = Sound(this, scope, library, SongArt(scope, library, renderer))
        quiet = Quiet(this, scope)

        quiet.off()
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            quiet.offNow()
            before?.uncaughtException(thread, error)
        }

        library.start()
        scope.launch {
            library.state.first { it is LibraryState.Ready && !it.checking }
            sound.rescueTakes()
            launch(Dispatchers.IO) { renderer.trimCache() }
        }
    }
}

val LocalApp = staticCompositionLocalOf<App> { error("No app") }
