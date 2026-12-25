package io.github.vidwathnkaranth.songnotes.feature.song

import android.net.Uri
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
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
 */
@Composable
fun LazyGridItemScope.PageCell(
    state: ReorderableLazyGridState, id: String, number: Int, count: Int, height: Dp, uri: Uri, pdfPage: Int?, edit: Edit?,
    note: String?, menu: List<MenuItem>, onOpen: (() -> Unit)?, onMove: (Int) -> Unit, onDropped: () -> Unit,
) {
    ReorderableItem(state, id) { dragging ->
        Column(Modifier.scale(if (dragging) 1.04f else 1f)) {
            val open = if (onOpen != null) Modifier.clickable(onClickLabel = "Open notes here", role = Role.Button, onClick = onOpen) else Modifier
            PageThumb(uri, pdfPage, edit, Modifier.fillMaxWidth().height(height).longPressDraggableHandle(onDragStopped = onDropped).then(open).clearAndSetSemantics {
                contentDescription = "Page $number"
                if (onOpen != null) onClick("Open notes here") { onOpen(); true }
            })
            Row(Modifier.fillMaxWidth().heightIn(min = Dim.touch), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Page $number", color = Ui.c.text, style = Type.body)
                    if (note != null) Text(note, color = Ui.c.accent, style = Type.small)
                }
                val moves = listOfNotNull(
                    MenuItem("Move earlier") { onMove(-1) }.takeIf { number > 1 },
                    MenuItem("Move later") { onMove(1) }.takeIf { number < count },
                )
                MenuHost(moves + menu) { openMenu ->
                    Box(
                        Modifier.size(Dim.touch).draggableHandle(onDragStopped = onDropped).clip(Shapes.pill).clickable(role = Role.Button, onClick = openMenu)
                            .clearAndSetSemantics { contentDescription = "Move or change page $number"; onClick { openMenu(); true } },
                        Alignment.Center,
                    ) { Icon(Icons.Handle, null, Modifier.size(Dim.icon), Ui.c.muted) }
                }
            }
        }
    }
}

/** The dashed “Add page” place at the end. */
@Composable
fun AddCell(text: String, height: Dp, sources: List<MenuItem>) = MenuHost(sources) { open ->
    val color = Ui.c.muted
    Column(
        Modifier.fillMaxWidth().height(height).clip(Shapes.sheet).drawBehind {
            val w = Dim.stroke.toPx()
            drawRoundRect(color, style = Stroke(w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(w * 3, w * 2.4f))), cornerRadius = CornerRadius(w * 2))
        }.clickable(role = Role.Button, onClick = open),
        Arrangement.spacedBy(Dim.s, Alignment.CenterVertically), Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Add, null, Modifier.size(Dim.iconSmall), Ui.c.text)
        Text(text, color = Ui.c.text, style = Type.body)
    }
}
