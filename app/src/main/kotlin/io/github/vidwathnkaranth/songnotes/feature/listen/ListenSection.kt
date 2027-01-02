package io.github.vidwathnkaranth.songnotes.feature.listen

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.vidwathnkaranth.songnotes.LocalApp
import io.github.vidwathnkaranth.songnotes.core.design.Cover
import io.github.vidwathnkaranth.songnotes.core.design.Dim
import io.github.vidwathnkaranth.songnotes.core.design.EmptyNote
import io.github.vidwathnkaranth.songnotes.core.design.IconBtn
import io.github.vidwathnkaranth.songnotes.core.design.Icons
import io.github.vidwathnkaranth.songnotes.core.design.LineButton
import io.github.vidwathnkaranth.songnotes.core.design.LocalStillMotion
import io.github.vidwathnkaranth.songnotes.core.design.MainButton
import io.github.vidwathnkaranth.songnotes.core.design.MenuHost
import io.github.vidwathnkaranth.songnotes.core.design.MenuItem
import io.github.vidwathnkaranth.songnotes.core.design.Motion
import io.github.vidwathnkaranth.songnotes.core.design.ProgressLine
import io.github.vidwathnkaranth.songnotes.core.design.Shapes
import io.github.vidwathnkaranth.songnotes.core.design.Type
import io.github.vidwathnkaranth.songnotes.core.design.Ui
import io.github.vidwathnkaranth.songnotes.core.design.clock
import io.github.vidwathnkaranth.songnotes.core.design.count
import io.github.vidwathnkaranth.songnotes.core.design.flushEnd
import io.github.vidwathnkaranth.songnotes.core.design.overline
import io.github.vidwathnkaranth.songnotes.core.design.scrollBar
import io.github.vidwathnkaranth.songnotes.core.model.AudioTrack
import io.github.vidwathnkaranth.songnotes.core.model.Song
import io.github.vidwathnkaranth.songnotes.core.sound.NowPlaying
import kotlinx.coroutines.delay

