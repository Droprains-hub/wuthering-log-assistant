package com.wuwalogdecoder.data

import android.content.Context
import androidx.core.content.edit
import com.wuwalogdecoder.privilege.GameServer
import java.nio.charset.StandardCharsets
import java.util.Base64

data class DecryptHistoryEntry(
    val id: String,
    val outputUri: String,
    val outputName: String,
    val sourceName: String,
    val server: GameServer?,
    val createdAt: Long,
    val size: Long,
)

class DecryptHistoryStore(context: Context) {
    private val preferences = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun load(): List<DecryptHistoryEntry> = DecryptHistoryCodec.decode(
        preferences.getString(KEY_HISTORY, null).orEmpty(),
    )

    fun add(entry: DecryptHistoryEntry): List<DecryptHistoryEntry> {
        val updated = (listOf(entry) + load().filterNot { it.outputUri == entry.outputUri })
            .take(MAX_ENTRIES)
        preferences.edit { putString(KEY_HISTORY, DecryptHistoryCodec.encode(updated)) }
        return updated
    }

    fun clear() {
        preferences.edit { remove(KEY_HISTORY) }
    }

    fun remove(id: String): List<DecryptHistoryEntry> {
        val updated = load().filterNot { it.id == id }
        preferences.edit { putString(KEY_HISTORY, DecryptHistoryCodec.encode(updated)) }
        return updated
    }

    private companion object {
        const val PREFERENCES_NAME = "decrypt_history"
        const val KEY_HISTORY = "entries"
        const val MAX_ENTRIES = 100
    }
}

internal object DecryptHistoryCodec {
    private const val FIELD_SEPARATOR = "|"
    private const val ENTRY_SEPARATOR = "\n"

    fun encode(entries: List<DecryptHistoryEntry>): String = entries.joinToString(ENTRY_SEPARATOR) { entry ->
        listOf(
            entry.id,
            entry.outputUri,
            entry.outputName,
            entry.sourceName,
            entry.server?.name.orEmpty(),
            entry.createdAt.toString(),
            entry.size.toString(),
        ).joinToString(FIELD_SEPARATOR, transform = ::encodeField)
    }

    fun decode(value: String): List<DecryptHistoryEntry> = value
        .lineSequence()
        .filter(String::isNotBlank)
        .mapNotNull(::decodeEntry)
        .sortedByDescending(DecryptHistoryEntry::createdAt)
        .toList()

    private fun decodeEntry(line: String): DecryptHistoryEntry? = runCatching {
        val fields = line.split(FIELD_SEPARATOR).map(::decodeField)
        if (fields.size != 7) return null
        DecryptHistoryEntry(
            id = fields[0],
            outputUri = fields[1],
            outputName = fields[2],
            sourceName = fields[3],
            server = fields[4].takeIf(String::isNotBlank)?.let(GameServer::valueOf),
            createdAt = fields[5].toLong(),
            size = fields[6].toLong(),
        )
    }.getOrNull()

    private fun encodeField(value: String): String = Base64.getUrlEncoder()
        .withoutPadding()
        .encodeToString(value.toByteArray(StandardCharsets.UTF_8))

    private fun decodeField(value: String): String = String(
        Base64.getUrlDecoder().decode(value),
        StandardCharsets.UTF_8,
    )
}
