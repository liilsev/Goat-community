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
// No time limit. This only keeps a recording within what the file server accepts (about 6 hours).
private const val MAX_VOICE_BYTES = SecureFiles.MAX_VIDEO_BYTES

data class RecordedVoiceClip(
    val audio: String,
    val durationSec: Int,
)

/** Records mono AAC/M4A voice notes, about 4 KB for each second. */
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
            // 44.1 kHz is what every phone's AAC encoder supports.
            val started = tryStartWithBitrate(file, bitrate = 32_000, sampleRate = 44_100)
                || tryStartWithBitrate(file, bitrate = 64_000, sampleRate = 44_100)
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
                setMaxFileSize(MAX_VOICE_BYTES)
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
            .coerceAtLeast(0)
    }

    suspend fun stopAndEncode(): Result<RecordedVoiceClip> = withContext(Dispatchers.IO) {
        val file = outputFile
        val activeRecorder = recorder
        val elapsedMs = System.currentTimeMillis() - startTimeMs
        val durationSec = (elapsedMs / 1000L).toInt().coerceAtLeast(1)

        recorder = null
        isRecording = false
        outputFile = null

        try {
            try {
                activeRecorder?.stop()
            } catch (_: RuntimeException) {
                file?.delete()
                return@withContext Result.failure(
                    IllegalStateException(
                        if (elapsedMs < 1_000) {
                            "Recording was too short. Speak a moment longer."
                        } else {
                            "This phone could not save the recording."
                        }
                    )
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

            // The file is handed on as it is: a long recording would not fit in memory as text.
            Result.success(RecordedVoiceClip(audio = SecureFiles.recordedAudio(file), durationSec = durationSec))
        } catch (e: Exception) {
            Result.failure(e)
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
            // A downloaded voice note is played straight from its file.
            val path = audioBase64?.takeIf { it.startsWith("file:") }?.removePrefix("file:")
            val file = if (path != null) File(path) else cacheFileFor(messageId)
            if (path == null && !audioBase64.isNullOrBlank()) {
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
