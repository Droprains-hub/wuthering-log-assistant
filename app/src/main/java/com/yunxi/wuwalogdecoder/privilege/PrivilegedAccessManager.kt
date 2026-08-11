package com.yunxi.wuwalogdecoder.privilege

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.ParcelFileDescriptor
import com.yunxi.wuwalogdecoder.BuildConfig
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

enum class AccessStatus {
    NOT_RUNNING,
    READY,
    REQUESTING,
    CONNECTING,
    GRANTED,
    DENIED,
    ERROR,
}

data class PrivilegeState(
    val shizukuStatus: AccessStatus = AccessStatus.NOT_RUNNING,
    val shizukuUid: Int? = null,
    val rootStatus: AccessStatus = AccessStatus.READY,
    val detail: String? = null,
) {
    val activeMode: AccessMode?
        get() = when {
            shizukuStatus == AccessStatus.GRANTED -> AccessMode.SHIZUKU
            rootStatus == AccessStatus.GRANTED -> AccessMode.ROOT
            else -> null
        }
}

class PrivilegedAccessManager(context: Context) : AutoCloseable {
    private val appContext = context.applicationContext
    private val mutableState = MutableStateFlow(PrivilegeState())
    val state: StateFlow<PrivilegeState> = mutableState.asStateFlow()

