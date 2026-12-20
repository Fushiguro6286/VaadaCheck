package com.luffy.vaadacheck.listen

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.luffy.vaadacheck.core.Lang
import com.luffy.vaadacheck.core.Language
import java.util.Locale

/** Picks the voice for [lang]. False when it is not on the phone: Android says "available" even for a voice still to be downloaded. */
fun TextToSpeech.speakIn(lang: Lang): Boolean {
    if (lang == Lang.EN) return setLanguage(Locale.forLanguageTag(lang.tag)) >= 0 || setLanguage(Locale.ENGLISH) >= 0
    if (setLanguage(Locale.forLanguageTag(lang.tag)) < 0) return false
    val v = voice ?: return false
    return !v.isNetworkConnectionRequired && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in v.features.orEmpty()
}

/** Android's own screen for downloading voices. */
fun Context.openVoiceDownload() {
    runCatching { startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)) }
        .recoverCatching { startActivity(Intent("com.android.settings.TTS_SETTINGS")) }
        .onFailure { startActivity(Intent(Settings.ACTION_SETTINGS)) }
}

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
        ready = status == TextToSpeech.SUCCESS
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

    /** Main thread only. False and silent if the phone has no voice for the chosen language: the words are on the screen. */
    fun say(text: String): Boolean {
        if (!ready || !tts.speakIn(Language.current)) return false
        if (pending == 0) onSpeaking(true)
        pending++
        if (tts.speak(text, TextToSpeech.QUEUE_ADD, null, "reply$pending") != TextToSpeech.SUCCESS) {
            if (--pending == 0) onSpeaking(false)
            return false
        }
        return true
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
