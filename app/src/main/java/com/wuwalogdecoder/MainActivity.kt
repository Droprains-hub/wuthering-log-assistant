package com.wuwalogdecoder

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wuwalogdecoder.ui.DecoderScreen
import com.wuwalogdecoder.ui.DecoderViewModel
import com.wuwalogdecoder.ui.AppLanguageManager
import com.wuwalogdecoder.ui.theme.WuWaLogDecoderTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private var incomingUri by mutableStateOf<Uri?>(null)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguageManager.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        incomingUri = intent?.data
        enableEdgeToEdge()
        setContent {
            DecoderApp(incomingUri)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingUri = intent.data
    }
}

@Composable
private fun DecoderApp(incomingUri: Uri?) {
    val viewModel: DecoderViewModel = viewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var consentAccepted by remember {
        mutableStateOf(FirstLaunchConsent.isAccepted(context))
    }
    WuWaLogDecoderTheme(
        themeMode = state.themeMode,
        dynamicColor = state.dynamicColor,
    ) {
        if (consentAccepted) {
            DecoderRoute(incomingUri, viewModel, state)
        } else {
            FirstLaunchConsentDialog(
                onAccept = {
                    FirstLaunchConsent.accept(context)
                    consentAccepted = true
                },
                onReject = {
                    (context as? MainActivity)?.finishAffinity()
                },
            )
        }
    }
}

@Composable
private fun FirstLaunchConsentDialog(
    onAccept: () -> Unit,
    onReject: () -> Unit,
) {
    val confirmationPhrase = stringResource(R.string.first_launch_confirmation_phrase)
    var secondsRemaining by rememberSaveable { mutableStateOf(FIRST_LAUNCH_COUNTDOWN_SECONDS) }
    var confirmationInput by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(Unit) {
        while (secondsRemaining > 0) {
            delay(1_000L)
            secondsRemaining--
        }
    }

    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.first_launch_title)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.first_launch_notice_heading),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(stringResource(R.string.first_launch_notice_1))
                Text(
                    stringResource(R.string.first_launch_notice_2),
                    color = MaterialTheme.colorScheme.error,
                )
                Text(stringResource(R.string.first_launch_notice_3))
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.first_launch_guide_heading),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(stringResource(R.string.first_launch_guide_body))
                Spacer(Modifier.height(4.dp))
                Text(
                    if (secondsRemaining > 0) {
                        stringResource(R.string.first_launch_countdown, secondsRemaining)
                    } else {
                        stringResource(R.string.first_launch_countdown_finished)
                    },
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge,
                )
                LinearProgressIndicator(
                    progress = {
                        (FIRST_LAUNCH_COUNTDOWN_SECONDS - secondsRemaining).toFloat() /
                            FIRST_LAUNCH_COUNTDOWN_SECONDS
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = confirmationInput,
                    onValueChange = { confirmationInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.first_launch_confirmation_label)) },
                    supportingText = {
                        Text(stringResource(R.string.first_launch_confirmation_hint, confirmationPhrase))
                    },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onAccept,
                enabled = secondsRemaining == 0 && confirmationInput == confirmationPhrase,
            ) {
                Text(
                    if (secondsRemaining > 0) {
                        stringResource(R.string.first_launch_accept_countdown, secondsRemaining)
                    } else {
                        stringResource(R.string.first_launch_accept)
                    },
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onReject) {
                Text(stringResource(R.string.first_launch_reject))
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
    )
}

private object FirstLaunchConsent {
    fun isAccepted(context: Context): Boolean = context
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
        .getBoolean(KEY_ACCEPTED, false)

    fun accept(context: Context) {
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ACCEPTED, true)
            .apply()
    }

    private const val PREFERENCES_NAME = "first_launch_consent"
    private const val KEY_ACCEPTED = "accepted"
}

private const val FIRST_LAUNCH_COUNTDOWN_SECONDS = 30

