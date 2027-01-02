package io.github.vidwathnkaranth.songnotes.feature.listen

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.vidwathnkaranth.songnotes.LocalApp
import io.github.vidwathnkaranth.songnotes.core.design.Cover
import io.github.vidwathnkaranth.songnotes.core.design.Dim
import io.github.vidwathnkaranth.songnotes.core.design.EmptyNote
import io.github.vidwathnkaranth.songnotes.core.design.IconBtn
import io.github.vidwathnkaranth.songnotes.core.design.Icons
import io.github.vidwathnkaranth.songnotes.core.design.LineButton
import io.github.vidwathnkaranth.songnotes.core.design.LineSlider
import io.github.vidwathnkaranth.songnotes.core.design.Motion
import io.github.vidwathnkaranth.songnotes.core.design.ScreenTitle
import io.github.vidwathnkaranth.songnotes.core.design.Shapes
import io.github.vidwathnkaranth.songnotes.core.design.Type
import io.github.vidwathnkaranth.songnotes.core.design.Ui
import io.github.vidwathnkaranth.songnotes.core.design.clock
import io.github.vidwathnkaranth.songnotes.core.design.clothOf
import io.github.vidwathnkaranth.songnotes.core.model.Song
import io.github.vidwathnkaranth.songnotes.core.sound.NowPlaying
import io.github.vidwathnkaranth.songnotes.core.sound.PlayQueue
import io.github.vidwathnkaranth.songnotes.core.sound.Repeat
import io.github.vidwathnkaranth.songnotes.feature.song.moved
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/** The big player. Without [onClose] it is the right side of a tablet, where it stays open. */
@Composable
fun PlayerScreen(songs: List<Song>, onClose: (() -> Unit)?, onNotes: (String) -> Unit) {
    val sound = LocalApp.current.sound
    val playing by sound.playing.collectAsStateWithLifecycle()
    val queue by sound.queue.collectAsStateWithLifecycle()
    var upNext by rememberSaveable { mutableStateOf(false) }
    val now = playing
    val song = songs.find { it.id == now?.songId }
    if (now == null || song == null) return Box(Modifier.fillMaxSize(), Alignment.Center) { EmptyNote("Nothing is playing", "Tap a song in the list and it plays here.") }

    val cloth by animateColorAsState(clothOf(song.id).first.copy(alpha = if (Ui.c.dark) .6f else .22f), tween(Motion.PAGE))
    BoxWithConstraints(Modifier.fillMaxSize().drawBehind { drawRect(Brush.verticalGradient(listOf(cloth, Color.Transparent))) }.statusBarsPadding().navigationBarsPadding()) {
        // A phone held wide has the cover beside the buttons.
        val flat = maxHeight < Dim.medium && maxWidth > maxHeight
        val art = minOf(maxWidth - Dim.gutter * 2, if (flat) minOf(maxHeight - Dim.button - Dim.xl, maxWidth * .33f) else maxHeight * .42f, Dim.playerCover)
        Column(Modifier.fillMaxSize().padding(horizontal = Dim.gutter), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().heightIn(min = Dim.button), Arrangement.spacedBy(Dim.s), Alignment.CenterVertically) {
                if (onClose != null) IconBtn(Icons.Down, "Close the player", onClose)
                Text("Listen", Modifier.weight(1f), color = Ui.c.text, style = Type.tab, textAlign = TextAlign.Center)
                // As wide as the button on the other side, so the word stays in the middle.
                if (onClose != null) Box(Modifier.size(Dim.touch))
            }
            if (flat) Row(Modifier.weight(1f), Arrangement.spacedBy(Dim.xl), Alignment.CenterVertically) {
                Art(song, art)
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), Arrangement.spacedBy(Dim.s)) { Controls(now, song, queue, { onNotes(song.id) }) { upNext = true } }
            } else Column(Modifier.weight(1f).widthIn(max = Dim.contentMax).verticalScroll(rememberScrollState()), Arrangement.spacedBy(Dim.l, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                Art(song, art)
                Controls(now, song, queue, { onNotes(song.id) }) { upNext = true }
            }
        }
    }
    if (upNext) UpNext(queue, songs, now) { upNext = false }
}

@Composable
private fun Art(song: Song, side: Dp) = Crossfade(song.id, Modifier.size(side), tween(Motion.PAGE)) { id ->
    if (id == song.id) Cover(song, Modifier.fillMaxWidth().aspectRatio(1f), Shapes.panel)
}

@Composable
private fun Controls(now: NowPlaying, song: Song, queue: PlayQueue, onNotes: () -> Unit, onUpNext: () -> Unit) {
    val sound = LocalApp.current.sound
    val repeat by sound.repeat.collectAsStateWithLifecycle()
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Dim.m), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(song.title, Modifier.semantics { heading() }, color = Ui.c.text, style = Type.section, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(now.track.label, color = Ui.c.muted, style = Type.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (song.pages.isNotEmpty()) LineButton("Notes", onNotes, small = true, leading = { Icon(Icons.Library, null, Modifier.size(Dim.iconSmall), Ui.c.text) })
    }
    Seek(now)
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Key(Icons.PreviousTrack, "Previous recording") { sound.previous() }
        Key(Icons.Back10, "Back 10 seconds") { sound.back10() }
        Box(
            Modifier.size(Dim.stageArrow).clip(CircleShape).background(Ui.c.accent).clickable(role = Role.Button) { sound.playPause() }.semantics { contentDescription = if (now.playing) "Pause" else "Play" },
            Alignment.Center,
        ) { Icon(if (now.playing) Icons.Pause else Icons.Play, null, Modifier.size(Dim.stageArrowIcon), Ui.c.onAccent) }
        Key(Icons.Forward10, "Forward 10 seconds") { sound.forward10() }
        Key(Icons.NextTrack, "Next recording", queue.next.isNotEmpty() || repeat == Repeat.All) { sound.next() }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Dim.s)) {
        Choice(if (queue.shuffled) "Shuffle on" else "Shuffle off", Icons.Shuffle, queue.shuffled, Modifier.weight(1f)) { sound.shuffle(!queue.shuffled) }
        Choice(repeat.label, if (repeat == Repeat.One) Icons.RepeatOne else Icons.Repeat, repeat != Repeat.Off, Modifier.weight(1f)) { sound.setRepeat(Repeat.entries[(repeat.ordinal + 1) % Repeat.entries.size]) }
        Choice("Up next", Icons.Queue, false, Modifier.weight(1f), onUpNext)
    }
}

