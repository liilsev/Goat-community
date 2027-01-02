package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Base64
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.PushbackInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap

/**
 * Photos, videos and voice notes, encrypted on this phone and kept in a private GitHub
 * repo behind the Goat file server. Large files go in pieces (see [MediaRef]), so there is
 * no size limit beyond the phone's storage. Only people who can read the database field
 * holding the reference (members for posts, the two participants for messages) can open it.
 */
object SecureFiles {
    private const val SERVER = "https://goat-app-store.liilsev.workers.dev/community"
    /** What the pickers and the recorder hand over, still to be uploaded. */
    private const val PICKED_PHOTO = "pick:"
    private const val PICKED_VIDEO = "pickv:"
    private const val RECORDED_AUDIO = "audio:"
    private const val CACHE_LIMIT = 1L shl 30

    private lateinit var app: Context
    // One lock per piece, so a long video download does not hold up the pictures.
    private val locks = ConcurrentHashMap<String, Mutex>()

    fun init(context: Context) {
        app = context.applicationContext
    }

    fun isRef(value: String) = value.startsWith("goat:") || value.startsWith("goatv:") || value.startsWith("goatm:")
    fun isPicked(value: String) = value.startsWith(PICKED_PHOTO) || value.startsWith(PICKED_VIDEO)
    fun isVideo(value: String) =
        value.startsWith("goatv:") || value.startsWith("goatm:v:") || value.startsWith(PICKED_VIDEO)
    fun isRecording(value: String) = value.startsWith(RECORDED_AUDIO)
    fun recordedAudio(file: File) = RECORDED_AUDIO + file.absolutePath
    fun pickedUri(value: String): Uri = Uri.parse(value.substringAfter(':'))

    fun picked(context: Context, uri: Uri): String {
        val video = context.contentResolver.getType(uri)?.startsWith("video/") == true
        return (if (video) PICKED_VIDEO else PICKED_PHOTO) + uri
    }

    // --- Upload ---

    /** Encrypts and uploads what a picker or recorder produced, and returns its reference. */
    suspend fun store(value: String, onProgress: (Int) -> Unit = {}): String = withContext(Dispatchers.IO) {
        when {
            isRef(value) -> value
            value.startsWith(RECORDED_AUDIO) -> {
                val file = File(value.removePrefix(RECORDED_AUDIO))
                val ref = upload('a', 0, 0, file.length(), file.inputStream(), onProgress)
                file.delete()
                ref
            }
            value.startsWith(PICKED_VIDEO) -> {
                val uri = pickedUri(value)
                val (width, height) = videoSize(uri)
                val input = app.contentResolver.openInputStream(uri) ?: error("Could not read the video.")
                upload('v', width, height, length(uri), input, onProgress)
            }
            value.startsWith(PICKED_PHOTO) -> {
                val photo = preparePhoto(pickedUri(value))
                try {
                    val (width, height) = photoSize(photo)
                    upload('p', width, height, photo.length(), photo.inputStream(), onProgress)
                } finally {
                    photo.delete()
                }
            }
            else -> error("Nothing to upload.")
        }
    }

    private suspend fun upload(
        kind: Char,
        width: Int,
        height: Int,
        expected: Long,
        source: InputStream,
        onProgress: (Int) -> Unit,
    ): String {
        val parts = mutableListOf<MediaRef.Part>()
        var total = 0L
        try {
            PushbackInputStream(source).use { input ->
                while (true) {
                    val first = input.read()
                    if (first < 0) break
                    input.unread(first)
                    val key = ByteArray(32).also { SecureRandom().nextBytes(it) }
                    val sealed = File.createTempFile("upload", ".bin", app.cacheDir)
                    try {
                        val piece = LimitedInput(input, MediaRef.PIECE_BYTES)
                        sealed.outputStream().use { MediaCrypto.encrypt(key, piece, it) }
                        total += MediaRef.PIECE_BYTES - piece.left
                        parts += MediaRef.Part(send(sealed), Base64.encodeToString(key, Base64.NO_WRAP or Base64.URL_SAFE))
                    } finally {
                        sealed.delete()
                    }
                    if (expected > 0) onProgress((total * 100 / expected).toInt().coerceIn(0, 100))
                }
            }
            check(parts.isNotEmpty()) { "The file is empty." }
        } catch (e: Throwable) {
            parts.forEach { deletePart(it.id) }
            throw e
        }
        return MediaRef.format(kind, width, height, total, parts)
    }

    /** Sends one piece, trying again after a dropped connection. */
    private suspend fun send(sealed: File): Long {
        var attempt = 1
        while (true) {
            try {
                val connection = open("$SERVER/upload", "POST")
                connection.doOutput = true
                connection.setFixedLengthStreamingMode(sealed.length())
                connection.setRequestProperty("Content-Type", "application/octet-stream")
                connection.outputStream.use { out -> sealed.inputStream().use { it.copyTo(out) } }
                check(connection.responseCode == 200) { "Upload failed (${connection.responseCode})." }
                return JSONObject(connection.inputStream.bufferedReader().readText()).getLong("id")
            } catch (e: Exception) {
                if (attempt >= 4) throw e
                delay(3_000L * attempt++)
            }
        }
    }

    private class LimitedInput(private val source: InputStream, var left: Long) : InputStream() {
        override fun read(): Int {
            val one = ByteArray(1)
            return if (read(one, 0, 1) < 0) -1 else one[0].toInt() and 0xFF
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (left <= 0) return -1
            val read = source.read(buffer, offset, minOf(length.toLong(), left).toInt())
            if (read > 0) left -= read
            return read
        }
    }

