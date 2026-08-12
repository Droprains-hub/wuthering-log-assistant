package com.wuwalogdecoder.ui

import android.app.Application
import android.net.Uri
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wuwalogdecoder.R
import com.wuwalogdecoder.core.DetectionResult
import com.wuwalogdecoder.core.LogState
import com.wuwalogdecoder.data.DecryptMetrics
import com.wuwalogdecoder.data.DecryptProgress
import com.wuwalogdecoder.data.DecryptHistoryEntry
import com.wuwalogdecoder.data.DecryptHistoryStore
import com.wuwalogdecoder.data.DocumentRepository
import com.wuwalogdecoder.data.LogDocument
import com.wuwalogdecoder.data.OutputNamePolicy
import com.wuwalogdecoder.data.OutputDirectorySettings
import com.wuwalogdecoder.data.OutputDirectoryStore
import com.wuwalogdecoder.privilege.AccessMode
import com.wuwalogdecoder.privilege.GameLogFile
import com.wuwalogdecoder.privilege.GameServer
import com.wuwalogdecoder.privilege.PrivilegeState
import com.wuwalogdecoder.privilege.PrivilegedAccessManager
import com.wuwalogdecoder.ui.theme.ThemeMode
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

data class BatchDecryptProgress(
    val total: Int,
    val completed: Int = 0,
    val skipped: Int = 0,
    val failed: Int = 0,
    val currentName: String? = null,
    val currentFraction: Float? = null,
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
    val selectedLogPaths: Set<String> = emptySet(),
    val batchProgress: BatchDecryptProgress? = null,
    val history: List<DecryptHistoryEntry> = emptyList(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val outputDirectory: OutputDirectorySettings = OutputDirectorySettings(),
) {
    val canDecrypt: Boolean
        get() {
            val sourceAvailable = document?.gameFile?.let { file ->
                file.accessMode == privilege.activeMode
            } ?: true
            return document != null && detection != null &&
                detection.state != LogState.EMPTY && !analyzing && !decrypting &&
                batchProgress == null && sourceAvailable
        }


    val busy: Boolean
        get() = decrypting || batchProgress != null
}

class DecoderViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val privilegedAccess = PrivilegedAccessManager(application)
    private val repository = DocumentRepository(application, privilegedAccess)
    private val historyStore = DecryptHistoryStore(application)
    private val outputDirectoryStore = OutputDirectoryStore(application)
    private val preferences = application.getSharedPreferences("decoder_preferences", 0)
    private val initialServer = runCatching {
        GameServer.valueOf(preferences.getString(PREFERENCE_SERVER, null).orEmpty())
    }.getOrDefault(GameServer.CN)
    private val initialTheme = runCatching {
        ThemeMode.valueOf(preferences.getString(PREFERENCE_THEME, null).orEmpty())
    }.getOrDefault(ThemeMode.SYSTEM)
    private val mutableState = MutableStateFlow(
        DecoderUiState(
            privilege = privilegedAccess.state.value,
            selectedServer = initialServer,
            history = historyStore.load(),
            themeMode = initialTheme,
            dynamicColor = preferences.getBoolean(PREFERENCE_DYNAMIC_COLOR, false),
            appLanguage = AppLanguageManager.load(application),
            outputDirectory = outputDirectoryStore.load(),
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

    fun setAppLanguage(language: AppLanguage) {
        AppLanguageManager.save(app, language)
        mutableState.update { it.copy(appLanguage = language) }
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
                selectedLogPaths = emptySet(),
                batchProgress = null,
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
                            selectedLogPaths = it.selectedLogPaths.intersect(logs.mapTo(mutableSetOf()) { log -> log.path }),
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
                    selectedLogPaths = emptySet(),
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

    fun setBatchSelection(paths: Set<String>) {
        if (mutableState.value.batchProgress != null) return
        val allowed = mutableState.value.gameLogs.mapTo(mutableSetOf()) { it.path }
        mutableState.update { it.copy(selectedLogPaths = paths.intersect(allowed)) }
    }

    fun setThemeMode(mode: ThemeMode) {
        preferences.edit { putString(PREFERENCE_THEME, mode.name) }
        mutableState.update { it.copy(themeMode = mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        preferences.edit { putBoolean(PREFERENCE_DYNAMIC_COLOR, enabled) }
        mutableState.update { it.copy(dynamicColor = enabled) }
    }

    fun setOutputDirectory(uri: Uri) {
        runCatching { repository.selectOutputDirectory(uri) }
            .onSuccess { settings ->
                mutableState.update {
                    it.copy(
                        outputDirectory = settings,
                        message = app.getString(R.string.output_directory_changed),
                    )
                }
            }
            .onFailure { error ->
                mutableState.update {
                    it.copy(message = error.deepestMessage(app.getString(R.string.output_directory_change_failed)))
                }
            }
    }

    fun deleteHistoryEntry(entry: DecryptHistoryEntry, deleteOutputFile: Boolean) {
        viewModelScope.launch {
            val fileDeleted = !deleteOutputFile || repository.deleteDocument(entry.outputUri.toUri())
            val updatedHistory = historyStore.remove(entry.id)
            mutableState.update {
                it.copy(
                    history = updatedHistory,
                    message = if (deleteOutputFile && !fileDeleted) {
                        app.getString(R.string.history_file_delete_failed)
                    } else {
                        null
                    },
                )
            }
        }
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
                batchProgress = null,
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

    fun decryptToDownloads() {
        val snapshot = mutableState.value
        val document = snapshot.document ?: return
        if (!snapshot.canDecrypt) return

        val currentId = ++operationId
        val fallbackOutputName = suggestedOutputName(document)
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
            var outputUri: Uri? = null
            try {
                val createdOutputUri = repository.createOutputDocument(fallbackOutputName)
                outputUri = createdOutputUri
                val metrics = repository.decrypt(document, createdOutputUri) { progress ->
                    if (currentId == operationId) {
                        mutableState.update { it.copy(progress = progress) }
                    }
                }
                repository.publishOutput(createdOutputUri)
                val actualOutputName = runCatching {
                    repository.readDocument(createdOutputUri).displayName
                }.getOrDefault(fallbackOutputName)
                val updatedHistory = addHistory(
                    document = document,
                    outputUri = createdOutputUri,
                    outputName = actualOutputName,
                    size = metrics.processedBytes,
                )
                if (currentId == operationId) {
                    mutableState.update {
                        it.copy(
                            decrypting = false,
                            progress = null,
                            result = DecryptResult(createdOutputUri, actualOutputName, metrics),
                            history = updatedHistory,
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                outputUri?.let { uri ->
                    withContext(NonCancellable) { repository.deleteDocument(uri) }
                }
                throw cancelled
            } catch (error: Throwable) {
                outputUri?.let { repository.deleteDocument(it) }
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

    fun decryptSelectedLogs() {
        val snapshot = mutableState.value
        if (snapshot.busy) return
        val files = snapshot.gameLogs.filter { it.path in snapshot.selectedLogPaths }
        if (files.isEmpty()) {
            mutableState.update { it.copy(message = app.getString(R.string.batch_select_first)) }
            return
        }

        val currentId = ++operationId
        work?.cancel()
        mutableState.update {
            it.copy(
                batchProgress = BatchDecryptProgress(total = files.size),
                result = null,
                message = null,
            )
        }

        work = viewModelScope.launch {
            var completed = 0
            var skipped = 0
            var failed = 0
            for (file in files) {
                if (currentId != operationId) return@launch
                mutableState.update {
                    it.copy(
                        batchProgress = BatchDecryptProgress(
                            total = files.size,
                            completed = completed,
                            skipped = skipped,
                            failed = failed,
                            currentName = file.name,
                        ),
                    )
                }

                val document = repository.fromGameLog(file)
                val detection = try {
                    repository.analyze(document)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Throwable) {
                    failed++
                    updateBatchCounts(files.size, completed, skipped, failed)
                    continue
                }
                if (detection.state != LogState.ENCRYPTED) {
                    skipped++
                    updateBatchCounts(files.size, completed, skipped, failed)
                    continue
                }

                var outputUri: Uri? = null
                try {
                    val fallbackName = suggestedOutputName(document)
                    val createdOutputUri = repository.createOutputDocument(fallbackName)
                    outputUri = createdOutputUri
                    val metrics = repository.decrypt(document, createdOutputUri) { progress ->
                        if (currentId == operationId) {
                            mutableState.update { state ->
                                state.copy(
                                    batchProgress = state.batchProgress?.copy(
                                        currentName = file.name,
                                        currentFraction = progress.fraction,
                                    ),
                                )
                            }
                        }
                    }
                    repository.publishOutput(createdOutputUri)
                    val actualName = runCatching {
                        repository.readDocument(createdOutputUri).displayName
                    }.getOrDefault(fallbackName)
                    addHistory(document, createdOutputUri, actualName, metrics.processedBytes)
                    completed++
                } catch (cancelled: CancellationException) {
                    outputUri?.let { uri ->
                        withContext(NonCancellable) { repository.deleteDocument(uri) }
                    }
                    throw cancelled
                } catch (_: Throwable) {
                    outputUri?.let { repository.deleteDocument(it) }
                    failed++
                }
                updateBatchCounts(files.size, completed, skipped, failed)
            }

            if (currentId == operationId) {
                mutableState.update {
                    it.copy(
                        batchProgress = null,
                        selectedLogPaths = emptySet(),
                        history = historyStore.load(),
                        message = app.getString(
                            R.string.batch_complete,
                            completed,
                            skipped,
                            failed,
                        ),
                    )
                }
            }
        }
    }

    fun cancelDecrypt() {
        if (!mutableState.value.busy) return
        operationId++
        work?.cancel()
        mutableState.update {
            it.copy(
                decrypting = false,
                progress = null,
                batchProgress = null,
                history = historyStore.load(),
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

    override fun onCleared() {
        scanWork?.cancel()
        work?.cancel()
        privilegedAccess.close()
        super.onCleared()
    }

    private fun suggestedOutputName(document: LogDocument): String {
        return OutputNamePolicy.create(
            inputName = document.displayName,
            server = document.gameFile?.server,
            timestamp = System.currentTimeMillis(),
        )
    }

    private fun addHistory(
        document: LogDocument,
        outputUri: Uri,
        outputName: String,
        size: Long,
    ): List<DecryptHistoryEntry> {
        val createdAt = System.currentTimeMillis()
        return historyStore.add(
            DecryptHistoryEntry(
                id = "$createdAt-${outputUri.hashCode()}",
                outputUri = outputUri.toString(),
                outputName = outputName,
                sourceName = document.displayName,
                server = document.gameFile?.server,
                createdAt = createdAt,
                size = size,
            ),
        )
    }

    private fun updateBatchCounts(total: Int, completed: Int, skipped: Int, failed: Int) {
        mutableState.update { state ->
            state.copy(
                batchProgress = state.batchProgress?.copy(
                    total = total,
                    completed = completed,
                    skipped = skipped,
                    failed = failed,
                    currentFraction = null,
                ),
            )
        }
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
        const val PREFERENCE_THEME = "theme_mode"
        const val PREFERENCE_DYNAMIC_COLOR = "dynamic_color"
    }
}
