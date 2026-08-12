package com.wuwalogdecoder.data

import com.wuwalogdecoder.privilege.GameServer
import org.junit.Assert.assertEquals
import org.junit.Test

class DecryptHistoryCodecTest {
    @Test
    fun `round trips entries with separators and unicode`() {
        val entries = listOf(
            DecryptHistoryEntry(
                id = "2",
                outputUri = "content://downloads/2|test",
                outputName = "国服_Client_2.log",
                sourceName = "Client-2.log",
                server = GameServer.CN,
                createdAt = 2,
                size = 200,
            ),
            DecryptHistoryEntry(
                id = "1",
                outputUri = "content://downloads/1",
                outputName = "Manual_Client_1.log",
                sourceName = "Client\n1.log",
                server = null,
                createdAt = 1,
                size = 100,
            ),
        )

        assertEquals(entries, DecryptHistoryCodec.decode(DecryptHistoryCodec.encode(entries)))
    }

    @Test
    fun `ignores damaged history rows`() {
        assertEquals(emptyList<DecryptHistoryEntry>(), DecryptHistoryCodec.decode("not-valid-base64"))
    }
}
