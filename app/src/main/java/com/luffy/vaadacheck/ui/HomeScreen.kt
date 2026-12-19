package com.luffy.vaadacheck.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.luffy.vaadacheck.R
import com.luffy.vaadacheck.ui.components.AppName
import com.luffy.vaadacheck.ui.components.Stamp
import com.luffy.vaadacheck.ui.components.formPaper
import com.luffy.vaadacheck.ui.theme.Paper
import com.luffy.vaadacheck.ui.theme.RuleLine
import com.luffy.vaadacheck.ui.theme.StampBlue
import com.luffy.vaadacheck.ui.theme.VaadaCheckTheme

val FormShape = RoundedCornerShape(8.dp)

@Composable
fun HomeScreen(onScan: () -> Unit, onListen: () -> Unit, onSample: () -> Unit, onDiagnostics: () -> Unit = {}) {
    Column(Modifier.fillMaxSize().background(Paper)) {
        // Top: the question. Scrolls on its own, so the buttons stay under the thumb at 200% text.
        BoxWithConstraints(
            Modifier
                .weight(1f)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        ) {
            // At least as tall as the space, so SpaceBetween puts the stamp in the middle of what is left.
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Spacer(Modifier.height(20.dp))
                    AppName()
                    HorizontalDivider(Modifier.padding(top = 10.dp), thickness = 1.dp, color = RuleLine)
                    Spacer(Modifier.height(36.dp))
                    Text(
                        "Is this really an FD?",
                        style = MaterialTheme.typography.displayLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "Before you sign, check that the paper says what the salesperson promised.",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                SaidAndWritten(Modifier.padding(top = 28.dp, bottom = 12.dp))
                // Out of the thumb panel on purpose: for the team and judges, not the main path.
                TextButton(onClick = onDiagnostics, modifier = Modifier.heightIn(min = 56.dp), shape = FormShape) {
                    Text(
                        "Diagnostics",
                        style = MaterialTheme.typography.bodyLarge.copy(textDecoration = TextDecoration.Underline),
                        color = StampBlue,
                    )
                }
            }
        }

        // Bottom: the form panel with the one main action, where a thumb reaches.
        BottomPanel {
            MainButton("Scan the paper", R.drawable.ic_scan, onScan)
            SecondButton("Listen to the promise", onListen, R.drawable.ic_mic)
            TextButton(
                onClick = onSample,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = FormShape,
            ) {
                Text(
                    "Try a sample",
                    style = MaterialTheme.typography.labelLarge.copy(textDecoration = TextDecoration.Underline),
                    color = StampBlue,
                )
            }
        }
    }
}

/** What the app is for, at a glance: what they say, what the paper says, and the stamp across both. An example, not a result. */
@Composable
private fun SaidAndWritten(modifier: Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SpeechBubble("It is just like an FD.", label = "They say")
        Column(Modifier.fillMaxWidth().formPaper()) {
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                Text("The paper says", style = MaterialTheme.typography.labelLarge, color = StampBlue)
                Text("“Life insurance policy”", style = MaterialTheme.typography.bodyLarge)
            }
            Stamp(
                "CHECK BEFORE\nYOU SIGN", StampBlue,
                modifier = Modifier.align(Alignment.End).padding(vertical = 6.dp),
                tilt = -5f, spokenLabel = "Check before you sign",
            )
        }
    }
}

@Preview(widthDp = 392, heightDp = 860)
@Composable
private fun HomePreview() = VaadaCheckTheme { HomeScreen({}, {}, {}) }

@Preview(widthDp = 392, heightDp = 860, fontScale = 2f)
@Composable
private fun HomePreviewLargeText() = VaadaCheckTheme { HomeScreen({}, {}, {}) }
