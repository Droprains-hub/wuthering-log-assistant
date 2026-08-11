package com.yunxi.wuwalogdecoder.ui

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLocale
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
import com.yunxi.wuwalogdecoder.BuildConfig
import com.yunxi.wuwalogdecoder.R
import com.yunxi.wuwalogdecoder.core.DetectionResult
import com.yunxi.wuwalogdecoder.core.LogState
import com.yunxi.wuwalogdecoder.data.DecryptProgress
import com.yunxi.wuwalogdecoder.data.LogDocument
import com.yunxi.wuwalogdecoder.privilege.AccessMode
import com.yunxi.wuwalogdecoder.privilege.AccessStatus
import com.yunxi.wuwalogdecoder.privilege.GameLogFile
import com.yunxi.wuwalogdecoder.privilege.GameServer
import com.yunxi.wuwalogdecoder.privilege.PrivilegeState
import com.yunxi.wuwalogdecoder.ui.theme.SuccessGreen
import com.yunxi.wuwalogdecoder.ui.theme.WarningAmber
import java.text.SimpleDateFormat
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
    onRequestOutput: () -> Unit,
    onCancel: () -> Unit,
    onClear: () -> Unit,
    onOpenResult: (Uri) -> Unit,
    onShareResult: (Uri) -> Unit,
    onMessageConsumed: () -> Unit,
) {
    val snackbar = remember { SnackbarHostState() }
    var showForceDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            onMessageConsumed()
        }
    }
    LaunchedEffect(state.document?.identity) {
        showForceDialog = false
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.app_name), fontWeight = FontWeight.SemiBold)
                        Text(
                            stringResource(R.string.app_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PrivacyBanner()

            AuthorizationCard(
                privilege = state.privilege,
                onRequestShizuku = onRequestShizuku,
                onOpenShizuku = onOpenShizuku,
                onRequestRoot = onRequestRoot,
            )

            AnimatedVisibility(state.privilege.activeMode != null) {
                GameLogsCard(
                    privilege = state.privilege,
                    selectedServer = state.selectedServer,
                    logs = state.gameLogs,
                    serverLogCounts = state.serverLogCounts,
                    selectedPath = state.document?.gameFile?.path,
                    scanning = state.scanning,
                    onServerSelected = onServerSelected,
                    onRefresh = onRefreshLogs,
                    onSelectLog = onSelectGameLog,
                )
            }

            ManualPickerCard(onPickLog)

            AnimatedVisibility(state.analyzing || state.document != null) {
                CurrentFileCard(
                    document = state.document,
                    analyzing = state.analyzing,
                    busy = state.decrypting,
                    onClear = onClear,
                )
            }

            AnimatedVisibility(state.detection != null) {
                state.detection?.let { DetectionCard(it) }
            }

            AnimatedVisibility(state.decrypting) {
                state.progress?.let { ProgressCard(it, onCancel) }
            }

            AnimatedVisibility(state.result != null) {
                state.result?.let { result ->
                    ResultCard(
                        result = result,
                        onOpen = { onOpenResult(result.outputUri) },
                        onShare = { onShareResult(result.outputUri) },
                    )
                }
            }

            if (state.canDecrypt && state.result == null) {
                val force = state.detection?.state != LogState.ENCRYPTED
                Button(
                    onClick = {
                        if (force) showForceDialog = true else onRequestOutput()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    colors = if (force) {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    } else {
                        ButtonDefaults.buttonColors()
                    },
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text(
                        if (force) {
                            stringResource(R.string.decrypt_force)
                        } else {
                            stringResource(R.string.decrypt_choose_output)
                        },
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            SecurityNotice()
            Text(
                stringResource(R.string.app_footer, BuildConfig.VERSION_NAME),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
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
}

@Composable
private fun PrivacyBanner() {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = RoundedCornerShape(20.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text("W", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.width(13.dp))
            Column {
                Text(stringResource(R.string.privacy_title), fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.privacy_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                )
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
) {
    SectionCard {
        SectionTitle(
            "1",
            stringResource(R.string.access_title),
            stringResource(R.string.access_subtitle),
        )
        Spacer(Modifier.height(16.dp))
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
        privilege.detail?.let {
            Spacer(Modifier.height(12.dp))
            Text(
                it,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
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
private fun GameLogsCard(
    privilege: PrivilegeState,
    selectedServer: GameServer,
    logs: List<GameLogFile>,
    serverLogCounts: Map<GameServer, Int>,
    selectedPath: String?,
    scanning: Boolean,
    onServerSelected: (GameServer) -> Unit,
    onRefresh: () -> Unit,
    onSelectLog: (GameLogFile) -> Unit,
) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                SectionTitle(
                    "2",
                    stringResource(R.string.logs_title),
                    stringResource(R.string.logs_subtitle),
                )
            }
            TextButton(onClick = onRefresh, enabled = !scanning) { Text(stringResource(R.string.refresh)) }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GameServer.entries.forEach { server ->
                FilterChip(
                    selected = server == selectedServer,
                    onClick = { onServerSelected(server) },
                    label = {
                        Text(
                            serverLogCounts[server]?.let { count ->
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
        Spacer(Modifier.height(10.dp))
        Text(
            selectedServer.logDirectory,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(10.dp))
        AccessModePill(privilege.activeMode)

        if (scanning) {
            Spacer(Modifier.height(16.dp))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.scanning_logs), style = MaterialTheme.typography.bodySmall)
        } else if (logs.isEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(R.string.logs_empty),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            Spacer(Modifier.height(14.dp))
            Text(
                pluralStringResource(R.plurals.logs_found, logs.size, logs.size),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
            )
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                logs.take(20).forEachIndexed { index, file ->
                    GameLogRow(
                        file = file,
                        selected = file.path == selectedPath,
                        latest = index == 0,
                        onClick = { onSelectLog(file) },
                    )
                }
            }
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
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton,
            ),
        color = if (selected) {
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
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(11.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "LOG",
                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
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
            if (selected) {
                Text("✓", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ManualPickerCard(onPickLog: () -> Unit) {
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
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.manual_title), fontWeight = FontWeight.Medium)
                Text(
                    stringResource(R.string.manual_subtitle),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            OutlinedButton(onClick = onPickLog) { Text(stringResource(R.string.select_file)) }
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
                    Text(document.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        buildString {
                            append(document.size?.let(::formatSize) ?: stringResource(R.string.size_unknown))
                            append("  ·  ")
                            append(
                                stringResource(
                                    if (document.gameFile != null) R.string.source_game else R.string.source_manual,
                                ),
                            )
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (!busy) TextButton(onClick = onClear) { Text(stringResource(R.string.clear)) }
            }
            document.gameFile?.let { gameFile ->
                Spacer(Modifier.height(9.dp))
                Text(
                    stringResource(R.string.snapshot_notice, formatSize(gameFile.size)),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                )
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
private fun DetectionCard(detection: DetectionResult) {
    val presentation = when (detection.state) {
        LogState.ENCRYPTED -> StatusPresentation(
            stringResource(R.string.encrypted_title),
            SuccessGreen,
            stringResource(R.string.encrypted_hint),
        )
        LogState.PLAINTEXT -> StatusPresentation(
            stringResource(R.string.plaintext_title),
            WarningAmber,
            stringResource(R.string.plaintext_hint),
        )
        LogState.UNKNOWN -> StatusPresentation(
            stringResource(R.string.unknown_title),
            WarningAmber,
            stringResource(R.string.unknown_hint),
        )
        LogState.EMPTY -> StatusPresentation(
            stringResource(R.string.empty_title),
            MaterialTheme.colorScheme.error,
            stringResource(R.string.empty_hint),
        )
    }

    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.detection_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    presentation.hint,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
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
        Spacer(Modifier.height(16.dp))
        ScoreRow(stringResource(R.string.raw_readability), detection.rawScore, MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(12.dp))
        ScoreRow(stringResource(R.string.converted_readability), detection.convertedScore, MaterialTheme.colorScheme.tertiary)
    }
}

private data class StatusPresentation(val title: String, val color: Color, val hint: String)

@Composable
private fun ScoreRow(label: String, score: Double, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.width(92.dp), style = MaterialTheme.typography.bodySmall)
        LinearProgressIndicator(
            progress = { (score / 100.0).toFloat() },
            modifier = Modifier
                .weight(1f)
                .height(7.dp),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
        Spacer(Modifier.width(10.dp))
        Text(
            String.format(Locale.CHINA, "%.1f", score),
            modifier = Modifier.width(36.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun ProgressCard(progress: DecryptProgress, onCancel: () -> Unit) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.decrypting), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.keep_foreground), style = MaterialTheme.typography.bodySmall)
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
private fun SecurityNotice() {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
    ) {
        Text(
            stringResource(R.string.security_notice),
            modifier = Modifier.padding(15.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            lineHeight = 18.sp,
        )
    }
}

@Composable
private fun SectionCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(modifier = Modifier.padding(18.dp), content = content)
    }
}

@Composable
private fun SectionTitle(number: String, title: String, subtitle: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(number, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(11.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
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
