package io.github.vidwathnkaranth.songnotes.core.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp

@Composable
fun IconBtn(
    icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    tint: Color = Ui.c.text, fill: Color = Color.Transparent, enabled: Boolean = true,
) {
    Box(
        modifier.size(Dim.touch).clip(CircleShape).background(fill)
            .clickable(enabled, onClickLabel = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        Alignment.Center,
    ) { Icon(icon, null, Modifier.size(Dim.icon).alpha(if (enabled) 1f else .4f), tint) }
}

/** Moves a button at the edge of a page outward, so its picture lines up with the text and not its touch area. */
val flushStart = Modifier.offset(x = (Dim.icon - Dim.touch) / 2)
val flushEnd = Modifier.offset(x = (Dim.touch - Dim.icon) / 2)

@Composable
fun MainButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, small: Boolean = false) {
    val c = Ui.c
    Row(
        modifier.heightIn(min = if (small) Dim.touch else Dim.button).alpha(if (enabled) 1f else .45f).clip(Shapes.button).background(c.accent)
            .clickable(enabled, role = Role.Button, onClick = onClick).padding(horizontal = if (small) Dim.l else Dim.xl),
        Arrangement.Center, Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.padding(end = Dim.s).size(Dim.iconSmall), c.onAccent)
        Text(text, color = c.onAccent, style = if (small) Type.segment else Type.button, textAlign = TextAlign.Center)
    }
}

/** Shows in setlists, or not. */
@Composable
fun TickMark(on: Boolean) = Box(
    Modifier.size(Dim.tick).background(if (on) Ui.c.accent else if (Ui.c.dark) Stage.veil else Ui.c.card, Shapes.sheet)
        .border(Dim.stroke, if (on) Ui.c.accent else if (Ui.c.dark) CoverInk.cream else Ui.c.muted, Shapes.sheet),
    Alignment.Center,
) { if (on) Icon(Icons.Check, null, Modifier.size(Dim.dot), Ui.c.onAccent) }

/** A bar at the right edge for as long as there is more than fits, so nobody misses what is further down. It only shows the place; the list is moved as always. */
@Composable
fun Modifier.scrollBar(list: ScrollableState): Modifier {
    val color = Ui.c.accent; val track = Ui.c.line
    return drawWithContent {
        drawContent()
        val at = list.scrollIndicatorState ?: return@drawWithContent
        val hidden = at.contentSize - at.viewportSize
        if (hidden <= 0 || at.viewportSize <= 0) return@drawWithContent
        val wide = Dim.scrollBar.toPx()
        val x = size.width - wide - Dim.xs.toPx()
        val room = size.height - 2 * Dim.s.toPx()
        val long = (room * at.viewportSize / at.contentSize).coerceAtLeast(Dim.huge.toPx()).coerceAtMost(room)
        val y = Dim.s.toPx() + (room - long) * (at.scrollOffset.toFloat() / hidden).coerceIn(0f, 1f)
        drawRoundRect(track, Offset(x, Dim.s.toPx()), Size(wide, room), CornerRadius(wide / 2))
        drawRoundRect(color, Offset(x, y), Size(wide, long), CornerRadius(wide / 2))
    }
}

/** An icon in a soft gold circle. */
@Composable
fun Medal(icon: ImageVector) = Box(Modifier.size(Dim.buttonSmall).background(Ui.c.accent.copy(alpha = .16f), CircleShape), Alignment.Center) {
    Icon(icon, null, Modifier.size(Dim.icon), Ui.c.accent)
}

@Composable
fun LineButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, small: Boolean = false,
    selected: Boolean = false, enabled: Boolean = true, leading: (@Composable () -> Unit)? = null,
) {
    val c = Ui.c
    Row(
        modifier.heightIn(min = if (small) Dim.buttonSmall else Dim.button).alpha(if (enabled) 1f else .45f).clip(Shapes.button)
            .background(if (selected) c.accent else Color.Transparent)
            .border(BorderStroke(Dim.stroke, if (selected) c.accent else c.muted), Shapes.button)
            .clickable(enabled, role = Role.Button, onClick = onClick).semantics { if (selected) this.selected = true }.padding(horizontal = Dim.m),
        Arrangement.spacedBy(Dim.s, Alignment.CenterHorizontally), Alignment.CenterVertically,
    ) {
        leading?.invoke()
        Text(text, color = if (selected) c.onAccent else c.text, style = if (small) Type.segment else Type.row, textAlign = TextAlign.Center, maxLines = 2)
    }
}

@Composable
fun RecordDot(color: Color = Ui.c.record) = Box(Modifier.size(Dim.dot).background(color, CircleShape))

