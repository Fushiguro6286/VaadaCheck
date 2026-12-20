package com.luffy.vaadacheck.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luffy.vaadacheck.ai.GemmaDownload
import com.luffy.vaadacheck.core.tr
import com.luffy.vaadacheck.ui.theme.FormBlue
import com.luffy.vaadacheck.ui.theme.StampBlue
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * The two AI helpers (spec section 19). Shown once before the first paper or talk when there is internet,
 * because words would leave the phone, and from Home at any time.
 */
@Composable
fun AiScreen(session: SessionViewModel, onDone: () -> Unit) {
    val choice by session.onlineChoice.collectAsStateWithLifecycle()
    val download = session.gemmaDownload
    var state by remember { mutableStateOf(download.state()) }
    // DownloadManager has no callback for progress: look again every second while this screen is open.
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            state = download.state()
        }
    }
    val size = String.format(Locale.US, "%.1f", GemmaDownload.SIZE / 1e9)

    FormPage(bottom = if (!session.onlineAiConfigured) null else {
        {
            MainButton(tr("Yes, use online AI")) { session.setOnlineAi(true); onDone() }
            SecondButton(tr("No, only this phone"), { session.setOnlineAi(false); onDone() })
        }
    }) {
        Text(tr("AI helper"), style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(16.dp))
        Text(tr("AI only helps to find promises and questions. Fixed rules always decide the stamp."), style = MaterialTheme.typography.bodyLarge)

        Spacer(Modifier.height(28.dp))
        Text(tr("With internet"), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(12.dp))
        Text(
            if (session.onlineAiConfigured) {
                tr("Online AI is faster and understands more. The words of the paper and of the conversation go to Groq, an AI company. Never the sound or the pictures. Phone, account and ID numbers are hidden first.")
            } else {
                tr("Online AI is not set up in this copy of the app.")
            },
            style = MaterialTheme.typography.bodyLarge,
        )
        choice?.let {
            Spacer(Modifier.height(12.dp))
            Text(if (it) tr("Online AI is on.") else tr("Online AI is off."), style = MaterialTheme.typography.titleLarge)
        }

        Spacer(Modifier.height(28.dp))
        Text(tr("Without internet"), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(12.dp))
        Text(
            tr("The app works without any AI. For extra help, download the offline AI once: {0} GB, so use Wi-Fi. The phone needs 6 GB of memory. Then nothing leaves the phone.", size),
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (val s = state) {
                is GemmaDownload.State.Running -> {
                    Text(tr("Downloading: {0}%", s.percent), style = MaterialTheme.typography.titleLarge)
                    LinearProgressIndicator(
                        progress = { s.percent / 100f },
                        modifier = Modifier.fillMaxWidth().height(10.dp), color = StampBlue, trackColor = FormBlue,
                    )
                    SecondButton(tr("Stop the download"), { download.remove(); state = download.state() })
                }
                GemmaDownload.State.Done -> {
                    Text(tr("The offline AI is on this phone."), style = MaterialTheme.typography.titleLarge)
                    if (download.canRemove) SecondButton(tr("Remove the offline AI"), { download.remove(); state = download.state() })
                }
                else -> {
                    if (s == GemmaDownload.State.Failed) {
                        Text(tr("The download failed. Check the internet and the free space, then try again."), style = MaterialTheme.typography.bodyLarge)
                    }
                    SecondButton(tr("Download the offline AI"), { download.start(); state = download.state() })
                }
            }
        }
    }
}
