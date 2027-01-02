package com.example.data

import kotlin.math.abs
import kotlin.concurrent.thread
import java.nio.ByteOrder
import java.nio.ByteBuffer
import java.io.RandomAccessFile
import java.io.FileOutputStream
import android.media.AudioRecord
import android.media.AudioFormat
import android.annotation.SuppressLint
import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

const val MAX_AUDIO_BASE64_LENGTH = 450_000
const val VOICE_CHUNK_SIZE_CHARS = 400_000
const val MAX_VOICE_CHUNKS = 8
const val MAX_TOTAL_AUDIO_BASE64_LENGTH = VOICE_CHUNK_SIZE_CHARS * MAX_VOICE_CHUNKS

data class RecordedVoiceClip(
    val audio: String,
    val durationSec: Int,
)

/**
 * Records voice notes as 16 kHz mono WAV straight from the microphone, about 32 KB a second.
 * No audio encoder is involved, because MediaRecorder failed to save on some phones.
 */
class VoiceRecorder(context: Context) {
    private val appContext = context.applicationContext
    private var recorder: AudioRecord? = null
    private var reader: Thread? = null
    private var outputFile: File? = null
    private var startTimeMs: Long = 0L
    @Volatile private var running = false
    @Volatile private var level = 0
    @Volatile private var loudest = 0

    var isRecording: Boolean = false
        private set

    @SuppressLint("MissingPermission") // The chat screen asks before calling this.
    fun start(): Result<Unit> {
        return try {
            cancel()
            val smallest = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL, ENCODING)
            val size = maxOf(smallest * 2, 8_192)
            val microphone = AudioRecord(MediaRecorder.AudioSource.MIC, SAMPLE_RATE, CHANNEL, ENCODING, size)
            if (microphone.state != AudioRecord.STATE_INITIALIZED) {
                microphone.release()
                return Result.failure(IllegalStateException("Microphone unavailable."))
            }
            recorder = microphone
            microphone.startRecording()
            check(microphone.recordingState == AudioRecord.RECORDSTATE_RECORDING) { "Microphone is busy." }
            val file = File(appContext.cacheDir, "goat_voice_${System.currentTimeMillis()}.wav")
            outputFile = file
            loudest = 0
            level = 0
            running = true
            reader = thread(name = "goat-voice") {
                runCatching {
                    FileOutputStream(file).use { out ->
                        out.write(ByteArray(HEADER_BYTES)) // Filled in when the length is known.
                        val buffer = ByteArray(size)
                        while (running) {
                            val read = microphone.read(buffer, 0, buffer.size)
                            if (read <= 0) break
                            out.write(buffer, 0, read)
                            var peak = 0
                            for (i in 0 until read - 1 step 2) {
                                val sample = (buffer[i].toInt() and 0xFF) or (buffer[i + 1].toInt() shl 8)
                                peak = maxOf(peak, abs(sample))
                            }
                            level = peak
                            loudest = maxOf(loudest, peak)
                        }
                    }
                }
            }
            startTimeMs = System.currentTimeMillis()
            isRecording = true
            Result.success(Unit)
        } catch (e: Exception) {
            cancel()
            Result.failure(e)
        }
    }

    /** Normalized microphone level between 0f and 1f for live waveform animation. */
    fun pollAmplitude(): Float = if (isRecording) (level / 18_000f).coerceIn(0.08f, 1f) else 0f

    fun elapsedSeconds(): Int {
        if (!isRecording) return 0
        return ((System.currentTimeMillis() - startTimeMs) / 1000L).toInt().coerceAtLeast(0)
    }

    suspend fun stopAndEncode(): Result<RecordedVoiceClip> = withContext(Dispatchers.IO) {
        val file = outputFile
        val durationSec = ((System.currentTimeMillis() - startTimeMs) / 1000L).toInt().coerceAtLeast(1)
        outputFile = null
        stopMicrophone()
        try {
            val sound = (file?.length() ?: 0L) - HEADER_BYTES
            when {
                file == null || sound < SAMPLE_RATE / 2 -> {
                    file?.delete()
                    Result.failure(IllegalStateException("Recording was too short. Speak a moment longer."))
                }
                // Android hands out pure silence when the microphone is blocked or taken.
                loudest == 0 -> {
                    file.delete()
                    Result.failure(
                        IllegalStateException("The microphone gave no sound. Another app may be using it.")
                    )
                }
                else -> {
                    RandomAccessFile(file, "rw").use { it.write(wavHeader(sound.toInt())) }
                    Result.success(RecordedVoiceClip(SecureFiles.recordedAudio(file), durationSec))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun cancel() {
        stopMicrophone()
        outputFile?.delete()
        outputFile = null
    }

    private fun stopMicrophone() {
        running = false
        isRecording = false
        val microphone = recorder
        recorder = null
        runCatching { microphone?.stop() }
        runCatching { reader?.join(2_000) }
        reader = null
        runCatching { microphone?.release() }
    }

    private fun wavHeader(sound: Int): ByteArray = ByteBuffer.allocate(HEADER_BYTES)
        .order(ByteOrder.LITTLE_ENDIAN)
        .put("RIFF".toByteArray())
        .putInt(sound + HEADER_BYTES - 8)
        .put("WAVEfmt ".toByteArray())
        .putInt(16)
        .putShort(1) // PCM
        .putShort(1) // mono
        .putInt(SAMPLE_RATE)
        .putInt(SAMPLE_RATE * 2)
        .putShort(2)
        .putShort(16)
        .put("data".toByteArray())
        .putInt(sound)
        .array()

    private companion object {
        const val SAMPLE_RATE = 16_000
        const val CHANNEL = AudioFormat.CHANNEL_IN_MONO
        const val ENCODING = AudioFormat.ENCODING_PCM_16BIT
        const val HEADER_BYTES = 44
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
