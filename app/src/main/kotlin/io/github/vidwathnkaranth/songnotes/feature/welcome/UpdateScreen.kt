package io.github.vidwathnkaranth.songnotes.feature.welcome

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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleStartEffect
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.install.model.UpdateAvailability
import io.github.vidwathnkaranth.songnotes.R
import io.github.vidwathnkaranth.songnotes.core.design.Dim
import io.github.vidwathnkaranth.songnotes.core.design.MainButton
import io.github.vidwathnkaranth.songnotes.core.design.ScreenTitle
import io.github.vidwathnkaranth.songnotes.core.design.Staff
import io.github.vidwathnkaranth.songnotes.core.design.Type
import io.github.vidwathnkaranth.songnotes.core.design.Ui
import io.github.vidwathnkaranth.songnotes.core.quiet.openLink

/**
 * True once the Play Store has a newer version for this phone. The app asks the Play Store on the phone and does not go online itself.
 * No answer means false: without internet, or when the app did not come from the Play Store, it must still open.
 */
@Composable
fun rememberUpdateNeeded(): Boolean {
    val context = LocalContext.current
    var needed by remember { mutableStateOf(false) }
    LifecycleStartEffect(Unit) {
        AppUpdateManagerFactory.create(context.applicationContext).appUpdateInfo
            .addOnSuccessListener { needed = it.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE }
        onStopOrDispose { }
    }
    return needed
}

/** Takes the place of the library until the app is updated. */
@Composable
fun UpdateScreen() {
    val context = LocalContext.current
    Box(Modifier.fillMaxSize().safeDrawingPadding(), Alignment.TopCenter) {
        Column(Modifier.widthIn(max = Dim.contentMax).fillMaxSize()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Staff(Modifier.fillMaxWidth().height(Dim.staffHead + Dim.xl), gap = Dim.m)
                Column(Modifier.padding(horizontal = Dim.gutter), Arrangement.spacedBy(Dim.m)) {
                    ScreenTitle("Time to update")
                    Text("A new version of ${stringResource(R.string.app_name)} is out. Update it to go on. Your songs, notes and setlists stay as they are.", color = Ui.c.muted, style = Type.body)
                }
            }
            MainButton("Update in the Play Store", { openLink(context, "https://play.google.com/store/apps/details?id=${context.packageName}") }, Modifier.fillMaxWidth().padding(horizontal = Dim.gutter, vertical = Dim.m))
        }
    }
}
