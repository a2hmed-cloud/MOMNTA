package com.example.core.media

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.UUID

data class RecordedAudioDraft(
    val file: File,
    val durationMs: Long,
    val mimeType: String = "audio/mp4"
)

/**
 * Lightweight AAC/M4A voice recorder tuned to stay safely under MOMENTA's
 * Spark-free encrypted Firestore media limit (<= 360 KB, max 60 seconds).
 */
class ChatAudioRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMs: Long = 0L

    companion object {
        const val MAX_DURATION_MS = 60_000
        const val MAX_FILE_BYTES = 360_000
        private const val AUDIO_BITRATE_BPS = 32_000 // ~240 KB per 60 seconds
        private const val AUDIO_SAMPLE_RATE = 16_000
    }

    fun start(): Result<Unit> = runCatching {
        cancel()
        val dir = File(context.cacheDir, "momenta_voice_drafts").apply { mkdirs() }
        val file = File(dir, "voice_${UUID.randomUUID().toString().replace("-", "").take(16)}.m4a")
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        try {
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(AUDIO_BITRATE_BPS)
            mr.setAudioSamplingRate(AUDIO_SAMPLE_RATE)
            mr.setAudioChannels(1)
            mr.setMaxDuration(MAX_DURATION_MS)
            mr.setMaxFileSize(MAX_FILE_BYTES.toLong())
            mr.setOutputFile(file.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            outputFile = file
            startedAtMs = System.currentTimeMillis()
        } catch (e: Exception) {
            runCatching { mr.release() }
            file.delete()
            throw e
        }
    }

    fun stop(): RecordedAudioDraft? {
        val mr = recorder ?: return null
        val file = outputFile
        val elapsed = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
        recorder = null
        outputFile = null
        startedAtMs = 0L
        return try {
            mr.stop()
            mr.release()
            if (file != null && file.exists() && file.length() > 0L && elapsed >= 300L) {
                RecordedAudioDraft(file = file, durationMs = elapsed.coerceAtMost(MAX_DURATION_MS.toLong()))
            } else {
                file?.delete()
                null
            }
        } catch (_: Exception) {
            runCatching { mr.release() }
            file?.delete()
            null
        }
    }

    fun cancel() {
        val mr = recorder
        val file = outputFile
        recorder = null
        outputFile = null
        startedAtMs = 0L
        if (mr != null) {
            runCatching { mr.stop() }
            runCatching { mr.release() }
        }
        file?.delete()
    }
}

data class AudioPlaybackState(
    val activeKey: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Int = 0,
    val durationMs: Int = 0
)

/**
 * Single-instance voice note player so starting a new clip cleanly stops the previous one.
 */
class ChatAudioPlayer {
    private var mediaPlayer: MediaPlayer? = null
    private val _state = MutableStateFlow(AudioPlaybackState())
    val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    fun togglePlay(key: String, filePath: String) {
        val current = _state.value
        if (current.activeKey == key && mediaPlayer != null) {
            val mp = mediaPlayer ?: return
            if (mp.isPlaying) {
                mp.pause()
                _state.value = current.copy(isPlaying = false, positionMs = mp.currentPosition)
            } else {
                mp.start()
                _state.value = current.copy(isPlaying = true)
            }
            return
        }
        stop()
        val file = File(filePath)
        if (!file.exists() || !file.canRead()) return
        try {
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    _state.value = AudioPlaybackState(activeKey = null, isPlaying = false, positionMs = 0, durationMs = 0)
                    releasePlayer()
                }
                setOnErrorListener { _, _, _ ->
                    _state.value = AudioPlaybackState()
                    releasePlayer()
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = mp
            _state.value = AudioPlaybackState(
                activeKey = key,
                isPlaying = true,
                positionMs = 0,
                durationMs = mp.duration.coerceAtLeast(0)
            )
        } catch (_: Exception) {
            stop()
        }
    }

    fun pollPosition() {
        val mp = mediaPlayer ?: return
        if (_state.value.isPlaying) {
            runCatching {
                _state.value = _state.value.copy(
                    positionMs = mp.currentPosition.coerceAtLeast(0),
                    durationMs = mp.duration.coerceAtLeast(0)
                )
            }
        }
    }

    fun stop() {
        releasePlayer()
        _state.value = AudioPlaybackState()
    }

    private fun releasePlayer() {
        val mp = mediaPlayer
        mediaPlayer = null
        if (mp != null) {
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
    }
}
