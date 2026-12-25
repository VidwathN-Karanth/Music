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
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import io.github.vidwathnkaranth.songnotes.MainActivity
import io.github.vidwathnkaranth.songnotes.R
import io.github.vidwathnkaranth.songnotes.core.model.AudioTrack
import io.github.vidwathnkaranth.songnotes.core.model.Song
import io.github.vidwathnkaranth.songnotes.core.storage.Library
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** What is loaded in the player. [playing] is false while paused. */
data class NowPlaying(val songId: String, val track: AudioTrack, val playing: Boolean)
data class NowRecording(val songId: String, val startedAt: Long)

/**
 * Playing and recording. Nothing here ever starts by itself: [toggle] and [startRecording] are only
 * called from a button. Call everything from the main thread.
 */
class Sound(private val context: Context, private val scope: CoroutineScope, private val library: Library) {
    private val _playing = MutableStateFlow<NowPlaying?>(null)
    val playing: StateFlow<NowPlaying?> = _playing.asStateFlow()
    private val _recording = MutableStateFlow<NowRecording?>(null)
    val recording: StateFlow<NowRecording?> = _recording.asStateFlow()

    private var player: ExoPlayer? = null
    val position get() = player?.currentPosition ?: 0
    val duration get() = player?.duration?.takeIf { it > 0 } ?: _playing.value?.track?.durationMs ?: 0

    // ---- playing ----

    fun toggle(song: Song, track: AudioTrack) {
        val now = _playing.value
        if (now?.track?.id == track.id && player != null) {
            if (now.playing) player?.pause() else player?.play()
            return
        }
        val p = player ?: newPlayer().also { player = it }
        _playing.value = NowPlaying(song.id, track, true)
        p.setMediaItem(MediaItem.fromUri(library.uri(song, track.file)))
        p.prepare()
        p.play()
    }

    private fun newPlayer() = ExoPlayer.Builder(context).setAudioAttributes(
        AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true,
    ).setHandleAudioBecomingNoisy(true).setWakeMode(C.WAKE_MODE_LOCAL).build().apply {
        addListener(object : Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) = update()
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) { pause(); seekTo(0) }
                update()
            }
            override fun onPlayerError(error: PlaybackException) {
                library.say("This recording could not be played. Its file may be missing or damaged.")
                stopPlaying()
            }
        })
    }

    private fun update() {
        val on = player?.playWhenReady == true && player?.playbackState != Player.STATE_ENDED
        _playing.value = _playing.value?.copy(playing = on)
        keepAlive()
    }

    fun seek(fraction: Float) { player?.seekTo((duration * fraction).toLong()) }

    fun stopPlaying() {
        _playing.value = null
        player?.release()
        player = null
        keepAlive()
    }

    /** Moving to a different song ends playback; opening the same song's notes does not. */
    fun openedSong(id: String) { if (_playing.value?.let { it.songId != id } == true) stopPlaying() }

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

    /** Android only lets sound and the microphone continue off-screen with a visible notification. */
    private fun keepAlive() {
        val intent = Intent(context, SoundService::class.java)
        val label = when {
            _recording.value != null -> "Recording"
            _playing.value?.playing == true -> _playing.value!!.track.label
            else -> { context.stopService(intent); return }
        }
        intent.putExtra(SoundService.LABEL, label).putExtra(SoundService.MIC, _recording.value != null)
        try {
            // Not startForegroundService: that one crashes when play and pause are pressed very quickly.
            context.startService(intent)
        } catch (_: IllegalStateException) {
            // Started from the background, which Android refuses. Sound continues while the app is open.
        }
    }
}

/** Only holds the notification. The work is in [Sound]. */
class SoundService : Service() {
    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val mic = intent?.getBooleanExtra(MIC, false) == true
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Playing and recording", NotificationManager.IMPORTANCE_LOW),
        )
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_status)
            .setContentTitle(intent?.getStringExtra(LABEL) ?: getString(R.string.app_name))
            .setContentText(if (mic) "The microphone is on" else "Playing")
            .setContentIntent(open).setOngoing(true).build()
        val type = when {
            !mic -> ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            Build.VERSION.SDK_INT >= 30 -> ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            else -> 0
        }
        try {
            ServiceCompat.startForeground(this, 1, notification, type)
        } catch (_: RuntimeException) {
            stopSelf()
        }
        return START_NOT_STICKY
    }

    companion object {
        const val LABEL = "label"
        const val MIC = "mic"
        private const val CHANNEL = "sound"
    }
}
