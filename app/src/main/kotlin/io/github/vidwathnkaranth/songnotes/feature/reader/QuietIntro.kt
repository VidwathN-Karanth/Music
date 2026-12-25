package io.github.vidwathnkaranth.songnotes.feature.reader

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import io.github.vidwathnkaranth.songnotes.App
import io.github.vidwathnkaranth.songnotes.R
import io.github.vidwathnkaranth.songnotes.core.design.Ask

fun openQuietPermission(context: Context) {
    try {
        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
    } catch (_: ActivityNotFoundException) {
        (context.applicationContext as App).library.say("This device has no Do Not Disturb setting for apps.")
    }
}

@Composable
fun QuietIntro(app: App) {
    val context = LocalContext.current
    fun done() = app.settings.update { it.copy(quietExplained = true) }
    val name = context.getString(R.string.app_name)
    Ask(
        title = "Silence while you play",
        text = "While notes are open, calls, notifications and alarms make no sound. " +
            "This includes medicine alarms. Settings can let alarms through.\n\n" +
            "Android needs your permission: find $name in the next list and turn it on. Reading works without it too.",
        confirm = "Open settings", onConfirm = { done(); openQuietPermission(context) },
        dismiss = "Not now", onDismiss = ::done,
    )
}
