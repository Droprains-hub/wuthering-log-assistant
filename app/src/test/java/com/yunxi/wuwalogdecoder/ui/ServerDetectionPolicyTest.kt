package com.yunxi.wuwalogdecoder.ui

import com.yunxi.wuwalogdecoder.privilege.AccessMode
import com.yunxi.wuwalogdecoder.privilege.GameLogFile
import com.yunxi.wuwalogdecoder.privilege.GameServer
import org.junit.Assert.assertEquals
import org.junit.Test

class ServerDetectionPolicyTest {
    @Test
    fun `keeps the remembered server when it has logs`() {
        val result = ServerDetectionPolicy.choose(
            preferred = GameServer.GLOBAL,
            logsByServer = mapOf(
                GameServer.CN to listOf(log(GameServer.CN, 200)),
                GameServer.GLOBAL to listOf(log(GameServer.GLOBAL, 100)),
            ),
        )

        assertEquals(GameServer.GLOBAL, result)
    }

    @Test
    fun `chooses the server with the newest log when remembered server is empty`() {
        val result = ServerDetectionPolicy.choose(
            preferred = GameServer.BILIBILI,
            logsByServer = mapOf(
                GameServer.CN to listOf(log(GameServer.CN, 100)),
                GameServer.GLOBAL to listOf(log(GameServer.GLOBAL, 300)),
                GameServer.BILIBILI to emptyList(),
            ),
        )

        assertEquals(GameServer.GLOBAL, result)
    }

    @Test
    fun `keeps the remembered server when no logs exist`() {
        assertEquals(
            GameServer.BILIBILI,
            ServerDetectionPolicy.choose(GameServer.BILIBILI, emptyMap()),
        )
    }

    private fun log(server: GameServer, modified: Long) = GameLogFile(
        server = server,
        path = "${server.logDirectory}/Client.log",
        name = "Client.log",
        size = 10,
        lastModified = modified,
        accessMode = AccessMode.SHIZUKU,
    )
}
