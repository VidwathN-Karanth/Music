package io.github.vidwathnkaranth.songnotes.feature.song

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.input.KeyboardCapitalization
import io.github.vidwathnkaranth.songnotes.LocalApp
import io.github.vidwathnkaranth.songnotes.core.design.BottomBar
import io.github.vidwathnkaranth.songnotes.core.design.Dim
import io.github.vidwathnkaranth.songnotes.core.design.flushStart
import io.github.vidwathnkaranth.songnotes.core.design.IconBtn
import io.github.vidwathnkaranth.songnotes.core.design.Icons
import io.github.vidwathnkaranth.songnotes.core.design.MainButton
import io.github.vidwathnkaranth.songnotes.core.design.MenuItem
import io.github.vidwathnkaranth.songnotes.core.design.ScreenTitle
import io.github.vidwathnkaranth.songnotes.core.design.TextInput
import io.github.vidwathnkaranth.songnotes.core.design.Type
import io.github.vidwathnkaranth.songnotes.core.design.Ui
import io.github.vidwathnkaranth.songnotes.core.design.count
import io.github.vidwathnkaranth.songnotes.core.design.pageSources
import io.github.vidwathnkaranth.songnotes.core.model.Song
import io.github.vidwathnkaranth.songnotes.core.render.PageRenderer.Companion.pixels
import io.github.vidwathnkaranth.songnotes.core.render.flatten
import io.github.vidwathnkaranth.songnotes.core.render.touchesEdge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sh.calvin.reorderable.rememberReorderableLazyGridState

fun tagsFrom(text: String) = text.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct()

/** Shown before anything is saved, so the page order is always the user's own choice. */
@Composable
fun ImportScreen(song: Song?, onClose: () -> Unit, onSaved: (String) -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var pages by remember { mutableStateOf(app.draft) }
    var title by rememberSaveable { mutableStateOf("") }
    var tags by rememberSaveable { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    app.draft = pages  // survives the screen being rebuilt
    val sources = pageSources { pages = pages + it }

    val cut = remember { mutableStateMapOf<String, Boolean>() }
    LaunchedEffect(pages.size) {
        pages.filter { it.pdfPage == null && it.id !in cut }.forEach { page ->
            cut[page.id] = withContext(Dispatchers.Default) {
                runCatching { app.renderer.original(page.uri, null, 1000).let { touchesEdge(flatten(it.width, it.height, it.pixels())) } }.getOrDefault(false)
            }
        }
    }

    val grid = rememberLazyGridState()
    val drag = rememberReorderableLazyGridState(grid) { from, to ->
        pages = pages.moved(pages.indexOfFirst { it.id == from.key }, pages.indexOfFirst { it.id == to.key })
    }
    val width = LocalConfiguration.current.screenWidthDp
    val columns = if (width >= Dim.expanded.value) 5 else if (width >= Dim.medium.value) 3 else 2
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        LazyVerticalGrid(
            GridCells.Fixed(columns), Modifier.weight(1f), grid, PaddingValues(Dim.gutter, Dim.s, Dim.gutter, Dim.xl),
            horizontalArrangement = Arrangement.spacedBy(Dim.l), verticalArrangement = Arrangement.spacedBy(Dim.s),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }, contentType = "head") {
                Column(verticalArrangement = Arrangement.spacedBy(Dim.m)) {
                    IconBtn(Icons.Back, "Cancel", onClose, flushStart)
                    ScreenTitle(if (song == null) "New song" else "Add to ${song.title}")
                    if (song == null) {
                        TextInput(title, { title = it }, "Title")
                        TextInput(tags, { tags = it }, "Tags, separated by commas", capitals = KeyboardCapitalization.Words)
                    }
                    Text("Check the order. Hold and drag a page to change its place.", color = Ui.c.muted, style = Type.small)
                }
            }
            itemsIndexed(pages, { _, p -> p.id }, contentType = { _, _ -> "page" }) { i, page ->
                PageCell(
                    drag, page.id, i + 1, pages.size, Dim.pageCard, page.uri, page.pdfPage, null,
                    note = if (cut[page.id] == true) "Writing touches the edge" else null,
                    menu = listOf(MenuItem("Leave out") { pages = pages - page }), onOpen = null,
                    onMove = { by -> pages = pages.moved(i, i + by) }, onDropped = {},
                )
            }
            item(contentType = "add") { AddCell("Add more", Dim.pageCard, sources) }
        }
        BottomBar {
            MainButton(
                if (song == null) "Save song" else "Add ${count(pages.size, "page")}",
                {
                    saving = true
                    scope.launch {
                        val id = if (song == null) app.library.createSong(title.trim(), tagsFrom(tags), pages)
                        else song.id.takeIf { app.library.addPages(song.id, pages) }
                        saving = false
                        if (id != null) onSaved(id)
                    }
                },
                Modifier.fillMaxWidth(), enabled = !saving && pages.isNotEmpty() && (song != null || title.isNotBlank()),
            )
        }
    }
}
