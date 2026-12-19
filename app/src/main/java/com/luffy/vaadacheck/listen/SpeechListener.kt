package com.luffy.vaadacheck.listen

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.ModelDownloadListener
import android.speech.RecognitionListener
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.annotation.RequiresApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class SpeechMode { ON_DEVICE, ONLINE }

enum class HearProblem { NO_MIC_PERMISSION, MIC_NOT_WORKING, NO_INTERNET, NO_SPEECH_SERVICE }

sealed interface HearState {
    data object Off : HearState
    data object Starting : HearState
    data class Listening(val mode: SpeechMode) : HearState
    /** On-device speech exists, but the pack for this language is not on the phone yet. */
    data object NeedsDownload : HearState
    data object Downloading : HearState
    /** No on-device speech for this language: the user must agree before sound goes to the online service. */
    data object AskOnline : HearState
    data class Failed(val problem: HearProblem) : HearState
}

/**
 * Android's SpeechRecognizer, on-device first (spec section 9). It stops after each silence,
 * so it is started again until [stop]. All calls must be on the main thread (SpeechRecognizer rule).
 * No audio is saved: only the recognised words are passed on, and never logged.
 */
class SpeechListener(
    private val context: Context,
    private val onText: (text: String, final: Boolean) -> Unit,
    private val onSpeechStart: () -> Unit,
) {
    private val _state = MutableStateFlow<HearState>(HearState.Off)
    val state: StateFlow<HearState> = _state.asStateFlow()

    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var mode = SpeechMode.ON_DEVICE
    private var wanted = false
    private var held = false
    private var failsInRow = 0

    /** The main language to listen for, like "hi-IN". Hindi and English words are always allowed too. Set it while stopped. */
    var language = HINDI

    fun start() {
        if (wanted && _state.value is HearState.Listening) return
        wanted = true
        failsInRow = 0
        if (!SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
            _state.value = HearState.AskOnline
            return
        }
        _state.value = HearState.Starting
        if (Build.VERSION.SDK_INT >= 33) checkLanguage() else open(SpeechMode.ON_DEVICE)
    }

    /** The user agreed to send sound to the online service. */
    fun useOnline() {
        wanted = true
        failsInRow = 0
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            open(SpeechMode.ONLINE)
        } else {
            _state.value = HearState.Failed(HearProblem.NO_SPEECH_SERVICE)
        }
    }

    @RequiresApi(33)
    fun downloadLanguage() {
        val r = recognizerFor(SpeechMode.ON_DEVICE) ?: return
        _state.value = HearState.Downloading
        if (Build.VERSION.SDK_INT >= 34) {
            // After any answer, check support again instead of trusting the download callback (spec section 9).
            r.triggerModelDownload(intent(SpeechMode.ON_DEVICE), context.mainExecutor, object : ModelDownloadListener {
                override fun onProgress(completedPercent: Int) {}
                override fun onSuccess() = checkLanguage()
                override fun onScheduled() {}
                override fun onError(error: Int) = checkLanguage()
            })
        } else {
            r.triggerModelDownload(intent(SpeechMode.ON_DEVICE))
        }
    }

    @RequiresApi(33)
    fun checkLanguage() {
        val r = recognizerFor(SpeechMode.ON_DEVICE) ?: return
        r.checkRecognitionSupport(intent(SpeechMode.ON_DEVICE), context.mainExecutor, object : RecognitionSupportCallback {
            override fun onSupportResult(support: RecognitionSupport) {
                if (!wanted) return
                // Language codes only, to explain what the phone can do. Never any words.
                Log.i(TAG, "On-device speech: installed=${support.installedOnDeviceLanguages} pending=${support.pendingOnDeviceLanguages} " +
                    "supported=${support.supportedOnDeviceLanguages.filter { it.startsWith("hi") || it.startsWith("en") }}")
                _state.value = when {
                    support.installedOnDeviceLanguages.hasOurs() -> return open(SpeechMode.ON_DEVICE)
                    support.pendingOnDeviceLanguages.hasOurs() -> HearState.Downloading
                    support.supportedOnDeviceLanguages.hasOurs() -> HearState.NeedsDownload
                    else -> HearState.AskOnline
                }
            }

            // The service could not answer: just try, and react to its error.
            override fun onError(error: Int) {
                if (wanted) open(SpeechMode.ON_DEVICE)
            }
        })
    }

    /** Stops the microphone at once. */
    fun stop() {
        wanted = false
        held = false
        main.removeCallbacksAndMessages(null)
        recognizer?.destroy()
        recognizer = null
        _state.value = HearState.Off
    }

    /**
     * Pauses the microphone while the app itself speaks, so it never captions its own voice.
     * The state stays Listening: the badge does not change. Call on the main thread.
     */
    fun hold(on: Boolean) {
        if (held == on) return
        held = on
        if (on) {
            main.removeCallbacksAndMessages(null)
            recognizer?.cancel()
        } else if (wanted && _state.value is HearState.Listening) {
            again(150)
        }
    }

    /** Cuts the sentence being heard, so the next words start a new one. */
    fun newSentence() {
        if (held) return
        hold(true)
        hold(false)
    }

    private fun List<String>.hasOurs() = any { it.equals(language, ignoreCase = true) }

    private fun intent(m: SpeechMode) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, m == SpeechMode.ON_DEVICE)
        if (Build.VERSION.SDK_INT >= 34) {
            // High precision: the balanced mode makes more Hinglish mistakes (spec section 9).
            putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_SWITCH, RecognizerIntent.LANGUAGE_SWITCH_HIGH_PRECISION)
            putStringArrayListExtra(RecognizerIntent.EXTRA_LANGUAGE_SWITCH_ALLOWED_LANGUAGES, ArrayList(listOf(language, HINDI, ENGLISH).distinct()))
        }
    }

    private fun recognizerFor(m: SpeechMode): SpeechRecognizer? {
        recognizer?.let { if (mode == m) return it }
        recognizer?.destroy()
        recognizer = null
        val r = try {
            if (m == SpeechMode.ON_DEVICE) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
                SpeechRecognizer.createSpeechRecognizer(context)
            }
        } catch (e: UnsupportedOperationException) {
            // Some Android 12 phones say on-device speech exists, then refuse it.
            _state.value = HearState.AskOnline
            return null
        }
        r.setRecognitionListener(listener)
        mode = m
        recognizer = r
        return r
    }

    private fun open(m: SpeechMode) {
        if (!wanted || held) return
        val r = recognizerFor(m) ?: return
        _state.value = HearState.Listening(m)
        r.startListening(intent(m))
    }

    private fun again(delayMs: Long = 50) {
        main.postDelayed({ open(mode) }, delayMs)
    }

    private fun fail(problem: HearProblem) {
        stop()
        _state.value = HearState.Failed(problem)
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() = onSpeechStart()
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onEvent(eventType: Int, params: Bundle?) {}

        override fun onPartialResults(partialResults: Bundle?) {
            partialResults.bestText()?.let { if (wanted && !held) onText(it, false) }
        }

        override fun onResults(results: Bundle?) {
            if (!wanted || held) return
            failsInRow = 0
            results.bestText()?.let { onText(it, true) }
            again()
        }

        override fun onError(error: Int) {
            if (!wanted || held) return
            Log.i(TAG, "Speech error code $error in mode $mode")
            when (error) {
                // Silence or nothing understood: normal in a conversation.
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> again()
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> fail(HearProblem.NO_MIC_PERMISSION)
                SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                    if (mode == SpeechMode.ON_DEVICE && Build.VERSION.SDK_INT >= 33) {
                        _state.value = HearState.NeedsDownload
                    } else {
                        recognizer?.destroy()
                        recognizer = null
                        _state.value = HearState.AskOnline
                    }
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER ->
                    if (mode == SpeechMode.ONLINE) fail(HearProblem.NO_INTERNET) else retry()
                else -> retry()
            }
        }
    }

    /** Busy, client or disconnected errors: start a fresh recognizer, slower each time, then give up. */
    private fun retry() {
        failsInRow++
        if (failsInRow > 5) return fail(HearProblem.MIC_NOT_WORKING)
        recognizer?.destroy()
        recognizer = null
        again(300L * failsInRow)
    }

    private fun Bundle?.bestText(): String? =
        this?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() }

    companion object {
        private const val TAG = "VaadaCheck"
        const val HINDI = "hi-IN"
        private const val ENGLISH = "en-IN"
    }
}
