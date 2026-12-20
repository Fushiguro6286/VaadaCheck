package com.luffy.vaadacheck.ai

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import com.luffy.vaadacheck.core.tr
import java.io.File

/**
 * Gets the offline AI once, with Android's own DownloadManager: it goes on when the app closes and after a lost
 * connection. The file is far too big for the APK. It is the model's public file, at one fixed version.
 */
class GemmaDownload(private val context: Context) {
    sealed interface State {
        data object None : State
        data class Running(val percent: Int) : State
        data object Done : State
        data object Failed : State
    }

    private val manager = context.getSystemService(DownloadManager::class.java)
    private val choices = context.getSharedPreferences("choices", Context.MODE_PRIVATE)
    private val file get() = downloaded(context)

    fun state(): State {
        val id = choices.getLong(ID, -1)
        if (id >= 0) {
            manager.query(DownloadManager.Query().setFilterById(id)).use { c ->
                if (c.moveToFirst()) {
                    when (c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) {
                        DownloadManager.STATUS_FAILED -> return State.Failed
                        DownloadManager.STATUS_SUCCESSFUL -> return if (isWhole(file)) State.Done else State.Failed
                        else -> {
                            val soFar = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                            return State.Running((soFar * 100 / SIZE).toInt().coerceIn(0, 99))
                        }
                    }
                }
            }
        }
        return if (isWhole(file) || File(context.filesDir, GemmaEngine.MODEL_NAME).isFile) State.Done else State.None
    }

    /** A file the team copied with adb is not ours to delete. */
    val canRemove get() = isWhole(file)

    fun start() {
        remove()
        val id = manager.enqueue(
            DownloadManager.Request(Uri.parse(LINK))
                .setTitle(tr("The offline AI for VaadaCheck"))
                .setDestinationInExternalFilesDir(context, null, GemmaEngine.MODEL_NAME),
        )
        choices.edit().putLong(ID, id).apply()
    }

    /** Stops a running download, or removes the finished file. */
    fun remove() {
        choices.getLong(ID, -1).takeIf { it >= 0 }?.let { manager.remove(it) }
        choices.edit().remove(ID).apply()
        file?.delete()
    }

    companion object {
        private const val ID = "gemma-download"
        const val SIZE = 2_481_831_936L
        private const val LINK = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/" +
            "c6a1202a829ddd234650c1adaebfa7215c935c8b/${GemmaEngine.MODEL_NAME}"

        fun downloaded(context: Context): File? = context.getExternalFilesDir(null)?.let { File(it, GemmaEngine.MODEL_NAME) }

        /** A half-finished file must never be loaded. */
        fun isWhole(file: File?) = file != null && file.length() == SIZE
    }
}
