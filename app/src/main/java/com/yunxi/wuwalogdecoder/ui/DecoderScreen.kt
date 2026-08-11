package com.yunxi.wuwalogdecoder.ui

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.yunxi.wuwalogdecoder.ui.theme.WaveCyan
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
                        Text("鸣潮日志解密", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Wuthering Waves Log Decoder",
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
                        if (force) "确认后继续转换" else "选择保存位置并解密",
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            SecurityNotice()
            Text(
                "APP v1.1.0  ·  Material 3",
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
            title = { Text(if (plaintext) "日志可能已经解密" else "无法确定日志状态") },
            text = {
                Text(
                    if (plaintext) {
                        "再次转换会改变现有明文内容。仅当检测结果不正确时才建议继续。"
                    } else {
                        "当前样本不足以可靠判断是否加密。继续后请检查输出内容是否正常。"
                    },
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showForceDialog = false
                        onRequestOutput()
                    },
                ) { Text("仍然继续") }
            },
            dismissButton = {
                TextButton(onClick = { showForceDialog = false }) { Text("取消") }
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
                Text("日志只在本机处理", fontWeight = FontWeight.SemiBold)
                Text(
                    "不上传、不联网、不修改游戏原文件",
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
        SectionTitle("1", "授权访问游戏目录", "推荐使用 Shizuku，Root 仅作为备用")
        Spacer(Modifier.height(16.dp))
        AccessRow(
            title = "Shizuku",
            subtitle = "无需 Root · 推荐",
            status = privilege.shizukuStatus,
            buttonText = when (privilege.shizukuStatus) {
                AccessStatus.NOT_RUNNING -> "打开"
                AccessStatus.READY -> "授权"
                AccessStatus.REQUESTING, AccessStatus.CONNECTING -> "等待"
                AccessStatus.GRANTED -> "已连接"
                AccessStatus.DENIED, AccessStatus.ERROR -> "重试"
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
            subtitle = "需要设备已 Root",
            status = privilege.rootStatus,
            buttonText = when (privilege.rootStatus) {
                AccessStatus.REQUESTING, AccessStatus.CONNECTING -> "等待"
                AccessStatus.GRANTED -> "已授权"
                AccessStatus.DENIED, AccessStatus.ERROR -> "重试"
                else -> "授权"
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
        AccessStatus.GRANTED -> "可用" to SuccessGreen
        AccessStatus.READY -> "待授权" to MaterialTheme.colorScheme.primary
        AccessStatus.REQUESTING, AccessStatus.CONNECTING -> "连接中" to MaterialTheme.colorScheme.primary
        AccessStatus.DENIED -> "已拒绝" to WarningAmber
        AccessStatus.ERROR -> "异常" to MaterialTheme.colorScheme.error
        AccessStatus.NOT_RUNNING -> "未运行" to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(color = color.copy(alpha = 0.14f), shape = CircleShape) {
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
    selectedPath: String?,
    scanning: Boolean,
    onServerSelected: (GameServer) -> Unit,
    onRefresh: () -> Unit,
    onSelectLog: (GameLogFile) -> Unit,
) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                SectionTitle("2", "游戏日志", "自动读取 Client 开头的日志")
            }
            TextButton(onClick = onRefresh, enabled = !scanning) { Text("刷新") }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GameServer.entries.forEach { server ->
                FilterChip(
                    selected = server == selectedServer,
                    onClick = { onServerSelected(server) },
                    label = {
                        Text(
                            server.displayName,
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
            Text("正在扫描日志目录…", style = MaterialTheme.typography.bodySmall)
        } else if (logs.isEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text(
                "暂未发现日志。请先启动一次对应服务器的游戏，然后点击刷新。",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            Spacer(Modifier.height(14.dp))
            Text(
                "找到 ${logs.size} 个日志",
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
        AccessMode.SHIZUKU -> "通过 Shizuku 读取"
        AccessMode.ROOT -> "通过 Root 读取"
        null -> "未授权"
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
            .clickable(onClick = onClick),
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
                            "最新",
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
                Text("手动选择日志", fontWeight = FontWeight.Medium)
                Text(
                    "也可从下载目录或其他位置导入",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            OutlinedButton(onClick = onPickLog) { Text("选择文件") }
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
        Text("当前日志", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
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
                            append(document.size?.let(::formatSize) ?: "大小未知")
                            append("  ·  ")
                            append(if (document.gameFile != null) "游戏目录" else "手动导入")
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (!busy) TextButton(onClick = onClear) { Text("清除") }
            }
        }
        if (analyzing) {
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Text(
                "正在读取 128 KB 样本并判断日志状态…",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun DetectionCard(detection: DetectionResult) {
    val presentation = when (detection.state) {
        LogState.ENCRYPTED -> StatusPresentation("检测到加密日志", SuccessGreen, "可以开始解密")
        LogState.PLAINTEXT -> StatusPresentation("疑似明文日志", WarningAmber, "请勿重复转换")
        LogState.UNKNOWN -> StatusPresentation("状态暂不确定", WarningAmber, "继续前请确认文件来源")
        LogState.EMPTY -> StatusPresentation("文件为空", MaterialTheme.colorScheme.error, "无法处理空文件")
    }

    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("状态检测", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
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
        ScoreRow("原始可读度", detection.rawScore, MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(12.dp))
        ScoreRow("转换后可读度", detection.convertedScore, MaterialTheme.colorScheme.tertiary)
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
                Text("正在解密", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("请保持应用在前台", style = MaterialTheme.typography.bodySmall)
            }
            Text(
                progress.fraction?.let { "${(it * 100).toInt()}%" } ?: "处理中",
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
            Metric("已处理", formatSize(progress.processedBytes))
            Metric("速度", "${formatSize(progress.speedBytesPerSecond.toLong())}/s")
            Metric("剩余", progress.remainingSeconds?.let(::formatDuration) ?: "--")
        }
        TextButton(onClick = onCancel, modifier = Modifier.align(Alignment.End)) { Text("取消任务") }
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
                    Text("解密完成", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                Metric("文件大小", formatSize(result.metrics.processedBytes))
                Metric("耗时", formatDuration(result.metrics.elapsedMillis / 1000.0))
                Metric("平均速度", "${formatSize(result.metrics.speedBytesPerSecond.toLong())}/s")
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onOpen, modifier = Modifier.weight(1f)) { Text("打开日志") }
                OutlinedButton(onClick = onShare, modifier = Modifier.weight(1f)) { Text("分享文件") }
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
            "权限仅用于读取三个鸣潮服务器的 Logs 目录；应用不会写入、删除或替换任何游戏文件。输出文件仍由你通过系统“另存为”选择位置。",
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

private fun formatDuration(seconds: Double): String = when {
    seconds < 1.0 -> "<1 秒"
    seconds < 60.0 -> String.format(Locale.CHINA, "%.1f 秒", seconds)
    else -> String.format(Locale.CHINA, "%.1f 分", seconds / 60.0)
}

private fun formatDate(timestamp: Long): String {
    if (timestamp <= 0L) return "时间未知"
    return SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(timestamp))
}

