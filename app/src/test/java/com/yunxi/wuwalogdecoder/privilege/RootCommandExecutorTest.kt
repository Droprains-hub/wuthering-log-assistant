package com.yunxi.wuwalogdecoder.privilege

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RootCommandExecutorTest {
    @Test
    fun `captures stdout and stderr without waiting for streams sequentially`() {
        val process = FakeProcess(
            stdout = "0\n",
            stderr = "notice\n",
            exitCode = 0,
            initiallyFinished = true,
        )
        val result = RootCommandExecutor { process }.execute("id -u")

        assertEquals(0, result.exitCode)
        assertEquals("0\n", result.stdout)
        assertEquals("notice\n", result.stderr)
    }

    @Test
    fun `destroys su process when the total timeout expires`() {
        val process = FakeProcess(initiallyFinished = false)

        assertThrows(RootCommandTimeoutException::class.java) {
            RootCommandExecutor { process }.execute("blocked", timeoutMillis = 1)
        }
        assertTrue(process.destroyed)
    }

    @Test
    fun `rejects excessive command output`() {
        val process = FakeProcess(stdout = "0123456789ABCDEF", initiallyFinished = true)

        assertThrows(java.io.IOException::class.java) {
            RootCommandExecutor { process }.execute("noisy", maxOutputBytes = 8)
        }
    }

    private class FakeProcess(
        stdout: String = "",
        stderr: String = "",
        private val exitCode: Int = 0,
        initiallyFinished: Boolean,
    ) : Process() {
        private val input = ByteArrayInputStream(stdout.toByteArray())
        private val error = ByteArrayInputStream(stderr.toByteArray())
        private val output = ByteArrayOutputStream()
        private var finished = initiallyFinished
        var destroyed: Boolean = false
            private set

        override fun getOutputStream(): OutputStream = output
        override fun getInputStream(): InputStream = input
        override fun getErrorStream(): InputStream = error
        override fun waitFor(): Int = exitCode
        override fun waitFor(timeout: Long, unit: TimeUnit): Boolean = finished
        override fun exitValue(): Int {
            if (!finished) throw IllegalThreadStateException()
            return exitCode
        }
        override fun destroy() {
            destroyed = true
            finished = true
        }
        override fun destroyForcibly(): Process {
            destroy()
            return this
        }
        override fun isAlive(): Boolean = !finished
    }
}
