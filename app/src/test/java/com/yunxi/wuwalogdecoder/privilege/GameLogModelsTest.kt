package com.yunxi.wuwalogdecoder.privilege

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GameLogModelsTest {
    @Test
    fun `servers map to the three expected Android data directories`() {
        assertEquals(
            "/storage/emulated/0/Android/data/com.kurogame.mingchao/files/UE4Game/Client/Client/Saved/Logs",
            GameServer.CN.logDirectory,
        )
        assertEquals(
            "/storage/emulated/0/Android/data/com.kurogame.wutheringwaves.global/files/UE4Game/Client/Client/Saved/Logs",
            GameServer.GLOBAL.logDirectory,
        )
        assertEquals(
            "/storage/emulated/0/Android/data/com.kurogame.mingchao.bilibili/files/UE4Game/Client/Client/Saved/Logs",
            GameServer.BILIBILI.logDirectory,
        )
    }

    @Test
    fun `allows only Client log files below an approved directory`() {
        for (server in GameServer.entries) {
            val file = GameLogPathPolicy.requireAllowedLogFile(
                "${server.logDirectory}/Client-backup.log",
            )
            assertEquals("Client-backup.log", file.name)
            assertNotNull(GameServer.fromDirectory(server.logDirectory))
        }
    }

    @Test
    fun `rejects non Client logs and traversal outside approved directory`() {
        assertThrows(SecurityException::class.java) {
            GameLogPathPolicy.requireAllowedLogFile("${GameServer.CN.logDirectory}/Other.log")
        }
        assertThrows(SecurityException::class.java) {
            GameLogPathPolicy.requireAllowedLogFile("${GameServer.CN.logDirectory}/../Client.log")
        }
        assertTrue(!GameLogPathPolicy.isClientLogName("Client.log\nOther"))
    }
}
