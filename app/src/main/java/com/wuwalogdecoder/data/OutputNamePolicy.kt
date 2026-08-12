package com.wuwalogdecoder.data

import com.wuwalogdecoder.privilege.GameServer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object OutputNamePolicy {
    fun create(inputName: String, server: GameServer?, timestamp: Long): String {
        val stem = inputName.substringBeforeLast('.', inputName)
            .removeSuffix("_readable")
            .ifBlank { "Client" }
        val serverPrefix = when (server) {
            GameServer.CN -> "CN"
            GameServer.GLOBAL -> "Global"
            GameServer.BILIBILI -> "Bilibili"
            null -> "Manual"
        }
        val formattedTime = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(timestamp))
        return "${serverPrefix}_${stem}_${formattedTime}_readable.log"
    }
}
