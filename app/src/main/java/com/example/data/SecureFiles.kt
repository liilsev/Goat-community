package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap

/**
 * Photos, videos and voice notes, encrypted on this phone and kept in a private GitHub
 * repo behind the Goat file server. Where a database field used to hold the file itself,
 * it now holds "goat:<file id>:<key>", or "goatv:" for a video. Only people who can read
 * that field (members for posts, the two participants for messages) can open the file.
 */
object SecureFiles {
    private const val SERVER = "https://goat-app-store.liilsev.workers.dev/community"
    private const val PHOTO = "goat:"
    private const val VIDEO = "goatv:"
    /** What the pickers hand over for a video that still has to be uploaded. */
    private const val PICKED_VIDEO = "video:"
    /** A finished recording that still has to be uploaded. */
    private const val RECORDED_AUDIO = "audio:"
    const val MAX_VIDEO_BYTES = 90L * 1000 * 1000

    private lateinit var app: Context
    // One lock per file, so a long video download does not hold up the pictures.
    private val downloads = ConcurrentHashMap<Long, Mutex>()

    fun init(context: Context) {
        app = context.applicationContext
    }

    fun isRef(value: String) = value.startsWith(PHOTO) || value.startsWith(VIDEO)
    fun isVideo(value: String) = value.startsWith(VIDEO) || value.startsWith(PICKED_VIDEO)
    fun pickedVideo(uri: Uri) = PICKED_VIDEO + uri
    fun recordedAudio(file: File) = RECORDED_AUDIO + file.absolutePath
    fun isRecording(value: String) = value.startsWith(RECORDED_AUDIO)

    /** True when the picked video is small enough to send. */
    fun videoFits(context: Context, uri: Uri): Boolean = runCatching {
        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length }
    }.getOrNull()?.let { it in 1..MAX_VIDEO_BYTES } == true

    /** Encrypts and uploads what a picker or recorder produced, and returns its reference. */
    suspend fun store(payload: String): String = withContext(Dispatchers.IO) {
        when {
            isRef(payload) -> payload
            payload.startsWith(PICKED_VIDEO) -> {
                val uri = Uri.parse(payload.removePrefix(PICKED_VIDEO))
                val input = app.contentResolver.openInputStream(uri) ?: error("Could not read the video.")
                input.use { VIDEO + upload(it) }
            }
            payload.startsWith(RECORDED_AUDIO) -> {
                val recording = File(payload.removePrefix(RECORDED_AUDIO))
                val ref = recording.inputStream().use { PHOTO + upload(it) }
                recording.delete()
                ref
            }
            else -> PHOTO + upload(Base64.decode(payload, Base64.DEFAULT).inputStream())
        }
    }

    private suspend fun upload(input: InputStream): String {
        val key = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val sealed = File.createTempFile("upload", ".bin", app.cacheDir)
        try {
            sealed.outputStream().use { MediaCrypto.encrypt(key, input, it) }
            val connection = open("$SERVER/upload", "POST")
            connection.doOutput = true
            connection.setFixedLengthStreamingMode(sealed.length())
            connection.setRequestProperty("Content-Type", "application/octet-stream")
            connection.outputStream.use { out -> sealed.inputStream().use { it.copyTo(out) } }
            check(connection.responseCode == 200) { "Upload failed (${connection.responseCode})." }
            val id = JSONObject(connection.inputStream.bufferedReader().readText()).getLong("id")
            return "$id:" + Base64.encodeToString(key, Base64.NO_WRAP or Base64.URL_SAFE)
        } finally {
            sealed.delete()
        }
    }

    /** The decrypted file, downloaded the first time and then kept in the app's private cache. */
    suspend fun open(ref: String): File = withContext(Dispatchers.IO) {
        val (id, key) = parse(ref)
        downloads.getOrPut(id) { Mutex() }.withLock {
            val file = cached(id, ref)
            if (!file.exists()) {
                val connection = open("$SERVER/f/$id", "GET")
                check(connection.responseCode == 200) { "This file is no longer available." }
                val partial = File(file.path + ".part")
                try {
                    connection.inputStream.use { input ->
                        partial.outputStream().use { MediaCrypto.decrypt(key, input, it) }
                    }
                    check(partial.renameTo(file)) { "Could not save the file." }
                } finally {
                    partial.delete()
                }
            }
            file
        }
    }

    /** Drops the decrypted copies, for sign-out. */
    fun clearCache() {
        File(app.cacheDir, "secure").deleteRecursively()
    }

    /** Removes the file from the repo. A failure is remembered and tried again later. */
    suspend fun delete(value: String) = withContext(Dispatchers.IO) {
        if (!isRef(value)) return@withContext
        val (id, _) = parse(value)
        cached(id, value).delete()
        val uid = Firebase.auth.currentUser?.uid ?: return@withContext
        pending().edit().putString(id.toString(), uid).apply()
        runCatching { remove(id.toString()) }
    }

    suspend fun retryDeletes() = withContext(Dispatchers.IO) {
        val uid = Firebase.auth.currentUser?.uid ?: return@withContext
        pending().all.filterValues { it == uid }.keys.forEach { runCatching { remove(it) } }
    }

    private suspend fun remove(id: String) {
        if (open("$SERVER/f/$id", "DELETE").responseCode == 204) pending().edit().remove(id).apply()
    }

    private fun pending() = app.getSharedPreferences("pending_file_deletes", Context.MODE_PRIVATE)

    private fun cached(id: Long, ref: String) =
        File(File(app.cacheDir, "secure").apply { mkdirs() }, "$id" + if (ref.startsWith(VIDEO)) ".mp4" else ".bin")

    private fun parse(ref: String): Pair<Long, ByteArray> {
        val parts = ref.substringAfter(':').split(':')
        return parts[0].toLong() to Base64.decode(parts[1], Base64.URL_SAFE)
    }

    private suspend fun open(url: String, method: String): HttpURLConnection {
        val token = Firebase.auth.currentUser?.getIdToken(false)?.await()?.token ?: error("Sign in first.")
        return (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 30_000
            readTimeout = 300_000
            setRequestProperty("Authorization", "Bearer $token")
        }
    }
}
