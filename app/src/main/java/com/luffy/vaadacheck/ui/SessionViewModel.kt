package com.luffy.vaadacheck.ui

import android.content.Context
import com.luffy.vaadacheck.core.Language
import com.luffy.vaadacheck.core.Lang
import android.content.ComponentCallbacks2
import android.content.res.Configuration
import android.os.Debug
import com.luffy.vaadacheck.Perf
import com.luffy.vaadacheck.ai.GemmaEngine
import com.luffy.vaadacheck.ai.GemmaPromiseFinder
import com.luffy.vaadacheck.ai.GemmaState
import com.luffy.vaadacheck.core.PromiseFinder
import kotlinx.coroutines.delay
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
import com.luffy.vaadacheck.core.PaperAnswer
import com.luffy.vaadacheck.core.PromiseChecker
import com.luffy.vaadacheck.core.QuestionAnswerer
import com.luffy.vaadacheck.listen.HearState
import com.luffy.vaadacheck.listen.PromiseTracker
import com.luffy.vaadacheck.listen.SpeechListener
import com.luffy.vaadacheck.listen.Speaker
import com.luffy.vaadacheck.core.spoken
import com.luffy.vaadacheck.core.spokenReply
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

/** Papers bundled in the app. They are read exactly like a camera scan: no answer is stored with them. */
enum class Sample(val asset: String, val paperName: String? = null) {
    LIFE("samples/sample-life.pdf"),
    BANK("samples/sample-bank.pdf"),

    // Real papers from the companies' own websites (docs/REAL_PAPERS.md). Their PDFs are not in git, so a
    // fresh clone builds without them. Names are as printed on the paper, so they are not translated.
    HDFC_LIFE("papers/ins-hdfc-guaranteed-savings.pdf", "HDFC Life Guaranteed Savings Plan"),
    DBS("papers/fd-dbs-form.pdf", "DBS Bank Resident Fixed Deposit Form"),
    LIC("papers/ins-lic-new-endowment.pdf", "LIC's New Endowment Plan"),
    IDFC("papers/fd-idfc-form.pdf", "IDFC FIRST Bank Fixed Deposit Form"),
    KOTAK("papers/ins-kotak-guaranteed-savings.pdf", "Kotak Guaranteed Savings Plan"),
    SBM("papers/fd-sbm-terms.pdf", "SBM Bank Fixed Deposit Terms"),
    INDIAFIRST("papers/ins-indiafirst-guaranteed-benefit.pdf", "IndiaFirst Life Guaranteed Benefit Plan"),
    UJJIVAN("papers/fd-ujjivan-terms.pdf", "Ujjivan Small Finance Bank Term Deposit Terms"),
}

sealed interface DocState {
    data object Empty : DocState
    data class Reading(val page: Int, val total: Int) : DocState
    data class Ready(val facts: DocumentFacts, val pages: Int, val lines: List<DocLine> = emptyList()) : DocState
    /** The pictures had no words we could read. */
    data object NoText : DocState
    data object CantRead : DocState
    data object ScannerUnavailable : DocState
}

/** The last finished sentences and the one being heard now. Words only: never saved or logged. */
data class Captions(val done: List<String> = emptyList(), val now: String = "")

/**
 * A question the customer asked aloud or typed, answered from the paper.
 * [afterPromise] is the newest promise at that moment, so cards stay in the order things were said.
 */
data class AnsweredQuestion(val id: Long, val afterPromise: Long, val question: String, val answer: PaperAnswer)

