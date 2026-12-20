package com.luffy.vaadacheck.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.luffy.vaadacheck.R
import com.luffy.vaadacheck.core.Language
import com.luffy.vaadacheck.core.tr
import com.luffy.vaadacheck.ui.components.AppName
import com.luffy.vaadacheck.ui.components.Stamp
import com.luffy.vaadacheck.ui.components.formPaper
import com.luffy.vaadacheck.ui.theme.Paper
import com.luffy.vaadacheck.ui.theme.RuleLine
import com.luffy.vaadacheck.ui.theme.StampBlue
import com.luffy.vaadacheck.ui.theme.VaadaCheckTheme

val FormShape = RoundedCornerShape(8.dp)

@Composable
fun HomeScreen(
    onScan: () -> Unit,
    onListen: () -> Unit,
    onSample: () -> Unit,
    onPdf: () -> Unit = {},
    onLanguage: () -> Unit = {},
    onAi: () -> Unit = {},
    onDiagnostics: () -> Unit = {},
) {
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
                    // With large text the language button moves to its own line.
                    FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppName()
                        LanguageButton(onLanguage)
                    }
                    HorizontalDivider(Modifier.padding(top = 10.dp), thickness = 1.dp, color = RuleLine)
                    Spacer(Modifier.height(36.dp))
                    Text(
                        tr("Is this really an FD?"),
                        style = MaterialTheme.typography.displayLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        tr("Before you sign, check that the paper says what the salesperson promised."),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                SaidAndWritten(Modifier.padding(top = 28.dp, bottom = 12.dp))
                // Out of the thumb panel on purpose: settings, and numbers for the team and judges.
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinkButton(tr("AI helper"), onAi)
                    LinkButton("Diagnostics", onDiagnostics)
                }
            }
        }

        // Bottom: the form panel with the one main action, where a thumb reaches.
        BottomPanel {
            MainButton(tr("Scan the paper"), R.drawable.ic_scan, onScan)
            SecondButton(tr("Listen to the promise"), onListen, R.drawable.ic_mic)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                LinkButton(tr("Open a PDF"), onPdf, Modifier.weight(1f))
                LinkButton(tr("Try a sample"), onSample, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun LinkButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick = onClick, modifier = modifier.heightIn(min = 56.dp), shape = FormShape) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge.copy(textDecoration = TextDecoration.Underline),
            color = StampBlue,
            textAlign = TextAlign.Center,
        )
    }
}

/** Two alphabets say "language" to someone who cannot read the words on the screen. The name is in its own script. */
@Composable
private fun LanguageButton(onClick: () -> Unit) {
    val label = tr("Choose your language")
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = label },
        shape = FormShape,
        border = BorderStroke(1.dp, StampBlue),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
    ) { Text("अ/A  ${Language.current.ownName}", style = MaterialTheme.typography.labelLarge, color = StampBlue) }
}

/** What the app is for, at a glance: what they say, what the paper says, and the stamp across both. An example, not a result. */
@Composable
private fun SaidAndWritten(modifier: Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SpeechBubble(tr("It is just like an FD."), label = tr("They say"))
        Column(Modifier.fillMaxWidth().formPaper()) {
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                Text(tr("The paper says"), style = MaterialTheme.typography.labelLarge, color = StampBlue)
                Text("“${tr("Life insurance policy")}”", style = MaterialTheme.typography.bodyLarge)
            }
            Stamp(
                tr("CHECK BEFORE\nYOU SIGN"), StampBlue,
                modifier = Modifier.align(Alignment.End).padding(vertical = 6.dp),
                tilt = -5f, spokenLabel = tr("CHECK BEFORE\nYOU SIGN").replace('\n', ' ').lowercase(),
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