@Composable
private fun DecoderRoute(
    incomingUri: Uri?,
    viewModel: DecoderViewModel,
    state: com.wuwalogdecoder.ui.DecoderUiState,
) {
    val context = LocalContext.current
    val openShizukuFailed = stringResource(R.string.open_shizuku_failed)
    val openLogFailed = stringResource(R.string.open_log_failed)
    val shareFailed = stringResource(R.string.share_failed)
    val storagePermissionDenied = stringResource(R.string.storage_permission_denied)
    val openOutputFolderFailed = stringResource(R.string.open_output_folder_failed)
    val openLinkFailed = stringResource(R.string.open_link_failed)
    val bilibiliUrl = stringResource(R.string.about_bilibili_url)
    val qqGroupUrl = stringResource(R.string.about_qq_group_url)
    var pendingStorageAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val pickLog = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::selectLog)
    }
    val chooseOutputDirectory = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        uri?.let(viewModel::setOutputDirectory)
    }
    val requestLegacyStorage = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            pendingStorageAction?.invoke()
        } else {
            viewModel.showMessage(storagePermissionDenied)
        }
        pendingStorageAction = null
    }

    fun runWithOutputPermission(action: () -> Unit) {
        val canWriteDownloads = state.outputDirectory.uri != null ||
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ) == PackageManager.PERMISSION_GRANTED
        if (canWriteDownloads) {
            action()
        } else {
            pendingStorageAction = action
            requestLegacyStorage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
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
        onSetBatchSelection = viewModel::setBatchSelection,
        onBatchDecrypt = { runWithOutputPermission(viewModel::decryptSelectedLogs) },
        onRequestOutput = { runWithOutputPermission(viewModel::decryptToDownloads) },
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
        onOpenOutputFolder = {
            openOutputFolder(context, state.outputDirectory.uri).onFailure {
                viewModel.showMessage(openOutputFolderFailed)
            }
        },
        onChooseOutputDirectory = {
            chooseOutputDirectory.launch(state.outputDirectory.uri ?: defaultOutputFolderUri())
        },
        onThemeModeSelected = viewModel::setThemeMode,
        onDynamicColorChanged = viewModel::setDynamicColor,
        onLanguageSelected = { language ->
            viewModel.setAppLanguage(language)
            (context as? MainActivity)?.recreate()
        },
        onOpenHistory = { uri ->
            openLog(context, uri).onFailure {
                viewModel.showMessage(openLogFailed)
            }
        },
        onDeleteHistory = viewModel::deleteHistoryEntry,
        onOpenBilibili = {
            openWebPage(context, bilibiliUrl).onFailure {
                viewModel.showMessage(openLinkFailed)
            }
        },
        onOpenQqGroup = {
            openWebPage(context, qqGroupUrl).onFailure {
                viewModel.showMessage(openLinkFailed)
            }
        },
        onMessageConsumed = viewModel::consumeMessage,
    )
}

private fun defaultOutputFolderUri(): Uri = DocumentsContract.buildDocumentUri(
    "com.android.externalstorage.documents",
    "primary:Download/Wuwa Log",
)

private fun openOutputFolder(context: Context, customTreeUri: Uri?): Result<Unit> = runCatching {
    val folderUri = customTreeUri ?: defaultOutputFolderUri()
    val directUri = customTreeUri?.let { treeUri ->
        DocumentsContract.buildDocumentUriUsingTree(
            treeUri,
            DocumentsContract.getTreeDocumentId(treeUri),
        )
    } ?: folderUri
    val directIntent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(directUri, DocumentsContract.Document.MIME_TYPE_DIR)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
    }
    val openedDirectly = directIntent.resolveActivity(context.packageManager) != null &&
        runCatching { context.startActivity(directIntent) }.isSuccess
    if (!openedDirectly) {
        val pickerIntent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            putExtra(DocumentsContract.EXTRA_INITIAL_URI, folderUri)
        }
        context.startActivity(pickerIntent)
    }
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

private fun openWebPage(context: Context, url: String): Result<Unit> = runCatching {
    require(url.startsWith("https://"))
    context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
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
