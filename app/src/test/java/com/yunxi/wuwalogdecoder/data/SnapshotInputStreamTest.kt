package com.yunxi.wuwalogdecoder.data

import java.io.ByteArrayInputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class SnapshotInputStreamTest {
    @Test
    fun `stops at the size observed during scanning`() {
        val source = ByteArrayInputStream(byteArrayOf(1, 2, 3, 4, 5, 6))
        val snapshot = DocumentRepository.SnapshotInputStream(source, 4)

        assertEquals(4, snapshot.available())
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), snapshot.readBytes())
        assertEquals(-1, snapshot.read())
    }

    @Test
    fun `reports delegate eof when a live file was truncated`() {
        val snapshot = DocumentRepository.SnapshotInputStream(
            ByteArrayInputStream(byteArrayOf(1, 2)),
            4,
        )

        assertArrayEquals(byteArrayOf(1, 2), snapshot.readBytes())
        assertEquals(-1, snapshot.read())
    }
}
