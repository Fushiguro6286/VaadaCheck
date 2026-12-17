package com.luffy.vaadacheck.ui

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.mlkit.vision.common.InputImage
import com.luffy.vaadacheck.core.DocLine
import com.luffy.vaadacheck.core.DocumentAnalyzer
import com.luffy.vaadacheck.core.DocumentFacts
import com.luffy.vaadacheck.scan.DocumentScanner
import com.luffy.vaadacheck.scan.TextReader
import com.luffy.vaadacheck.scan.forEachPdfPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Made-up papers bundled in the app. They are read exactly like a camera scan. */
enum class Sample(val asset: String) {
    LIFE("samples/sample-life.pdf"),
    BANK("samples/sample-bank.pdf"),
}

sealed interface DocState {
    data object Empty : DocState
    data class Reading(val page: Int, val total: Int) : DocState
    data class Ready(val facts: DocumentFacts, val pages: Int) : DocState
    /** The pictures had no words we could read. */
    data object NoText : DocState
    data object CantRead : DocState
    data object ScannerUnavailable : DocState
}

/**
 * The whole session lives here, in memory only: nothing is written to disk.
 * Scanned page images are deleted as soon as their words are read.
 */
class SessionViewModel(app: Application) : AndroidViewModel(app) {
    private val _doc = MutableStateFlow<DocState>(DocState.Empty)
    val doc: StateFlow<DocState> = _doc.asStateFlow()

    private val readerLazy = lazy { TextReader() }
    private val reader by readerLazy
    private var job: Job? = null

    init {
        DocumentScanner.prepare(app)
    }

    fun scannerFailed() {
        job?.cancel()
        _doc.value = DocState.ScannerUnavailable
    }

    fun readScan(uris: List<Uri>) {
        val ctx = getApplication<Application>()
        read(uris.size) { onPage ->
            try {
                uris.mapIndexed { i, uri ->
                    onPage(i) { reader.readPage(withContext(Dispatchers.IO) { InputImage.fromFilePath(ctx, uri) }, i + 1) }
                }
            } finally {
                uris.forEach { DocumentScanner.deletePage(ctx, it) }
            }
        }
    }

    fun readSample(sample: Sample) {
        read(total = 0) { onPage ->
            forEachPdfPage(getApplication(), sample.asset) { i, count, bitmap ->
                _doc.value = DocState.Reading(i + 1, count)
                onPage(i) { reader.readPage(InputImage.fromBitmap(bitmap, 0), i + 1) }
            }
        }
    }

    private fun read(total: Int, pages: suspend (onPage: suspend (Int, suspend () -> List<DocLine>) -> List<DocLine>) -> List<List<DocLine>>) {
        job?.cancel()
        _doc.value = DocState.Reading(1, total)
        job = viewModelScope.launch {
            val times = mutableListOf<Long>()
            _doc.value = try {
                val perPage = pages { i, readOne ->
                    if (total > 0) _doc.value = DocState.Reading(i + 1, total)
                    val start = SystemClock.elapsedRealtime()
                    readOne().also { times += SystemClock.elapsedRealtime() - start }
                }
                val lines = perPage.flatten()
                if (lines.isEmpty()) {
                    DocState.NoText
                } else {
                    DocState.Ready(withContext(Dispatchers.Default) { DocumentAnalyzer.analyze(lines) }, perPage.size)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Only the kind of error: never the words or numbers on the paper.
                Log.w(TAG, "Reading failed: ${e.javaClass.simpleName}")
                DocState.CantRead
            }
            Log.i(TAG, "Read ${times.size} pages, ms per page: $times")
        }
    }

    /** "Delete everything": forget the paper and all its facts. */
    fun deleteEverything() {
        job?.cancel()
        _doc.value = DocState.Empty
    }

    override fun onCleared() {
        if (readerLazy.isInitialized()) reader.close()
    }

    private companion object {
        const val TAG = "VaadaCheck"
    }
}
