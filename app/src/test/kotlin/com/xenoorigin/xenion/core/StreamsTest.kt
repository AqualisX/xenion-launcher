package com.xenoorigin.xenion.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class StreamsTest {
    @Test fun readsEverythingWhenShort() {
        assertArrayEquals(byteArrayOf(1, 2, 3), Streams.readUpTo(byteArrayOf(1, 2, 3).inputStream(), 10))
    }

    @Test fun stopsAtTheLimit() {
        val big = ByteArray(200_000) { it.toByte() }
        val got = Streams.readUpTo(big.inputStream(), 100_001)
        assertEquals(100_001, got.size)
        assertArrayEquals(big.copyOf(100_001), got)
    }
}
