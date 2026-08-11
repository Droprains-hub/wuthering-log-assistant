package com.yunxi.wuwalogdecoder.core

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

enum class LogState {
    PLAINTEXT,
    ENCRYPTED,
    UNKNOWN,
    EMPTY,
}

data class ScoreInfo(
    val score: Double,
    val keywords: Int,
    val utf8Valid: Boolean,
    val lines: Int,
)

data class DetectionResult(
    val state: LogState,
    val rawScore: Double,
    val convertedScore: Double,
    val rawKeywords: Int,
    val convertedKeywords: Int,
    val nameHint: Boolean,
    val rawUtf8: Boolean,
    val convertedUtf8: Boolean,
)

/**
 * 与桌面批处理内嵌 C# 核心保持一致的鸣潮日志转换算法。
 *
 * 这里只执行固定字节映射，不上传、解析或保存日志内容。
 */
object WuWaLogCodec {
    const val SAMPLE_SIZE = 128 * 1024
    private val byteMap = ByteArray(256) { value ->
        if (((value and 0x0F) and 1) == 1) {
            (value xor 0xA5).toByte()
        } else {
            (value xor 0xEF).toByte()
        }
    }

    private val keywords = arrayOf(
        "log",
        "error",
        "warning",
        "info",
        "display",
        "client",
        "engine",
        "timestamp",
    )

    fun detect(input: InputStream, nameHintSource: String): DetectionResult {
        val sample = readSample(input)
        val raw = score(sample)
        val converted = score(transformCopy(sample))
        val normalizedName = nameHintSource.lowercase(Locale.ROOT)
        val nameHint = "readable" in normalizedName ||
            "鸣潮日志文件解密" in normalizedName ||
            "已解密" in normalizedName

        val state = when {
            sample.isEmpty() -> LogState.EMPTY
            (raw.score >= 78.0 && raw.score >= converted.score + 15.0 && raw.keywords >= 1) ||
                (nameHint && raw.score >= 65.0 && raw.score >= converted.score + 5.0) ||
                (raw.score >= 90.0 && raw.keywords >= 2) -> LogState.PLAINTEXT

            converted.score >= 70.0 && converted.score >= raw.score + 12.0 -> LogState.ENCRYPTED
            else -> LogState.UNKNOWN
        }

        return DetectionResult(
            state = state,
            rawScore = raw.score,
            convertedScore = converted.score,
            rawKeywords = raw.keywords,
            convertedKeywords = converted.keywords,
            nameHint = nameHint,
            rawUtf8 = raw.utf8Valid,
            convertedUtf8 = converted.utf8Valid,
        )
    }

    fun transformInPlace(buffer: ByteArray, length: Int = buffer.size) {
        require(length in 0..buffer.size) { "无效的转换长度" }
        for (index in 0 until length) {
            buffer[index] = byteMap[buffer[index].toInt() and 0xFF]
        }
    }

    private fun readSample(input: InputStream): ByteArray {
        val output = ByteArrayOutputStream(SAMPLE_SIZE)
        val buffer = ByteArray(16 * 1024)
        var remaining = SAMPLE_SIZE
        while (remaining > 0) {
            val count = input.read(buffer, 0, min(buffer.size, remaining))
            if (count <= 0) break
            output.write(buffer, 0, count)
            remaining -= count
        }
        return output.toByteArray()
    }

    private fun transformCopy(source: ByteArray): ByteArray = source.copyOf().also {
        transformInPlace(it)
    }

    private fun score(data: ByteArray): ScoreInfo {
        if (data.isEmpty()) return ScoreInfo(0.0, 0, false, 0)

        val decoded = decodeUtf8(data)
        val text = decoded.first
        val utf8Valid = decoded.second
        var good = 0
        var bad = 0
        var lines = 0

        text.forEach { char ->
            if (char == '\n') lines++
            if (char == '\r' || char == '\n' || char == '\t' || !Character.isISOControl(char)) {
                good++
            } else {
                bad++
            }
        }

        val lower = text.lowercase(Locale.ROOT)
        val keywordCount = keywords.count { lower.contains(it) }
        val readable = 100.0 * good / max(1, text.length)
        val badRatio = 100.0 * bad / max(1, text.length)
        var value = readable * 0.75
        if (utf8Valid) value += 12.0
        value += min(10.0, keywordCount * 2.0)
        if (lines >= 2) value += 3.0
        value -= min(15.0, badRatio * 1.5)

        return ScoreInfo(
            score = value.coerceIn(0.0, 100.0),
            keywords = keywordCount,
            utf8Valid = utf8Valid,
            lines = lines,
        )
    }

    private fun decodeUtf8(data: ByteArray): Pair<String, Boolean> {
        return try {
            val decoder = Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            decoder.decode(ByteBuffer.wrap(data)).toString() to true
        } catch (_: CharacterCodingException) {
            val fallback = CharArray(data.size) { index ->
                val value = data[index].toInt() and 0xFF
                if (value == 9 || value == 10 || value == 13 || value in 32..126) {
                    value.toChar()
                } else {
                    '\u0001'
                }
            }
            String(fallback) to false
        }
    }
}

