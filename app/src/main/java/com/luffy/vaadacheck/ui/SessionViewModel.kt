package com.luffy.vaadacheck.ui

import android.content.Context
import com.luffy.vaadacheck.core.Language
import com.luffy.vaadacheck.core.Lang
import android.content.ComponentCallbacks2
import android.content.res.Configuration
import android.os.Debug
import com.luffy.vaadacheck.Perf
import com.luffy.vaadacheck.ai.AiTasks
import com.luffy.vaadacheck.ai.GemmaDownload
import com.luffy.vaadacheck.ai.GemmaEngine
import com.luffy.vaadacheck.ai.GemmaPromiseFinder
import com.luffy.vaadacheck.ai.GemmaState
import com.luffy.vaadacheck.ai.OnlineAi
import com.luffy.vaadacheck.ai.SuggestedQuestion
import com.luffy.vaadacheck.core.AiSource
import com.luffy.vaadacheck.core.keyQuestions
import com.luffy.vaadacheck.core.tr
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
import com.luffy.vaadacheck.receipt.ReceiptQuestion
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
    /** A PDF that needs a password: many insurers send such files. */
    data object Locked : DocState
    data object ScannerUnavailable : DocState
}

/** The last finished sentences and the one being heard now. Words only: never saved or logged. */
data class Captions(val done: List<String> = emptyList(), val now: String = "")

/**
 * A question from the customer, or asked aloud by the app ([byApp]), answered from the paper.
 * [afterPromise] is the newest promise at that moment, so cards stay in the order things were said.
 * [reply]: what the salesperson said after the app asked. [aiLine]: the paper line AI found when the fixed
 * rules found none. [searching]: AI is still looking.
 */
data class AnsweredQuestion(
    val id: Long,
    val afterPromise: Long,
    val question: String,
    val answer: PaperAnswer,
    val byApp: Boolean = false,
    val reply: String? = null,
    val aiLine: DocLine? = null,
    val searching: Boolean = false,
)

/**
 * An important question before signing: from the fixed list, or suggested by online AI from a line of the paper
 * ([suggested]). [words] is in the user's language, [asked] once anybody asked it.
 */
data class ImportantQuestion(val words: String, val answer: PaperAnswer, val asked: Boolean, val suggested: Boolean)

