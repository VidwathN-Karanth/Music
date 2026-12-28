package io.github.vidwathnkaranth.songnotes.feature.welcome

import io.github.vidwathnkaranth.songnotes.core.design.Staff
import android.os.Build
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import io.github.vidwathnkaranth.songnotes.LocalApp
import io.github.vidwathnkaranth.songnotes.R
import io.github.vidwathnkaranth.songnotes.core.design.Dim
import io.github.vidwathnkaranth.songnotes.core.design.LineButton
import io.github.vidwathnkaranth.songnotes.core.design.MainButton
import io.github.vidwathnkaranth.songnotes.core.design.Shapes
import io.github.vidwathnkaranth.songnotes.core.design.Stage
import io.github.vidwathnkaranth.songnotes.core.design.Type
import io.github.vidwathnkaranth.songnotes.core.design.Ui
import io.github.vidwathnkaranth.songnotes.core.storage.SafTree
import kotlinx.coroutines.launch

/**
 * Opens Android's folder picker at Documents, or at the internal storage on Android 10. Used here and in Settings.
 * The picker of Android 10 hides the internal storage and opens at Downloads, which cannot hold a library. The intent
 * made by the storage itself brings it back.
 */
@Composable
fun rememberFolderPicker(create: Boolean, onResult: (problem: String?) -> Unit): () -> Unit {
    val library = LocalApp.current.library
    val storage = LocalContext.current.getSystemService(StorageManager::class.java)
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.data?.let { uri -> scope.launch { onResult(library.openFolder(uri, create)) } }
    }
    return {
        val intent = storage.primaryStorageVolume.createOpenDocumentTreeIntent()
        // From Android 11 on, the top of the internal storage may not be chosen.
        if (Build.VERSION.SDK_INT > Build.VERSION_CODES.Q) {
            intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI, DocumentsContract.buildDocumentUri(SafTree.AUTHORITY, "primary:Documents"))
        }
        picker.launch(intent)
    }
}

@Composable
fun WelcomeScreen(lost: Boolean) {
    var problem by rememberSaveable { mutableStateOf<String?>(null) }
    val create = rememberFolderPicker(create = true) { problem = it }
    val open = rememberFolderPicker(create = false) { problem = it }
    val wide = LocalConfiguration.current.run { screenWidthDp > screenHeightDp }

    val words = @Composable { modifier: Modifier ->
        Column(modifier) {
            Staff(Modifier.fillMaxWidth().height(Dim.staffHead), clefAt = Dim.xs)
            Text(stringResource(R.string.app_name), color = Ui.c.text, style = Type.hero)
            Text(
                problem ?: if (lost) "Your library folder can’t be opened. It may have been moved or renamed. Your files are not deleted: choose the folder again."
                else "Your notes and recordings live in a normal folder on this device. If you ever remove the app, the folder stays. Open it again and everything is back.",
                Modifier.padding(top = Dim.dot, bottom = Dim.xl), color = if (problem != null || lost) Ui.c.record else Ui.c.muted, style = Type.row,
            )
            if (lost) {
                MainButton("Open an existing library", open, Modifier.fillMaxWidth())
                Spacer(Modifier.height(Dim.m))
                LineButton("Create a new library", create, Modifier.fillMaxWidth())
            } else {
                MainButton("Create a new library", create, Modifier.fillMaxWidth())
                Spacer(Modifier.height(Dim.m))
                LineButton("Open an existing library", open, Modifier.fillMaxWidth())
            }
        }
    }
    if (wide) {
        Row(Modifier.fillMaxSize().safeDrawingPadding().padding(Dim.xl), Arrangement.spacedBy(Dim.huge), Alignment.CenterVertically) {
            Box(Modifier.weight(1f).fillMaxHeight(), Alignment.Center) { Art(Modifier.heightIn(max = Dim.welcomeArt)) }
            words(Modifier.weight(1f).widthIn(max = Dim.contentMax).verticalScroll(rememberScrollState()))
        }
    } else {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = Dim.xl).padding(bottom = Dim.xl), Arrangement.SpaceBetween, Alignment.CenterHorizontally) {
            Box(Modifier.weight(1f, fill = false).heightIn(max = Dim.welcomeArt), Alignment.Center) { Art(Modifier.padding(vertical = Dim.xxl)) }
            words(Modifier.widthIn(max = Dim.contentMax))
        }
    }
}

/** A stack of handwritten notation, the first thing a musician should recognise. */
@Composable
private fun Art(modifier: Modifier) {
    val sheet = Modifier.fillMaxHeight().aspectRatio(.78f)
    Box(modifier.clearAndSetSemantics {}, Alignment.Center) {
        Box(sheet.rotate(9f).background(Ui.c.sheet3, Shapes.sheet))
        Box(sheet.rotate(3f).background(Ui.c.sheet2, Shapes.sheet))
        val notes = remember {
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Hamsadhwani\n") }
                append("S  R  G  P  |  N  S' |\nS'  N  P  G  |  R  S |\n")
                withStyle(SpanStyle(color = Stage.redPen)) { append("G  P  N  S'  |  R'  S' |\n") }
                append("N  P  G  R  |  S  ,  ||\nP  N  S'  R' |  N  P |\nG  R  S  ,  |  ,  ,  ||")
            }
        }
        Text(
            notes,
            sheet.rotate(-4f).shadow(Dim.m, Shapes.sheet).background(Stage.paper, Shapes.sheet).border(Dim.hair, Ui.c.sheetEdge, Shapes.sheet).padding(Dim.xl),
            color = Stage.pen, style = Type.pen, softWrap = false,
        )
    }
}
