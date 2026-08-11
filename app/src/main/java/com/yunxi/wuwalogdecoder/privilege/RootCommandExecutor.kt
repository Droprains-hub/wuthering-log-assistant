package com.yunxi.wuwalogdecoder.privilege

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

internal data class RootCommandResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String,
)

internal class RootCommandTimeoutException(message: String) : IOException(message)

/** Executes a bounded, time-limited command through su without pipe deadlocks. */
internal class RootCommandExecutor(
    private val processFactory: (String) -> Process = { command ->
        ProcessBuilder("su", "-c", command).start()
    },
) {
    fun execute(
        command: String,
        timeoutMillis: Long = DEFAULT_TIMEOUT_MILLIS,
        maxOutputBytes: Int = DEFAULT_MAX_OUTPUT_BYTES,
    ): RootCommandResult {
        require(timeoutMillis > 0)
        require(maxOutputBytes > 0)

        val process = processFactory(command)
        val readers = Executors.newFixedThreadPool(2) { task ->
            Thread(task, "wuwalog-root-output").apply { isDaemon = true }
        }
        val stdoutFuture = readers.submit(Callable {
            capture(process.inputStream, maxOutputBytes)
        })
        val stderrFuture = readers.submit(Callable {
            capture(process.errorStream, maxOutputBytes)
        })

        try {
            if (!process.waitFor(timeoutMillis, TimeUnit.MILLISECONDS)) {
                process.destroyForcibly()
                process.waitFor(2, TimeUnit.SECONDS)
                throw RootCommandTimeoutException("Root 命令执行超时")
            }

            val stdout = stdoutFuture.get(2, TimeUnit.SECONDS)
            val stderr = stderrFuture.get(2, TimeUnit.SECONDS)
            if (stdout.truncated || stderr.truncated) {
                throw IOException("Root 命令输出超过安全限制")
            }
            return RootCommandResult(
                exitCode = process.exitValue(),
                stdout = stdout.text,
                stderr = stderr.text,
            )
        } finally {
            if (process.isAlive) process.destroyForcibly()
            runCatching { process.inputStream.close() }
            runCatching { process.errorStream.close() }
            runCatching { process.outputStream.close() }
            stdoutFuture.cancel(true)
            stderrFuture.cancel(true)
            readers.shutdownNow()
        }
    }

    private fun capture(input: InputStream, maxBytes: Int): CapturedOutput = input.use { stream ->
        val output = ByteArrayOutputStream(minOf(maxBytes, 16 * 1024))
        val buffer = ByteArray(8 * 1024)
        var total = 0L
        var truncated = false
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) break
            if (count == 0) continue

            val remaining = (maxBytes - output.size()).coerceAtLeast(0)
            if (remaining > 0) output.write(buffer, 0, minOf(count, remaining))
            total += count
            if (total > maxBytes) truncated = true
        }
        CapturedOutput(
            text = output.toString(StandardCharsets.UTF_8.name()),
            truncated = truncated,
        )
    }

    private data class CapturedOutput(
        val text: String,
        val truncated: Boolean,
    )

    private companion object {
        const val DEFAULT_TIMEOUT_MILLIS = 20_000L
        const val DEFAULT_MAX_OUTPUT_BYTES = 2 * 1024 * 1024
    }
}
