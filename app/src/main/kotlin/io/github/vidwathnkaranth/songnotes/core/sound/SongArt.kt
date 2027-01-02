package io.github.vidwathnkaranth.songnotes.core.sound

import android.graphics.Bitmap
import android.net.Uri
import androidx.media3.common.util.BitmapLoader
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import io.github.vidwathnkaranth.songnotes.core.design.THUMB_WIDTH
import io.github.vidwathnkaranth.songnotes.core.design.drawnCover
import io.github.vidwathnkaranth.songnotes.core.render.PageRenderer
import io.github.vidwathnkaranth.songnotes.core.storage.Library
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.FileNotFoundException

/** A song's cover for the lock screen and the notification: the user's own picture, or the drawn one. */
class SongArt(private val scope: CoroutineScope, private val library: Library, private val renderer: PageRenderer) : BitmapLoader {
    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        val result = SettableFuture.create<Bitmap>()
        scope.launch(Dispatchers.Default) {
            runCatching {
                val song = library.ready?.song(uri.schemeSpecificPart) ?: throw FileNotFoundException("$uri")
                // A picture that cannot be read gives way to the drawn cover. Android's own screens need a copy they can read.
                val own = song.data.picture?.let { file -> runCatching { renderer.thumb(library.uri(song, file), null, null, THUMB_WIDTH).copy(Bitmap.Config.ARGB_8888, false) }.getOrNull() }
                own ?: drawnCover(song.id, song.title, THUMB_WIDTH)
            }.fold(result::set, result::setException)
        }
        return result
    }

    // The covers inside audio files are not used: a song looks the same everywhere.
    override fun supportsMimeType(mimeType: String) = false
    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> = Futures.immediateFailedFuture(UnsupportedOperationException())

    companion object { fun uri(songId: String): Uri = Uri.fromParts("song", songId, null) }
}
