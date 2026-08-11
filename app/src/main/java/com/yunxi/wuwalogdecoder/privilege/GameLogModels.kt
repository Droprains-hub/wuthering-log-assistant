package com.yunxi.wuwalogdecoder.privilege

import java.io.File

enum class GameServer(
    val displayName: String,
    val packageName: String,
    val gameName: String,
) {
    CN(
        displayName = "国服",
        packageName = "com.kurogame.mingchao",
        gameName = "鸣潮",
    ),
    GLOBAL(
        displayName = "国际服",
        packageName = "com.kurogame.wutheringwaves.global",
        gameName = "Wuthering Waves",
    ),
    BILIBILI(
        displayName = "哔哩哔哩服",
        packageName = "com.kurogame.mingchao.bilibili",
        gameName = "鸣潮",
    );

    val logDirectory: String
        get() = "/storage/emulated/0/Android/data/$packageName/files/UE4Game/Client/Client/Saved/Logs"

    companion object {
        fun fromDirectory(directory: String): GameServer? {
            val requested = runCatching { File(directory).canonicalPath }.getOrNull() ?: return null
            return entries.firstOrNull {
                runCatching { File(it.logDirectory).canonicalPath }.getOrNull() == requested
            }
        }
    }
}

enum class AccessMode {
    SHIZUKU,
    ROOT,
}

data class GameLogFile(
    val server: GameServer,
    val path: String,
    val name: String,
    val size: Long,
    val lastModified: Long,
    val accessMode: AccessMode,
)

object GameLogPathPolicy {
    fun requireAllowedDirectory(directory: String): File {
        val server = GameServer.fromDirectory(directory)
            ?: throw SecurityException("不允许访问该目录")
        return File(server.logDirectory).canonicalFile
    }

    fun requireAllowedLogFile(path: String): File {
        val file = File(path).canonicalFile
        val parent = file.parentFile?.canonicalPath
            ?: throw SecurityException("日志路径无效")
        val allowedParent = GameServer.entries.any {
            File(it.logDirectory).canonicalPath == parent
        }
        if (!allowedParent || !isClientLogName(file.name)) {
            throw SecurityException("只允许读取 Client 开头的游戏日志")
        }
        return file
    }

    fun isClientLogName(name: String): Boolean {
        if (!name.startsWith("Client", ignoreCase = true) ||
            !name.endsWith(".log", ignoreCase = true)
        ) {
            return false
        }
        return name.none { it == '/' || it == '\\' || it == '\u0000' || it == '\r' || it == '\n' || it == '\t' }
    }
}

