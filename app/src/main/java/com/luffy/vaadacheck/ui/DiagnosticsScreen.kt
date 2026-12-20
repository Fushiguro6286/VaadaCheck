package com.luffy.vaadacheck.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luffy.vaadacheck.Perf
import com.luffy.vaadacheck.PerfNumbers
import com.luffy.vaadacheck.ai.GemmaDownload
import com.luffy.vaadacheck.ai.GemmaState
import com.luffy.vaadacheck.ui.theme.Contradicted
import com.luffy.vaadacheck.ui.theme.Ink
import com.luffy.vaadacheck.ui.theme.NotFound
import com.luffy.vaadacheck.ui.theme.RuleLine
import com.luffy.vaadacheck.ui.theme.Written
import java.util.Locale

private enum class Result(val words: String) { MEETS("Meets the target"), MISSES("Misses the target"), NOT_YET("Not measured yet") }

private data class Row(val what: String, val measured: String, val target: String, val result: Result)

private fun seconds(ms: Long) = String.format(Locale.US, "%.1f s", ms / 1000.0)

private fun rows(n: PerfNumbers): List<Row> {
    fun judge(ms: Long?, limit: Long) = when {
        ms == null -> Result.NOT_YET
        ms < limit -> Result.MEETS
        else -> Result.MISSES
    }
    val slowestPage = n.pageReadMs.maxOrNull()
    val memory = when {
        n.memoryStartMb == null -> "Open Listen to measure."
        else -> "Listened ${String.format(Locale.US, "%.1f", n.listenMinutes)} min. Memory at start ${n.memoryStartMb} MB, " +
            "now ${n.memoryNowMb} MB, highest ${n.memoryPeakMb} MB."
    }
    val memoryResult = when {
        n.memoryStartMb == null || n.listenMinutes < 10 -> Result.NOT_YET
        // shortcut: "not growing" = now within 20% of the start; a real leak test needs a longer run and a heap dump.
        (n.memoryNowMb ?: 0) <= n.memoryStartMb * 1.2 -> Result.MEETS
        else -> Result.MISSES
    }
    return listOf(
        Row("Open the app", n.appOpenMs?.let(::seconds) ?: "Not measured: the app was already open.", "under 2 s", judge(n.appOpenMs, 2_000)),
        Row(
            "Read one page",
            slowestPage?.let { "Last paper: ${n.pageReadMs.size} pages, slowest ${seconds(it)}" } ?: "Scan a paper or try a sample.",
            "under 3 s",
            judge(slowestPage, 3_000),
        ),
        Row(
            "Spoken promise to vibration",
            n.speechToVibrationMs?.let { "Last time: ${seconds(it)}" } ?: "Say a promise that the paper contradicts.",
            "under 5 s",
            judge(n.speechToVibrationMs, 5_000),
        ),
        Row("10 minutes of listening", memory, "no crash, memory not growing", memoryResult),
    )
}

@Composable
fun DiagnosticsScreen(session: SessionViewModel) {
    val numbers by Perf.numbers.collectAsStateWithLifecycle()
    val gemmaOn by session.gemmaOn.collectAsStateWithLifecycle()
    val gemmaState by session.gemma.state.collectAsStateWithLifecycle()

    FormPage(bottom = null) {
        Text("Diagnostics", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(16.dp))
        Text(
            "Measured on this phone since the app opened. Only times and memory, never words or amounts. Nothing here is saved.",
            style = MaterialTheme.typography.bodyLarge,
        )
        rows(numbers).forEach { row ->
            Spacer(Modifier.height(20.dp))
            Column(
                Modifier.fillMaxWidth().border(1.dp, RuleLine, FormShape).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(row.what, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                Text(row.measured, style = MaterialTheme.typography.bodyLarge)
                Text("Target: ${row.target}", style = MaterialTheme.typography.bodyLarge)
                Text(
                    row.result.words,
                    style = MaterialTheme.typography.titleLarge,
                    color = when (row.result) {
                        Result.MEETS -> Written
                        Result.MISSES -> Contradicted
                        Result.NOT_YET -> NotFound
                    },
                )
            }
        }

        Spacer(Modifier.height(36.dp))
        Text("Offline AI (Gemma)", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(12.dp))
        Text(
            "Gemma runs on this phone, with no internet. It looks only at finished sentences and questions the fixed rules did not understand. " +
                "It can suggest; the same fixed rules still decide the stamp. The app works fully with it off.",
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(16.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .border(1.dp, RuleLine, FormShape)
                .toggleable(value = gemmaOn, role = Role.Switch, onValueChange = session::setGemma)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                if (gemmaOn) "Offline AI is on" else "Offline AI is off",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            Switch(checked = gemmaOn, onCheckedChange = null)
        }
        Spacer(Modifier.height(16.dp))
        val file = session.gemma.modelFile
        val status = when {
            !GemmaDownload.isWhole(file) -> "The Gemma file (${file.name}) is not on this phone yet. Download it in AI helper on the Home screen."
            gemmaState is GemmaState.Ready -> (gemmaState as GemmaState.Ready).let {
                "Loaded on the ${it.backend} in ${seconds(it.loadMs)}."
            }
            gemmaState == GemmaState.Loading -> "Loading Gemma."
            gemmaState == GemmaState.Failed -> "Gemma could not start on this phone. The app keeps working without it."
            gemmaOn -> "Gemma file found (${String.format(Locale.US, "%.1f", file.length() / 1e9)} GB). It loads when you open Listen without internet."
            else -> "Gemma file found (${String.format(Locale.US, "%.1f", file.length() / 1e9)} GB). Switch on to use it."
        }
        Text(status, style = MaterialTheme.typography.bodyLarge, color = Ink)
        if (numbers.gemmaChecks > 0) {
            Spacer(Modifier.height(12.dp))
            Text(
                "Sentences checked: ${numbers.gemmaChecks}. Promises found: ${numbers.gemmaFound}. " +
                    "Replies thrown away: ${numbers.gemmaRejected}. No reply in 8 s or failed: ${numbers.gemmaSkipped}. " +
                    "Last check: ${numbers.gemmaLastMs?.let(::seconds)}.",
                style = MaterialTheme.typography.bodyLarge,
            )
        }

        Spacer(Modifier.height(36.dp))
        Text("Online AI (Groq)", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(12.dp))
        val aiOnline by session.aiOnline.collectAsStateWithLifecycle()
        Text(
            when {
                !session.onlineAiConfigured -> "No key in this build, so online AI is off."
                aiOnline -> "In use now: there is internet and you said yes."
                else -> "Not in use now: no internet, or you said no."
            } + if (numbers.onlineReplies + numbers.onlineFailed > 0) {
                " Replies: ${numbers.onlineReplies}. No reply: ${numbers.onlineFailed}. Last one: ${numbers.onlineLastMs?.let(::seconds)}."
            } else {
                ""
            },
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}
