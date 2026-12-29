package com.example.core.media

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class RecordedAudioDraft(
    val file: File,
    val durationMs: Long,
    val mimeType: String = "audio/mp4"
)

sealed interface VoiceRecorderState {
    data object Idle : VoiceRecorderState
    data object Starting : VoiceRecorderState
    data class Recording(val startedAtMs: Long) : VoiceRecorderState
    data object Stopping : VoiceRecorderState
}

/**
 * Non-blocking AAC/M4A voice recorder tuned to stay safely under MOMENTA's
 * Spark-free encrypted Firestore media limit (<= 360 KB, max 60 seconds).
 *
 * All MediaRecorder prepare/start/stop/release operations run strictly on Dispatchers.IO
 * serialized by a Mutex so the UI thread never freezes.
 */
class ChatAudioRecorder(private val context: Context) {
    private val appContext = context.applicationContext
    private val mutex = Mutex()
    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var recorder: MediaRecorder? = null
    @Volatile
    private var outputFile: File? = null
    @Volatile
    private var startedAtMs: Long = 0L

    private val _state = MutableStateFlow<VoiceRecorderState>(VoiceRecorderState.Idle)
    val state: StateFlow<VoiceRecorderState> = _state.asStateFlow()

    companion object {
        const val MAX_DURATION_MS = 60_000
        const val MAX_FILE_BYTES = 360_000
        const val MIN_DURATION_MS = 300L
        private const val AUDIO_BITRATE_BPS = 32_000 // ~240 KB per 60 seconds
        private const val AUDIO_SAMPLE_RATE = 16_000
    }

    suspend fun startAsync(): Result<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            _state.value = VoiceRecorderState.Starting
            runCatching {
                releaseInternal(deleteFile = true)
                val dir = File(appContext.cacheDir, "momenta_voice_drafts").apply { mkdirs() }
                val file = File(dir, "voice_${UUID.randomUUID().toString().replace("-", "").take(16)}.m4a")
                val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    MediaRecorder(appContext)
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
                    val now = System.currentTimeMillis()
                    recorder = mr
                    outputFile = file
                    startedAtMs = now
                    _state.value = VoiceRecorderState.Recording(now)
                } catch (e: Exception) {
                    runCatching { mr.release() }
                    runCatching { file.delete() }
                    _state.value = VoiceRecorderState.Idle
                    throw e
                }
            }.onFailure {
                _state.value = VoiceRecorderState.Idle
            }
        }
    }

    suspend fun stopAsync(): RecordedAudioDraft? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val mr = recorder ?: run {
                _state.value = VoiceRecorderState.Idle
                return@withLock null
            }
            val file = outputFile
            val elapsed = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
            _state.value = VoiceRecorderState.Stopping
            recorder = null
            outputFile = null
            startedAtMs = 0L
            try {
                mr.stop()
                mr.release()
                _state.value = VoiceRecorderState.Idle
                if (file != null && file.exists() && file.length() > 0L && elapsed >= MIN_DURATION_MS) {
                    RecordedAudioDraft(
                        file = file,
                        durationMs = elapsed.coerceAtMost(MAX_DURATION_MS.toLong())
                    )
                } else {
                    runCatching { file?.delete() }
                    null
                }
            } catch (_: Exception) {
                runCatching { mr.release() }
                runCatching { file?.delete() }
                _state.value = VoiceRecorderState.Idle
                null
            }
        }
    }

    suspend fun cancelAsync() = withContext(Dispatchers.IO) {
        mutex.withLock {
            releaseInternal(deleteFile = true)
            _state.value = VoiceRecorderState.Idle
        }
    }

    /** Fire-and-forget non-blocking cancel safe to invoke from DisposableEffect.onDispose. */
    fun cancelFireAndForget() {
        _state.value = VoiceRecorderState.Idle
        cleanupScope.launch {
            mutex.withLock {
                releaseInternal(deleteFile = true)
            }
        }
    }

    private fun releaseInternal(deleteFile: Boolean) {
        val mr = recorder
        val file = outputFile
        recorder = null
        outputFile = null
        startedAtMs = 0L
        if (mr != null) {
            runCatching { mr.stop() }
            runCatching { mr.release() }
        }
        if (deleteFile) {
            runCatching { file?.delete() }
        }
    }
}

data class AudioPlaybackState(
    val activeKey: String? = null,
    val isPlaying: Boolean = false,
    val isPreparing: Boolean = false,
    val positionMs: Int = 0,
    val durationMs: Int = 0
)

/**
 * Non-blocking single-instance voice note player so starting a new clip cleanly stops the previous
 * one without ever blocking the Main Thread during MediaPlayer prepare/stop/release.
 */
class ChatAudioPlayer {
    private val mutex = Mutex()
    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var mediaPlayer: MediaPlayer? = null
    private val _state = MutableStateFlow(AudioPlaybackState())
    val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    suspend fun togglePlayAsync(key: String, filePath: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = _state.value
            if (current.activeKey == key && mediaPlayer != null) {
                val mp = mediaPlayer ?: return@withLock
                runCatching {
                    if (mp.isPlaying) {
                        mp.pause()
                        _state.value = current.copy(isPlaying = false, isPreparing = false, positionMs = mp.currentPosition)
                    } else {
                        mp.start()
                        _state.value = current.copy(isPlaying = true, isPreparing = false)
                    }
                }.onFailure {
                    releasePlayerInternal()
                    _state.value = AudioPlaybackState()
                }
                return@withLock
            }

            releasePlayerInternal()
            val file = File(filePath)
            if (!file.exists() || !file.canRead()) {
                _state.value = AudioPlaybackState()
                return@withLock
            }

            _state.value = AudioPlaybackState(activeKey = key, isPlaying = false, isPreparing = true)
            try {
                val mp = MediaPlayer().apply {
                    setDataSource(file.absolutePath)
                    setOnCompletionListener {
                        _state.value = AudioPlaybackState()
                        cleanupScope.launch {
                            mutex.withLock { releasePlayerInternal() }
                        }
                    }
                    setOnErrorListener { _, _, _ ->
                        _state.value = AudioPlaybackState()
                        cleanupScope.launch {
                            mutex.withLock { releasePlayerInternal() }
                        }
                        true
                    }
                    prepare()
                    start()
                }
                mediaPlayer = mp
                _state.value = AudioPlaybackState(
                    activeKey = key,
                    isPlaying = true,
                    isPreparing = false,
                    positionMs = 0,
                    durationMs = mp.duration.coerceAtLeast(0)
                )
            } catch (_: Exception) {
                releasePlayerInternal()
                _state.value = AudioPlaybackState()
            }
        }
    }

    fun pollPosition() {
        val mp = mediaPlayer ?: return
        val current = _state.value
        if (current.isPlaying) {
            runCatching {
                _state.value = current.copy(
                    positionMs = mp.currentPosition.coerceAtLeast(0),
                    durationMs = mp.duration.coerceAtLeast(0)
                )
            }
        }
    }

    suspend fun stopAsync() = withContext(Dispatchers.IO) {
        mutex.withLock {
            releasePlayerInternal()
            _state.value = AudioPlaybackState()
        }
    }

    /** Fire-and-forget non-blocking stop safe to invoke from DisposableEffect.onDispose. */
    fun stopFireAndForget() {
        _state.value = AudioPlaybackState()
        cleanupScope.launch {
            mutex.withLock {
                releasePlayerInternal()
            }
        }
    }

    private fun releasePlayerInternal() {
        val mp = mediaPlayer
        mediaPlayer = null
        if (mp != null) {
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
    }
}
