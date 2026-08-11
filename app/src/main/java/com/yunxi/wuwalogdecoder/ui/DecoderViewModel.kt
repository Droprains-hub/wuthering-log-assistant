package com.yunxi.wuwalogdecoder.ui

import android.app.Application
import android.net.Uri
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yunxi.wuwalogdecoder.R
import com.yunxi.wuwalogdecoder.core.DetectionResult
import com.yunxi.wuwalogdecoder.core.LogState
import com.yunxi.wuwalogdecoder.data.DecryptMetrics
import com.yunxi.wuwalogdecoder.data.DecryptProgress
import com.yunxi.wuwalogdecoder.data.DocumentRepository
import com.yunxi.wuwalogdecoder.data.LogDocument
import com.yunxi.wuwalogdecoder.privilege.AccessMode
import com.yunxi.wuwalogdecoder.privilege.GameLogFile
import com.yunxi.wuwalogdecoder.privilege.GameServer
import com.yunxi.wuwalogdecoder.privilege.PrivilegeState
import com.yunxi.wuwalogdecoder.privilege.PrivilegedAccessManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DecryptResult(
    val outputUri: Uri,
    val outputName: String,
    val metrics: DecryptMetrics,
)

data class DecoderUiState(
    val document: LogDocument? = null,
    val detection: DetectionResult? = null,
    val analyzing: Boolean = false,
    val decrypting: Boolean = false,
    val progress: DecryptProgress? = null,
    val result: DecryptResult? = null,
    val message: String? = null,
    val privilege: PrivilegeState = PrivilegeState(),
    val selectedServer: GameServer = GameServer.CN,
    val gameLogs: List<GameLogFile> = emptyList(),
    val serverLogCounts: Map<GameServer, Int> = emptyMap(),
    val scanning: Boolean = false,
) {
    val canDecrypt: Boolean
        get() {
            val sourceAvailable = document?.gameFile?.let { file ->
                file.accessMode == privilege.activeMode
            } ?: true
            return document != null && detection != null &&
                detection.state != LogState.EMPTY && !analyzing && !decrypting && sourceAvailable
        }
}

class DecoderViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val privilegedAccess = PrivilegedAccessManager(application)
    private val repository = DocumentRepository(application, privilegedAccess)
    private val preferences = application.getSharedPreferences("decoder_preferences", 0)
    private val initialServer = runCatching {
        GameServer.valueOf(preferences.getString(PREFERENCE_SERVER, null).orEmpty())
    }.getOrDefault(GameServer.CN)
    private val mutableState = MutableStateFlow(
        DecoderUiState(
            privilege = privilegedAccess.state.value,
            selectedServer = initialServer,
        ),
    )
    val state: StateFlow<DecoderUiState> = mutableState.asStateFlow()

    private var work: Job? = null
    private var scanWork: Job? = null
    private var operationId = 0L
    private var scanId = 0L

    init {
        viewModelScope.launch {
            var previousMode: AccessMode? = null
            privilegedAccess.state.collectLatest { privilege ->
                mutableState.update { it.copy(privilege = privilege) }
                val newMode = privilege.activeMode
                if (newMode != null && newMode != previousMode) {
                    scanAllGameLogs()
                }
                previousMode = newMode
            }
        }
    }

    fun requestShizukuPermission() {
        privilegedAccess.requestShizukuPermission()
    }

    fun requestRootAccess() {
        viewModelScope.launch {
            privilegedAccess.requestRootAccess()
        }
    }

    fun selectServer(server: GameServer) {
        if (server == mutableState.value.selectedServer) return
        preferences.edit { putString(PREFERENCE_SERVER, server.name) }
        operationId++
        work?.cancel()
        mutableState.update {
            it.copy(
                selectedServer = server,
                gameLogs = emptyList(),
                document = null,
                detection = null,
                analyzing = false,
                progress = null,
                result = null,
                message = null,
            )
        }
        scanGameLogs()
    }

    fun scanGameLogs() {
        if (privilegedAccess.state.value.activeMode == null) {
            mutableState.update { it.copy(message = app.getString(R.string.permission_required)) }
            return
        }
        val server = mutableState.value.selectedServer
        val currentScanId = ++scanId
        scanWork?.cancel()
        mutableState.update { it.copy(scanning = true, message = null) }
        scanWork = viewModelScope.launch {
            runCatching { privilegedAccess.listLogs(server) }
                .onSuccess { logs ->
                    if (currentScanId != scanId) return@onSuccess
                    val currentPath = mutableState.value.document?.gameFile?.path
                    mutableState.update {
                        it.copy(
                            gameLogs = logs,
                            serverLogCounts = it.serverLogCounts + (server to logs.size),
                            scanning = false,
                        )
                    }
                    val selected = logs.firstOrNull { it.path == currentPath } ?: logs.firstOrNull()
                    when {
                        selected != null -> selectGameLog(selected)
                        else -> {
                            operationId++
                            work?.cancel()
                            mutableState.update {
                                it.copy(
                                    document = null,
                                    detection = null,
                                    analyzing = false,
                                    result = null,
                                    message = app.getString(
                                        R.string.no_logs_server,
                                        app.getString(server.displayNameRes),
                                    ),
                                )
                            }
                        }
                    }
                }
                .onFailure { error ->
                    if (error !is CancellationException && currentScanId == scanId) {
                        mutableState.update {
                            it.copy(
                                scanning = false,
                                gameLogs = emptyList(),
                                message = error.deepestMessage(app.getString(R.string.read_logs_failed)),
                            )
                        }
                    }
                }
        }
    }

    private fun scanAllGameLogs() {
        if (privilegedAccess.state.value.activeMode == null) return

        val currentScanId = ++scanId
        scanWork?.cancel()
        mutableState.update { it.copy(scanning = true, message = null) }
        scanWork = viewModelScope.launch {
            val logsByServer = linkedMapOf<GameServer, List<GameLogFile>>()
            var firstFailure: Throwable? = null
            for (server in GameServer.entries) {
                runCatching { privilegedAccess.listLogs(server) }
                    .onSuccess { logsByServer[server] = it }
                    .onFailure { error ->
                        if (error is CancellationException) throw error
                        firstFailure = firstFailure ?: error
                    }
            }
            if (currentScanId != scanId) return@launch

            val scanFailure = firstFailure
            if (logsByServer.isEmpty() && scanFailure != null) {
                mutableState.update {
                    it.copy(
                        scanning = false,
                        gameLogs = emptyList(),
                        serverLogCounts = emptyMap(),
                        message = scanFailure.deepestMessage(app.getString(R.string.read_logs_failed)),
                    )
                }
                return@launch
            }

            val preferred = mutableState.value.selectedServer
            val detectedServer = ServerDetectionPolicy.choose(preferred, logsByServer)
            val detectedLogs = logsByServer[detectedServer].orEmpty()
            preferences.edit { putString(PREFERENCE_SERVER, detectedServer.name) }
            mutableState.update {
                it.copy(
                    selectedServer = detectedServer,
                    gameLogs = detectedLogs,
                    serverLogCounts = GameServer.entries.associateWith { server ->
                        logsByServer[server].orEmpty().size
                    },
                    scanning = false,
                )
            }

            val latest = detectedLogs.firstOrNull()
            if (latest != null) {
                selectGameLog(latest)
            } else {
                operationId++
                work?.cancel()
                mutableState.update {
                    it.copy(
                        document = null,
                        detection = null,
                        analyzing = false,
                        result = null,
                        message = app.getString(R.string.no_logs_all),
                    )
                }
            }
        }
    }

    fun selectGameLog(file: GameLogFile) {
        startAnalysis { repository.fromGameLog(file) }
    }

    fun selectLog(uri: Uri) {
        repository.retainReadPermission(uri)
        startAnalysis { repository.readDocument(uri) }
    }

    private fun startAnalysis(loadDocument: suspend () -> LogDocument) {
        val currentId = ++operationId
        work?.cancel()
        mutableState.update {
            it.copy(
                document = null,
                detection = null,
                analyzing = true,
                decrypting = false,
                progress = null,
                result = null,
                message = null,
            )
        }
        work = viewModelScope.launch {
            runCatching {
                val document = loadDocument()
                if (currentId == operationId) {
                    mutableState.update { it.copy(document = document) }
                }
                val detection = repository.analyze(document)
                document to detection
            }.onSuccess { (document, detection) ->
                if (currentId == operationId) {
                    mutableState.update {
                        it.copy(
                            document = document,
                            detection = detection,
                            analyzing = false,
                        )
                    }
                }
            }.onFailure { error ->
                if (error !is CancellationException && currentId == operationId) {
                    mutableState.update {
                        it.copy(
                            document = null,
                            detection = null,
                            analyzing = false,
                            message = error.deepestMessage(app.getString(R.string.read_file_failed)),
                        )
                    }
                }
            }
        }
    }

    fun decryptTo(outputUri: Uri) {
        val snapshot = mutableState.value
        val document = snapshot.document ?: return
        if (!snapshot.canDecrypt) return

        val currentId = ++operationId
        val fallbackOutputName = suggestedOutputName(document.displayName)
        work?.cancel()
        mutableState.update {
            it.copy(
                decrypting = true,
                progress = DecryptProgress(0L, document.size, 0f, 0.0, null),
                result = null,
                message = null,
            )
        }

        work = viewModelScope.launch {
            try {
                val metrics = repository.decrypt(document, outputUri) { progress ->
                    if (currentId == operationId) {
                        mutableState.update { it.copy(progress = progress) }
                    }
                }
                val actualOutputName = runCatching {
                    repository.readDocument(outputUri).displayName
                }.getOrDefault(fallbackOutputName)
                if (currentId == operationId) {
                    mutableState.update {
                        it.copy(
                            decrypting = false,
                            progress = null,
                            result = DecryptResult(outputUri, actualOutputName, metrics),
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                withContext(NonCancellable) { repository.deleteDocument(outputUri) }
                throw cancelled
            } catch (error: Throwable) {
                repository.deleteDocument(outputUri)
                if (currentId == operationId) {
                    mutableState.update {
                        it.copy(
                            decrypting = false,
                            progress = null,
                            message = error.deepestMessage(app.getString(R.string.decrypt_failed)),
                        )
                    }
                }
            }
        }
    }

    fun cancelDecrypt() {
        if (!mutableState.value.decrypting) return
        operationId++
        work?.cancel()
        mutableState.update {
            it.copy(
                decrypting = false,
                progress = null,
                message = app.getString(R.string.cancelled_cleanup),
            )
        }
    }

    fun clearSelection() {
        operationId++
        work?.cancel()
        mutableState.update {
            it.copy(
                document = null,
                detection = null,
                analyzing = false,
                decrypting = false,
                progress = null,
                result = null,
                message = null,
            )
        }
    }

    fun showMessage(message: String) {
        mutableState.update { it.copy(message = message) }
    }

    fun consumeMessage() {
        mutableState.update { it.copy(message = null) }
    }

    fun suggestedOutputName(): String = mutableState.value.document
        ?.displayName
        ?.let(::suggestedOutputName)
        ?: "Client_readable.log"

    override fun onCleared() {
        scanWork?.cancel()
        work?.cancel()
        privilegedAccess.close()
        super.onCleared()
    }

    private fun suggestedOutputName(inputName: String): String {
        val stem = inputName.substringBeforeLast('.', inputName)
            .removeSuffix("_readable")
            .ifBlank { "Client" }
        return "${stem}_readable.log"
    }

    private fun Throwable.deepestMessage(fallback: String): String {
        var current: Throwable = this
        while (current.cause != null && current.cause !== current) {
            current = current.cause!!
        }
        return current.message?.takeIf { it.isNotBlank() } ?: fallback
    }

    private companion object {
        const val PREFERENCE_SERVER = "selected_server"
    }
}