data class CheckedPromise(val id: Long, val result: CheckResult, val byAi: AiSource? = null)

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

    /** Remembered between openings: the app's few settings, the only thing it keeps. First time: the phone's language if it is one of the five. */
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
        list.map { it.copy(answer = answerTo(it, doc)) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Questions online AI suggested for this paper. Each points at a real line of it. */
    private val suggested = MutableStateFlow<List<SuggestedQuestion>>(emptyList())

    /** Topics of the fixed questions, and the words of the suggested ones, that were already asked. */
    private val askedAlready = MutableStateFlow<Set<Any>>(emptySet())

    val important: StateFlow<List<ImportantQuestion>> = combine(_doc, suggested, askedAlready, language) { doc, extra, done, _ ->
        val ready = doc as? DocState.Ready
        keyQuestions(ready?.facts?.type).map { q ->
            ImportantQuestion(tr(q.text), QuestionAnswerer.answer(q.text, ready?.facts, ready?.lines.orEmpty()), q.topic in done, suggested = false)
        } + extra.map { ImportantQuestion(it.text, PaperAnswer(QuestionAnswerer.PAPER_SAYS, it.line), it.text in done, suggested = true) }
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
        lastSoundAt = SystemClock.elapsedRealtime()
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

    /**
     * AI helps in two ways (spec section 19): the online AI while there is internet and the user said yes, else
     * Gemma on this phone if its file is there. Without both, the fixed rules do everything.
     */
    private val onlineAi = OnlineAi(app)
    val onlineAiConfigured get() = onlineAi.configured
    private val _onlineChoice = MutableStateFlow(if (choices.contains(ONLINE_AI)) choices.getBoolean(ONLINE_AI, false) else null)
    /** The user's answer about online AI. Null: not asked yet. */
    val onlineChoice: StateFlow<Boolean?> = _onlineChoice.asStateFlow()

    /** True while words really go to the online AI. The badge on Listen shows it. */
    val aiOnline: StateFlow<Boolean> = combine(onlineAi.connected, _onlineChoice) { up, choice -> up && choice == true && onlineAi.configured }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** Ask once, the first time it matters: there is internet and the user has not answered yet. */
    fun mustAskAboutOnlineAi() = onlineAi.configured && onlineAi.connected.value && _onlineChoice.value == null

    fun setOnlineAi(on: Boolean) {
        _onlineChoice.value = on
        choices.edit().putBoolean(ONLINE_AI, on).apply()
    }

    /** Gemma is loaded only while Listen is open and the online AI is not in use: it needs over 1 GB of memory. */
    val gemma = GemmaEngine(app)
    val gemmaDownload = GemmaDownload(app)
    private val _gemmaOn = MutableStateFlow(true)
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
        // Internet came or went: the other AI takes over.
        viewModelScope.launch {
            aiOnline.collect { online ->
                if (online) suggestQuestions()
                loadOrReleaseGemma()
            }
        }
    }

    private fun loadOrReleaseGemma() = viewModelScope.launch {
        if (_gemmaOn.value && listenOpen && !aiOnline.value) gemma.load() else gemma.release()
    }

    fun setGemma(on: Boolean) {
        _gemmaOn.value = on
        loadOrReleaseGemma()
    }

    /** One question to whichever AI is in use. [user] gives each AI its own text: Gemma can only read a little. [spoken]: what a person said or typed. */
    private suspend fun askAi(instruction: String, user: (AiSource) -> String, spoken: String, timeoutMs: Long = GemmaEngine.TIMEOUT_MS): Pair<String, AiSource>? {
        if (aiOnline.value && AiTasks.mayGoOnline(spoken)) {
            val start = SystemClock.elapsedRealtime()
            val reply = onlineAi.ask(instruction, user(AiSource.ONLINE))
            Perf.update {
                it.copy(
                    onlineReplies = it.onlineReplies + if (reply != null) 1 else 0,
                    onlineFailed = it.onlineFailed + if (reply == null) 1 else 0,
                    onlineLastMs = SystemClock.elapsedRealtime() - start,
                )
            }
            if (reply != null) return reply to AiSource.ONLINE
        }
        if (gemma.state.value !is GemmaState.Ready) return null
        return gemma.ask(instruction, user(AiSource.PHONE), timeoutMs)?.let { it to AiSource.PHONE }
    }

    /** Online AI reads the whole paper once and suggests questions about lines a customer could miss. */
    private fun suggestQuestions() {
        val ready = _doc.value as? DocState.Ready ?: return
        if (!aiOnline.value || suggested.value.isNotEmpty()) return
        val askedIn = session
        viewModelScope.launch {
            val instruction = AiTasks.suggestQuestions(language.value.englishName, keyQuestions(ready.facts.type).map { it.text })
            val reply = onlineAi.ask(instruction, "Paper:\n" + AiTasks.paperText(ready.lines, ONLINE_PAPER_CHARS)) ?: return@launch
            if (askedIn == session && _doc.value === ready) suggested.value = AiTasks.readQuestions(reply, ready.lines)
        }
    }

    /** The Listen screen tells us when it opens and closes: Gemma lives only while it is open. */
    fun listenScreen(open: Boolean) {
        listenOpen = open
        memoryJob?.cancel()
        autoAskJob?.cancel()
        waitingFor = null
        if (open) {
            memoryJob = viewModelScope.launch { watchMemory() }
            autoAskJob = viewModelScope.launch {
                while (true) {
                    delay(1_000)
                    if (quietLongEnough()) askNextImportant()
                }
            }
        }
        loadOrReleaseGemma()
    }

    // ---- The app asks what the customer forgot (spec section 19)

    private val _autoAsk = MutableStateFlow(choices.getBoolean(AUTO_ASK, true))
    val autoAsk: StateFlow<Boolean> = _autoAsk.asStateFlow()
    private var autoAskJob: Job? = null
    private var lastSoundAt = 0L
    /** The question the app asked last, while the next words are its answer. */
    private var waitingFor: Long? = null

    /** The user is typing: the app must not start talking. */
    var typing = false
        set(value) {
            field = value
            lastSoundAt = SystemClock.elapsedRealtime()
        }

    fun setAutoAsk(on: Boolean) {
        _autoAsk.value = on
        choices.edit().putBoolean(AUTO_ASK, on).apply()
    }

    /**
     * Only in a real pause of a real conversation. After a question nobody answered, the app waits until
     * someone speaks again, so it never reads its whole list to an empty room.
     */
    private fun quietLongEnough(): Boolean {
        val conversation = _captions.value.done.isNotEmpty()
        val unanswered = waitingFor?.let { id -> asked.value.firstOrNull { it.id == id }?.reply == null } ?: false
        return _autoAsk.value && conversation && !unanswered && !typing && !_speaking.value && !_asking.value &&
            hearState.value is HearState.Listening && _captions.value.now.isEmpty() &&
            SystemClock.elapsedRealtime() - lastSoundAt >= QUIET_MS
    }

    /** Asks the next important question aloud. False: nothing left to ask, or this phone has no voice for the language. */
    fun askNextImportant(): Boolean {
        val next = important.value.firstOrNull { !it.asked } ?: return false
        if (!speaker.say(tr("One question from VaadaCheck: {0}", next.words))) return false
        _asking.value = false
        markAsked(next.words)
        waitingFor = addQuestion(next.words, byApp = true, line = next.answer.line.takeIf { next.suggested })
        return true
    }

    /** [words]: a question just asked by the customer or the app, or a sentence that may hold one. */
    private fun markAsked(words: String, topic: Any? = QuestionAnswerer.topicOf(words)) {
        askedAlready.update { done -> done + listOfNotNull(topic, words.takeIf { w -> suggested.value.any { it.text == w } }) }
    }

    private fun addQuestion(question: String, byApp: Boolean, line: DocLine? = null): Long {
        val id = (asked.value.firstOrNull()?.id ?: 0) + 1
        val new = AnsweredQuestion(id, tracker.heard.firstOrNull()?.id ?: 0, question, PaperAnswer("", null), byApp, aiLine = line)
        asked.update { listOf(new.copy(answer = answerTo(new, _doc.value))) + it }
        return id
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
        waitingFor = null
        lastSoundAt = SystemClock.elapsedRealtime()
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
        waitingFor = null
        markAsked(q)
        val id = addQuestion(q, byApp = false)
        val answer = asked.value.first { it.id == id }.answer
        val lines = (_doc.value as? DocState.Ready)?.lines
        if (answer.line != null || lines == null || (!aiOnline.value && gemma.state.value !is GemmaState.Ready)) {
            speaker.say(answer.spoken())
            return
        }
        // The fixed rules found nothing: AI may point at a line, and the line must really be on the paper.
        change(id) { it.copy(searching = true) }
        viewModelScope.launch {
            val near = QuestionAnswerer.nearbyLines(q, lines, max = 12)
            val reply = askAi(
                AiTasks.FIND_LINE,
                { ai ->
                    val paper = if (ai == AiSource.ONLINE) AiTasks.paperText(lines, ONLINE_PAPER_CHARS, near) else AiTasks.paperText(near, PHONE_PAPER_CHARS)
                    AiTasks.question(q, paper)
                },
                spoken = q,
                timeoutMs = 20_000,
            )
            change(id) { it.copy(searching = false, aiLine = reply?.let { (words, _) -> AiTasks.readLine(words, lines) }) }
            asked.value.firstOrNull { it.id == id }?.let { speaker.say(answerTo(it, _doc.value).spoken()) }
        }
    }

    private fun change(id: Long, how: (AnsweredQuestion) -> AnsweredQuestion) =
        asked.update { list -> list.map { if (it.id == id) how(it) else it } }

    fun removeQuestion(id: Long) {
        if (waitingFor == id) waitingFor = null
        asked.update { list -> list.filterNot { it.id == id } }
    }

    /** The fixed rules first. A line AI found counts only while the same paper is open. */
    private fun answerTo(question: AnsweredQuestion, doc: DocState): PaperAnswer {
        val ready = doc as? DocState.Ready
        val byRules = QuestionAnswerer.answer(question.question, ready?.facts, ready?.lines.orEmpty())
        val ai = question.aiLine?.takeIf { it in ready?.lines.orEmpty() }
        return if (byRules.line == null && ai != null) PaperAnswer(QuestionAnswerer.PAPER_SAYS, ai) else byRules
    }

    private fun onHeard(text: String, final: Boolean) {
        lastSoundAt = SystemClock.elapsedRealtime()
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
        if (!final) return
        lastSoundAt = now
        waitingFor?.let { id -> change(id) { it.copy(reply = listOfNotNull(it.reply, text).joinToString(" ").take(MAX_REPLY)) } }
        // The customer may ask without touching the button: then the app must not ask the same again.
        QuestionAnswerer.topicAsked(text)?.let { markAsked(text, it) }
        // AI only looks at finished sentences where the fixed patterns found nothing.
        if (PromiseFinder.find(text).isEmpty() && text.trim().split(Regex("\\s+")).size >= 3) findWithAi(text)
    }

    /** Goes up on "Delete everything", so an AI answer that arrives after the wipe is dropped. */
    private var session = 0

    private fun findWithAi(sentence: String) = viewModelScope.launch {
        val askedIn = session
        val said = speechStartedAt
        val start = SystemClock.elapsedRealtime()
        val (reply, source) = askAi(GemmaPromiseFinder.INSTRUCTION, { ai ->
            if (ai == AiSource.ONLINE) AiTasks.PROMISE_TYPES + "\nSentence: " + AiTasks.hidePersonal(sentence) else "Sentence: $sentence"
        }, spoken = sentence) ?: (null to null)
        if (askedIn != session) return@launch
        val ms = SystemClock.elapsedRealtime() - start
        val verdict = reply?.let { GemmaPromiseFinder.read(GemmaPromiseFinder.firstObject(it) ?: it, sentence) }
        if (source != AiSource.ONLINE && gemma.state.value is GemmaState.Ready) {
            Perf.update {
                it.copy(
                    gemmaChecks = it.gemmaChecks + 1,
                    gemmaLastMs = ms,
                    gemmaFound = it.gemmaFound + if (verdict is GemmaPromiseFinder.Verdict.Found) 1 else 0,
                    gemmaRejected = it.gemmaRejected + if (verdict == GemmaPromiseFinder.Verdict.Rejected) 1 else 0,
                    gemmaSkipped = it.gemmaSkipped + if (verdict == null) 1 else 0,
                )
            }
        }
        // Only the outcome and timing, never the sentence or the reply.
        Log.i(TAG, "AI check ($source): ${verdict?.javaClass?.simpleName ?: "no reply"} in $ms ms")
        if (verdict is GemmaPromiseFinder.Verdict.Found && source != null) {
            tracker.addFromAi(verdict.promise, source)?.let {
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
        val talk = questions.value.reversed().map { ReceiptQuestion(it.question, it.answer, it.byApp, it.reply, aiFoundLine = it.aiLine != null && it.answer.line == it.aiLine && !it.byApp) }
        val notAsked = important.value.filterNot { it.asked }.map { it.words }
        val madeOn = LocalDateTime.now().format(DateTimeFormatter.ofPattern(if (language.value == Lang.EN) "d MMM yyyy 'at' h:mm a" else "dd-MM-yyyy, HH:mm", Locale.ENGLISH))
        return withContext(Dispatchers.IO) {
            runCatching { ReceiptPdf.write(getApplication(), ReceiptContent.build(madeOn, facts, items, talk, notAsked)) }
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

    /** The user's own PDF, every page of it. The copy is deleted as soon as the words are read. */
    fun readPdf(uri: Uri) {
        val ctx = getApplication<Application>()
        read(total = 0) { onPage ->
            // A copy, because PdfRenderer must jump around in the file and cloud apps only give a stream.
            val file = File(ctx.cacheDir, "your-paper.pdf")
            try {
                withContext(Dispatchers.IO) {
                    requireNotNull(ctx.contentResolver.openInputStream(uri)).use { input -> file.outputStream().use { input.copyTo(it) } }
                }
                forEachPdfPage(file) { i, count, bitmap ->
                    _doc.value = DocState.Reading(i + 1, count)
                    onPage(i) { reader.readPage(InputImage.fromBitmap(bitmap, 0), i + 1) }
                }
            } finally {
                file.delete()
            }
        }
    }

    private fun read(total: Int, pages: suspend (onPage: suspend (Int, suspend () -> List<DocLine>) -> List<DocLine>) -> List<List<DocLine>>) {
        job?.cancel()
        suggested.value = emptyList()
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
            } catch (e: SecurityException) {
                DocState.Locked // PdfRenderer's answer to a PDF with a password
            } catch (e: Exception) {
                // Only the kind of error: never the words or numbers on the paper.
                Log.w(TAG, "Reading failed: ${e.javaClass.simpleName}")
                DocState.CantRead
            }
            Log.i(TAG, "Read ${times.size} pages, ms per page: $times")
            if (times.isNotEmpty()) Perf.update { it.copy(pageReadMs = times.toList()) }
            suggestQuestions()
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
        suggested.value = emptyList()
        askedAlready.value = emptySet()
        waitingFor = null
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
        onlineAi.close()
        if (readerLazy.isInitialized()) reader.close()
    }

    private companion object {
        const val TAG = "VaadaCheck"
        const val LANGUAGE = "language"
        const val ONLINE_AI = "online-ai"
        const val AUTO_ASK = "auto-ask"
        /** A pause this long means nobody is about to speak. */
        const val QUIET_MS = 12_000L
        const val MAX_REPLY = 400
        // The free plan allows 8,000 tokens a minute; Gemma reads slowly on a phone.
        const val ONLINE_PAPER_CHARS = 12_000
        const val PHONE_PAPER_CHARS = 900
    }
}
