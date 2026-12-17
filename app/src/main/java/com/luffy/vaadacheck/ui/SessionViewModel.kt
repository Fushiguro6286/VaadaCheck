package com.luffy.vaadacheck.ui

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.VibratorManager
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.mlkit.vision.common.InputImage
import com.luffy.vaadacheck.core.CheckResult
import com.luffy.vaadacheck.core.DocLine
import com.luffy.vaadacheck.core.DocumentAnalyzer
import com.luffy.vaadacheck.core.DocumentFacts
import com.luffy.vaadacheck.core.PromiseChecker
import com.luffy.vaadacheck.listen.HearState
import com.luffy.vaadacheck.listen.PromiseTracker
import com.luffy.vaadacheck.listen.SpeechListener
import com.luffy.vaadacheck.receipt.ReceiptContent
import com.luffy.vaadacheck.receipt.ReceiptItem
import com.luffy.vaadacheck.receipt.ReceiptPdf
import com.luffy.vaadacheck.scan.DocumentScanner
import com.luffy.vaadacheck.scan.TextReader
import com.luffy.vaadacheck.scan.forEachPdfPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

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

/** The last finished sentences and the one being heard now. Words only: never saved or logged. */
data class Captions(val done: List<String> = emptyList(), val now: String = "")

data class CheckedPromise(val id: Long, val result: CheckResult)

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

    private val tracker = PromiseTracker()
    private val heard = MutableStateFlow(tracker.heard)

    /** Every heard promise checked against the current paper, newest first. Scanning later re-checks them. */
    val promises: StateFlow<List<CheckedPromise>> = combine(_doc, heard) { doc, list ->
        val facts = (doc as? DocState.Ready)?.facts
        list.map { CheckedPromise(it.id, PromiseChecker.check(it.promise, facts)) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _captions = MutableStateFlow(Captions())
    val captions: StateFlow<Captions> = _captions.asStateFlow()

    private val speech = SpeechListener(app, ::onHeard) { speechStartedAt = SystemClock.elapsedRealtime() }
    val hearState: StateFlow<HearState> = speech.state

    private var speechStartedAt = 0L
    private val foundAt = mutableMapOf<Long, Long>()
    private val vibrated = mutableSetOf<Long>()
    private val vibrator = app.getSystemService(VibratorManager::class.java).defaultVibrator

    init {
        DocumentScanner.prepare(app)
    }

    fun startListening() = speech.start()
    fun stopListening() = speech.stop()
    fun useOnlineSpeech() = speech.useOnline()
    @RequiresApi(33)
    fun downloadHindi() = speech.downloadHindi()

    @RequiresApi(33)
    fun checkHindiAgain() = speech.checkHindi()

    /** Typed by the user in a noisy place: checked exactly like speech. */
    fun typed(text: String) {
        if (text.isNotBlank()) {
            speechStartedAt = SystemClock.elapsedRealtime()
            onHeard(text.trim(), final = true)
        }
    }

    private fun onHeard(text: String, final: Boolean) {
        _captions.update { if (final) Captions((it.done + text).takeLast(2), "") else it.copy(now = text) }
        val now = SystemClock.elapsedRealtime()
        tracker.hear(text, final).forEach { foundAt[it] = now }
        heard.value = tracker.heard
    }

    fun removePromise(id: Long) {
        tracker.remove(id)
        heard.value = tracker.heard
        _confirmations.update { it - id }
    }

    /** On the Receipt screen the salesperson taps "I confirm" (true) or "I don't confirm" (false). */
    private val _confirmations = MutableStateFlow<Map<Long, Boolean>>(emptyMap())
    val confirmations: StateFlow<Map<Long, Boolean>> = _confirmations.asStateFlow()

    fun confirm(id: Long, yes: Boolean) = _confirmations.update { it + (id to yes) }

    /** Writes the Vaada Receipt PDF into the app's private receipts folder. Null if writing failed. */
    suspend fun writeReceipt(): File? {
        val facts = (_doc.value as? DocState.Ready)?.facts
        val items = promises.value.map { ReceiptItem(it.result, _confirmations.value[it.id]) }
        val madeOn = LocalDateTime.now().format(DateTimeFormatter.ofPattern("d MMM yyyy 'at' h:mm a", Locale.ENGLISH))
        return withContext(Dispatchers.IO) {
            runCatching { ReceiptPdf.write(getApplication(), ReceiptContent.build(madeOn, facts, items)) }
                .onFailure { Log.w(TAG, "Receipt failed: ${it.javaClass.simpleName}") }
                .getOrNull()
        }
    }

    /** Called when a CONTRADICTED stamp lands: two strong pulses, once per promise (spec section 8). */
    fun contradictedStampLanded(id: Long) {
        if (!vibrated.add(id)) return
        vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 220, 140, 220), intArrayOf(0, 255, 0, 255), -1))
        val now = SystemClock.elapsedRealtime()
        // Timing only, for the "under 5 seconds" target. Never the words.
        Log.i(TAG, "Vibration: ${now - (foundAt[id] ?: now)} ms after the promise was found, ${now - speechStartedAt} ms after speech began")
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

    /** "Delete everything": forget the paper, its facts, every heard promise and the captions. */
    fun deleteEverything() {
        job?.cancel()
        speech.stop()
        _doc.value = DocState.Empty
        tracker.clear()
        heard.value = tracker.heard
        _captions.value = Captions()
        foundAt.clear()
        vibrated.clear()
        _confirmations.value = emptyMap()
        ReceiptPdf.receiptsDir(getApplication()).deleteRecursively()
    }

    override fun onCleared() {
        speech.stop()
        if (readerLazy.isInitialized()) reader.close()
    }

    private companion object {
        const val TAG = "VaadaCheck"
    }
}
