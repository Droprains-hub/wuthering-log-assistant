package com.yunxi.wuwalogdecoder.ui

import com.yunxi.wuwalogdecoder.privilege.GameLogFile
import com.yunxi.wuwalogdecoder.privilege.GameServer

internal object ServerDetectionPolicy {
    fun choose(
        preferred: GameServer,
        logsByServer: Map<GameServer, List<GameLogFile>>,
    ): GameServer {
        if (logsByServer[preferred].orEmpty().isNotEmpty()) return preferred
        return logsByServer
            .filterValues { it.isNotEmpty() }
            .maxByOrNull { (_, logs) -> logs.maxOf(GameLogFile::lastModified) }
            ?.key
            ?: preferred
    }
}
