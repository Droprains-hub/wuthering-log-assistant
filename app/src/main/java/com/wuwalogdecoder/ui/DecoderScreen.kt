package com.wuwalogdecoder.ui

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.wuwalogdecoder.BuildConfig
import com.wuwalogdecoder.R
import com.wuwalogdecoder.core.DetectionResult
import com.wuwalogdecoder.core.LogState
import com.wuwalogdecoder.data.DecryptProgress
import com.wuwalogdecoder.data.DecryptHistoryEntry
import com.wuwalogdecoder.data.LogDocument
import com.wuwalogdecoder.privilege.AccessMode
import com.wuwalogdecoder.privilege.AccessStatus
import com.wuwalogdecoder.privilege.GameLogFile
import com.wuwalogdecoder.privilege.GameServer
import com.wuwalogdecoder.privilege.PrivilegeState
import com.wuwalogdecoder.ui.theme.SuccessGreen
import com.wuwalogdecoder.ui.theme.ThemeMode
import com.wuwalogdecoder.ui.theme.WarningAmber
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DecoderScreen(
    state: DecoderUiState,
    onPickLog: () -> Unit,
    onRequestShizuku: () -> Unit,
    onOpenShizuku: () -> Unit,
    onRequestRoot: () -> Unit,
    onServerSelected: (GameServer) -> Unit,
    onRefreshLogs: () -> Unit,
    onSelectGameLog: (GameLogFile) -> Unit,
    onSetBatchSelection: (Set<String>) -> Unit,
    onBatchDecrypt: () -> Unit,
    onRequestOutput: () -> Unit,
    onCancel: () -> Unit,
    onClear: () -> Unit,
    onOpenResult: (Uri) -> Unit,
    onShareResult: (Uri) -> Unit,
    onOpenOutputFolder: () -> Unit,
    onChooseOutputDirectory: () -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onDynamicColorChanged: (Boolean) -> Unit,
    onOpenHistory: (Uri) -> Unit,
    onDeleteHistory: (DecryptHistoryEntry, Boolean) -> Unit,
    onOpenBilibili: () -> Unit,
    onOpenQqGroup: () -> Unit,
    onMessageConsumed: () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    var showForceDialog by rememberSaveable { mutableStateOf(false) }
    var showOutputDialog by rememberSaveable { mutableStateOf(false) }
    var selectedTab by rememberSaveable { mutableStateOf(AppTab.HOME) }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            onMessageConsumed()
        }
    }
    LaunchedEffect(state.document?.identity) {
        showForceDialog = false
    }
    LaunchedEffect(state.result?.outputUri) {
        showOutputDialog = state.result != null
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                AppTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = tab == selectedTab,
                        onClick = { selectedTab = tab },
                        icon = {
                            Icon(
                                painter = painterResource(tab.iconRes),
                                contentDescription = null,
                            )
                        },
                        label = { Text(stringResource(tab.labelRes)) },
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { contentPadding ->
        when (selectedTab) {
            AppTab.HOME -> HomePage(
                state = state,
                contentPadding = contentPadding,
                onPickLog = onPickLog,
                onGoToLogs = { selectedTab = AppTab.LOGS },
                onGoToSettings = { selectedTab = AppTab.SETTINGS },
                onRequestOutput = {
                    if (state.detection?.state == LogState.ENCRYPTED) {
                        onRequestOutput()
                    } else {
                        showForceDialog = true
                    }
                },
                onCancel = onCancel,
                onClear = onClear,
                onOpenResult = onOpenResult,
                onShareResult = onShareResult,
                onOpenHistory = onOpenHistory,
                onDeleteHistory = onDeleteHistory,
            )
            AppTab.LOGS -> LogsPage(
                state = state,
                contentPadding = contentPadding,
                onServerSelected = onServerSelected,
                onRefresh = onRefreshLogs,
                onSelectLog = { file ->
                    onSelectGameLog(file)
                    selectedTab = AppTab.HOME
                },
                onSetBatchSelection = onSetBatchSelection,
                onBatchDecrypt = onBatchDecrypt,
                onCancel = onCancel,
                onGoToSettings = { selectedTab = AppTab.SETTINGS },
            )
            AppTab.SETTINGS -> SettingsPage(
                state = state,
                contentPadding = contentPadding,
                onRequestShizuku = onRequestShizuku,
                onOpenShizuku = onOpenShizuku,
                onRequestRoot = onRequestRoot,
                onOpenOutputFolder = onOpenOutputFolder,
                onChooseOutputDirectory = onChooseOutputDirectory,
                onLanguageSelected = onLanguageSelected,
                onThemeModeSelected = onThemeModeSelected,
                onDynamicColorChanged = onDynamicColorChanged,
                onOpenBilibili = onOpenBilibili,
                onOpenQqGroup = onOpenQqGroup,
            )
        }
    }

    if (showForceDialog) {
        val plaintext = state.detection?.state == LogState.PLAINTEXT
        AlertDialog(
            onDismissRequest = { showForceDialog = false },
            title = {
                Text(
                    stringResource(
                        if (plaintext) R.string.dialog_plaintext_title else R.string.dialog_unknown_title,
                    ),
                )
            },
            text = {
                Text(
                    if (plaintext) {
                        stringResource(R.string.dialog_plaintext_body)
                    } else {
                        stringResource(R.string.dialog_unknown_body)
                    },
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showForceDialog = false
                        onRequestOutput()
                    },
                ) { Text(stringResource(R.string.continue_anyway)) }
            },
            dismissButton = {
                TextButton(onClick = { showForceDialog = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    if (showOutputDialog && state.result != null) {
        AlertDialog(
            onDismissRequest = { showOutputDialog = false },
            title = { Text(stringResource(R.string.output_complete_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.output_complete_message,
                        state.outputDirectory.displayPath,
                    ),
                )
            },
            confirmButton = {
                Button(onClick = { showOutputDialog = false }) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
        )
    }
}

private enum class AppTab(val labelRes: Int, val iconRes: Int) {
    HOME(R.string.nav_home, R.drawable.ic_nav_home),
    LOGS(R.string.nav_logs, R.drawable.ic_nav_logs),
    SETTINGS(R.string.nav_settings, R.drawable.ic_nav_settings),
}

@Composable
private fun AboutInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            modifier = Modifier.weight(0.8f),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            value,
            modifier = Modifier.weight(1.2f),
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun HomePage(
    state: DecoderUiState,
    contentPadding: PaddingValues,
    onPickLog: () -> Unit,
    onGoToLogs: () -> Unit,
    onGoToSettings: () -> Unit,
    onRequestOutput: () -> Unit,
    onCancel: () -> Unit,
    onClear: () -> Unit,
    onOpenResult: (Uri) -> Unit,
    onShareResult: (Uri) -> Unit,
    onOpenHistory: (Uri) -> Unit,
    onDeleteHistory: (DecryptHistoryEntry, Boolean) -> Unit,
) {
    var historyToDelete by remember { mutableStateOf<DecryptHistoryEntry?>(null) }
    var showAllHistory by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        PageTitle(stringResource(R.string.nav_home))

        HomeConnectionCard(
            state = state,
            onGoToSettings = onGoToSettings,
        )

        AnimatedVisibility(state.analyzing || state.document != null) {
            CurrentFileCard(
                document = state.document,
                analyzing = state.analyzing,
                busy = state.busy,
                onClear = onClear,
            )
        }

        if (state.document == null && !state.analyzing) {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        stringResource(R.string.no_log_selected),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = onGoToLogs, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.choose_from_logs))
                    }
                }
            }
        }

        ManualPickerCard(onPickLog, enabled = !state.busy)

        state.detection?.let { detection ->
            state.document?.let { document -> DetectionCard(document, detection) }
        }
        if (state.decrypting) state.progress?.let { ProgressCard(it, onCancel) }
        state.batchProgress?.let { BatchProgressCard(it, onCancel) }
        state.result?.let { result ->
            ResultCard(
                result = result,
                onOpen = { onOpenResult(result.outputUri) },
                onShare = { onShareResult(result.outputUri) },
            )
        }

        if (state.canDecrypt && state.result == null) {
            val force = state.detection?.state != LogState.ENCRYPTED
            Button(
                onClick = onRequestOutput,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                colors = if (force) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                } else {
                    ButtonDefaults.buttonColors()
                },
                shape = RoundedCornerShape(18.dp),
            ) {
                Text(
                    stringResource(if (force) R.string.decrypt_force else R.string.decrypt_choose_output),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Text(
            stringResource(R.string.history_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 8.dp),
        )
        if (state.history.isEmpty()) {
            SectionCard {
                Text(
                    stringResource(R.string.history_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            SectionCard {
                val visibleHistory = if (showAllHistory) state.history else state.history.take(5)
                visibleHistory.forEachIndexed { index, entry ->
                    HistoryRow(
                        entry = entry,
                        onOpen = { onOpenHistory(entry.outputUri.toUri()) },
                        onDelete = { historyToDelete = entry },
                    )
                    if (index != visibleHistory.lastIndex) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    }
                }
                if (state.history.size > 5) {
                    TextButton(
                        onClick = { showAllHistory = !showAllHistory },
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text(
                            if (showAllHistory) {
                                stringResource(R.string.history_collapse)
                            } else {
                                stringResource(R.string.history_show_all, state.history.size)
                            },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }

    historyToDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { historyToDelete = null },
            title = { Text(stringResource(R.string.delete_history_title)) },
            text = { Text(stringResource(R.string.delete_history_body, entry.outputName)) },
            confirmButton = {
                Button(
                    onClick = {
                        historyToDelete = null
                        onDeleteHistory(entry, true)
                    },
                ) { Text(stringResource(R.string.delete_record_and_file)) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { historyToDelete = null }) {
                        Text(stringResource(R.string.cancel))
                    }
                    TextButton(
                        onClick = {
                            historyToDelete = null
                            onDeleteHistory(entry, false)
                        },
                    ) { Text(stringResource(R.string.delete_record_only)) }
                }
            },
        )
    }
}

@Composable
private fun HomeConnectionCard(
    state: DecoderUiState,
    onGoToSettings: () -> Unit,
) {
    val connected = state.privilege.activeMode != null
    val hasLogs = state.gameLogs.isNotEmpty()
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                brush = Brush.horizontalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.secondaryContainer,
                    ),
                ),
                shape = shape,
            )
            .padding(22.dp),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(
                            if (connected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (hasLogs) "✓" else if (connected) "•" else "!",
                        color = if (connected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Black,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(
                            when {
                                hasLogs -> R.string.home_logs_loaded
                                connected -> R.string.home_access_ready
                                else -> R.string.home_not_connected
                            },
                        ),
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (connected) {
                        val count = state.serverLogCounts[state.selectedServer] ?: state.gameLogs.size
                        Text(
                            "${stringResource(state.selectedServer.displayNameRes)} · ${pluralStringResource(R.plurals.logs_found, count, count)}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
            if (!connected) {
                Spacer(Modifier.height(14.dp))
                FilledTonalButton(
                    onClick = onGoToSettings,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.go_to_settings))
                }
            }
        }
    }
}

@Composable
private fun AuthorizationCard(
    privilege: PrivilegeState,
    onRequestShizuku: () -> Unit,
    onOpenShizuku: () -> Unit,
    onRequestRoot: () -> Unit,
    onShowHelp: () -> Unit,
) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.settings_access_title),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            IconButton(onClick = onShowHelp, modifier = Modifier.size(32.dp)) {
                Text(
                    "?",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        AccessRow(
            title = "Shizuku",
            subtitle = stringResource(R.string.shizuku_subtitle),
            status = privilege.shizukuStatus,
            buttonText = when (privilege.shizukuStatus) {
                AccessStatus.NOT_RUNNING -> stringResource(R.string.action_open)
                AccessStatus.READY -> stringResource(R.string.action_authorize)
                AccessStatus.REQUESTING, AccessStatus.CONNECTING -> stringResource(R.string.action_wait)
                AccessStatus.GRANTED -> stringResource(R.string.action_connected)
                AccessStatus.DENIED, AccessStatus.ERROR -> stringResource(R.string.action_retry)
            },
            enabled = privilege.shizukuStatus !in setOf(
                AccessStatus.REQUESTING,
                AccessStatus.CONNECTING,
                AccessStatus.GRANTED,
            ),
            onClick = if (privilege.shizukuStatus == AccessStatus.NOT_RUNNING) {
                onOpenShizuku
            } else {
                onRequestShizuku
            },
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
        AccessRow(
            title = "Root",
            subtitle = stringResource(R.string.root_subtitle),
            status = privilege.rootStatus,
            buttonText = when (privilege.rootStatus) {
                AccessStatus.REQUESTING, AccessStatus.CONNECTING -> stringResource(R.string.action_wait)
                AccessStatus.GRANTED -> stringResource(R.string.action_authorized)
                AccessStatus.DENIED, AccessStatus.ERROR -> stringResource(R.string.action_retry)
                else -> stringResource(R.string.action_authorize)
            },
            enabled = privilege.rootStatus !in setOf(
                AccessStatus.REQUESTING,
                AccessStatus.CONNECTING,
                AccessStatus.GRANTED,
            ),
            onClick = onRequestRoot,
        )
        if (privilege.activeMode == null) {
            privilege.detail?.let { detail ->
                Spacer(Modifier.height(12.dp))
                Text(
                    detail,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun AccessRow(
    title: String,
    subtitle: String,
    status: AccessStatus,
    buttonText: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(title.first().toString(), fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontWeight = FontWeight.Medium)
                Spacer(Modifier.width(8.dp))
                StatusPill(status)
            }
            Text(
                subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        FilledTonalButton(onClick = onClick, enabled = enabled) {
            if (status == AccessStatus.REQUESTING || status == AccessStatus.CONNECTING) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            } else {
                Text(buttonText)
            }
        }
    }
}

@Composable
private fun StatusPill(status: AccessStatus) {
    val (label, color) = when (status) {
        AccessStatus.GRANTED -> stringResource(R.string.status_available) to SuccessGreen
        AccessStatus.READY -> stringResource(R.string.status_pending) to MaterialTheme.colorScheme.primary
        AccessStatus.REQUESTING, AccessStatus.CONNECTING -> stringResource(R.string.status_connecting) to MaterialTheme.colorScheme.primary
        AccessStatus.DENIED -> stringResource(R.string.status_denied) to WarningAmber
        AccessStatus.ERROR -> stringResource(R.string.status_error) to MaterialTheme.colorScheme.error
        AccessStatus.NOT_RUNNING -> stringResource(R.string.status_not_running) to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        modifier = Modifier.semantics { stateDescription = label },
        color = color.copy(alpha = 0.14f),
        shape = CircleShape,
    ) {
        Text(
            label,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun LogsPage(
    state: DecoderUiState,
    contentPadding: PaddingValues,
    onServerSelected: (GameServer) -> Unit,
    onRefresh: () -> Unit,
    onSelectLog: (GameLogFile) -> Unit,
    onSetBatchSelection: (Set<String>) -> Unit,
    onBatchDecrypt: () -> Unit,
    onCancel: () -> Unit,
    onGoToSettings: () -> Unit,
) {
    var query by rememberSaveable(state.selectedServer.name) { mutableStateOf("") }
    var dateFilter by rememberSaveable { mutableStateOf(LogDateFilter.ALL) }
    var sortField by rememberSaveable { mutableStateOf(LogSortField.TIME) }
    var sortDirection by rememberSaveable { mutableStateOf(SortDirection.DESCENDING) }
    var selectionMode by rememberSaveable { mutableStateOf(false) }
    val now = System.currentTimeMillis()
    val startOfToday = remember(now / DAY_MILLIS) {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val filteredLogs = remember(state.gameLogs, query, dateFilter, sortField, sortDirection, startOfToday) {
        GameLogFilterPolicy.filterAndSort(
            logs = state.gameLogs,
            query = query,
            dateFilter = dateFilter,
            startOfToday = startOfToday,
            sortField = sortField,
            sortDirection = sortDirection,
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(horizontal = 20.dp, vertical = 20.dp),
    ) {
        PageTitle(stringResource(R.string.nav_logs))
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GameServer.entries.forEach { server ->
                FilterChip(
                    selected = server == state.selectedServer,
                    onClick = { if (!state.busy) onServerSelected(server) },
                    enabled = !state.busy,
                    label = {
                        Text(
                            state.serverLogCounts[server]?.let { count ->
                                stringResource(
                                    R.string.server_with_count,
                                    stringResource(server.displayNameRes),
                                    count,
                                )
                            } ?: stringResource(server.displayNameRes),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontSize = 12.sp,
                        )
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            AccessModePill(state.privilege.activeMode)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onRefresh, enabled = !state.scanning && !state.busy) {
                Text(stringResource(R.string.refresh))
            }
            TextButton(
                onClick = {
                    selectionMode = !selectionMode
                    if (!selectionMode) onSetBatchSelection(emptySet())
                },
                enabled = state.gameLogs.isNotEmpty() && !state.busy,
            ) {
                Text(stringResource(if (selectionMode) R.string.selection_done else R.string.selection_mode))
            }
        }

        if (state.privilege.activeMode == null) {
            Spacer(Modifier.height(20.dp))
            OutlinedCard(shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(stringResource(R.string.home_not_connected), fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(10.dp))
                    FilledTonalButton(onClick = onGoToSettings, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.go_to_settings))
                    }
                }
            }
            return@Column
        }

        state.batchProgress?.let { progress ->
            Spacer(Modifier.height(14.dp))
            BatchProgressCard(progress, onCancel)
            Spacer(Modifier.weight(1f))
            return@Column
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.search_logs_hint)) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LogDateFilter.entries.forEach { filter ->
                FilterChip(
                    selected = filter == dateFilter,
                    onClick = { dateFilter = filter },
                    label = {
                        Text(
                            stringResource(
                                when (filter) {
                                    LogDateFilter.ALL -> R.string.filter_date_all
                                    LogDateFilter.TODAY -> R.string.filter_today
                                    LogDateFilter.YESTERDAY -> R.string.filter_yesterday
                                    LogDateFilter.THREE_DAYS -> R.string.filter_three_days
                                    LogDateFilter.WEEK -> R.string.filter_week
                                },
                            ),
                        )
                    },
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LogSortField.entries.forEach { field ->
                FilterChip(
                    selected = field == sortField,
                    onClick = { sortField = field },
                    label = {
                        Text(
                            stringResource(
                                when (field) {
                                    LogSortField.TIME -> R.string.sort_time
                                    LogSortField.SIZE -> R.string.sort_size
                                },
                            ),
                        )
                    },
                )
            }
            FilterChip(
                selected = true,
                onClick = {
                    sortDirection = if (sortDirection == SortDirection.ASCENDING) {
                        SortDirection.DESCENDING
                    } else {
                        SortDirection.ASCENDING
                    }
                },
                label = {
                    Text(
                        stringResource(
                            if (sortDirection == SortDirection.ASCENDING) {
                                R.string.sort_ascending
                            } else {
                                R.string.sort_descending
                            },
                        ),
                    )
                },
            )
        }

        if (selectionMode && filteredLogs.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val allVisibleSelected = filteredLogs.all { it.path in state.selectedLogPaths }
                TextButton(
                    onClick = {
                        val visiblePaths = filteredLogs.mapTo(mutableSetOf()) { it.path }
                        onSetBatchSelection(
                            if (allVisibleSelected) state.selectedLogPaths - visiblePaths
                            else state.selectedLogPaths + visiblePaths,
                        )
                    },
                ) {
                    Text(stringResource(if (allVisibleSelected) R.string.clear_selection else R.string.select_all))
                }
                Spacer(Modifier.weight(1f))
                Text(
                    pluralStringResource(
                        R.plurals.logs_found,
                        filteredLogs.size,
                        filteredLogs.size,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }

        when {
            state.scanning -> {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(
                    stringResource(R.string.scanning_logs),
                    modifier = Modifier.padding(vertical = 10.dp),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            filteredLogs.isEmpty() -> {
                Text(
                    stringResource(
                        if (state.gameLogs.isEmpty()) R.string.logs_empty else R.string.filtered_logs_empty,
                    ),
                    modifier = Modifier.padding(vertical = 28.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 10.dp),
                ) {
                    items(filteredLogs, key = { it.path }) { file ->
                        GameLogRow(
                            file = file,
                            selected = file.path == state.document?.gameFile?.path,
                            latest = file.path == state.gameLogs.maxByOrNull { it.lastModified }?.path,
                            selectionMode = selectionMode,
                            checked = file.path in state.selectedLogPaths,
                            onClick = {
                                if (selectionMode) {
                                    onSetBatchSelection(
                                        if (file.path in state.selectedLogPaths) {
                                            state.selectedLogPaths - file.path
                                        } else {
                                            state.selectedLogPaths + file.path
                                        },
                                    )
                                } else {
                                    onSelectLog(file)
                                }
                            },
                        )
                    }
                }
            }
        }

        if (selectionMode && state.selectedLogPaths.isNotEmpty() && state.batchProgress == null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(18.dp),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        pluralStringResource(
                            R.plurals.logs_selected,
                            state.selectedLogPaths.size,
                            state.selectedLogPaths.size,
                        ),
                        modifier = Modifier.weight(1f),
                        fontWeight = FontWeight.SemiBold,
                    )
                    Button(onClick = onBatchDecrypt) {
                        Text(stringResource(R.string.batch_decrypt))
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsPage(
    state: DecoderUiState,
    contentPadding: PaddingValues,
    onRequestShizuku: () -> Unit,
    onOpenShizuku: () -> Unit,
    onRequestRoot: () -> Unit,
    onOpenOutputFolder: () -> Unit,
    onChooseOutputDirectory: () -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onDynamicColorChanged: (Boolean) -> Unit,
    onOpenBilibili: () -> Unit,
    onOpenQqGroup: () -> Unit,
) {
    var showPermissionHelp by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        PageTitle(stringResource(R.string.nav_settings))

        AuthorizationCard(
            privilege = state.privilege,
            onRequestShizuku = onRequestShizuku,
            onOpenShizuku = onOpenShizuku,
            onRequestRoot = onRequestRoot,
            onShowHelp = { showPermissionHelp = true },
        )

        SectionCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.settings_output_title),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(10.dp))
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(18.dp),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_folder),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.current_output_directory),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Text(
                            state.outputDirectory.displayPath,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onOpenOutputFolder, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.open_output_folder))
                }
                Button(onClick = onChooseOutputDirectory, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.action_change))
                }
            }
        }

        SectionCard {
            Text(
                stringResource(R.string.appearance_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = mode == state.themeMode,
                        onClick = { onThemeModeSelected(mode) },
                        label = {
                            Text(
                                stringResource(
                                    when (mode) {
                                        ThemeMode.SYSTEM -> R.string.theme_system
                                        ThemeMode.LIGHT -> R.string.theme_light
                                        ThemeMode.DARK -> R.string.theme_dark
                                    },
                                ),
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.dynamic_color),
                    modifier = Modifier.weight(1f),
                    fontWeight = FontWeight.Medium,
                )
                Switch(
                    checked = state.dynamicColor,
                    onCheckedChange = onDynamicColorChanged,
                )
            }
        }

        SectionCard {
            Text(
                stringResource(R.string.language_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppLanguage.entries.forEach { language ->
                    FilterChip(
                        selected = language == state.appLanguage,
                        onClick = { onLanguageSelected(language) },
                        label = {
                            Text(
                                stringResource(
                                    when (language) {
                                        AppLanguage.SYSTEM -> R.string.language_system
                                        AppLanguage.SIMPLIFIED_CHINESE -> R.string.language_chinese
                                        AppLanguage.ENGLISH -> R.string.language_english
                                    },
                                ),
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        Text(
            stringResource(R.string.about_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 8.dp),
        )
        SectionCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(78.dp)
                        .clip(RoundedCornerShape(22.dp)),
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_launcher_artwork),
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(scaleX = 1.12f, scaleY = 1.12f),
                        contentScale = ContentScale.Crop,
                    )
                }
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(stringResource(R.string.version_label, BuildConfig.VERSION_NAME))
                    Text(
                        stringResource(R.string.about_author_with_name, stringResource(R.string.about_author_value)),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp))
            Text(
                stringResource(R.string.about_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(R.string.about_disclaimer_title),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.about_disclaimer_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp))
            AboutActionRow(
                label = stringResource(R.string.about_bilibili_short),
                buttonLabel = stringResource(R.string.action_open),
                onClick = onOpenBilibili,
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
            AboutActionRow(
                label = stringResource(R.string.about_qq_group),
                buttonLabel = stringResource(R.string.action_join),
                onClick = onOpenQqGroup,
            )
        }
        Text(
            stringResource(R.string.ai_generated_content),
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(vertical = 10.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
        )
    }

    if (showPermissionHelp) {
        AlertDialog(
            onDismissRequest = { showPermissionHelp = false },
            title = { Text(stringResource(R.string.access_help_title)) },
            text = { Text(stringResource(R.string.access_help_body)) },
            confirmButton = {
                Button(onClick = { showPermissionHelp = false }) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
        )
    }
}

@Composable
private fun AboutActionRow(
    label: String,
    buttonLabel: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
        FilledTonalButton(onClick = onClick) {
            Text(buttonLabel)
        }
    }
}

@Composable
private fun HistoryRow(
    entry: DecryptHistoryEntry,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    entry.outputName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    "${formatSize(entry.size)} · ${formatDate(entry.createdAt)}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            TextButton(onClick = onOpen) { Text(stringResource(R.string.action_open)) }
            TextButton(onClick = onDelete) { Text(stringResource(R.string.action_delete)) }
        }
    }
}

@Composable
private fun BatchProgressCard(progress: BatchDecryptProgress, onCancel: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.batch_title), fontWeight = FontWeight.SemiBold)
                    Text(
                        stringResource(R.string.batch_progress, progress.completed, progress.total),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel_task)) }
            }
            progress.currentFraction?.let { fraction ->
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                )
            } ?: LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            progress.currentName?.let { name ->
                Text(
                    name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            Text(
                stringResource(R.string.batch_skipped_failed, progress.skipped, progress.failed),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun AccessModePill(mode: AccessMode?) {
    val label = when (mode) {
        AccessMode.SHIZUKU -> stringResource(R.string.access_via_shizuku)
        AccessMode.ROOT -> stringResource(R.string.access_via_root)
        null -> stringResource(R.string.access_unauthorized)
    }
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = CircleShape,
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun GameLogRow(
    file: GameLogFile,
    selected: Boolean,
    latest: Boolean,
    selectionMode: Boolean = false,
    checked: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = if (selectionMode) checked else selected,
                onClick = onClick,
                role = if (selectionMode) Role.Checkbox else Role.RadioButton,
            ),
        color = if (selected || checked) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(
            modifier = Modifier.padding(13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(
                        if (selected || checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(11.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "LOG",
                    color = if (selected || checked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        file.name,
                        modifier = Modifier.weight(1f, fill = false),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Medium,
                    )
                    if (latest) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            stringResource(R.string.latest),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
                Text(
                    "${formatSize(file.size)}  ·  ${formatDate(file.lastModified)}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (selectionMode) {
                Checkbox(checked = checked, onCheckedChange = { onClick() })
            } else if (selected) {
                Text("✓", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ManualPickerCard(onPickLog: () -> Unit, enabled: Boolean = true) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.manual_title),
                modifier = Modifier.weight(1f),
                fontWeight = FontWeight.Medium,
            )
            OutlinedButton(onClick = onPickLog, enabled = enabled) { Text(stringResource(R.string.select_file)) }
        }
    }
}

@Composable
private fun CurrentFileCard(
    document: LogDocument?,
    analyzing: Boolean,
    busy: Boolean,
    onClear: () -> Unit,
) {
    SectionCard {
        Text(stringResource(R.string.current_log), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        if (document != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("LOG", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        document.displayName,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Medium,
                    )
                }
                if (!busy) TextButton(onClick = onClear) { Text(stringResource(R.string.clear)) }
            }
        }
        if (analyzing) {
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.analyzing),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun DetectionCard(document: LogDocument, detection: DetectionResult) {
    val presentation = when (detection.state) {
        LogState.ENCRYPTED -> StatusPresentation(
            stringResource(R.string.encrypted_title),
            SuccessGreen,
        )
        LogState.PLAINTEXT -> StatusPresentation(
            stringResource(R.string.plaintext_title),
            WarningAmber,
        )
        LogState.UNKNOWN -> StatusPresentation(
            stringResource(R.string.unknown_title),
            WarningAmber,
        )
        LogState.EMPTY -> StatusPresentation(
            stringResource(R.string.empty_title),
            MaterialTheme.colorScheme.error,
        )
    }

    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.detection_title),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Surface(color = presentation.color.copy(alpha = 0.14f), shape = CircleShape) {
                Text(
                    presentation.title,
                    color = presentation.color,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp))
        AboutInfoRow(
            stringResource(R.string.file_size),
            document.size?.let(::formatSize) ?: stringResource(R.string.size_unknown),
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
        AboutInfoRow(
            stringResource(R.string.file_source),
            stringResource(if (document.gameFile != null) R.string.source_game else R.string.source_manual),
        )
        document.gameFile?.let { file ->
            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
            AboutInfoRow(stringResource(R.string.file_server), stringResource(file.server.displayNameRes))
            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
            AboutInfoRow(stringResource(R.string.file_modified), formatDate(file.lastModified))
        }
    }
}

private data class StatusPresentation(val title: String, val color: Color)

@Composable
private fun ProgressCard(progress: DecryptProgress, onCancel: () -> Unit) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.decrypting), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            Text(
                progress.fraction?.let { "${(it * 100).toInt()}%" } ?: stringResource(R.string.processing),
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(16.dp))
        val fraction = progress.fraction
        if (fraction != null) {
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(9.dp),
            )
        } else {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(14.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Metric(stringResource(R.string.processed), formatSize(progress.processedBytes))
            Metric(stringResource(R.string.speed), "${formatSize(progress.speedBytesPerSecond.toLong())}/s")
            Metric(stringResource(R.string.remaining), progress.remainingSeconds?.let { formatDuration(it) } ?: "--")
        }
        TextButton(onClick = onCancel, modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.cancel_task)) }
    }
}

@Composable
private fun Metric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        Text(value, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ResultCard(result: DecryptResult, onOpen: () -> Unit, onShare: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
        colors = CardDefaults.cardColors(containerColor = SuccessGreen.copy(alpha = 0.12f)),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .background(SuccessGreen, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("✓", color = Color(0xFF05271B), fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.decrypt_complete), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        result.outputName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Metric(stringResource(R.string.file_size), formatSize(result.metrics.processedBytes))
                Metric(stringResource(R.string.elapsed), formatDuration(result.metrics.elapsedMillis / 1000.0))
                Metric(stringResource(R.string.average_speed), "${formatSize(result.metrics.speedBytesPerSecond.toLong())}/s")
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onOpen, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.open_log)) }
                OutlinedButton(onClick = onShare, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.share_file)) }
            }
        }
    }
}

