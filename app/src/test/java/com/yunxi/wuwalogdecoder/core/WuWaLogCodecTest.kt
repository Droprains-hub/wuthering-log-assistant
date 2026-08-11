package com.yunxi.wuwalogdecoder.core

import java.io.ByteArrayInputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WuWaLogCodecTest {
    @Test
    fun transform_usesSameMappingAsDesktopCore() {
        val input = byteArrayOf(0x00, 0x01, 0x02, 0x03)

        WuWaLogCodec.transformInPlace(input)

        assertArrayEquals(
            byteArrayOf(0xEF.toByte(), 0xA4.toByte(), 0xED.toByte(), 0xA6.toByte()),
            input,
        )
    }

    @Test
    fun detect_recognizesReadableLog() {
        val plain = buildPlainLog()

        val result = WuWaLogCodec.detect(ByteArrayInputStream(plain), "Client_readable.log")

        assertEquals(LogState.PLAINTEXT, result.state)
        assertTrue(result.rawScore > result.convertedScore)
        assertTrue(result.rawKeywords >= 2)
    }

    @Test
    fun detect_andTransform_recognizeEncryptedLog() {
        val plain = buildPlainLog()
        val encrypted = encryptForDesktopDecoder(plain)

        val result = WuWaLogCodec.detect(ByteArrayInputStream(encrypted), "Client.log")
        WuWaLogCodec.transformInPlace(encrypted)

        assertEquals(LogState.ENCRYPTED, result.state)
        assertTrue(result.convertedScore > result.rawScore)
        assertArrayEquals(plain, encrypted)
    }

    @Test
    fun detect_rejectsEmptyFile() {
        val result = WuWaLogCodec.detect(ByteArrayInputStream(byteArrayOf()), "Client.log")
        assertEquals(LogState.EMPTY, result.state)
    }

    private fun buildPlainLog(): ByteArray = buildString {
        repeat(40) { index ->
            append("[2026-08-11 23:59:")
            append(index.toString().padStart(2, '0'))
            append("] LogClient Display: Info Engine timestamp warning\n")
        }
    }.toByteArray(Charsets.UTF_8)

    /** 构造满足桌面解密映射的测试密文；这不是应用的生产加密功能。 */
    private fun encryptForDesktopDecoder(plain: ByteArray): ByteArray = ByteArray(plain.size) { index ->
        val value = plain[index].toInt() and 0xFF
        if ((value and 1) == 0) {
            (value xor 0xA5).toByte()
        } else {
            (value xor 0xEF).toByte()
        }
    }
}

