package com.wuwalogdecoder.data

import android.content.Context
import android.net.Uri
import androidx.core.content.edit

data class OutputDirectorySettings(
    val treeUri: String? = null,
    val displayPath: String = DEFAULT_OUTPUT_PATH,
) {
    val uri: Uri?
        get() = treeUri?.let(Uri::parse)

    companion object {
        const val DEFAULT_OUTPUT_PATH = "/storage/emulated/0/Download/Wuwa Log/"
    }
}

class OutputDirectoryStore(context: Context) {
    private val preferences = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun load(): OutputDirectorySettings = OutputDirectorySettings(
        treeUri = preferences.getString(KEY_TREE_URI, null),
        displayPath = preferences.getString(KEY_DISPLAY_PATH, null)
            ?.takeIf(String::isNotBlank)
            ?: OutputDirectorySettings.DEFAULT_OUTPUT_PATH,
    )

    fun save(treeUri: Uri, displayPath: String): OutputDirectorySettings {
        val settings = OutputDirectorySettings(
            treeUri = treeUri.toString(),
            displayPath = displayPath.trim().ifBlank { treeUri.toString() },
        )
        preferences.edit {
            putString(KEY_TREE_URI, settings.treeUri)
            putString(KEY_DISPLAY_PATH, settings.displayPath)
        }
        return settings
    }

    private companion object {
        const val PREFERENCES_NAME = "output_directory"
        const val KEY_TREE_URI = "tree_uri"
        const val KEY_DISPLAY_PATH = "display_path"
    }
}
