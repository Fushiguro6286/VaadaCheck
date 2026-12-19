package com.luffy.vaadacheck.ui

import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.luffy.vaadacheck.core.DocumentFacts
import com.luffy.vaadacheck.core.QuestionAnswerer
import com.luffy.vaadacheck.ui.theme.RuleLine
import java.util.Locale

/** Spec section 8, screen 6. Answered by the same rules as the customer's own questions. */
private val QUESTIONS = listOf(
    "Is this an FD or insurance?",
    "For how many years must I pay?",
    "What do I get back if I stop after two years?",
)

@Composable
fun QuestionsScreen(facts: DocumentFacts?) {
    val context = LocalContext.current
    var ready by remember { mutableStateOf<Boolean?>(null) } // null: still starting
    var speaking by remember { mutableStateOf(false) }
    val tts = remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            val e = engine
            ready = status == TextToSpeech.SUCCESS && e != null &&
                (e.setLanguage(Locale.forLanguageTag("en-IN")) >= 0 || e.setLanguage(Locale.ENGLISH) >= 0)
        }.apply {
            setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) { speaking = true }
                override fun onDone(utteranceId: String?) { speaking = false }
                @Deprecated("Required override") override fun onError(utteranceId: String?) { speaking = false }
                override fun onStop(utteranceId: String?, interrupted: Boolean) { speaking = false }
            })
        }
        tts.value = engine
        onDispose {
            engine.stop()
            engine.shutdown()
        }
    }

    val qa = QUESTIONS.map { it to QuestionAnswerer.answer(it, facts) }
    FormPage(bottom = {
        when {
            speaking -> MainButton("Stop reading") { tts.value?.stop() }
            ready == false -> Text("Read aloud is not available on this phone.", style = MaterialTheme.typography.bodyLarge)
            // No button until the voice is ready, so a tap is never lost.
            ready == null -> Text("Getting Read aloud ready.", style = MaterialTheme.typography.bodyLarge)
            else -> MainButton("Read aloud") {
                // The question, then the answer in words. The quoted paper lines are on screen.
                val text = qa.mapIndexed { i, (q, a) ->
                    "Question ${i + 1}. $q ${a.words} ${a.line?.text?.takeIf { a.words == QuestionAnswerer.PAPER_SAYS } ?: ""}"
                }.joinToString(" ")
                tts.value?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "questions")
            }
        }
    }) {
        Text("Ask before you sign", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(16.dp))
        Text(
            "Ask the salesperson these questions. Under each one is what the paper says.",
            style = MaterialTheme.typography.bodyLarge,
        )
        qa.forEach { (question, answer) ->
            Spacer(Modifier.height(24.dp))
            Column(
                Modifier.fillMaxWidth().border(1.dp, RuleLine, FormShape).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(question, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
                Text(answer.words, style = MaterialTheme.typography.bodyLarge)
                answer.line?.let { PaperStrip(it) }
            }
        }
    }
}