/** The row of joined choices used in Settings, the reader panels and the tablet pane. */
@Composable
fun <T> Segments(
    options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier,
    track: Color = Ui.c.card, accent: Color = Ui.c.accent, onAccent: Color = Ui.c.onAccent, text: Color = Ui.c.text,
) {
    Row(modifier.fillMaxWidth().clip(Shapes.field).background(track).padding(Dim.xs).selectableGroup(), Arrangement.spacedBy(Dim.xs)) {
        options.forEach { (value, label) ->
            val on = value == selected
            val fill by animateColorAsState(if (on) accent else accent.copy(alpha = 0f), tween(Motion.QUICK), label = "segment")
            Box(
                Modifier.weight(1f).heightIn(min = Dim.touch).clip(Shapes.segment).drawBehind { drawRect(fill) }
                    .selectable(on, role = Role.RadioButton) { onSelect(value) }.padding(horizontal = Dim.xs),
                Alignment.Center,
            ) { Text(label, color = if (on) onAccent else text, style = Type.segment, textAlign = TextAlign.Center) }
        }
    }
}

@Composable
fun SwitchMark(on: Boolean, accent: Color = Ui.c.accent, onAccent: Color = Ui.c.onAccent, off: Color = Ui.c.muted) {
    val x by animateDpAsState(if (on) Dim.xl + Dim.xs / 2 else Dim.xs / 2 + Dim.xs, tween(Motion.QUICK), label = "switch")
    Box(
        Modifier.size(Dim.huge + Dim.s - Dim.hair * 2, Dim.xxl).clip(Shapes.pill).background(if (on) accent else Color.Transparent)
            .border(Dim.hair * 2, if (on) accent else off, Shapes.pill),
        Alignment.CenterStart,
    ) { Box(Modifier.offset { androidx.compose.ui.unit.IntOffset(x.roundToPx(), 0) }.size(Dim.iconSmall).background(if (on) onAccent else off, CircleShape)) }
}

@Composable
fun SwitchRow(title: String, detail: String, on: Boolean, onChange: (Boolean) -> Unit, enabled: Boolean = true) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = Dim.row).alpha(if (enabled) 1f else .45f)
            .toggleable(on, enabled, role = Role.Switch, onValueChange = onChange).underline().padding(vertical = Dim.s),
        Arrangement.spacedBy(Dim.l), Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Ui.c.text, style = Type.row)
            Text(detail, color = Ui.c.muted, style = Type.small)
        }
        SwitchMark(on)
    }
}

/** A row that opens something or runs an action. */
@Composable
fun ActionRow(title: String, detail: String?, onClick: () -> Unit, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = Dim.row).clickable(role = Role.Button, onClick = onClick).underline().padding(vertical = Dim.s),
        Arrangement.spacedBy(Dim.l), Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Ui.c.text, style = Type.row)
            if (detail != null) Text(detail, color = Ui.c.muted, style = Type.small)
        }
        trailing()
    }
}

@Composable
fun Modifier.underline(color: Color = Ui.c.line) = drawBehind {
    val h = Dim.hair.toPx()
    drawLine(color, Offset(0f, size.height - h / 2), Offset(size.width, size.height - h / 2), h)
}

@Composable
fun Modifier.overline(color: Color = Ui.c.line) = drawBehind { drawLine(color, Offset.Zero, Offset(size.width, 0f), Dim.hair.toPx()) }

@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.semantics { heading() }, color = Ui.c.text, style = Type.title)

@Composable
fun Section(text: String) =
    Text(text, Modifier.padding(top = Dim.xl).semantics { heading() }, color = Ui.c.text, style = Type.section)

@Composable
fun Tags(tags: List<String>, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.FlowRow(modifier, Arrangement.spacedBy(Dim.s), Arrangement.spacedBy(Dim.s)) {
        tags.forEach { Text(it, Modifier.background(Ui.c.accent.copy(alpha = .15f), Shapes.pill).padding(horizontal = Dim.m, vertical = Dim.xs), color = Ui.c.accent, style = Type.small) }
    }
}

