package io.github.vidwathnkaranth.songnotes.core.design

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onVisibilityChanged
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
    Box(modifier.then(seen).clip(Shapes.sheet).background(Stage.paper).border(Dim.hair, Ui.c.sheetEdge, Shapes.sheet)) {
        image?.let { Image(it, null, Modifier.fillMaxSize(), Alignment.TopCenter, ContentScale.Crop) }
    }
}

/** A song's first page with the edges of up to two more behind it. */
@Composable
fun SongSheets(song: Song, modifier: Modifier = Modifier, onlyWhenVisible: Boolean = false) {
    val library = LocalApp.current.library
    Box(modifier.padding(end = Dim.sheetStep * 2)) {
        if (song.pages.size > 2) Box(Modifier.fillMaxSize().offset(x = Dim.sheetStep * 2).background(Ui.c.sheet3, Shapes.sheet))
        if (song.pages.size > 1) Box(Modifier.fillMaxSize().offset(x = Dim.sheetStep).background(Ui.c.sheet2, Shapes.sheet))
        val page = song.pages.firstOrNull()
        if (page != null) PageThumb(library.uri(song, page.file), page.pdfPage, page.edit, Modifier.fillMaxSize(), onlyWhenVisible)
        else Box(Modifier.fillMaxSize().border(Dim.stroke, Ui.c.line, Shapes.sheet))
    }
}

fun count(n: Int, one: String) = if (n == 1) "1 $one" else "$n ${one}s"

fun Song.summary() = listOfNotNull(count(pages.size, "page"), audio.size.takeIf { it > 0 }?.let { count(it, "recording") }).joinToString(", ")
