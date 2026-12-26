package io.github.vidwathnkaranth.songnotes.core.design

import io.github.vidwathnkaranth.songnotes.core.model.SongFile
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import io.github.vidwathnkaranth.songnotes.LocalApp
import io.github.vidwathnkaranth.songnotes.core.model.Edit
import io.github.vidwathnkaranth.songnotes.core.model.Song

/** Pixels. Wide enough for the biggest page card on a tablet. */
const val THUMB_WIDTH = 420

/** The real page, top part first. Blank paper shows until it is ready, never a spinner. */
@Composable
fun PageThumb(uri: Uri, pdfPage: Int?, edit: Edit?, modifier: Modifier = Modifier, onlyWhenVisible: Boolean = false) {
    val renderer = LocalApp.current.renderer
    var image by remember(uri, pdfPage, edit) {
        mutableStateOf<ImageBitmap?>(renderer.cachedThumb(uri, pdfPage, edit, THUMB_WIDTH)?.asImageBitmap())
    }
    var visible by remember { mutableStateOf(!onlyWhenVisible) }
    LaunchedEffect(uri, pdfPage, edit, visible) {
        if (visible && image == null) image = renderer.thumb(uri, pdfPage, edit, THUMB_WIDTH).asImageBitmap()
    }
    val seen = if (onlyWhenVisible) Modifier.onVisibilityChanged { if (it) visible = true } else Modifier
    Box(modifier.then(seen).clip(Shapes.page).background(Stage.paper).border(Dim.hair, Ui.c.sheetEdge, Shapes.page)) {
        image?.let { Image(it, null, Modifier.fillMaxSize(), Alignment.TopCenter, ContentScale.Crop) }
    }
}

/** A song's cover: the user's own picture, or the drawn one. [head] is the big one behind a title, darker at the top so the buttons can be seen on it. */
@Composable
fun Cover(song: Song, modifier: Modifier = Modifier, shape: Shape = Shapes.cover, head: Boolean = false) {
    val file = song.data.picture
    if (file == null) Cover(song.id, song.title, modifier, shape) else {
        val app = LocalApp.current
        val uri = app.library.uri(song, file)
        val width = if (head) THUMB_WIDTH * 3 else THUMB_WIDTH * 3 / 2
        var image by remember(uri, width) { mutableStateOf(app.renderer.cachedThumb(uri, null, null, width)?.asImageBitmap()) }
        LaunchedEffect(uri, width) { if (image == null) image = app.renderer.thumb(uri, null, null, width).asImageBitmap() }
        Box(modifier.clearAndSetSemantics { }.clip(shape).background(clothOf(song.id).second)) {
            image?.let { Image(it, null, Modifier.fillMaxSize(), Alignment.Center, ContentScale.Crop) }
            if (head) Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Stage.background.copy(alpha = .6f), .5f to Color.Transparent)))
        }
    }
}

fun count(n: Int, one: String) = if (n == 1) "1 $one" else "$n ${one}s"

/** “3 pages, lyrics, 1 recording” */
fun SongFile.contents(): String {
    val notes = pages.count { !it.isLyrics }
    return listOf(notes to "page", pages.filter { it.isLyrics }.distinctBy { it.file }.size to "lyrics", audio.size to "recording", videos.size to "video", links.size to "music link")
        .filter { it.first > 0 }.joinToString(", ") { (n, what) -> if (what == "lyrics") what else count(n, what) }
}

fun Song.summary(): String {
    val notes = pages.count { !it.isLyrics }
    return listOfNotNull(
        count(notes, "page").takeIf { notes > 0 || pages.isEmpty() }, "lyrics".takeIf { notes < pages.size },
        count(audio.size, "recording").takeIf { audio.isNotEmpty() }, count(videos.size, "video").takeIf { videos.isNotEmpty() },
    ).joinToString(", ")
}
