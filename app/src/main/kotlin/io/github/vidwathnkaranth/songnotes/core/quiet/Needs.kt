package io.github.vidwathnkaranth.songnotes.core.quiet

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.vidwathnkaranth.songnotes.App
import io.github.vidwathnkaranth.songnotes.LocalApp
import io.github.vidwathnkaranth.songnotes.core.design.Icons

/** What the app asks the phone for. Everything else works without them. */
enum class Need(val title: String, val why: String, val missing: String, val risk: String, val icon: ImageVector, val permission: String?) {
    Quiet(
        "Do Not Disturb", "No calls or alarms while notes are open, medicine alarms too. Android opens a list: turn the app on there.",
        "Do Not Disturb isn’t allowed", "Calls can ring while you play", Icons.Moon, null,
    ),
    Microphone(
        "Microphone", "To record your class or practice.",
        "The microphone isn’t allowed", "Recording can’t start", Icons.Mic, Manifest.permission.RECORD_AUDIO,
    ),
    Notifications(
        "Notifications", "To show and stop a recording from the lock screen.",
        "Notifications aren’t allowed", "You can’t stop a recording from the lock screen", Icons.Bell, "android.permission.POST_NOTIFICATIONS",
    );

    fun given(app: App) = when {
        permission == null -> app.quiet.allowed
        this == Notifications && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU -> true
        else -> ContextCompat.checkSelfPermission(app, permission) == PackageManager.PERMISSION_GRANTED
    }
}

class Needs(val missing: List<Need>, val ask: (Need) -> Unit)

/** Looks again every time the app comes back to the front, because the user may have been in the phone's settings. */
@Composable
fun rememberNeeds(): Needs {
    val app = LocalApp.current
    val context = LocalContext.current
    fun look() = Need.entries.filter { !it.given(app) }
    var missing by remember { mutableStateOf(look()) }
    LifecycleResumeEffect(Unit) { missing = look(); onPauseOrDispose { } }
    val activity = LocalActivity.current
    var asked by remember { mutableStateOf("") }
    var askedAt by remember { mutableLongStateOf(0L) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { given ->
        missing = look()
        // After two refusals Android answers at once without asking anybody. Only its settings page helps then.
        if (!given && SystemClock.elapsedRealtime() - askedAt < 1500 && activity?.shouldShowRequestPermissionRationale(asked) != true) context.open(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
        )
    }
    return Needs(missing) { need ->
        if (need.permission == null) openQuietPermission(context)
        else { asked = need.permission; askedAt = SystemClock.elapsedRealtime(); launcher.launch(need.permission) }
    }
}

private fun Context.open(intent: Intent) = try {
    if (this !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    startActivity(intent)
    true
} catch (_: ActivityNotFoundException) { false }

fun openQuietPermission(context: Context) {
    if (!context.open(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))) {
        (context.applicationContext as App).library.say("This device has no Do Not Disturb setting for apps.")
    }
}

/** YouTube and the music apps play their own things; without the app the link opens in the browser. */
fun openLink(context: Context, url: String) {
    if (!context.open(Intent(Intent.ACTION_VIEW, Uri.parse(url)))) (context.applicationContext as App).library.say("No app on this device can open this link.")
}