    private fun length(uri: Uri): Long = runCatching {
        app.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length }
    }.getOrNull() ?: -1L

    /** A copy of the photo at full size, without the place it was taken. */
    private fun preparePhoto(uri: Uri): File {
        val type = app.contentResolver.getType(uri).orEmpty()
        val file = File.createTempFile("photo", ".img", app.cacheDir)
        if (type == "image/heic" || type == "image/heif") {
            // Their metadata cannot be rewritten, so they are saved again as JPEG.
            val bitmap = app.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                ?: error("Could not read the photo.")
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            bitmap.recycle()
            return file
        }
        val input = app.contentResolver.openInputStream(uri) ?: error("Could not read the photo.")
        input.use { source -> file.outputStream().use { source.copyTo(it) } }
        if (type == "image/jpeg") {
            val exif = ExifInterface(file.absolutePath)
            listOf(
                ExifInterface.TAG_GPS_LATITUDE, ExifInterface.TAG_GPS_LATITUDE_REF,
                ExifInterface.TAG_GPS_LONGITUDE, ExifInterface.TAG_GPS_LONGITUDE_REF,
                ExifInterface.TAG_GPS_ALTITUDE, ExifInterface.TAG_GPS_ALTITUDE_REF,
                ExifInterface.TAG_GPS_TIMESTAMP, ExifInterface.TAG_GPS_DATESTAMP,
            ).forEach { exif.setAttribute(it, null) }
            exif.saveAttributes()
        }
        return file
    }

    /** Width and height as shown, after the camera's rotation. */
    fun photoSize(file: File): Pair<Int, Int> {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val turned = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) in 5..8
        }.getOrDefault(false)
        val width = bounds.outWidth.coerceAtLeast(0)
        val height = bounds.outHeight.coerceAtLeast(0)
        return if (turned) height to width else width to height
    }

    private fun videoSize(uri: Uri): Pair<Int, Int> {
        val reader = MediaMetadataRetriever()
        return try {
            reader.setDataSource(app, uri)
            fun number(key: Int) = reader.extractMetadata(key)?.toIntOrNull() ?: 0
            val width = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
            val height = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
            val turned = number(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) % 180 != 0
            if (turned) height to width else width to height
        } catch (_: Exception) {
            0 to 0
        } finally {
            runCatching { reader.release() }
        }
    }

    // --- Download ---

    /** One decrypted piece, downloaded the first time and then kept in the private cache. */
    suspend fun part(part: MediaRef.Part): File = withContext(Dispatchers.IO) {
        locks.getOrPut("p${part.id}") { Mutex() }.withLock {
            val file = cached("${part.id}.bin")
            if (!file.exists()) {
                trimCache()
                val connection = open("$SERVER/f/${part.id}", "GET")
                check(connection.responseCode == 200) { "This file is no longer available." }
                val partial = File(file.path + ".part")
                try {
                    connection.inputStream.use { input ->
                        partial.outputStream().use {
                            MediaCrypto.decrypt(Base64.decode(part.key, Base64.URL_SAFE), input, it)
                        }
                    }
                    check(partial.renameTo(file)) { "Could not save the file." }
                } finally {
                    partial.delete()
                }
            }
            file
        }
    }

    /** The whole decrypted file, for pictures and voice notes. */
    suspend fun open(item: String): File = withContext(Dispatchers.IO) {
        val ref = MediaRef.parse(item)
        if (ref.parts.size == 1) return@withContext part(ref.parts[0])
        val name = "${ref.parts[0].id}.whole"
        locks.getOrPut(name) { Mutex() }.withLock {
            val file = cached(name)
            if (file.length() != ref.size) {
                check(file.parentFile!!.usableSpace > ref.size * 2) { "Not enough free storage on this phone." }
                file.outputStream().use { out ->
                    ref.parts.forEach { piece ->
                        val decrypted = part(piece)
                        decrypted.inputStream().use { it.copyTo(out) }
                        decrypted.delete()
                    }
                }
            }
            file
        }
    }

    private fun cached(name: String) = File(File(app.cacheDir, "secure").apply { mkdirs() }, name)

    /** Keeps downloads from filling the phone: the oldest go first. */
    private fun trimCache() {
        val files = File(app.cacheDir, "secure").listFiles().orEmpty().sortedBy { it.lastModified() }
        var total = files.sumOf { it.length() }
        for (file in files) {
            if (total <= CACHE_LIMIT) break
            if (file.name.endsWith(".part")) continue
            total -= file.length()
            file.delete()
        }
    }

    /** Drops the decrypted copies, for sign-out. */
    fun clearCache() {
        File(app.cacheDir, "secure").deleteRecursively()
    }

    // --- Delete ---

    /** Removes every file a field points at. Failures are remembered and tried again later. */
    suspend fun delete(value: String) = withContext(Dispatchers.IO) {
        MediaRef.items(value).filter(::isRef).forEach { item ->
            val ref = MediaRef.parse(item)
            cached("${ref.parts[0].id}.whole").delete()
            ref.parts.forEach { deletePart(it.id) }
        }
    }

    private suspend fun deletePart(id: Long) {
        cached("$id.bin").delete()
        val uid = Firebase.auth.currentUser?.uid ?: return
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
