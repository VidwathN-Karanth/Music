package io.github.vidwathnkaranth.songnotes.core.design

import android.app.Activity
import android.net.Uri
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import io.github.vidwathnkaranth.songnotes.LocalApp
import io.github.vidwathnkaranth.songnotes.core.storage.Incoming
import io.github.vidwathnkaranth.songnotes.core.storage.newId
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

const val SCAN_PAGE = "Scan page"

/** The ways to add pages: photos, PDF files, and Google's scanner where the device has it. */
@Composable
fun pageSources(onPages: (List<Incoming>) -> Unit): List<MenuItem> {
    val library = LocalApp.current.library
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    val give by rememberUpdatedState(onPages)
    fun take(uris: List<Uri>) { if (uris.isNotEmpty()) scope.launch { library.incoming(uris).let { if (it.isNotEmpty()) give(it) } } }

    val photos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(100), ::take)
    val files = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments(), ::take)
    val scan = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HHmm"))
            val pages = GmsDocumentScanningResult.fromActivityResultIntent(result.data)?.pages.orEmpty()
            give(pages.mapIndexed { i, page -> Incoming(newId(), page.imageUri, "Scan $time ${i + 1}.jpg") })
        }
    }
    val canScan = remember {
        activity != null && GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(activity) == ConnectionResult.SUCCESS
    }
    return buildList {
        add(MenuItem("Photos", Icons.Photos) { photos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly, isOrderedSelection = true)) })
        add(MenuItem("PDF file", Icons.Turning) { files.launch(arrayOf("application/pdf", "image/*")) })
        if (canScan) add(MenuItem(SCAN_PAGE, Icons.Scan) {
            val options = GmsDocumentScannerOptions.Builder().setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG).setGalleryImportAllowed(true).build()
            GmsDocumentScanning.getClient(options).getStartScanIntent(activity!!)
                .addOnSuccessListener { scan.launch(IntentSenderRequest.Builder(it).build()) }
                .addOnFailureListener { library.say("The scanner is not ready. Google Play services may need the internet once to fetch it.") }
        })
    }
}
