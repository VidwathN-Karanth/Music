package io.github.vidwathnkaranth.songnotes.feature.song

import io.github.vidwathnkaranth.songnotes.core.design.Segments
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.IntOffset
import io.github.vidwathnkaranth.songnotes.LocalApp
import io.github.vidwathnkaranth.songnotes.core.design.Ask
import io.github.vidwathnkaranth.songnotes.core.design.Dim
import io.github.vidwathnkaranth.songnotes.core.design.IconBtn
import io.github.vidwathnkaranth.songnotes.core.design.Icons
import io.github.vidwathnkaranth.songnotes.core.design.MainButton
import io.github.vidwathnkaranth.songnotes.core.design.ScreenTitle
import io.github.vidwathnkaranth.songnotes.core.design.Section
import io.github.vidwathnkaranth.songnotes.core.design.Shapes
import io.github.vidwathnkaranth.songnotes.core.design.Stage
import io.github.vidwathnkaranth.songnotes.core.design.TextInput
import io.github.vidwathnkaranth.songnotes.core.design.Type
import io.github.vidwathnkaranth.songnotes.core.design.Ui
import io.github.vidwathnkaranth.songnotes.core.design.flushStart
import io.github.vidwathnkaranth.songnotes.core.model.Song
import io.github.vidwathnkaranth.songnotes.core.model.isPartName
import io.github.vidwathnkaranth.songnotes.core.model.looksExtra
import io.github.vidwathnkaranth.songnotes.core.model.lyricPages
import io.github.vidwathnkaranth.songnotes.core.web.fetchLyrics
import kotlinx.coroutines.launch

/** Lyrics as a page of the song: from a website when [web], typed or pasted, or the ones already in [file]. */
@Composable
fun LyricsScreen(song: Song, file: String?, web: Boolean, onClose: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var address by rememberSaveable { mutableStateOf("") }
    // The address the text on the paper came from.
    var from by rememberSaveable { mutableStateOf("") }
    var problem by rememberSaveable { mutableStateOf<String?>(null) }
    var writing by rememberSaveable { mutableStateOf(!web || file != null) }
    var text by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    // What is in the song now, to know whether leaving loses anything. Null until it has been read.
    var saved by rememberSaveable { mutableStateOf(if (file == null) "" else null) }
    val scrolled = remember { file != null && song.pages.any { it.file == file && it.scrolls } }
    // Lyrics from a website scroll down unless the user wants pages.
    var scrolls by rememberSaveable { mutableStateOf(scrolled || web && file == null) }
    var busy by remember { mutableStateOf(false) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    val written = remember { song.pages.filter { it.file == file }.takeIf { old -> old.any { it.written } }?.size ?: 0 }
    var losing by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(file) {
        if (file != null && saved == null) {
            val old = app.library.lyrics(song, file)
            if (old == null) { app.library.say("These lyrics can’t be read."); onClose() } else { saved = old; text = TextFieldValue(old) }
        }
    }
    fun get() {
        if (busy) return
        busy = true; problem = null
        scope.launch {
            fetchLyrics(address).onSuccess { text = TextFieldValue(it); from = address; writing = true }.onFailure { problem = it.message }
            busy = false
        }
    }
    fun save() {
        if (busy) return
        busy = true
        scope.launch { if (app.library.saveLyrics(song.id, file, text.text.trim(), scrolls)) onClose() else busy = false }
    }
    fun leave() { if (saved != null && (text.text != saved || file != null && scrolls != scrolled)) leaving = true else onClose() }
    BackHandler { leave() }

    Box(Modifier.fillMaxSize().safeDrawingPadding(), Alignment.TopCenter) {
        Column(Modifier.widthIn(max = Dim.contentMax).fillMaxSize().padding(horizontal = Dim.gutter)) {
            IconBtn(Icons.Back, "Back to the song", ::leave, flushStart)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), Arrangement.spacedBy(Dim.m)) {
                ScreenTitle(if (file != null) "Edit lyrics" else if (web) "Lyrics from a website" else "Lyrics")
                if (web && file == null) {
                    Text("Web address", color = Ui.c.muted, style = Type.small)
                    TextInput(address, { address = it }, "Paste the link here", icon = Icons.Link, keyboard = KeyboardType.Uri, capitals = KeyboardCapitalization.None)
                    if (text.text.isBlank() || address != from) MainButton(if (busy) "Getting the lyrics" else "Get the lyrics", ::get, Modifier.fillMaxWidth(), enabled = address.isNotBlank() && !busy)
                    problem?.let { Text(it, color = Ui.c.record, style = Type.body) }
                }
                if (writing) {
                    if (web && file == null) Section(if (text.text.isBlank()) "Paste the text" else "Check the text")
                    val parts = remember(text.text) { lyricPages(text.text).size }
                    Text(
                        when {
                            text.text.isBlank() -> "Tap the paper, then type or paste the lyrics."
                            parts > 1 && !scrolls -> "Tap to change it, or remove lines that aren’t lyrics. It fills $parts pages."
                            else -> "Tap to change it, or remove lines that aren’t lyrics."
                        },
                        color = Ui.c.muted, style = Type.small,
                    )
                    if (web || file != null) {
                        Text("In the notes, show them as", color = Ui.c.muted, style = Type.small)
                        Segments(listOf(true to "PDF, scroll down", false to "Pages, sideways"), scrolls, { scrolls = it })
                    }
                    if (written > 0) Text("Your pencil writing stays in its place on the page. If you add or remove lines, check it afterwards.", color = Ui.c.muted, style = Type.small)
                    Paper(text) { text = it }
                }
            }
            Column(Modifier.fillMaxWidth().padding(vertical = Dim.m), horizontalAlignment = Alignment.CenterHorizontally) {
                if (writing) MainButton(if (file != null) "Save" else "Save to the song", { if (written > 0 && (scrolls != scrolled || !scrolls && lyricPages(text.text).size < written)) losing = true else save() }, Modifier.fillMaxWidth(), enabled = text.text.isNotBlank() && saved != null && !busy)
                else TextButton({ writing = true }) { Text("Paste the text myself", color = Ui.c.accent, style = Type.row) }
            }
        }
    }
    if (losing) Ask("Remove some of your writing?", "The pages get another shape, so what you wrote on them with the pencil can’t all stay.", "Save anyway", { losing = false; save() }, { losing = false })
    if (leaving) Ask("Leave without saving?", "The lyrics you see here are not in the song yet.", "Leave", { leaving = false; onClose() }, { leaving = false }, dismiss = "Stay")
}