@Composable
private fun PageTitle(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.displaySmall,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.sp,
    )
}

@Composable
private fun SectionCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        shape = RoundedCornerShape(26.dp),
    ) {
        Column(modifier = Modifier.padding(18.dp), content = content)
    }
}

private fun formatSize(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    return when {
        safe >= (1L shl 30) -> String.format(Locale.CHINA, "%.2f GB", safe / (1L shl 30).toDouble())
        safe >= (1L shl 20) -> String.format(Locale.CHINA, "%.2f MB", safe / (1L shl 20).toDouble())
        safe >= (1L shl 10) -> String.format(Locale.CHINA, "%.2f KB", safe / (1L shl 10).toDouble())
        else -> "$safe B"
    }
}

@Composable
private fun formatDuration(seconds: Double): String = when {
    seconds < 1.0 -> stringResource(R.string.duration_under_second)
    seconds < 60.0 -> stringResource(R.string.duration_seconds, seconds)
    else -> stringResource(R.string.duration_minutes, seconds / 60.0)
}

@Composable
private fun formatDate(timestamp: Long): String {
    if (timestamp <= 0L) return stringResource(R.string.time_unknown)
    return SimpleDateFormat("MM-dd HH:mm", LocalLocale.current.platformLocale).format(Date(timestamp))
}

private const val DAY_MILLIS = 24L * 60L * 60L * 1_000L
