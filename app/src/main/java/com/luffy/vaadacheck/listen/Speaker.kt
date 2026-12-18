package com.luffy.vaadacheck.listen

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/**
 * Android text-to-speech for the spoken reply (spec section 19). Sentences are queued, so two
 * contradictions are read one after the other. [onSpeaking] is told on the main thread when
 * speaking starts and when the queue is empty, so the microphone can pause meanwhile.
 */
class Speaker(context: Context, private val onSpeaking: (Boolean) -> Unit) {
    private val main = Handler(Looper.getMainLooper())
    private var ready = false
    private var pending = 0

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        ready = status == TextToSpeech.SUCCESS &&
            (tts.setLanguage(Locale.forLanguageTag("en-IN")) >= 0 || tts.setLanguage(Locale.ENGLISH) >= 0)
    }.apply {
        setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) = finished()
            @Deprecated("Required override") override fun onError(utteranceId: String?) = finished()
            override fun onStop(utteranceId: String?, interrupted: Boolean) = finished()
        })
    }

    private fun finished() {
        main.post {
            if (pending > 0 && --pending == 0) onSpeaking(false)
        }
    }

    /** Main thread only. Does nothing if the phone has no voice. */
    fun say(text: String) {
        if (!ready) return
        if (pending == 0) onSpeaking(true)
        pending++
        if (tts.speak(text, TextToSpeech.QUEUE_ADD, null, "reply$pending") != TextToSpeech.SUCCESS) {
            if (--pending == 0) onSpeaking(false)
        }
    }

    fun stop() {
        tts.stop()
        if (pending > 0) onSpeaking(false)
        pending = 0
    }

    fun shutdown() {
        tts.stop()
        tts.shutdown()
    }
}
