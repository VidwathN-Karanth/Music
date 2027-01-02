package io.github.vidwathnkaranth.songnotes.core.sound

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.core.app.ServiceCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.CacheBitmapLoader
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import io.github.vidwathnkaranth.songnotes.App
import io.github.vidwathnkaranth.songnotes.MainActivity
import io.github.vidwathnkaranth.songnotes.R
import io.github.vidwathnkaranth.songnotes.core.model.AudioTrack
import io.github.vidwathnkaranth.songnotes.core.model.Song
import io.github.vidwathnkaranth.songnotes.core.storage.Library
import io.github.vidwathnkaranth.songnotes.core.storage.LibraryState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * What is loaded in the player. [playing] is false while paused. [jump] changes when the place in the recording jumps.
 * [listening]: started in the Listen section, so it goes on while other songs are opened.
 */
data class NowPlaying(val songId: String, val track: AudioTrack, val playing: Boolean, val listening: Boolean = false, val jump: Int = 0)
data class NowRecording(val songId: String, val startedAt: Long)

/**
 * Playing and recording. Nothing here ever starts by itself: [toggle], [listen] and [startRecording] are only
 * called from a button. Call everything from the main thread.
 */
class Sound(private val context: Context, private val scope: CoroutineScope, private val library: Library, private val art: SongArt) {
    private val _playing = MutableStateFlow<NowPlaying?>(null)
    val playing: StateFlow<NowPlaying?> = _playing.asStateFlow()
    private val _queue = MutableStateFlow(PlayQueue())
    /** What plays now and after it. Empty while nothing is loaded. */
    val queue: StateFlow<PlayQueue> = _queue.asStateFlow()
    private val _repeat = MutableStateFlow(Repeat.Off)
    val repeat: StateFlow<Repeat> = _repeat.asStateFlow()
    private val _recording = MutableStateFlow<NowRecording?>(null)
    val recording: StateFlow<NowRecording?> = _recording.asStateFlow()

    private var player: ExoPlayer? = null
    /** Shows the player to Android: the lock screen, headphones and the notification. */
    var session: MediaSession? = null
        private set
    private var keys = 0L
    private var failed = 0
    val position get() = player?.currentPosition ?: 0
    val duration get() = player?.duration?.takeIf { it > 0 } ?: _playing.value?.track?.durationMs ?: 0

    init {
        // A recording that was renamed or deleted in the library changes in the queue too.
        scope.launch { library.state.collect { if (it is LibraryState.Ready && player != null) follow(it.songs) } }
    }

    // ---- playing ----

    /** One recording alone, from the song it belongs to. It stops when another song is opened. */
    fun toggle(song: Song, track: AudioTrack) {
        if (_playing.value?.track?.id == track.id && player != null) playPause()
        else start(PlayQueue(queued(listOf(song to track))), listening = false)
    }

    /** The Listen section: [tracks] one after another, beginning with [from], or in a mixed order. */
    fun listen(tracks: List<Pair<Song, AudioTrack>>, from: AudioTrack? = null, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        val items = queued(tracks)
        val at = if (from != null) tracks.indexOfFirst { it.second.id == from.id }.coerceAtLeast(0) else if (shuffle) items.indices.random() else 0
        start(PlayQueue(items, at).shuffle(shuffle), listening = true)
    }

    private fun queued(tracks: List<Pair<Song, AudioTrack>>) = tracks.map { (song, track) -> Queued(keys++, song.id, track) }

    private fun start(new: PlayQueue, listening: Boolean) {
        val now = new.now ?: return
        val p = player ?: newPlayer().also { player = it }
        failed = 0
        // A single recording plays once. The choice made in the Listen section stays for the next time there.
        p.repeatMode = if (listening) modeOf(_repeat.value) else Player.REPEAT_MODE_OFF
        _queue.value = new
        _playing.value = NowPlaying(now.songId, now.track, true, listening)
        p.setMediaItems(new.items.map(::item), new.at, 0)
        p.prepare()
        p.play()
    }

    private fun item(q: Queued): MediaItem {
        val song = library.ready?.song(q.songId)
        val about = MediaMetadata.Builder().setTitle(song?.title).setArtist(q.track.label).setArtworkUri(SongArt.uri(q.songId)).build()
        return MediaItem.Builder().setMediaId("${q.key}").setUri(song?.let { library.uri(it, q.track.file) }).setMediaMetadata(about).build()
    }