/** Every recording in the library, in the order of the songs. A tap plays it and the ones after it. */
@Composable
fun ListenList(
    tracks: List<Pair<Song, AudioTrack>>, modifier: Modifier, padding: PaddingValues, top: (@Composable () -> Unit)?,
    onPlayer: () -> Unit, onSong: (String) -> Unit,
) {
    val sound = LocalApp.current.sound
    val now by sound.playing.collectAsStateWithLifecycle()
    val list = rememberLazyListState()
    fun play(track: AudioTrack) {
        val current = now
        if (current?.listening == true && current.track.id == track.id) { if (!current.playing) sound.playPause() }
        else sound.listen(tracks, track, shuffle = current?.listening == true && sound.queue.value.shuffled)
        onPlayer()
    }
    LazyColumn(modifier.scrollBar(list), list, padding) {
        if (top != null) item("top") { top() }
        if (tracks.isEmpty()) item("none") {
            EmptyNote("Nothing to listen to yet", "Open a song, go to Listen and press Record or Add file. Every song with a recording then shows here. Links to YouTube and music apps stay in the song.")
        } else item("head") {
            Column(Modifier.padding(bottom = Dim.m), Arrangement.spacedBy(Dim.m)) {
                val length = tracks.sumOf { it.second.durationMs }
                Text(listOfNotNull(count(tracks.size, "recording"), clock(length).takeIf { length > 0 }).joinToString(", "), color = Ui.c.muted, style = Type.small)
                Row(horizontalArrangement = Arrangement.spacedBy(Dim.m)) {
                    MainButton("Play all", { sound.listen(tracks) }, Modifier.weight(1f), Icons.Play)
                    LineButton("Shuffle", { sound.listen(tracks, shuffle = true) }, Modifier.weight(1f), leading = { Icon(Icons.Shuffle, null, Modifier.size(Dim.iconSmall), Ui.c.text) })
                }
            }
        }
        items(tracks, { (song, track) -> "${song.id} ${track.id}" }, { 0 }) { (song, track) ->
            val loaded = now?.track?.id == track.id && now?.songId == song.id
            Row(
                Modifier.fillMaxWidth().clip(Shapes.cover).clickable(onClickLabel = "Play", role = Role.Button) { play(track) }.semantics { selected = loaded }.padding(vertical = Dim.s),
                Arrangement.spacedBy(Dim.m), Alignment.CenterVertically,
            ) {
                Cover(song, Modifier.size(Dim.button), Shapes.coverSmall)
                Column(Modifier.weight(1f)) {
                    Text(song.title, color = if (loaded) Ui.c.accent else Ui.c.text, style = Type.song, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(listOfNotNull(clock(track.durationMs).takeIf { track.durationMs > 0 }, track.label).joinToString("  ·  "), color = Ui.c.muted, style = Type.small, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (loaded) Beat(now?.playing == true)
                MenuHost(
                    listOf(
                        MenuItem("Play next") { sound.addToQueue(song, track, soon = true) },
                        MenuItem("Play at the end") { sound.addToQueue(song, track, soon = false) },
                        MenuItem("Open song") { onSong(song.id) },
                    ),
                ) { IconBtn(Icons.More, "Options for ${song.title}, ${track.label}", it, flushEnd) }
            }
        }
    }
}

/** Three little bars that dance while the recording plays. */
@Composable
private fun Beat(on: Boolean) {
    val color = Ui.c.accent
    val dance = if (on && !LocalStillMotion.current) rememberInfiniteTransition().animateFloat(0f, 1f, infiniteRepeatable(tween(Motion.BEAT, easing = LinearEasing), RepeatMode.Reverse)) else null
    Box(Modifier.size(Dim.iconSmall).drawBehind {
        val wide = size.width / 5
        for (i in 0..2) {
            val share = dance?.value ?: .4f
            val high = size.height * if (i == 1) 1f - .7f * share else .3f + (.5f + i * .1f) * share
            drawRect(color, Offset(i * 2 * wide, size.height - high), Size(wide, high))
        }
    })
}

/** How far the recording is, in milliseconds. Asked a few times a second, and only while somebody can see it. */
data class Place(val at: Long = 0, val of: Long = 0) { val share get() = if (of > 0) at / of.toFloat() else 0f }

@Composable
fun rememberPlace(now: NowPlaying): State<Place> {
    val sound = LocalApp.current.sound
    val place = remember { mutableStateOf(Place(sound.position, sound.duration)) }
    LaunchedEffect(now) { while (true) { place.value = Place(sound.position, sound.duration); if (!now.playing) delay(900); delay(300) } }
    return place
}

/** The slim player at the bottom of the library. A tap opens the big one. */
@Composable
fun MiniPlayer(now: NowPlaying, song: Song, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val sound = LocalApp.current.sound
    val place by rememberPlace(now)
    Column(modifier.fillMaxWidth().background(Ui.c.card).overline().clickable(onClickLabel = "Open the player", role = Role.Button, onClick = onOpen)) {
        ProgressLine({ place.share }, height = Dim.timerLine)
        Row(Modifier.fillMaxWidth().heightIn(min = Dim.row).padding(start = Dim.m, end = Dim.s), Arrangement.spacedBy(Dim.xs), Alignment.CenterVertically) {
            Cover(song, Modifier.size(Dim.buttonSmall), Shapes.coverSmall)
            Column(Modifier.weight(1f).padding(start = Dim.s)) {
                Text(song.title, color = Ui.c.text, style = Type.song, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(now.track.label, color = Ui.c.muted, style = Type.small, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconBtn(if (now.playing) Icons.Pause else Icons.Play, if (now.playing) "Pause" else "Play", { sound.playPause() })
            if (now.playing) IconBtn(Icons.NextTrack, "Next recording", { sound.next() }) else IconBtn(Icons.Close, "Close the player", { sound.stopPlaying() })
        }
    }
}
