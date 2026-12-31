package com.example.data

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

const val MAX_AUDIO_BASE64_LENGTH = 450_000
const val VOICE_CHUNK_SIZE_CHARS = 400_000
const val MAX_VOICE_CHUNKS = 8
const val MAX_TOTAL_AUDIO_BASE64_LENGTH = VOICE_CHUNK_SIZE_CHARS * MAX_VOICE_CHUNKS
const val MAX_VOICE_DURATION_SEC = 600 // 10 minutes

data class RecordedVoiceClip(
    val audioBase64: String,
    val durationSec: Int,
)

/**
 * Records ultra-compact mono AAC/M4A voice notes (16 kHz, 16 kbps -> ~2 KB/s,
 * ~120 KB/min, ~1.2 MB for a full 10-minute recording) with automatic 24 kbps fallback
 * if a device encoder rejects the lower bitrate.
 */
class VoiceRecorder(context: Context) {
    private val appContext = context.applicationContext
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startTimeMs: Long = 0L

    var isRecording: Boolean = false
        private set

    fun start(): Result<Unit> {
        return try {
            cancel()
            val file = File(appContext.cacheDir, "goat_voice_${System.currentTimeMillis()}.m4a")
            val started = tryStartWithBitrate(file, bitrate = 16_000, sampleRate = 16_000)
                || tryStartWithBitrate(file, bitrate = 24_000, sampleRate = 16_000)
            if (!started) {
                file.delete()
                return Result.failure(IllegalStateException("Microphone encoder unavailable."))
            }
            outputFile = file
            startTimeMs = System.currentTimeMillis()
            isRecording = true
            Result.success(Unit)
        } catch (e: Exception) {
            cleanupFiles()
            Result.failure(e)
        }
    }

    private fun tryStartWithBitrate(file: File, bitrate: Int, sampleRate: Int): Boolean {
        val candidate = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(appContext)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        return try {
            candidate.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(sampleRate)
                setAudioEncodingBitRate(bitrate)
                setAudioChannels(1)
                setMaxDuration(MAX_VOICE_DURATION_SEC * 1000)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = candidate
            true
        } catch (_: Exception) {
            runCatching { candidate.reset() }
            runCatching { candidate.release() }
            false
        }
    }

    /** Normalized microphone level between 0f and 1f for live waveform animation. */
    fun pollAmplitude(): Float {
        if (!isRecording) return 0f
        return try {
            val amp = recorder?.maxAmplitude ?: 0
            (amp / 18_000f).coerceIn(0.08f, 1f)
        } catch (_: Exception) {
            0.08f
        }
    }

    fun elapsedSeconds(): Int {
        if (!isRecording) return 0
        return ((System.currentTimeMillis() - startTimeMs) / 1000L)
            .toInt()
            .coerceIn(0, MAX_VOICE_DURATION_SEC)
    }

    suspend fun stopAndEncode(): Result<RecordedVoiceClip> = withContext(Dispatchers.IO) {
        val file = outputFile
        val activeRecorder = recorder
        val durationSec = ((System.currentTimeMillis() - startTimeMs) / 1000L)
            .toInt()
            .coerceIn(1, MAX_VOICE_DURATION_SEC)

        recorder = null
        isRecording = false
        outputFile = null

        try {
            try {
                activeRecorder?.stop()
            } catch (_: RuntimeException) {
                file?.delete()
                return@withContext Result.failure(
                    IllegalStateException("Recording was too short. Hold or speak a moment longer.")
                )
            } finally {
                runCatching { activeRecorder?.reset() }
                runCatching { activeRecorder?.release() }
            }

            if (file == null || !file.exists() || file.length() < 64L) {
                file?.delete()
                return@withContext Result.failure(
                    IllegalStateException("No audio was captured. Please try again.")
                )
            }

            val bytes = file.readBytes()
            val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            if (base64.length !in 20..MAX_TOTAL_AUDIO_BASE64_LENGTH) {
                return@withContext Result.failure(
                    IllegalStateException("Voice note is too large. Keep it under 10 minutes.")
                )
            }
            Result.success(RecordedVoiceClip(audioBase64 = base64, durationSec = durationSec))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            file?.delete()
        }
    }

    fun cancel() {
        val activeRecorder = recorder
        recorder = null
        isRecording = false
        runCatching { activeRecorder?.stop() }
        runCatching { activeRecorder?.reset() }
        runCatching { activeRecorder?.release() }
        cleanupFiles()
    }

    private fun cleanupFiles() {
        outputFile?.delete()
        outputFile = null
    }
}

/**
 * Single-active-track player for inline and chunked M4A voice notes.
 * Caches decoded audio files in cacheDir so replaying long notes is instant.
 */
class VoicePlayer(context: Context) {
    private val appContext = context.applicationContext
    private var mediaPlayer: MediaPlayer? = null

    var activeMessageId: String? = null
        private set

    fun cacheFileFor(messageId: String): File =
        File(appContext.cacheDir, "goat_play_${messageId.hashCode()}.m4a")

    fun hasCachedClip(messageId: String): Boolean {
        val file = cacheFileFor(messageId)
        return file.exists() && file.length() > 64L
    }

    fun play(
        messageId: String,
        audioBase64: String? = null,
        onPrepared: () -> Unit = {},
        onCompleted: () -> Unit = {},
        onError: (String) -> Unit = {},
    ) {
        stop()
        try {
            val file = cacheFileFor(messageId)
            if (!audioBase64.isNullOrBlank()) {
                val bytes = Base64.decode(audioBase64, Base64.DEFAULT)
                if (bytes.isEmpty()) {
                    onError("Voice note data is empty.")
                    return
                }
                file.writeBytes(bytes)
            } else if (!file.exists() || file.length() < 64L) {
                onError("Voice note could not be loaded.")
                return
            }

            activeMessageId = messageId

            val player = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnPreparedListener { mp ->
                    mp.start()
                    onPrepared()
                }
                setOnCompletionListener {
                    stop()
                    onCompleted()
                }
                setOnErrorListener { _, _, _ ->
                    stop()
                    onError("Could not play this voice note.")
                    true
                }
                prepareAsync()
            }
            mediaPlayer = player
        } catch (_: Exception) {
            stop()
            onError("Could not play this voice note.")
        }
    }

    fun progressFraction(): Float {
        val player = mediaPlayer ?: return 0f
        return try {
            val dur = player.duration
            if (dur > 0) (player.currentPosition.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f
        } catch (_: Exception) {
            0f
        }
    }

    fun currentPositionSec(): Int {
        val player = mediaPlayer ?: return 0
        return try {
            (player.currentPosition / 1000).coerceAtLeast(0)
        } catch (_: Exception) {
            0
        }
    }

    fun stop() {
        val player = mediaPlayer
        mediaPlayer = null
        activeMessageId = null
        runCatching {
            if (player?.isPlaying == true) player.stop()
        }
        runCatching { player?.reset() }
        runCatching { player?.release() }
    }
}

fun formatDurationSec(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return String.format(Locale.US, "%d:%02d", mins, secs)
}
