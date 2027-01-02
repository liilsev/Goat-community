package com.example.data

import java.io.DataInputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * AES-256-GCM in 1 MB pieces, so a large video never has to fit in memory.
 * Every file gets its own key, which makes the piece number a safe nonce. The nonce
 * also marks the last piece, so a file that was cut short fails to decrypt.
 */
object MediaCrypto {
    private const val PIECE = 1 shl 20
    private const val TAG_BYTES = 16

    fun encrypt(key: ByteArray, input: InputStream, output: OutputStream) =
        process(Cipher.ENCRYPT_MODE, key, PIECE, input, output)

    fun decrypt(key: ByteArray, input: InputStream, output: OutputStream) =
        process(Cipher.DECRYPT_MODE, key, PIECE + TAG_BYTES, input, output)

    private fun process(mode: Int, key: ByteArray, size: Int, input: InputStream, output: OutputStream) {
        val source = DataInputStream(input)
        val secret = SecretKeySpec(key, "AES")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        var current = ByteArray(size)
        var next = ByteArray(size)
        var length = fill(source, current)
        var index = 0L
        while (true) {
            val nextLength = if (length == size) fill(source, next) else 0
            val last = nextLength == 0
            val nonce = ByteBuffer.allocate(12).putLong(index).put(if (last) 1 else 0).array()
            cipher.init(mode, secret, GCMParameterSpec(TAG_BYTES * 8, nonce))
            output.write(cipher.doFinal(current, 0, length))
            if (last) break
            current = next.also { next = current }
            length = nextLength
            index++
        }
    }

    /** Reads until the buffer is full or the input ends. */
    private fun fill(input: InputStream, buffer: ByteArray): Int {
        var total = 0
        while (total < buffer.size) {
            val read = input.read(buffer, total, buffer.size - total)
            if (read < 0) break
            total += read
        }
        return total
    }
}
