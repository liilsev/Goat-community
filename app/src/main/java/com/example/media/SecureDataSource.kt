package com.example.media

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSpec
import com.example.data.MediaRef
import com.example.data.SecureFiles
import kotlinx.coroutines.runBlocking
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile

/** Reads an encrypted video piece by piece. Runs on the player's loading thread. */
@OptIn(UnstableApi::class)
class SecureDataSource(item: String) : BaseDataSource(true) {
    private val ref = MediaRef.parse(item)
    private var uri: Uri? = null
    private var position = 0L
    private var remaining = 0L
    private var file: RandomAccessFile? = null
    private var fileIndex = -1

    override fun open(dataSpec: DataSpec): Long {
        uri = dataSpec.uri
        transferInitializing(dataSpec)
        position = dataSpec.position
        // Older videos are one file whose size is only known once it is here.
        val size = if (ref.size >= 0) ref.size else piece(0).length()
        remaining = if (dataSpec.length != C.LENGTH_UNSET.toLong()) dataSpec.length else size - position
        transferStarted(dataSpec)
        return remaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (remaining <= 0) return C.RESULT_END_OF_INPUT
        val index = if (ref.parts.size == 1) 0 else (position / MediaRef.PIECE_BYTES).toInt()
        if (index != fileIndex) {
            file?.close()
            file = RandomAccessFile(piece(index), "r")
            fileIndex = index
        }
        val open = file ?: return C.RESULT_END_OF_INPUT
        open.seek(position - index * MediaRef.PIECE_BYTES)
        val read = open.read(buffer, offset, minOf(length.toLong(), remaining).toInt())
        if (read < 0) return C.RESULT_END_OF_INPUT
        position += read
        remaining -= read
        bytesTransferred(read)
        return read
    }

    private fun piece(index: Int): File = try {
        runBlocking { SecureFiles.part(ref.parts[index]) }
    } catch (e: Exception) {
        throw IOException(e.message, e)
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        file?.close()
        file = null
        fileIndex = -1
        if (uri != null) {
            uri = null
            transferEnded()
        }
    }
}