    @Volatile
    private var shizukuService: IPrivilegedFileService? = null

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshShizukuState()
    }
    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        shizukuService = null
        mutableState.update {
            it.copy(
                shizukuStatus = AccessStatus.NOT_RUNNING,
                shizukuUid = null,
                detail = "Shizuku 服务已停止",
            )
        }
    }
    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, result ->
        if (requestCode != SHIZUKU_PERMISSION_REQUEST) return@OnRequestPermissionResultListener
        if (result == PackageManager.PERMISSION_GRANTED) {
            bindShizukuService()
        } else {
            mutableState.update {
                it.copy(shizukuStatus = AccessStatus.DENIED, detail = "Shizuku 授权被拒绝")
            }
        }
    }
    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            val service = IPrivilegedFileService.Stub.asInterface(binder)
            if (service == null || !binder.pingBinder()) {
                mutableState.update {
                    it.copy(shizukuStatus = AccessStatus.ERROR, detail = "Shizuku 文件服务连接无效")
                }
                return
            }
            shizukuService = service
            val uid = runCatching { service.getServiceUid() }.getOrNull()
            mutableState.update {
                it.copy(
                    shizukuStatus = AccessStatus.GRANTED,
                    shizukuUid = uid,
                    detail = if (uid == 0) "Shizuku 已通过 root 连接" else "Shizuku 已通过 ADB shell 连接",
                )
            }
        }

        override fun onServiceDisconnected(name: ComponentName) {
            shizukuService = null
            mutableState.update {
                it.copy(
                    shizukuStatus = AccessStatus.READY,
                    shizukuUid = null,
                    detail = "Shizuku 文件服务已断开",
                )
            }
        }
    }

    private val userServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(appContext.packageName, PrivilegedFileService::class.java.name),
        )
            .tag("wuwalog_file_access")
            .daemon(false)
            .processNameSuffix("privileged")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    init {
        runCatching {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionResultListener)
        }.onFailure { error ->
            mutableState.update {
                it.copy(shizukuStatus = AccessStatus.ERROR, detail = error.message ?: "Shizuku 初始化失败")
            }
        }
    }

    fun requestShizukuPermission() {
        runCatching {
            if (!Shizuku.pingBinder()) {
                mutableState.update {
                    it.copy(shizukuStatus = AccessStatus.NOT_RUNNING, detail = "请先安装并启动 Shizuku")
                }
                return
            }
            if (Shizuku.isPreV11()) {
                mutableState.update {
                    it.copy(shizukuStatus = AccessStatus.ERROR, detail = "需要 Shizuku 11 或更高版本")
                }
                return
            }
            when {
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> bindShizukuService()
                Shizuku.shouldShowRequestPermissionRationale() -> mutableState.update {
                    it.copy(shizukuStatus = AccessStatus.DENIED, detail = "请在 Shizuku 的授权应用中重新允许本应用")
                }
                else -> {
                    mutableState.update {
                        it.copy(shizukuStatus = AccessStatus.REQUESTING, detail = "等待 Shizuku 授权")
                    }
                    Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST)
                }
            }
        }.onFailure { error ->
            mutableState.update {
                it.copy(shizukuStatus = AccessStatus.ERROR, detail = error.message ?: "无法请求 Shizuku 授权")
            }
        }
    }

    suspend fun requestRootAccess(): Boolean = withContext(Dispatchers.IO) {
        mutableState.update {
            it.copy(rootStatus = AccessStatus.REQUESTING, detail = "等待 Root 管理器授权")
        }
        val granted = runCatching {
            val process = ProcessBuilder("su", "-c", "id -u")
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
            val finished = process.waitFor(20, TimeUnit.SECONDS)
            if (!finished) process.destroyForcibly()
            finished && process.exitValue() == 0 && output.lineSequence().any { it.trim() == "0" }
        }.getOrDefault(false)

        mutableState.update {
            it.copy(
                rootStatus = if (granted) AccessStatus.GRANTED else AccessStatus.DENIED,
                detail = if (granted) "Root 授权成功" else "未获得 Root 权限",
            )
        }
        granted
    }

    suspend fun listLogs(server: GameServer): List<GameLogFile> = withContext(Dispatchers.IO) {
        when (val mode = mutableState.value.activeMode) {
            AccessMode.SHIZUKU -> listWithShizuku(server)
            AccessMode.ROOT -> listWithRoot(server)
            null -> throw IOException("请先完成 Shizuku 或 Root 授权")
        }.sortedByDescending { it.lastModified }
    }

    fun openLog(file: GameLogFile): InputStream {
        GameLogPathPolicy.requireAllowedLogFile(file.path)
        return when (file.accessMode) {
            AccessMode.SHIZUKU -> {
                val service = shizukuService ?: throw IOException("Shizuku 文件服务未连接")
                val descriptor: ParcelFileDescriptor = service.openLogFile(file.path)
                ParcelFileDescriptor.AutoCloseInputStream(descriptor)
            }
            AccessMode.ROOT -> openWithRoot(file.path)
        }
    }

    private fun refreshShizukuState() {
        runCatching {
            if (Shizuku.isPreV11()) {
                mutableState.update {
                    it.copy(shizukuStatus = AccessStatus.ERROR, detail = "需要 Shizuku 11 或更高版本")
                }
                return
            }
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                bindShizukuService()
            } else {
                mutableState.update {
                    it.copy(shizukuStatus = AccessStatus.READY, detail = "Shizuku 已运行，等待授权")
                }
            }
        }.onFailure { error ->
            mutableState.update {
                it.copy(shizukuStatus = AccessStatus.ERROR, detail = error.message ?: "Shizuku 状态读取失败")
            }
        }
    }

    private fun bindShizukuService() {
        if (shizukuService != null) {
            mutableState.update { it.copy(shizukuStatus = AccessStatus.GRANTED) }
            return
        }
        mutableState.update {
            it.copy(shizukuStatus = AccessStatus.CONNECTING, detail = "正在连接 Shizuku 文件服务")
        }
        Shizuku.bindUserService(userServiceArgs, serviceConnection)
    }

    private fun listWithShizuku(server: GameServer): List<GameLogFile> {
        val service = shizukuService ?: throw IOException("Shizuku 文件服务未连接")
        return service.listLogEntries(server.logDirectory).mapNotNull { entry ->
            parseEntry(server, entry, AccessMode.SHIZUKU, timestampIsSeconds = false)
        }
    }

    private fun listWithRoot(server: GameServer): List<GameLogFile> {
        val directory = shellQuote(server.logDirectory)
        val script = """
            for f in $directory/Client*.log; do
              [ -f "${'$'}f" ] || continue
              n="${'$'}{f##*/}"
              s="${'$'}(stat -c %s "${'$'}f" 2>/dev/null)" || continue
              t="${'$'}(stat -c %Y "${'$'}f" 2>/dev/null)" || t=0
              printf '%s\t%s\t%s\n' "${'$'}n" "${'$'}s" "${'$'}t"
            done
        """.trimIndent()
        val process = ProcessBuilder("su", "-c", script).start()
        val output = process.inputStream.bufferedReader().use { it.readText() }
        val error = process.errorStream.bufferedReader().use { it.readText() }.trim()
        if (!process.waitFor(20, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            throw IOException("Root 扫描超时")
        }
        if (process.exitValue() != 0) {
            throw IOException(error.ifBlank { "Root 无法读取游戏日志目录" })
        }
        return output.lineSequence().mapNotNull { entry ->
            parseEntry(server, entry, AccessMode.ROOT, timestampIsSeconds = true)
        }.toList()
    }

    private fun parseEntry(
        server: GameServer,
        entry: String,
        mode: AccessMode,
        timestampIsSeconds: Boolean,
    ): GameLogFile? {
        val parts = entry.split('\t', limit = 3)
        if (parts.size != 3) return null
        val name = parts[0]
        if (!GameLogPathPolicy.isClientLogName(name)) return null
        val size = parts[1].toLongOrNull()?.takeIf { it >= 0L } ?: return null
        var modified = parts[2].toLongOrNull()?.takeIf { it >= 0L } ?: 0L
        if (timestampIsSeconds) modified *= 1000L
        val path = "${server.logDirectory}/$name"
        GameLogPathPolicy.requireAllowedLogFile(path)
        return GameLogFile(server, path, name, size, modified, mode)
    }

    private fun openWithRoot(path: String): InputStream {
        val allowed = GameLogPathPolicy.requireAllowedLogFile(path)
        val process = ProcessBuilder("su", "-c", "cat ${shellQuote(allowed.path)}").start()
        return RootProcessInputStream(process)
    }

    override fun close() {
        runCatching { Shizuku.removeBinderReceivedListener(binderReceivedListener) }
        runCatching { Shizuku.removeBinderDeadListener(binderDeadListener) }
        runCatching { Shizuku.removeRequestPermissionResultListener(permissionResultListener) }
        runCatching {
            if (shizukuService != null) {
                Shizuku.unbindUserService(userServiceArgs, serviceConnection, false)
            }
        }
        shizukuService = null
    }

    private fun shellQuote(value: String): String = "'" + value.replace("'", "'\\''") + "'"

    private class RootProcessInputStream(private val process: Process) : InputStream() {
        private val delegate = process.inputStream
        private var reachedEnd = false

        override fun read(): Int = verifyAtEnd(delegate.read())

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
            verifyAtEnd(delegate.read(buffer, offset, length))

        override fun available(): Int = delegate.available()

        override fun close() {
            runCatching { delegate.close() }
            if (!reachedEnd) process.destroy()
            runCatching { process.errorStream.close() }
        }

        private fun verifyAtEnd(result: Int): Int {
            if (result >= 0 || reachedEnd) return result
            reachedEnd = true
            if (!process.waitFor(10, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                throw IOException("Root 读取日志超时")
            }
            if (process.exitValue() != 0) {
                val error = process.errorStream.bufferedReader().use { it.readText() }.trim()
                throw IOException(error.ifBlank { "Root 读取日志失败" })
            }
            return result
        }
    }

    private companion object {
        const val SHIZUKU_PERMISSION_REQUEST = 4101
    }
}
