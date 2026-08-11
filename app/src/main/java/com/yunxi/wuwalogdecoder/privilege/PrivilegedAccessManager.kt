package com.yunxi.wuwalogdecoder.privilege

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.ParcelFileDescriptor
import com.yunxi.wuwalogdecoder.BuildConfig
import com.yunxi.wuwalogdecoder.R
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.TimeUnit
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.atomic.AtomicBoolean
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
    private val rootCommands = RootCommandExecutor()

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
                detail = appContext.getString(R.string.shizuku_stopped),
            )
        }
    }
    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, result ->
        if (requestCode != SHIZUKU_PERMISSION_REQUEST) return@OnRequestPermissionResultListener
        if (result == PackageManager.PERMISSION_GRANTED) {
            bindShizukuService()
        } else {
            mutableState.update {
                it.copy(shizukuStatus = AccessStatus.DENIED, detail = appContext.getString(R.string.shizuku_denied))
            }
        }
    }
    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            val service = IPrivilegedFileService.Stub.asInterface(binder)
            if (service == null || !binder.pingBinder()) {
                mutableState.update {
                    it.copy(shizukuStatus = AccessStatus.ERROR, detail = appContext.getString(R.string.shizuku_invalid))
                }
                return
            }
            shizukuService = service
            val uid = runCatching { service.getServiceUid() }.getOrNull()
            mutableState.update {
                it.copy(
                    shizukuStatus = AccessStatus.GRANTED,
                    shizukuUid = uid,
                    detail = appContext.getString(
                        if (uid == 0) R.string.shizuku_root_connected else R.string.shizuku_adb_connected,
                    ),
                )
            }
        }

        override fun onServiceDisconnected(name: ComponentName) {
            shizukuService = null
            mutableState.update {
                it.copy(
                    shizukuStatus = AccessStatus.READY,
                    shizukuUid = null,
                    detail = appContext.getString(R.string.shizuku_disconnected),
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
                it.copy(
                    shizukuStatus = AccessStatus.ERROR,
                    detail = error.message ?: appContext.getString(R.string.shizuku_init_failed),
                )
            }
        }
    }

    fun requestShizukuPermission() {
        runCatching {
            if (!Shizuku.pingBinder()) {
                mutableState.update {
                    it.copy(shizukuStatus = AccessStatus.NOT_RUNNING, detail = appContext.getString(R.string.shizuku_start_first))
                }
                return
            }
            if (Shizuku.isPreV11()) {
                mutableState.update {
                    it.copy(shizukuStatus = AccessStatus.ERROR, detail = appContext.getString(R.string.shizuku_version_required))
                }
                return
            }
            when {
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> bindShizukuService()
                Shizuku.shouldShowRequestPermissionRationale() -> mutableState.update {
                    it.copy(shizukuStatus = AccessStatus.DENIED, detail = appContext.getString(R.string.shizuku_allow_again))
                }
                else -> {
                    mutableState.update {
                        it.copy(shizukuStatus = AccessStatus.REQUESTING, detail = appContext.getString(R.string.shizuku_waiting))
                    }
                    Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST)
                }
            }
        }.onFailure { error ->
            mutableState.update {
                it.copy(
                    shizukuStatus = AccessStatus.ERROR,
                    detail = error.message ?: appContext.getString(R.string.shizuku_request_failed),
                )
            }
        }
    }

    suspend fun requestRootAccess(): Boolean = withContext(Dispatchers.IO) {
        mutableState.update {
            it.copy(rootStatus = AccessStatus.REQUESTING, detail = appContext.getString(R.string.root_waiting))
        }
        var failureDetail: String? = null
        val granted = runCatching {
            val result = rootCommands.execute("id -u")
            result.exitCode == 0 && result.stdout.lineSequence().any { it.trim() == "0" }
        }.onFailure { error ->
            failureDetail = when (error) {
                is RootCommandTimeoutException -> appContext.getString(R.string.root_timeout)
                else -> error.message?.takeIf { it.isNotBlank() }
                    ?: appContext.getString(R.string.root_denied)
            }
        }.getOrDefault(false)

        mutableState.update {
            it.copy(
                rootStatus = if (granted) AccessStatus.GRANTED else AccessStatus.DENIED,
                detail = if (granted) {
                    appContext.getString(R.string.root_granted)
                } else {
                    failureDetail ?: appContext.getString(R.string.root_denied)
                },
            )
        }
        granted
    }

    suspend fun listLogs(server: GameServer): List<GameLogFile> = withContext(Dispatchers.IO) {
        when (val mode = mutableState.value.activeMode) {
            AccessMode.SHIZUKU -> listWithShizuku(server)
            AccessMode.ROOT -> listWithRoot(server)
            null -> throw IOException(appContext.getString(R.string.permission_required))
        }.sortedByDescending { it.lastModified }
    }

    fun openLog(file: GameLogFile): InputStream {
        GameLogPathPolicy.requireAllowedLogFile(file.path)
        return when (file.accessMode) {
            AccessMode.SHIZUKU -> {
                val service = shizukuService
                    ?: throw IOException(appContext.getString(R.string.shizuku_service_unavailable))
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
                    it.copy(shizukuStatus = AccessStatus.ERROR, detail = appContext.getString(R.string.shizuku_version_required))
                }
                return
            }
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                bindShizukuService()
            } else {
                mutableState.update {
                    it.copy(shizukuStatus = AccessStatus.READY, detail = appContext.getString(R.string.shizuku_running))
                }
            }
        }.onFailure { error ->
            mutableState.update {
                it.copy(
                    shizukuStatus = AccessStatus.ERROR,
                    detail = error.message ?: appContext.getString(R.string.shizuku_state_failed),
                )
            }
        }
    }

    private fun bindShizukuService() {
        if (shizukuService != null) {
            mutableState.update { it.copy(shizukuStatus = AccessStatus.GRANTED) }
            return
        }
        mutableState.update {
            it.copy(shizukuStatus = AccessStatus.CONNECTING, detail = appContext.getString(R.string.shizuku_connecting))
        }
        Shizuku.bindUserService(userServiceArgs, serviceConnection)
    }

    private fun listWithShizuku(server: GameServer): List<GameLogFile> {
        val service = shizukuService
            ?: throw IOException(appContext.getString(R.string.shizuku_service_unavailable))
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
        val result = try {
            rootCommands.execute(script)
        } catch (error: RootCommandTimeoutException) {
            throw IOException(appContext.getString(R.string.root_scan_timeout), error)
        }
        if (result.exitCode != 0) {
            throw IOException(result.stderr.trim().ifBlank { appContext.getString(R.string.root_scan_failed) })
        }
        return result.stdout.lineSequence().mapNotNull { entry ->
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

    private inner class RootProcessInputStream(private val process: Process) : InputStream() {
        private val delegate = process.inputStream
        private var reachedEnd = false
        private val firstByteReceived = AtomicBoolean(false)
        private val startupTimedOut = AtomicBoolean(false)
        private val watchdog = Executors.newSingleThreadScheduledExecutor { task ->
            Thread(task, "wuwalog-root-read-watchdog").apply { isDaemon = true }
        }
        private val startupTimeout: ScheduledFuture<*> = watchdog.schedule({
            if (firstByteReceived.compareAndSet(false, true) && process.isAlive) {
                startupTimedOut.set(true)
                process.destroyForcibly()
            }
        }, 20, TimeUnit.SECONDS)

        override fun read(): Int = verifyRead(delegate.read())

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
            verifyRead(delegate.read(buffer, offset, length))

        override fun available(): Int = delegate.available()

        override fun close() {
            startupTimeout.cancel(true)
            watchdog.shutdownNow()
            runCatching { delegate.close() }
            if (!reachedEnd) process.destroy()
            runCatching { process.errorStream.close() }
        }

        private fun verifyRead(result: Int): Int {
            if (result >= 0) {
                if (firstByteReceived.compareAndSet(false, true)) startupTimeout.cancel(false)
                return result
            }
            if (reachedEnd) return result
            reachedEnd = true
            startupTimeout.cancel(false)
            watchdog.shutdownNow()
            if (startupTimedOut.get()) throw IOException(appContext.getString(R.string.root_read_start_timeout))
            if (!process.waitFor(10, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                throw IOException(appContext.getString(R.string.root_read_timeout))
            }
            if (process.exitValue() != 0) {
                val error = process.errorStream.bufferedReader().use { it.readText() }.trim()
                throw IOException(error.ifBlank { appContext.getString(R.string.root_read_failed) })
            }
            return result
        }
    }

    private companion object {
        const val SHIZUKU_PERMISSION_REQUEST = 4101
    }
}