/** The text on cream paper. Lines that look like part of the website are marked and get a cross. */
@Composable
private fun Paper(text: TextFieldValue, onChange: (TextFieldValue) -> Unit) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val extra = remember(text.text) {
        var at = 0
        text.text.split('\n').mapNotNull { line -> TextRange(at, at + line.length).also { at += line.length + 1 }.takeIf { line.isNotBlank() && looksExtra(line) } }
    }
    // For a moment after a change the layout still belongs to the old text.
    val drawn = layout?.takeIf { it.layoutInput.text.text == text.text }
    fun top(line: TextRange) = drawn!!.getLineTop(drawn.getLineForOffset(line.start))
    fun bottom(line: TextRange) = drawn!!.getLineBottom(drawn.getLineForOffset(line.end))
    val space = Dim.l
    val density = LocalDensity.current
    Box(Modifier.fillMaxWidth().clip(Shapes.card).background(Stage.lyricPaper)) {
        BasicTextField(
            text, onChange,
            Modifier.fillMaxWidth().heightIn(min = Dim.songHead).semantics { contentDescription = "Lyrics" }.drawBehind {
                if (drawn != null) extra.forEach { line ->
                    val inset = Dim.s.toPx()
                    drawRoundRect(Stage.lyricMark, Offset(inset, top(line) + space.toPx()), Size(size.width - inset * 2, bottom(line) - top(line)), CornerRadius(inset))
                }
            }.padding(PaddingValues(space, space, Dim.touch + Dim.s, space)),
            textStyle = Type.lyrics.copy(color = Stage.lyricInk), cursorBrush = SolidColor(Stage.redPen), visualTransformation = Colours,
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences), onTextLayout = { layout = it },
        )
        if (drawn != null) extra.forEach { line ->
            val y = with(density) { (space.toPx() + (top(line) + bottom(line)) / 2 - Dim.touch.toPx() / 2).toInt() }
            IconBtn(
                Icons.Close, "Remove “${text.text.substring(line.start, line.end).take(40)}”",
                { onChange(TextFieldValue(text.text.removeRange(line.start, minOf(line.end + 1, text.text.length)), TextRange(line.start))) },
                Modifier.align(Alignment.TopEnd).offset { IntOffset(0, y) }, Stage.redPen,
            )
        }
    }
}

/** Part names in red and doubtful lines in grey, without changing the text itself. */
private val Colours = VisualTransformation { text ->
    TransformedText(
        buildAnnotatedString {
            append(text)
            var at = 0
            text.text.split('\n').forEach { line ->
                if (isPartName(line)) addStyle(SpanStyle(Stage.redPen), at, at + line.length)
                else if (looksExtra(line)) addStyle(SpanStyle(Stage.lyricMuted), at, at + line.length)
                at += line.length + 1
            }
        },
        OffsetMapping.Identity,
    )
}
