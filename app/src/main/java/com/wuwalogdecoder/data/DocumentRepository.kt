package com.wuwalogdecoder.data

import android.content.ContentValues
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.wuwalogdecoder.R
import com.wuwalogdecoder.core.DetectionResult
import com.wuwalogdecoder.core.WuWaLogCodec
import com.wuwalogdecoder.privilege.GameLogFile
import com.wuwalogdecoder.privilege.PrivilegedAccessManager
import java.io.FileNotFoundException
import java.io.File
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
    context: Context,
    private val privilegedAccess: PrivilegedAccessManager,
) {
    private val appContext = context.applicationContext
    private val resolver: ContentResolver = appContext.contentResolver
    private val outputDirectoryStore = OutputDirectoryStore(appContext)
    fun retainReadPermission(uri: Uri) {
        runCatching {
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun selectOutputDirectory(treeUri: Uri): OutputDirectorySettings {
        resolver.takePersistableUriPermission(
            treeUri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
        return outputDirectoryStore.save(treeUri, describeTreeUri(treeUri))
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

    suspend fun createOutputDocument(displayName: String): Uri = withContext(Dispatchers.IO) {
        val safeName = sanitizeOutputName(displayName)
        outputDirectoryStore.load().uri?.let { treeUri ->
            val parentUri = DocumentsContract.buildDocumentUriUsingTree(
                treeUri,
                DocumentsContract.getTreeDocumentId(treeUri),
            )
            return@withContext DocumentsContract.createDocument(
                resolver,
                parentUri,
                "text/plain",
                safeName,
            ) ?: throw IOException(appContext.getString(R.string.create_output_failed))
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
            put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
        }
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                "${Environment.DIRECTORY_DOWNLOADS}/$OUTPUT_DIRECTORY",
            )
            values.put(MediaStore.MediaColumns.IS_PENDING, 1)
            MediaStore.Downloads.EXTERNAL_CONTENT_URI
        } else {
            @Suppress("DEPRECATION")
            val directory = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                OUTPUT_DIRECTORY,
            )
            if (!directory.isDirectory && !directory.mkdirs()) {
                throw IOException(appContext.getString(R.string.create_output_failed))
            }
            val target = findAvailableFile(directory, safeName)
            @Suppress("DEPRECATION")
            values.put(MediaStore.MediaColumns.DATA, target.absolutePath)
            MediaStore.Files.getContentUri("external")
        }

        resolver.insert(collection, values)
            ?: throw IOException(appContext.getString(R.string.create_output_failed))
    }

    suspend fun publishOutput(uri: Uri) = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && uri.authority == MediaStore.AUTHORITY) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            if (resolver.update(uri, values, null, null) <= 0) {
                throw IOException(appContext.getString(R.string.create_output_failed))
            }
        }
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
                ?: throw FileNotFoundException(appContext.getString(R.string.create_output_failed))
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
            throw IOException(appContext.getString(R.string.source_incomplete))
        }

        val elapsed = max(1L, SystemClock.elapsedRealtime() - startedAt)
        val speed = processed * 1000.0 / elapsed
        reportProgress(processed, processed, startedAt, onProgress)
        DecryptMetrics(processed, elapsed, speed)
    }

    suspend fun deleteDocument(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val deletedAsDocument = runCatching {
            DocumentsContract.deleteDocument(resolver, uri)
        }.getOrDefault(false)
        deletedAsDocument || runCatching {
            resolver.delete(uri, null, null) > 0
        }.getOrDefault(false)
    }

    private fun describeTreeUri(treeUri: Uri): String {
        val documentId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
        if (documentId?.startsWith("primary:") == true) {
            val relative = documentId.substringAfter("primary:").trim('/')
            return if (relative.isBlank()) "/storage/emulated/0/" else "/storage/emulated/0/$relative/"
        }
        var name: String? = null
        val documentUri = runCatching {
            DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId.orEmpty())
        }.getOrNull()
        documentUri?.let { uri ->
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0 && !cursor.isNull(index)) name = cursor.getString(index)
                }
            }
        }
        return name?.let { "$it/" } ?: treeUri.toString()
    }

    private fun sanitizeOutputName(displayName: String): String {
        val safe = displayName
            .replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_")
            .trim()
            .take(120)
            .ifBlank { "Client_readable.log" }
        return if (safe.endsWith(".log", ignoreCase = true)) safe else "$safe.log"
    }

    private fun findAvailableFile(directory: File, displayName: String): File {
        val direct = File(directory, displayName)
        if (!direct.exists()) return direct
        val stem = displayName.substringBeforeLast('.', displayName)
        val extension = displayName.substringAfterLast('.', "")
        for (suffix in 1..9_999) {
            val candidateName = if (extension.isBlank()) "$stem ($suffix)" else "$stem ($suffix).$extension"
            val candidate = File(directory, candidateName)
            if (!candidate.exists()) return candidate
        }
        throw IOException(appContext.getString(R.string.create_output_failed))
    }

    private fun openInput(document: LogDocument): InputStream {
        document.uri?.let { uri ->
            return resolver.openInputStream(uri)
                ?: throw FileNotFoundException(appContext.getString(R.string.selected_log_unreadable))
        }
        document.gameFile?.let { file ->
            return SnapshotInputStream(privilegedAccess.openLog(file), file.size)
        }
        throw FileNotFoundException(appContext.getString(R.string.invalid_log_source))
    }

    /** Reads exactly the size observed during scanning and ignores later appends. */
    internal class SnapshotInputStream(
        private val delegate: InputStream,
        size: Long,
    ) : InputStream() {
        private var remaining = size.coerceAtLeast(0L)

        override fun read(): Int {
            if (remaining == 0L) return -1
            val result = delegate.read()
            if (result >= 0) remaining--
            return result
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (remaining == 0L) return -1
            val allowed = minOf(length.toLong(), remaining).toInt()
            val count = delegate.read(buffer, offset, allowed)
            if (count > 0) remaining -= count
            return count
        }

        override fun available(): Int = minOf(delegate.available().toLong(), remaining).toInt()

        override fun close() = delegate.close()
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

    private companion object {
        const val OUTPUT_DIRECTORY = "Wuwa Log"
    }
}
