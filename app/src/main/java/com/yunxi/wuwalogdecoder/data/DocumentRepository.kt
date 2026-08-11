package com.yunxi.wuwalogdecoder.data

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.yunxi.wuwalogdecoder.core.DetectionResult
import com.yunxi.wuwalogdecoder.core.WuWaLogCodec
import com.yunxi.wuwalogdecoder.privilege.GameLogFile
import com.yunxi.wuwalogdecoder.privilege.PrivilegedAccessManager
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.max

data class LogDocument(
    val uri: Uri? = null,
    val gameFile: GameLogFile? = null,
    val displayName: String,
    val size: Long?,
) {
    init {
        require((uri == null) != (gameFile == null)) { "日志来源必须是系统文件或游戏目录文件" }
    }

    val identity: String
        get() = uri?.toString() ?: gameFile?.path.orEmpty()
}

data class DecryptProgress(
    val processedBytes: Long,
    val totalBytes: Long?,
    val fraction: Float?,
    val speedBytesPerSecond: Double,
    val remainingSeconds: Double?,
)

data class DecryptMetrics(
    val processedBytes: Long,
    val elapsedMillis: Long,
    val speedBytesPerSecond: Double,
)

class DocumentRepository(
    private val resolver: ContentResolver,
    private val privilegedAccess: PrivilegedAccessManager,
) {
    fun retainReadPermission(uri: Uri) {
        runCatching {
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun readDocument(uri: Uri): LogDocument = withContext(Dispatchers.IO) {
        var name: String? = null
        var size: Long? = null
        resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0 && !cursor.isNull(nameIndex)) name = cursor.getString(nameIndex)
                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
            }
        }

        LogDocument(
            uri = uri,
            displayName = name?.takeIf { it.isNotBlank() }
                ?: uri.lastPathSegment?.substringAfterLast('/')
                ?: "Client.log",
            size = size?.takeIf { it >= 0L },
        )
    }

    fun fromGameLog(file: GameLogFile): LogDocument = LogDocument(
        gameFile = file,
        displayName = file.name,
        size = file.size,
    )

    suspend fun analyze(document: LogDocument): DetectionResult = withContext(Dispatchers.IO) {
        openInput(document).use { WuWaLogCodec.detect(it, document.displayName) }
    }

    suspend fun decrypt(
        input: LogDocument,
        outputUri: Uri,
        onProgress: (DecryptProgress) -> Unit,
    ): DecryptMetrics = withContext(Dispatchers.IO) {
        val buffer = ByteArray(4 * 1024 * 1024)
        val startedAt = SystemClock.elapsedRealtime()
        var processed = 0L
        var lastReportAt = startedAt - 1_000L
        var lastPercent = -1

        openInput(input).use { source ->
            val outputStream = resolver.openOutputStream(outputUri, "wt")
                ?: throw FileNotFoundException("无法创建输出文件")
            outputStream.use { destination ->
                reportProgress(0L, input.size, startedAt, onProgress)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val count = source.read(buffer)
                    if (count < 0) break
                    if (count == 0) continue

                    WuWaLogCodec.transformInPlace(buffer, count)
                    destination.write(buffer, 0, count)
                    processed += count

                    val now = SystemClock.elapsedRealtime()
                    val percent = input.size
                        ?.takeIf { it > 0L }
                        ?.let { ((processed * 100L) / it).toInt().coerceAtMost(100) }
                        ?: -1
                    if (now - lastReportAt >= 250L || percent != lastPercent) {
                        reportProgress(processed, input.size, startedAt, onProgress)
                        lastReportAt = now
                        lastPercent = percent
                    }
                }
                destination.flush()
            }
        }

        if (input.size != null && processed < input.size) {
            throw IOException("源文件读取不完整，请关闭游戏后重试")
        }

        val elapsed = max(1L, SystemClock.elapsedRealtime() - startedAt)
        val speed = processed * 1000.0 / elapsed
        reportProgress(processed, processed, startedAt, onProgress)
        DecryptMetrics(processed, elapsed, speed)
    }

    suspend fun deleteDocument(uri: Uri) = withContext(Dispatchers.IO) {
        runCatching {
            DocumentsContract.deleteDocument(resolver, uri)
        }.recoverCatching {
            resolver.delete(uri, null, null)
        }
    }

    private fun openInput(document: LogDocument): InputStream {
        document.uri?.let { uri ->
            return resolver.openInputStream(uri)
                ?: throw FileNotFoundException("无法读取所选日志")
        }
        document.gameFile?.let { return privilegedAccess.openLog(it) }
        throw FileNotFoundException("日志来源无效")
    }

    private fun reportProgress(
        processed: Long,
        total: Long?,
        startedAt: Long,
        callback: (DecryptProgress) -> Unit,
    ) {
        val elapsedSeconds = max(0.001, (SystemClock.elapsedRealtime() - startedAt) / 1000.0)
        val speed = processed / elapsedSeconds
        val fraction = total
            ?.takeIf { it > 0L }
            ?.let { (processed.toDouble() / it).toFloat().coerceIn(0f, 1f) }
        val remaining = if (total != null && speed > 1.0) {
            max(0.0, (total - processed) / speed)
        } else {
            null
        }
        callback(
            DecryptProgress(
                processedBytes = processed,
                totalBytes = total,
                fraction = fraction,
                speedBytesPerSecond = speed,
                remainingSeconds = remaining,
            ),
        )
    }
}