data class CheckedPromise(val id: Long, val result: CheckResult, val byAi: Boolean = false)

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

    /** Remembered between openings: the only thing the app keeps. First time: the phone's language if it is one of the five. */
    private val choices = app.getSharedPreferences("choices", Context.MODE_PRIVATE)
    private val language = MutableStateFlow(
        choices.getString(LANGUAGE, null)?.let { saved -> Lang.entries.firstOrNull { it.name == saved } }
            ?: Lang.entries.firstOrNull { it.tag.startsWith(Locale.getDefault().language + "-") }
            ?: Lang.EN,
    ).also { Language.current = it.value }

    /** Every heard promise checked against the current paper, newest first. Scanning later re-checks them. */
    val promises: StateFlow<List<CheckedPromise>> = combine(_doc, heard, language) { doc, list, _ ->
        val facts = (doc as? DocState.Ready)?.facts
        list.map { CheckedPromise(it.id, PromiseChecker.check(it.promise, facts), it.byAi) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val asked = MutableStateFlow<List<AnsweredQuestion>>(emptyList())

    /** The customer's questions, newest first. Scanning a paper later answers them again. */
    val questions: StateFlow<List<AnsweredQuestion>> = combine(_doc, asked, language) { doc, list, _ ->
        list.map { it.copy(answer = answerTo(it.question, doc)) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** True after "I'm asking": the next sentence is the customer's question, not a promise. */
    private val _asking = MutableStateFlow(false)
    val asking: StateFlow<Boolean> = _asking.asStateFlow()

    private val _captions = MutableStateFlow(Captions())
    val captions: StateFlow<Captions> = _captions.asStateFlow()

    private val speech = SpeechListener(app, ::onHeard) { speechStartedAt = SystemClock.elapsedRealtime() }
    val hearState: StateFlow<HearState> = speech.state

    /** What the microphone listens for: the chosen language, or Hindi when the user asked for that. */
    private val _speechTag = MutableStateFlow(language.value.speechTag)
    val speechTag: StateFlow<String> = _speechTag.asStateFlow()

    fun setLanguage(lang: Lang) {
        Language.current = lang
        language.value = lang
        choices.edit().putString(LANGUAGE, lang.name).apply()
        listenFor(lang.speechTag)
    }

    fun listenInHindi() {
        listenFor(SpeechListener.HINDI)
        speech.start()
    }

    private fun listenFor(tag: String) {
        _speechTag.value = tag
        speech.language = tag
    }

    /** Reads each contradiction aloud; the microphone pauses meanwhile so it never hears the app. */
    private val speaker = Speaker(app) {
        speech.hold(it)
        _speaking.value = it
    }
    private val _speaking = MutableStateFlow(false)
    val speaking: StateFlow<Boolean> = _speaking.asStateFlow()

    /** Stops the voice; the microphone listens again at once. */
    fun stopReading() = speaker.stop()

    private var speechStartedAt = 0L
    private val foundAt = mutableMapOf<Long, Long>()
    // When the sentence holding each promise began: later speech must not move it.
    private val saidAt = mutableMapOf<Long, Long>()
    private val vibrated = mutableSetOf<Long>()
    private val vibrator = app.getSystemService(VibratorManager::class.java).defaultVibrator

    /** Gemma: off by default, the app works fully without it. Loaded only while the switch is on and Listen is open. */
    val gemma = GemmaEngine(app)
    private val _gemmaOn = MutableStateFlow(false)
    val gemmaOn: StateFlow<Boolean> = _gemmaOn.asStateFlow()
    private var listenOpen = false
    private var memoryJob: Job? = null

    private val lowMemory = object : ComponentCallbacks2 {
        override fun onTrimMemory(level: Int) {
            // Includes the app going to the background. The fixed rules keep working without Gemma.
            if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) viewModelScope.launch { gemma.release() }
        }
        override fun onConfigurationChanged(newConfig: Configuration) = Unit
        @Deprecated("Required override") override fun onLowMemory() { viewModelScope.launch { gemma.release() } }
    }

    init {
        DocumentScanner.prepare(app)
        app.registerComponentCallbacks(lowMemory)
        speech.language = language.value.speechTag
    }

    fun setGemma(on: Boolean) {
        _gemmaOn.value = on
        viewModelScope.launch { if (on && listenOpen) gemma.load() else if (!on) gemma.release() }
    }

    /** The Listen screen tells us when it opens and closes: Gemma lives only while it is open. */
    fun listenScreen(open: Boolean) {
        listenOpen = open
        memoryJob?.cancel()
        if (open) {
            if (_gemmaOn.value) viewModelScope.launch { gemma.load() }
            memoryJob = viewModelScope.launch { watchMemory() }
        } else {
            viewModelScope.launch { gemma.release() }
        }
    }

    /** For the 10-minute test: memory every 30 seconds while Listen is open. */
    private suspend fun watchMemory() {
        val start = SystemClock.elapsedRealtime()
        val first = memoryMb()
        Perf.update { it.copy(memoryStartMb = first, memoryNowMb = first, memoryPeakMb = first, listenMinutes = 0.0) }
        while (true) {
            delay(30_000)
            val mb = memoryMb()
            Perf.update {
                it.copy(
                    memoryNowMb = mb,
                    memoryPeakMb = maxOf(mb, it.memoryPeakMb ?: mb),
                    listenMinutes = (SystemClock.elapsedRealtime() - start) / 60_000.0,
                )
            }
        }
    }

    private suspend fun memoryMb(): Int = withContext(Dispatchers.Default) {
        Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }.totalPss / 1024
    }

    fun startListening() = speech.start()
    fun stopListening() {
        _asking.value = false
        speaker.stop()
        speech.stop()
    }
    fun useOnlineSpeech() = speech.useOnline()
    @RequiresApi(33)
    fun downloadSpeech() = speech.downloadLanguage()

    @RequiresApi(33)
    fun checkSpeechAgain() = speech.checkLanguage()

    /** Typed by the user in a noisy place: checked exactly like speech. */
    fun typed(text: String) {
        if (text.isNotBlank()) {
            speechStartedAt = SystemClock.elapsedRealtime()
            onPromiseWords(text.trim(), final = true)
        }
    }

    /**
     * The two talk buttons. One tap on "I'm asking" is one question: after it the app checks the salesperson
     * again by itself, so a promise in the reply is never missed.
     */
    fun setAsking(on: Boolean) {
        if (_asking.value == on) return
        // What was being said so far belongs to the other person.
        val half = _captions.value.now
        if (half.isNotEmpty()) {
            _captions.update { Captions((it.done + half).takeLast(2), "") }
            if (on) tracker.hear(half, final = true)
        }
        _asking.value = on
        if (_speaking.value) speaker.stop() else speech.newSentence()
    }

    fun ask(question: String) {
        if (question.isBlank()) return
        val q = question.trim()
        val answer = answerTo(q, _doc.value)
        asked.update { listOf(AnsweredQuestion((it.firstOrNull()?.id ?: 0) + 1, tracker.heard.firstOrNull()?.id ?: 0, q, answer)) + it }
        speaker.say(answer.spoken())
    }

    fun removeQuestion(id: Long) = asked.update { list -> list.filterNot { it.id == id } }

    private fun answerTo(question: String, doc: DocState): PaperAnswer {
        val ready = doc as? DocState.Ready
        return QuestionAnswerer.answer(question, ready?.facts, ready?.lines.orEmpty())
    }

    private fun onHeard(text: String, final: Boolean) {
        if (!_asking.value) return onPromiseWords(text, final)
        _captions.update { if (final) Captions((it.done + text).takeLast(2), "") else it.copy(now = text) }
        if (final) {
            _asking.value = false
            ask(text)
        }
    }

    private fun onPromiseWords(text: String, final: Boolean) {
        _captions.update { if (final) Captions((it.done + text).takeLast(2), "") else it.copy(now = text) }
        val now = SystemClock.elapsedRealtime()
        tracker.hear(text, final).forEach {
            foundAt[it] = now
            saidAt[it] = speechStartedAt
        }
        heard.value = tracker.heard
        // Gemma only looks at finished sentences where the fixed patterns found nothing.
        if (final && _gemmaOn.value && PromiseFinder.find(text).isEmpty()) askGemma(text)
    }

    /** Goes up on "Delete everything", so a Gemma answer that arrives after the wipe is dropped. */
    private var session = 0

    private fun askGemma(sentence: String) = viewModelScope.launch {
        if (gemma.state.value !is GemmaState.Ready) return@launch
        val askedIn = session
        val said = speechStartedAt
        val start = SystemClock.elapsedRealtime()
        val reply = gemma.ask(sentence)
        if (askedIn != session) return@launch
        val ms = SystemClock.elapsedRealtime() - start
        val verdict = reply?.let { GemmaPromiseFinder.read(it, sentence) }
        Perf.update {
            it.copy(
                gemmaChecks = it.gemmaChecks + 1,
                gemmaLastMs = ms,
                gemmaFound = it.gemmaFound + if (verdict is GemmaPromiseFinder.Verdict.Found) 1 else 0,
                gemmaRejected = it.gemmaRejected + if (verdict == GemmaPromiseFinder.Verdict.Rejected) 1 else 0,
                gemmaSkipped = it.gemmaSkipped + if (verdict == null) 1 else 0,
            )
        }
        // Only the outcome and timing, never the sentence or the reply.
        Log.i(TAG, "Gemma check: ${verdict?.javaClass?.simpleName ?: "no reply"} in $ms ms")
        if (verdict is GemmaPromiseFinder.Verdict.Found) {
            tracker.addFromAi(verdict.promise)?.let {
                foundAt[it] = SystemClock.elapsedRealtime()
                saidAt[it] = said
            }
            heard.value = tracker.heard
        }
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
        val items = promises.value.map { ReceiptItem(it.result, _confirmations.value[it.id], it.byAi) }
        val madeOn = LocalDateTime.now().format(DateTimeFormatter.ofPattern(if (language.value == Lang.EN) "d MMM yyyy 'at' h:mm a" else "dd-MM-yyyy, HH:mm", Locale.ENGLISH))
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
        val said = saidAt[id] ?: now
        Log.i(TAG, "Vibration: ${now - (foundAt[id] ?: now)} ms after the promise was found, ${now - said} ms after its sentence began")
        Perf.update { it.copy(speechToVibrationMs = now - said) }
        promises.value.firstOrNull { it.id == id }?.let { speaker.say(it.result.spokenReply()) }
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
                    DocState.Ready(withContext(Dispatchers.Default) { DocumentAnalyzer.analyze(lines) }, perPage.size, lines)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Only the kind of error: never the words or numbers on the paper.
                Log.w(TAG, "Reading failed: ${e.javaClass.simpleName}")
                DocState.CantRead
            }
            Log.i(TAG, "Read ${times.size} pages, ms per page: $times")
            if (times.isNotEmpty()) Perf.update { it.copy(pageReadMs = times.toList()) }
        }
    }

    /** "Delete everything": forget the paper, its facts, every heard promise and the captions. */
    fun deleteEverything() {
        session++
        job?.cancel()
        speaker.stop()
        speech.stop()
        _doc.value = DocState.Empty
        tracker.clear()
        heard.value = tracker.heard
        asked.value = emptyList()
        _asking.value = false
        _captions.value = Captions()
        foundAt.clear()
        saidAt.clear()
        vibrated.clear()
        _confirmations.value = emptyMap()
        ReceiptPdf.receiptsDir(getApplication()).deleteRecursively()
    }

    override fun onCleared() {
        speaker.shutdown()
        speech.stop()
        getApplication<Application>().unregisterComponentCallbacks(lowMemory)
        gemma.shutdown()
        if (readerLazy.isInitialized()) reader.close()
    }

    private companion object {
        const val TAG = "VaadaCheck"
        const val LANGUAGE = "language"
    }
}
