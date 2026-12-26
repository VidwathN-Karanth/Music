package io.github.vidwathnkaranth.songnotes.feature.setlist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import io.github.vidwathnkaranth.songnotes.LocalApp
import io.github.vidwathnkaranth.songnotes.core.design.Dim
import io.github.vidwathnkaranth.songnotes.core.design.IconBtn
import io.github.vidwathnkaranth.songnotes.core.design.Icons
import io.github.vidwathnkaranth.songnotes.core.design.MainButton
import io.github.vidwathnkaranth.songnotes.core.design.MenuHost
import io.github.vidwathnkaranth.songnotes.core.design.MenuItem
import io.github.vidwathnkaranth.songnotes.core.design.PageThumb
import io.github.vidwathnkaranth.songnotes.core.design.ScreenTitle
import io.github.vidwathnkaranth.songnotes.core.design.TickMark
import io.github.vidwathnkaranth.songnotes.core.design.Type
import io.github.vidwathnkaranth.songnotes.core.design.Ui
import io.github.vidwathnkaranth.songnotes.core.design.count
import io.github.vidwathnkaranth.songnotes.core.design.underline
import io.github.vidwathnkaranth.songnotes.core.model.Page
import io.github.vidwathnkaranth.songnotes.core.model.Setlist
import io.github.vidwathnkaranth.songnotes.core.model.Shows
import io.github.vidwathnkaranth.songnotes.core.model.Song
import io.github.vidwathnkaranth.songnotes.core.model.copyOf
import io.github.vidwathnkaranth.songnotes.core.model.hiddenFor
import io.github.vidwathnkaranth.songnotes.core.model.pageNames
import io.github.vidwathnkaranth.songnotes.core.model.pagesFor
import io.github.vidwathnkaranth.songnotes.core.model.shownWith
import io.github.vidwathnkaranth.songnotes.feature.song.moved
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/** “Everything shows”, “Page 1, Lyrics, Page 2” or “5 of 9 pages, 1 recording”. */
fun Song.showing(shows: Shows?): String {
    val shown = shownWith(shows)
    if (shown.pages == pages && shown.audio == audio && shown.videos == videos) return "Everything shows"
    val names = pageNames()
    return listOfNotNull(
        when (shown.pages.size) {
            0 -> "No pages"
            in 1..3 -> shown.pages.joinToString(", ") { names[it.id].orEmpty() }
            else -> "${shown.pages.size} of ${count(pages.size, "page")}"
        },
        count(shown.audio.size, "recording").takeIf { shown.audio.isNotEmpty() }, count(shown.videos.size, "video").takeIf { shown.videos.isNotEmpty() },
    ).joinToString(", ")
}

/** What this setlist shows of one song, and in which order. The library keeps its own. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatShows(setlist: Setlist, song: Song, onClose: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val shows = setlist.data.shows[song.id]
    val hidden = song.hiddenFor(shows)
    val names = remember(song) { song.pageNames() }
    var pages by remember(song, shows) { mutableStateOf(song.pagesFor(shows)) }

    fun save(next: Shows?) = app.library.updateSetlist(setlist.id) { it.copy(shows = if (next == null) it.shows - song.id else it.shows + (song.id to next)) }
    fun show(id: String, on: Boolean) { val now = song.copyOf(shows); save(now.copy(hidden = if (on) now.hidden - id else now.hidden + id)) }
    fun order(next: List<Page>) {
        pages = next
        val now = song.copyOf(shows)
        val ids = next.map { it.id }
        save(now.copy(order = ids + (now.order - ids.toSet())))
    }
    fun close() { scope.launch { sheet.hide() }.invokeOnCompletion { onClose() } }

    val list = rememberLazyListState()
    val drag = rememberReorderableLazyListState(list) { from, to -> pages = pages.moved(pages.indexOfFirst { it.id == from.key }, pages.indexOfFirst { it.id == to.key }) }
    ModalBottomSheet(onClose, sheetState = sheet, containerColor = Ui.c.card, contentColor = Ui.c.text) {
        Column(Modifier.padding(horizontal = Dim.gutter).navigationBarsPadding()) {
            ScreenTitle("What shows")
            Text("${song.title} in ${setlist.title} only", Modifier.padding(bottom = Dim.m), color = Ui.c.muted, style = Type.body)
            LazyColumn(Modifier.weight(1f, fill = false), list) {
                itemsIndexed(pages, { _, p -> p.id }, { _, _ -> "page" }) { i, page ->
                    val name = names[page.id].orEmpty()
                    ReorderableItem(drag, page.id) {
                        Part(name, page.id !in hidden, { show(page.id, it) }, { PageThumb(app.library.uri(song, page.file), page.pdfPage, page.edit, Modifier.size(Dim.partWide, Dim.touch)) }) {
                            val moves = listOfNotNull(
                                MenuItem("Move earlier") { order(pages.moved(i, i - 1)) }.takeIf { i > 0 },
                                MenuItem("Move later") { order(pages.moved(i, i + 1)) }.takeIf { i < pages.lastIndex },
                            )
                            MenuHost(moves) { open -> IconBtn(Icons.Handle, "Move $name", open, Modifier.draggableHandle(onDragStopped = { order(pages) })) }
                        }
                    }
                }
                items(song.audio, { it.id }, { "listen" }) { a -> Part(a.label, a.id !in hidden, { show(a.id, it) }, { PlayMark() }) }
                items(song.videos, { it.id }, { "listen" }) { v -> Part("${v.label}, YouTube", v.id !in hidden, { show(v.id, it) }, { PlayMark() }) }
            }
            // Always there, so the list does not jump under the finger at the first change.
            TextButton({ save(null) }, Modifier.align(Alignment.CenterHorizontally), enabled = shows != null) {
                Text(if (shows != null) "Go back to the library’s choice" else "Same as in the library", color = if (shows != null) Ui.c.accent else Ui.c.muted, style = Type.row)
            }
            MainButton("Done", ::close, Modifier.fillMaxWidth().padding(vertical = Dim.m))
        }
    }
}

@Composable
private fun PlayMark() = Box(Modifier.size(Dim.partWide, Dim.touch), Alignment.Center) { Icon(Icons.Play, null, Modifier.size(Dim.iconSmall), Ui.c.accent) }

@Composable
private fun Part(name: String, on: Boolean, onChange: (Boolean) -> Unit, picture: @Composable () -> Unit, end: @Composable RowScope.() -> Unit = {}) = Row(
    Modifier.fillMaxWidth().heightIn(min = Dim.row).underline(), Arrangement.spacedBy(Dim.s), Alignment.CenterVertically,
) {
    Row(
        Modifier.weight(1f).toggleable(on, role = Role.Checkbox, onValueChange = onChange).padding(vertical = Dim.xs),
        Arrangement.spacedBy(Dim.l), Alignment.CenterVertically,
    ) {
        TickMark(on)
        Box(Modifier.alpha(if (on) 1f else .45f)) { picture() }
        Text(name, color = if (on) Ui.c.text else Ui.c.muted, style = Type.row, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    end()
}
