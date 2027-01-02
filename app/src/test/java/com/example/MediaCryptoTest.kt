package com.example

import com.example.data.MediaCrypto
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayOutputStream
import kotlin.random.Random

class MediaCryptoTest {
    private val key = Random(1).nextBytes(32)
    private val piece = 1 shl 20

    private fun seal(data: ByteArray) =
        ByteArrayOutputStream().also { MediaCrypto.encrypt(key, data.inputStream(), it) }.toByteArray()

    private fun unseal(data: ByteArray, with: ByteArray = key) =
        ByteArrayOutputStream().also { MediaCrypto.decrypt(with, data.inputStream(), it) }.toByteArray()

    @Test
    fun roundTripsAtPieceBoundaries() {
        for (size in listOf(0, 1, piece - 1, piece, piece + 1, 3 * piece, 3 * piece + 7)) {
            val data = Random(size).nextBytes(size)
            assertArrayEquals(data, unseal(seal(data)))
        }
    }

    @Test
    fun refusesWrongKeyChangedAndCutFiles() {
        val sealed = seal(Random(2).nextBytes(2 * piece + 5))
        assertThrows(Exception::class.java) { unseal(sealed, Random(3).nextBytes(32)) }
        val changed = sealed.copyOf().also { it[100] = (it[100] + 1).toByte() }
        assertThrows(Exception::class.java) { unseal(changed) }
        assertThrows(Exception::class.java) { unseal(sealed.copyOf(piece + 16)) }
    }
}