@Composable
fun TextInput(
    value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier,
    fill: Color = Ui.c.field, icon: ImageVector? = null, shape: Shape = Shapes.field, keyboard: KeyboardType = KeyboardType.Text,
    capitals: KeyboardCapitalization = KeyboardCapitalization.Sentences, done: ImeAction = ImeAction.Done,
    focus: Boolean = false,
) {
    val c = Ui.c
    // Holds the cursor too, so it starts after the text and not before it.
    var typed by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    val shown = if (typed.text == value) typed else TextFieldValue(value, TextRange(value.length))
    val focuser = remember { FocusRequester() }
    if (focus) LaunchedEffect(Unit) { focuser.requestFocus() }
    BasicTextField(
        shown, { typed = it; if (it.text != value) onChange(it.text) },
        modifier.fillMaxWidth().focusRequester(focuser).semantics { contentDescription = hint },
        textStyle = Type.body.copy(color = c.text), singleLine = true, cursorBrush = SolidColor(c.accent),
        keyboardOptions = KeyboardOptions(capitals, autoCorrectEnabled = keyboard != KeyboardType.Uri, keyboardType = keyboard, imeAction = done),
    ) { field ->
        Row(
            Modifier.clip(shape).background(fill).border(Dim.hair, c.line, shape).heightIn(min = Dim.field).padding(horizontal = Dim.dot),
            Arrangement.spacedBy(Dim.s), Alignment.CenterVertically,
        ) {
            if (icon != null) Icon(icon, null, Modifier.size(Dim.iconSmall), c.muted)
            Box(Modifier.weight(1f)) {
                if (value.isEmpty()) Text(hint, color = c.muted, style = Type.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                field()
            }
            if (value.isNotEmpty() && icon == Icons.Search) {
                Icon(Icons.Close, "Clear search", Modifier.clip(CircleShape).clickable { onChange("") }.padding(Dim.s).size(Dim.iconSmall), c.muted)
            }
        }
    }
}

class MenuItem(val label: String, val icon: ImageVector? = null, val onClick: () -> Unit)

/** A button that opens a short list of actions. [anchor] receives the function that opens it. */
@Composable
fun MenuHost(items: List<MenuItem>, modifier: Modifier = Modifier, anchor: @Composable (open: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        anchor { open = true }
        DropdownMenu(open, { open = false }, containerColor = Ui.c.card, shape = Shapes.field) {
            items.forEach { item ->
                DropdownMenuItem(
                    { Text(item.label, color = Ui.c.text, style = Type.row) }, { open = false; item.onClick() },
                    Modifier.heightIn(min = Dim.touch),
                )
            }
        }
    }
}

@Composable
fun Ask(
    title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit,
    dismiss: String = "Cancel", body: (@Composable () -> Unit)? = null, canConfirm: Boolean = true,
) {
    AlertDialog(
        onDismiss,
        confirmButton = { TextButton(onConfirm, enabled = canConfirm) { Text(confirm, color = Ui.c.accent.copy(alpha = if (canConfirm) 1f else .45f), style = Type.tab) } },
        dismissButton = { TextButton(onDismiss) { Text(dismiss, color = Ui.c.text, style = Type.row) } },
        title = { Text(title, color = Ui.c.text, style = Type.section) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dim.m)) {
                if (text.isNotEmpty()) Text(text, color = Ui.c.muted, style = Type.body)
                body?.invoke()
            }
        },
        containerColor = Ui.c.card, shape = Shapes.panel,
    )
}

@Composable
fun EmptyNote(title: String, text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(horizontal = Dim.xl, vertical = Dim.huge), Arrangement.spacedBy(Dim.s), Alignment.CenterHorizontally) {
        Text(title, color = Ui.c.text, style = Type.section, textAlign = TextAlign.Center)
        Text(text, color = Ui.c.muted, style = Type.body, textAlign = TextAlign.Center)
        if (action != null) Box(Modifier.padding(top = Dim.m)) { action() }
    }
}

/** The bar at the bottom of Song and Setlist that holds the one important button. */
@Composable
fun BottomBar(content: @Composable BoxScope.() -> Unit) =
    Box(Modifier.fillMaxWidth().background(Ui.c.background).padding(horizontal = Dim.gutter, vertical = Dim.m), content = content)

/** With [at], the line slides along with the pages under the tabs: 0 is the first tab, 1 the second. */
@Composable
fun <T> Tabs(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier, at: (() -> Float)? = null) {
    val c = Ui.c
    Row(modifier.fillMaxWidth().underline().selectableGroup()) {
        options.forEachIndexed { i, (value, label) ->
            val on = value == selected
            val bar by animateColorAsState(if (on) c.accent else c.accent.copy(alpha = 0f), tween(Motion.QUICK), label = "tab")
            Box(
                Modifier.weight(1f).height(Dim.button).selectable(on, role = Role.Tab) { onSelect(value) }.drawBehind {
                    val h = Dim.tab.toPx()
                    val line = androidx.compose.ui.geometry.Size(size.width, h)
                    if (at == null) drawRect(bar, Offset(0f, size.height - h), line)
                    else if (i == 0) drawRect(c.accent, Offset(at() * size.width, size.height - h), line)
                },
                Alignment.Center,
            ) { Text(label, color = if (on) c.text else c.muted, style = Type.tab) }
        }
    }
}

@Composable
fun ProgressLine(fraction: () -> Float, modifier: Modifier = Modifier, track: Color = Ui.c.line, fill: Color = Ui.c.accent, height: Dp = Dim.xs) =
    Box(modifier.fillMaxWidth().height(height).clip(Shapes.pill).background(track).drawBehind {
        drawRect(fill, size = size.copy(width = size.width * fraction().coerceIn(0f, 1f)))
    })

@Composable
fun VerticalLine() = Box(Modifier.fillMaxHeight().width(Dim.hair).background(Ui.c.line))

/** A thin line with a round handle. [value] is the truth; the slider only reports where the finger wants it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LineSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val state = remember(range) { SliderState(value, trackRange = range) }
    SideEffect { if (state.value != value) state.value = value }
    Slider(
        state, onChange, modifier.semantics { contentDescription = label }, onValueChangeFinished = onDone,
        thumb = { Box(Modifier.size(Dim.iconSmall).background(Ui.c.accent, CircleShape)) },
        track = { ProgressLine({ (value - range.start) / (range.endInclusive - range.start) }, Modifier.fillMaxWidth()) },
    )
}
