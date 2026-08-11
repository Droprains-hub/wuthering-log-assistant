package com.yunxi.wuwalogdecoder

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yunxi.wuwalogdecoder.ui.DecoderScreen
import com.yunxi.wuwalogdecoder.ui.DecoderViewModel
import com.yunxi.wuwalogdecoder.ui.theme.WuWaLogDecoderTheme

class MainActivity : ComponentActivity() {
    private var incomingUri by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        incomingUri = intent?.data
        enableEdgeToEdge()
        setContent {
            WuWaLogDecoderTheme {
                DecoderRoute(incomingUri)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingUri = intent.data
    }
}

@Composable
private fun DecoderRoute(incomingUri: Uri?) {
    val viewModel: DecoderViewModel = viewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val openShizukuFailed = stringResource(R.string.open_shizuku_failed)
    val openLogFailed = stringResource(R.string.open_log_failed)
    val shareFailed = stringResource(R.string.share_failed)

    val pickLog = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::selectLog)
    }
    val saveOutput = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        uri?.let(viewModel::decryptTo)
    }

    LaunchedEffect(incomingUri) {
        incomingUri?.let(viewModel::selectLog)
    }

    DecoderScreen(
        state = state,
        onPickLog = { pickLog.launch(arrayOf("text/plain", "application/octet-stream", "*/*")) },
        onRequestShizuku = viewModel::requestShizukuPermission,
        onOpenShizuku = {
            openShizuku(context).onFailure {
                viewModel.showMessage(openShizukuFailed)
            }
        },
        onRequestRoot = viewModel::requestRootAccess,
        onServerSelected = viewModel::selectServer,
        onRefreshLogs = viewModel::scanGameLogs,
        onSelectGameLog = viewModel::selectGameLog,
        onRequestOutput = { saveOutput.launch(viewModel.suggestedOutputName()) },
        onCancel = viewModel::cancelDecrypt,
        onClear = viewModel::clearSelection,
        onOpenResult = { uri ->
            openLog(context, uri).onFailure {
                viewModel.showMessage(openLogFailed)
            }
        },
        onShareResult = { uri ->
            shareLog(context, uri).onFailure {
                viewModel.showMessage(shareFailed)
            }
        },
        onMessageConsumed = viewModel::consumeMessage,
    )
}

private fun openShizuku(context: Context): Result<Unit> = runCatching {
    val launchIntent = context.packageManager
        .getLaunchIntentForPackage("moe.shizuku.privileged.api")
    val intent = launchIntent ?: Intent(
        Intent.ACTION_VIEW,
        "https://shizuku.rikka.app/download/".toUri(),
    )
    context.startActivity(intent)
}

private fun openLog(context: Context, uri: Uri): Result<Unit> = runCatching {
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "text/plain")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, context.getString(R.string.open_decrypted_log)))
}

private fun shareLog(context: Context, uri: Uri): Result<Unit> = runCatching {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, context.getString(R.string.share_decrypted_log)))
}