    private fun newPlayer() = ExoPlayer.Builder(context).setAudioAttributes(
        AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true,
    ).setHandleAudioBecomingNoisy(true).setWakeMode(C.WAKE_MODE_LOCAL).setSeekBackIncrementMs(SKIP).setSeekForwardIncrementMs(SKIP).build().apply {
        addListener(object : Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) { if (playWhenReady) keepPlaying(); update() }
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) failed = 0
                // The end of the queue: back to its beginning, waiting for Play.
                if (state == Player.STATE_ENDED) { pause(); seekTo(0, 0) }
                update()
            }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                mediaItem?.mediaId?.toLongOrNull()?.let { key -> _queue.update { it.playing(key) } }
                update()
            }
            override fun onPositionDiscontinuity(old: Player.PositionInfo, new: Player.PositionInfo, reason: Int) {
                _playing.update { it?.copy(jump = it.jump + 1) }
            }
            override fun onPlayerError(error: PlaybackException) = skipBroken()
        })
        session = MediaSession.Builder(context, this).setBitmapLoader(CacheBitmapLoader(art)).setSessionActivity(openApp(context)).setMediaButtonPreferences(
            listOf(
                // Previous and next keep their place beside Play. These two go outside them.
                CommandButton.Builder(CommandButton.ICON_SKIP_BACK_10).setDisplayName("Back 10 seconds").setPlayerCommand(Player.COMMAND_SEEK_BACK).setSlots(CommandButton.SLOT_BACK_SECONDARY, CommandButton.SLOT_OVERFLOW).build(),
                CommandButton.Builder(CommandButton.ICON_SKIP_FORWARD_10).setDisplayName("Forward 10 seconds").setPlayerCommand(Player.COMMAND_SEEK_FORWARD).setSlots(CommandButton.SLOT_FORWARD_SECONDARY, CommandButton.SLOT_OVERFLOW).build(),
            ),
        ).build()
    }

    private fun keepPlaying() {
        try {
            context.startService(Intent(context, PlayerService::class.java))
        } catch (_: IllegalStateException) {
            // Started from the background, which Android refuses. The music plays while the app stays open.
        }
    }

    /** A missing or damaged file must not end the whole queue. After three in a row something else is wrong, such as a removed memory card. */
    private fun skipBroken() {
        val p = player ?: return
        val more = p.hasNextMediaItem() && p.repeatMode != Player.REPEAT_MODE_ONE
        if (!more || ++failed >= 3) {
            library.say("This recording could not be played. Its file may be missing or damaged.")
            return stopPlaying()
        }
        library.say("“${_playing.value?.track?.label}” was skipped. Its file may be missing or damaged.")
        p.seekToNextMediaItem()
        p.prepare()
    }

    private fun update() {
        val p = player ?: return
        val now = _queue.value.now ?: return
        _playing.update { it?.copy(songId = now.songId, track = now.track, playing = p.playWhenReady && p.playbackState != Player.STATE_ENDED) }
    }

    fun playPause() { player?.run { if (playWhenReady) pause() else play() } }
    fun seek(fraction: Float) { player?.seekTo((duration * fraction).toLong()) }
    fun seekTo(ms: Long) { player?.seekTo(ms) }
    fun back10() { player?.seekBack() }
    fun forward10() { player?.seekForward() }

    /** Like every music app: the beginning of this recording first, and the one before it when pressed right away. */
    fun previous() { player?.seekToPrevious() }
    fun next() { player?.seekToNextMediaItem() }

    fun playFromQueue(key: Long) {
        player?.seekTo(_queue.value.items.indexOfFirst { it.key == key }.takeIf { it >= 0 } ?: return, 0)
        player?.play()
    }

    fun setRepeat(to: Repeat) {
        _repeat.value = to
        player?.repeatMode = modeOf(to)
        _playing.update { it?.copy(listening = true) }
    }

    private fun modeOf(repeat: Repeat) = when (repeat) {
        Repeat.Off -> Player.REPEAT_MODE_OFF
        Repeat.All -> Player.REPEAT_MODE_ALL
        Repeat.One -> Player.REPEAT_MODE_ONE
    }

    fun shuffle(on: Boolean) = arrange(_queue.value.shuffle(on))
    fun removeFromQueue(key: Long) = arrange(_queue.value.without(key))
    fun orderNext(keys: List<Long>) = arrange(_queue.value.orderNext(keys))

    /** [soon]: right after this one. Otherwise at the end. Starts playing when nothing is loaded. */
    fun addToQueue(song: Song, track: AudioTrack, soon: Boolean) {
        if (player == null) return listen(listOf(song to track))
        arrange(_queue.value.add(queued(listOf(song to track)), soon))
        _playing.update { it?.copy(listening = true) }
    }

    /** Puts everything around the recording that plays now into the new order, without a gap in the sound. */
    private fun arrange(new: PlayQueue) {
        val p = player ?: return
        if (new.items != _queue.value.items) {
            val at = p.currentMediaItemIndex
            p.removeMediaItems(at + 1, p.mediaItemCount)
            p.removeMediaItems(0, at)
            p.addMediaItems(new.next.map(::item))
            p.addMediaItems(0, new.items.take(new.at).map(::item))
        }
        _queue.value = new
    }

    private fun follow(songs: List<Song>) {
        val old = _queue.value
        val new = old.refreshed(songs) ?: return stopPlaying()
        if (new == old) return
        if (new.items.size < old.items.size) arrange(new) else _queue.value = new
        update()
    }

    fun stopPlaying() {
        _playing.value = null
        _queue.value = PlayQueue()
        context.stopService(Intent(context, PlayerService::class.java))
        session?.release()
        session = null
        player?.release()
        player = null
    }

    /** Opening a different song ends a recording that was started inside a song. What was started in the Listen section goes on. */
    fun openedSong(id: String) { if (_playing.value?.let { it.songId != id && !it.listening } == true) stopPlaying() }

    // ---- recording ----

    private var recorder: MediaRecorder? = null
    private var take: File? = null
    private val takes get() = File(context.filesDir, "takes").apply { mkdirs() }

    fun startRecording(songId: String) {
        if (recorder != null) return
        stopPlaying()
        val name = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HHmm"))
        // A plain AAC stream stays playable even when the app dies halfway. It becomes .m4a at the end.
        val file = File(takes, "$songId~$name.aac")
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
        try {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.AAC_ADTS)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioSamplingRate(44_100)
            r.setAudioEncodingBitRate(160_000)
            r.setOutputFile(file)
            r.setOnErrorListener { _, _, _ -> stopRecording() }
            r.prepare()
            r.start()
        } catch (_: Exception) {
            r.release()
            file.delete()
            library.say("Recording could not start. Another app may be using the microphone.")
            return
        }
        recorder = r
        take = file
        _recording.value = NowRecording(songId, SystemClock.elapsedRealtime())
        keepAlive()
    }

    fun stopRecording() {
        val r = recorder ?: return
        val file = take
        recorder = null
        take = null
        _recording.value = null
        scope.launch(Dispatchers.IO) {
            runCatching { r.stop() }  // throws when nothing was recorded yet; the empty file is dropped below
            r.release()
            withContext(Dispatchers.Main) { keepAlive() }
            if (file != null) keep(file)
        }
    }

    /** Saves takes left behind by a crash. Call once the library is open. */
    fun rescueTakes() = scope.launch(Dispatchers.IO) {
        takes.listFiles().orEmpty().filter { it.extension == "aac" && it != take }.forEach {
            if (keep(it)) library.say("A recording that was cut off has been saved.")
        }
    }

    private suspend fun keep(raw: File): Boolean {
        val songId = raw.name.substringBefore('~')
        if (library.ready?.song(songId) == null) return false  // kept until the song is back
        if (raw.length() < 2000) { raw.delete(); return false }
        val m4a = File(File(takes, "done").apply { mkdirs() }, raw.nameWithoutExtension.substringAfter('~') + ".m4a")
        val saved = try {
            library.addTake(songId, m4a, repack(raw, m4a))
        } catch (_: Exception) {
            val plain = File(m4a.parentFile, m4a.nameWithoutExtension + ".aac")
            raw.copyTo(plain, overwrite = true)
            library.addTake(songId, plain, 0).also { plain.delete() }
        }
        m4a.delete()
        if (saved) raw.delete()
        return saved
    }

    /** Puts the AAC stream into an .m4a file without re-encoding. Returns its length in ms. */
    private fun repack(from: File, to: File): Long {
        val source = MediaExtractor()
        try {
            source.setDataSource(from.path)
            if (source.trackCount == 0) throw IOException("No sound")
            source.selectTrack(0)
            val muxer = MediaMuxer(to.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val track = muxer.addTrack(source.getTrackFormat(0))
            muxer.start()
            val buffer = ByteBuffer.allocate(64 * 1024)
            val info = MediaCodec.BufferInfo()
            var last = 0L
            while (true) {
                val size = source.readSampleData(buffer, 0)
                if (size < 0) break
                last = source.sampleTime
                info.set(0, size, last, MediaCodec.BUFFER_FLAG_KEY_FRAME)
                muxer.writeSampleData(track, buffer, info)
                source.advance()
            }
            muxer.stop()
            muxer.release()
            return last / 1000
        } finally {
            source.release()
        }
    }

    /** Android only lets the microphone continue off-screen with a visible notification. */
    private fun keepAlive() {
        val intent = Intent(context, SoundService::class.java)
        if (_recording.value == null) { context.stopService(intent); return }
        try {
            // Not startForegroundService: that one crashes when the button is pressed twice very quickly.
            context.startService(intent)
        } catch (_: IllegalStateException) {
            // Started from the background, which Android refuses. Recording continues while the app is open.
        }
    }
}

private const val SKIP = 10_000L
private const val CHANNEL = "sound"

private fun openApp(context: Context) = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)

/** Only holds the notification of a running recording. The work is in [Sound]. */
class SoundService : Service() {
    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.sound_channel), NotificationManager.IMPORTANCE_LOW),
        )
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_status).setContentTitle("Recording").setContentText("The microphone is on")
            .setContentIntent(openApp(this)).setOngoing(true).build()
        try {
            ServiceCompat.startForeground(this, 1, notification, if (Build.VERSION.SDK_INT >= 30) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0)
        } catch (_: RuntimeException) {
            stopSelf()
        }
        return START_NOT_STICKY
    }
}

/** Keeps the music going while the app is in the background, with the buttons on the lock screen. Media3 does the work. */
class PlayerService : MediaSessionService() {
    override fun onCreate() {
        super.onCreate()
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider(this, { 2 }, CHANNEL, R.string.sound_channel).apply { setSmallIcon(R.drawable.ic_status) },
        )
        (application as App).sound.session?.let(::addSession)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = (application as App).sound.session
}
