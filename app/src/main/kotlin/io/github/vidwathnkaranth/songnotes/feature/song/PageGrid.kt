package io.github.vidwathnkaranth.songnotes.feature.song

import io.github.vidwathnkaranth.songnotes.core.design.TickMark
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.Dp
import io.github.vidwathnkaranth.songnotes.core.design.Dim
import io.github.vidwathnkaranth.songnotes.core.design.Icons
import io.github.vidwathnkaranth.songnotes.core.design.MenuHost
import io.github.vidwathnkaranth.songnotes.core.design.MenuItem
import io.github.vidwathnkaranth.songnotes.core.design.PageThumb
import io.github.vidwathnkaranth.songnotes.core.design.Shapes
import io.github.vidwathnkaranth.songnotes.core.design.Stage
import io.github.vidwathnkaranth.songnotes.core.design.Type
import io.github.vidwathnkaranth.songnotes.core.design.Ui
import io.github.vidwathnkaranth.songnotes.core.model.Edit
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.ReorderableLazyGridState

/** Moves one item, keeping everything else in its order. */
fun <T> List<T>.moved(from: Int, to: Int): List<T> =
    if (from !in indices || to !in indices) this else toMutableList().apply { add(to, removeAt(from)) }

/**
 * One page that can be dragged to a new place. Hold the picture, or drag the handle.
 * Tapping the handle opens the same moves as buttons, for TalkBack and unsteady hands.
 * With [onShown], holding also calls [onHold]. While [choosing], a small box sits in the corner and a tap on the page ticks it.
 */
@Composable
fun LazyGridItemScope.PageCell(
    state: ReorderableLazyGridState, id: String, number: Int, count: Int, height: Dp, uri: Uri, pdfPage: Int?, edit: Edit?,
    note: String?, menu: List<MenuItem>, onOpen: (() -> Unit)?, onMove: (Int) -> Unit, onDropped: () -> Unit,
    name: String = "Page $number", shown: Boolean = true, onShown: ((Boolean) -> Unit)? = null, choosing: Boolean = false, onHold: () -> Unit = {},
) {
    ReorderableItem(state, id) { dragging ->
        Column(Modifier.scale(if (dragging) 1.04f else 1f)) {
            val ticking = choosing && onShown != null
            val open = if (ticking) Modifier.toggleable(shown, role = Role.Checkbox, onValueChange = onShown)
            else if (onOpen != null) Modifier.clickable(onClickLabel = "Open notes here", role = Role.Button, onClick = onOpen) else Modifier
            Box {
                PageThumb(uri, pdfPage, edit, Modifier.fillMaxWidth().height(height).longPressDraggableHandle(onDragStarted = { onHold() }, onDragStopped = onDropped).then(open).clearAndSetSemantics {
                    contentDescription = name
                    if (onShown != null) stateDescription = if (shown) "Shows in setlists" else "Not in setlists"
                    if (ticking) {
                        role = Role.Checkbox
                        toggleableState = ToggleableState(shown)
                        onClick { onShown(!shown); true }
                    } else {
                        if (onOpen != null) onClick("Open notes here") { onOpen(); true }
                        if (onShown != null) onLongClick("Choose what shows in setlists") { onHold(); true }
                    }
                })
                // In words, not by fading the picture: a faded page looks as if its edits were lost.
                if (!shown) Text(
                    "Not in setlists",
                    Modifier.align(Alignment.BottomCenter).padding(Dim.xs).background(Stage.background.copy(alpha = .8f), Shapes.row).padding(horizontal = Dim.s).clearAndSetSemantics {},
                    color = Stage.text, style = Type.small, textAlign = TextAlign.Center,
                )
                if (ticking) Box(Modifier.align(Alignment.TopEnd).padding(Dim.xs)) { TickMark(shown) }
            }
            Row(Modifier.fillMaxWidth().heightIn(min = Dim.touch), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(name, color = if (shown) Ui.c.text else Ui.c.muted, style = Type.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (note != null) Text(note, color = Ui.c.accent, style = Type.small)
                }
                val moves = listOfNotNull(
                    MenuItem("Move earlier") { onMove(-1) }.takeIf { number > 1 },
                    MenuItem("Move later") { onMove(1) }.takeIf { number < count },
                )
                MenuHost(moves + menu) { openMenu ->
                    Box(
                        Modifier.size(Dim.touch).draggableHandle(onDragStopped = onDropped).clip(Shapes.pill).clickable(role = Role.Button, onClick = openMenu)
                            .clearAndSetSemantics { contentDescription = "Move or change $name"; onClick { openMenu(); true } },
                        Alignment.Center,
                    ) { Icon(Icons.Handle, null, Modifier.size(Dim.icon), Ui.c.muted) }
                }
            }
        }
    }
}

/** The “Add page” button at the end: a small gold circle, as high as a page so it sits beside the pages. */
@Composable
fun AddCell(text: String, height: Dp, sources: List<MenuItem>) = MenuHost(sources) { open ->
    Box(Modifier.fillMaxWidth().height(height), Alignment.Center) {
        Column(
            Modifier.clip(Shapes.card).clickable(role = Role.Button, onClick = open).padding(Dim.s),
            Arrangement.spacedBy(Dim.s), Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(Dim.touch).background(Ui.c.accent, CircleShape), Alignment.Center) { Icon(Icons.Add, null, Modifier.size(Dim.icon), Ui.c.onAccent) }
            Text(text, color = Ui.c.text, style = Type.body, textAlign = TextAlign.Center)
        }
    }
}
