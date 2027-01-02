package com.example

import com.example.data.MediaRef
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaRefTest {
    @Test
    fun readsWhatItWrites() {
        val parts = listOf(MediaRef.Part(12, "abc-_="), MediaRef.Part(13, "def="))
        val item = MediaRef.format('v', 1920, 1080, 4_000_000_000L, parts)
        assertEquals(MediaRef(true, 1920, 1080, 4_000_000_000L, parts), MediaRef.parse(item))
        assertEquals(listOf(item, item), MediaRef.items("$item|$item"))
    }

    @Test
    fun readsOlderItems() {
        assertEquals(MediaRef(false, 0, 0, -1L, listOf(MediaRef.Part(7, "k="))), MediaRef.parse("goat:7:k="))
    }
}
