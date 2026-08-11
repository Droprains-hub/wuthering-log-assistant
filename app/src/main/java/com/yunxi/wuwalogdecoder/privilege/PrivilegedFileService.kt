package com.yunxi.wuwalogdecoder.privilege

import android.content.Context
import android.os.ParcelFileDescriptor
import android.os.Process
import androidx.annotation.Keep
import kotlin.system.exitProcess

/**
 * 由 Shizuku 在 shell/root UID 下创建的最小只读服务。
 *
 * 服务只接受 [GameServer] 定义的三个 Logs 目录，并且只打开 Client*.log。
 */
@Keep
class PrivilegedFileService : IPrivilegedFileService.Stub {
    constructor() : super()

    @Keep
    constructor(@Suppress("UNUSED_PARAMETER") context: Context) : super()

    override fun destroy() {
        exitProcess(0)
    }

    override fun listLogEntries(directory: String): Array<String> {
        val allowedDirectory = GameLogPathPolicy.requireAllowedDirectory(directory)
        if (!allowedDirectory.isDirectory) return emptyArray()

        return allowedDirectory.listFiles()
            .orEmpty()
            .asSequence()
            .filter { it.isFile && GameLogPathPolicy.isClientLogName(it.name) }
            .sortedByDescending { it.lastModified() }
            .map { "${it.name}\t${it.length()}\t${it.lastModified()}" }
            .toList()
            .toTypedArray()
    }

    override fun openLogFile(path: String): ParcelFileDescriptor {
        val file = GameLogPathPolicy.requireAllowedLogFile(path)
        if (!file.isFile) throw java.io.FileNotFoundException("日志文件不存在")
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getServiceUid(): Int = Process.myUid()
}