/** The line to move through the recording. The recording jumps when the finger lifts. */
@Composable
private fun Seek(now: NowPlaying) {
    val sound = LocalApp.current.sound
    val place by rememberPlace(now)
    var wanted by remember(now.track.id) { mutableStateOf<Float?>(null) }
    Column {
        LineSlider("Place in the recording", wanted ?: place.share.coerceIn(0f, 1f), 0f..1f, { wanted = it }, { wanted?.let(sound::seek); wanted = null })
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text(clock(wanted?.let { (it * place.of).toLong() } ?: place.at), color = Ui.c.muted, style = Type.small)
            Text(if (place.of > 0) clock(place.of) else "", color = Ui.c.muted, style = Type.small)
        }
    }
}

@Composable
private fun Key(icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) = Box(
    Modifier.size(Dim.button).clip(CircleShape).clickable(enabled, role = Role.Button, onClick = onClick).semantics { contentDescription = label }, Alignment.Center,
) { Icon(icon, null, Modifier.size(Dim.xxl).alpha(if (enabled) 1f else .4f), Ui.c.text) }

/** A button that says in words what it is set to. */
@Composable
private fun Choice(text: String, icon: ImageVector, on: Boolean, modifier: Modifier, onClick: () -> Unit) = Column(
    modifier.clip(Shapes.field).clickable(role = Role.Button, onClick = onClick).sizeIn(minHeight = Dim.button).padding(Dim.s),
    Arrangement.spacedBy(Dim.xs, Alignment.CenterVertically), Alignment.CenterHorizontally,
) {
    Icon(icon, null, Modifier.size(Dim.icon), if (on) Ui.c.accent else Ui.c.text)
    Text(text, color = if (on) Ui.c.accent else Ui.c.muted, style = Type.small, textAlign = TextAlign.Center, maxLines = 1)
}

/** The queue. A tap plays at once, holding and dragging changes the order. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UpNext(queue: PlayQueue, songs: List<Song>, now: NowPlaying, onClose: () -> Unit) {
    val sound = LocalApp.current.sound
    val byId = remember(songs) { songs.associateBy { it.id } }
    // What the finger has moved so far. The player hears about it when the finger lifts.
    var next by remember(queue) { mutableStateOf(queue.next) }
    val list = rememberLazyListState()
    val drag = rememberReorderableLazyListState(list) { from, to -> next = next.moved(next.indexOfFirst { it.key == from.key }, next.indexOfFirst { it.key == to.key }) }
    fun save() = sound.orderNext(next.map { it.key })
    ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Ui.c.background, contentColor = Ui.c.text) {
        LazyColumn(Modifier.fillMaxWidth(), list, PaddingValues(Dim.gutter, Dim.none, Dim.gutter, Dim.xl)) {
            item("now") {
                Column(Modifier.padding(bottom = Dim.m)) {
                    ScreenTitle("Up next")
                    Text("Now: ${listOfNotNull(byId[now.songId]?.title, now.track.label).joinToString(", ")}", color = Ui.c.accent, style = Type.small, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (next.isEmpty()) "Nothing comes after this. In the list, the three dots of a recording have Play next." else "Hold and drag to change the order.", color = Ui.c.muted, style = Type.small)
                }
            }
            itemsIndexed(next, { _, q -> q.key }) { i, q ->
                val song = byId[q.songId] ?: return@itemsIndexed
                val moves = listOfNotNull(
                    CustomAccessibilityAction("Move earlier") { next = next.moved(i, i - 1); save(); true }.takeIf { i > 0 },
                    CustomAccessibilityAction("Move later") { next = next.moved(i, i + 1); save(); true }.takeIf { i < next.lastIndex },
                )
                ReorderableItem(drag, q.key) { held ->
                    Row(
                        Modifier.fillMaxWidth().clip(Shapes.cover).background(if (held) Ui.c.card else Color.Transparent).longPressDraggableHandle(onDragStopped = { save() })
                            .clickable(onClickLabel = "Play", role = Role.Button) { sound.playFromQueue(q.key) }.semantics { customActions = moves }.padding(vertical = Dim.s),
                        Arrangement.spacedBy(Dim.m), Alignment.CenterVertically,
                    ) {
                        Cover(song, Modifier.size(Dim.buttonSmall), Shapes.coverSmall)
                        Column(Modifier.weight(1f)) {
                            Text(song.title, color = Ui.c.text, style = Type.song, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(q.track.label, color = Ui.c.muted, style = Type.small, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconBtn(Icons.Close, "Take ${song.title} out of the queue", { sound.removeFromQueue(q.key) })
                    }
                }
            }
        }
    }
}
