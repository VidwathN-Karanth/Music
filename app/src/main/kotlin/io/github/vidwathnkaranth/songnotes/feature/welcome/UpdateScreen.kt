package io.github.vidwathnkaranth.songnotes.feature.welcome

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.install.model.UpdateAvailability
import io.github.vidwathnkaranth.songnotes.BuildConfig
import io.github.vidwathnkaranth.songnotes.R
import io.github.vidwathnkaranth.songnotes.core.design.Dim
import io.github.vidwathnkaranth.songnotes.core.design.MainButton
import io.github.vidwathnkaranth.songnotes.core.design.ProgressLine
import io.github.vidwathnkaranth.songnotes.core.design.ScreenTitle
import io.github.vidwathnkaranth.songnotes.core.design.Staff
import io.github.vidwathnkaranth.songnotes.core.design.Type
import io.github.vidwathnkaranth.songnotes.core.design.Ui
import io.github.vidwathnkaranth.songnotes.core.quiet.openLink
import io.github.vidwathnkaranth.songnotes.core.web.AppFile
import io.github.vidwathnkaranth.songnotes.core.web.fetchUpdate
import io.github.vidwathnkaranth.songnotes.core.web.findUpdate
import java.io.File
import java.io.IOException
import kotlinx.coroutines.launch

/** A newer version of the app. [file] is null when it waits in the Play Store. */
class Update(val file: AppFile?)

/** Where an update waits for Android's installer. Other apps may read only this folder of the app. */
private fun Context.updateFile() = File(File(cacheDir, "export"), "update.apk")

private const val HOUR = 60 * 60 * 1000L

/**
 * The newer version, once there is one. An app from the Play Store asks the Play Store on the phone; any other copy asks GitHub, at most once an hour.
 * No answer means null: without internet the app must still open.
 */
@Composable
fun rememberUpdate(): Update? {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var update by remember { mutableStateOf<Update?>(null) }
    var askedAt by remember { mutableLongStateOf(-HOUR) }
    LifecycleStartEffect(Unit) {
        @Suppress("DEPRECATION") // The new call needs Android 11.
        val fromStore = context.packageManager.getInstallerPackageName(context.packageName) == "com.android.vending"
        val now = SystemClock.elapsedRealtime()
        if (fromStore) AppUpdateManagerFactory.create(context).appUpdateInfo
            .addOnSuccessListener { update = if (it.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE) Update(null) else null }
        // A debug build is another app for Android, so a release can't replace it.
        else if (!BuildConfig.DEBUG && update == null && now - askedAt >= HOUR) {
            askedAt = now
            scope.launch { update = findUpdate(BuildConfig.VERSION_NAME)?.let(::Update) }
        }
        onStopOrDispose { }
    }
    return update
}

/** Takes the place of the library until the app is updated. [onSkip] opens the library this once. */
@Composable
fun UpdateScreen(update: Update, onSkip: () -> Unit) {
    val context = LocalContext.current
    val name = stringResource(R.string.app_name)
    val progress = remember { mutableFloatStateOf(0f) }
    var ready by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var tries by remember { mutableIntStateOf(0) }
    var opened by remember { mutableIntStateOf(0) }
    fun install() {
        opened++
        val uri = FileProvider.getUriForFile(context, context.packageName + ".export", context.updateFile())
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try { context.startActivity(intent) } catch (_: ActivityNotFoundException) { ready = false; failed = true }
    }
    if (update.file != null) LaunchedEffect(update, tries) {
        failed = false
        try {
            fetchUpdate(update.file, context.updateFile()) { progress.floatValue = it }
            val new = context.packageManager.getPackageArchiveInfo(context.updateFile().path, 0)
            if (new == null || new.packageName != context.packageName || PackageInfoCompat.getLongVersionCode(new) <= BuildConfig.VERSION_CODE) throw IOException("Not an update of this app")
            ready = true
            install()
        } catch (_: IOException) { failed = true }
    }
    Box(Modifier.fillMaxSize().safeDrawingPadding(), Alignment.TopCenter) {
        Column(Modifier.widthIn(max = Dim.contentMax).fillMaxSize()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Staff(Modifier.fillMaxWidth().height(Dim.staffHead + Dim.xl), gap = Dim.m)
                Column(Modifier.padding(horizontal = Dim.gutter), Arrangement.spacedBy(Dim.m)) {
                    ScreenTitle("Time to update")
                    Text("A new version of $name is out. ${if (update.file == null) "Update it to go on. " else ""}Your songs, notes and setlists stay as they are.", color = Ui.c.muted, style = Type.body)
                    if (failed) Text("The update could not be downloaded. Check your internet connection and try again.", color = Ui.c.record, style = Type.body)
                    else if (ready) Text("Android asks you to confirm. The first time it may also ask you to allow $name to install apps: turn that on, then go back.", color = Ui.c.text, style = Type.body)
                    else if (update.file != null) {
                        Text("Downloading the update", color = Ui.c.text, style = Type.body)
                        ProgressLine({ progress.floatValue })
                    }
                }
            }
            Column(Modifier.padding(horizontal = Dim.gutter, vertical = Dim.m)) {
                // Someone whose update does not work must still reach the notes, perhaps minutes before a concert.
                if (failed || opened > 1) TextButton(onSkip, Modifier.fillMaxWidth()) { Text("Open without updating this time", color = Ui.c.accent, style = Type.tab) }
                when {
                    update.file == null -> MainButton("Update in the Play Store", { openLink(context, "https://play.google.com/store/apps/details?id=${context.packageName}") }, Modifier.fillMaxWidth())
                    failed -> MainButton("Try again", { tries++ }, Modifier.fillMaxWidth())
                    ready -> MainButton("Install the update", { install() }, Modifier.fillMaxWidth())
                }
            }
        }
    }
}
