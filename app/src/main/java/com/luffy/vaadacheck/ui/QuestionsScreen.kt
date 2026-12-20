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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.luffy.vaadacheck.core.Language
import com.luffy.vaadacheck.core.QuestionAnswerer
import com.luffy.vaadacheck.core.tr
import com.luffy.vaadacheck.listen.openVoiceDownload
import com.luffy.vaadacheck.listen.speakIn
import com.luffy.vaadacheck.ui.theme.RuleLine

/** Spec section 8, screen 6. Answered by the same rules as the customer's own questions. */
@Composable
fun QuestionsScreen(questions: List<ImportantQuestion>) {
    val context = LocalContext.current
    var ready by remember { mutableStateOf<Boolean?>(null) } // null: still starting
    var speaking by remember { mutableStateOf(false) }
    val tts = remember { mutableStateOf<TextToSpeech?>(null) }
    // Back from downloading the voice: look again.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { if (ready == false) ready = tts.value?.speakIn(Language.current) == true }
    DisposableEffect(Unit) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            val e = engine
            ready = status == TextToSpeech.SUCCESS && e != null &&
                e.speakIn(Language.current)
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

    FormPage(bottom = {
        when {
            speaking -> MainButton(tr("Stop reading")) { tts.value?.stop() }
            ready == false -> {
                Text(
                    tr("The {0} voice is not on this phone. Download it once while you have internet.", Language.current.ownName),
                    style = MaterialTheme.typography.bodyLarge,
                )
                MainButton(tr("Get the voice")) { context.openVoiceDownload() }
            }
            // No button until the voice is ready, so a tap is never lost.
            ready == null -> Text(tr("Getting Read aloud ready."), style = MaterialTheme.typography.bodyLarge)
            else -> MainButton(tr("Read aloud")) {
                // The question, then the answer in words. The quoted paper lines are on screen.
                val text = questions.mapIndexed { i, item ->
                    val (q, a) = item
                    tr("Question {0}. {1} {2}", i + 1, q, a.words) + " " + (a.line?.text?.takeIf { a.words == QuestionAnswerer.PAPER_SAYS } ?: "")
                }.joinToString(" ")
                tts.value?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "questions")
            }
        }
    }) {
        Text(tr("Ask before you sign"), style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(16.dp))
        Text(
            tr("Ask the salesperson these questions. Under each one is what the paper says."),
            style = MaterialTheme.typography.bodyLarge,
        )
        questions.forEach { item ->
            val (question, answer) = item
            Spacer(Modifier.height(24.dp))
            Column(
                Modifier.fillMaxWidth().border(1.dp, RuleLine, FormShape).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(question, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
                Text(answer.words, style = MaterialTheme.typography.bodyLarge)
                answer.line?.let { PaperStrip(it) }
                if (item.suggested) Text(tr("Online AI suggested this question because of this line."), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
