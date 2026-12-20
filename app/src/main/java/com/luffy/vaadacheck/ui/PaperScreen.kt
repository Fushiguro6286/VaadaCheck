package com.luffy.vaadacheck.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.luffy.vaadacheck.R
import com.luffy.vaadacheck.core.DocLine
import com.luffy.vaadacheck.core.DocType
import com.luffy.vaadacheck.core.DocumentFacts
import com.luffy.vaadacheck.core.Fact
import com.luffy.vaadacheck.core.mustPayFor
import com.luffy.vaadacheck.core.tr
import com.luffy.vaadacheck.core.verdict
import com.luffy.vaadacheck.ui.components.AppName
import com.luffy.vaadacheck.ui.components.formPaper
import com.luffy.vaadacheck.ui.theme.Contradicted
import com.luffy.vaadacheck.ui.theme.FormBlue
import com.luffy.vaadacheck.ui.theme.Ink
import com.luffy.vaadacheck.ui.theme.NotFound
import com.luffy.vaadacheck.ui.theme.Paper
import com.luffy.vaadacheck.ui.theme.RuleLine
import com.luffy.vaadacheck.ui.theme.StampBlue
import com.luffy.vaadacheck.ui.theme.VaadaCheckTheme
import com.luffy.vaadacheck.ui.theme.Written

/** Everything about the paper: reading progress, the verdict, and what to do when reading fails. */
@Composable
fun PaperScreen(
    state: DocState,
    onScan: () -> Unit,
    onSample: () -> Unit,
    onListen: () -> Unit,
    onDeleteEverything: () -> Unit,
    onQuestions: () -> Unit = {},
    onRealReturn: () -> Unit = {},
    important: List<ImportantQuestion> = emptyList(),
    aiOnline: Boolean = false,
) {
    val buttons = @Composable {
        when (state) {
            is DocState.Ready -> {
                MainButton(tr("Listen to the promise"), R.drawable.ic_mic, onListen)
                SecondButton(tr("Scan another paper"), onScan)
                TextButton(
                    onClick = onDeleteEverything,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = FormShape,
                ) { Text(tr("Delete everything"), style = MaterialTheme.typography.labelLarge, color = StampBlue) }
            }
            DocState.ScannerUnavailable -> {
                MainButton(tr("Try a sample"), onSample)
                SecondButton(tr("Try the scanner again"), onScan)
            }
            else -> {
                MainButton(tr("Scan the paper"), R.drawable.ic_scan, onScan)
                SecondButton(tr("Try a sample"), onSample)
            }
        }
    }
    // While reading there is nothing to press, so no button panel.
    FormPage(bottom = buttons.takeIf { state !is DocState.Reading }) {
        when (state) {
            is DocState.Reading -> Reading(state, aiOnline)
            is DocState.Ready -> {
                Verdict(state.facts, state.pages)
                Spacer(Modifier.height(28.dp))
                AskBeforeSigning(important)
                Spacer(Modifier.height(20.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SecondButton(tr("Questions to ask"), onQuestions)
                    SecondButton(tr("What you really earn"), onRealReturn)
                }
            }
            DocState.NoText -> Problem(
                tr("No words found on these pages."),
                tr("Put the paper on a flat table in good light. Hold the phone straight above it, then scan again."),
            )
            DocState.CantRead -> Problem(
                tr("The pages could not be read."),
                tr("Scan the paper again. If it keeps happening, try a sample to check the app works."),
            )
            DocState.Locked -> Problem(
                tr("This PDF is locked with a password."),
                tr("Open it in your PDF app with the password and take it as a printout. Then scan the printed pages here."),
            )
            DocState.ScannerUnavailable -> Problem(
                tr("The scanner did not open."),
                tr("The scanner comes with Google Play services. Connect to the internet once so the phone can download it, then try again. You can try a sample without it."),
            )
            DocState.Empty -> Problem(tr("No paper yet."), tr("Scan the paper the salesperson gave you, or try a sample."))
        }
    }
}

@Composable
private fun Reading(state: DocState.Reading, aiOnline: Boolean) {
    val words = if (state.total > 0) tr("Reading page {0} of {1}", state.page, state.total) else tr("Reading the paper")
    Text(
        words,
        style = MaterialTheme.typography.headlineLarge,
        modifier = Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite },
    )
    Spacer(Modifier.height(24.dp))
    val bar = Modifier.fillMaxWidth().height(10.dp)
    if (state.total > 0) {
        LinearProgressIndicator(
            progress = { (state.page - 1f) / state.total },
            modifier = bar, color = StampBlue, trackColor = FormBlue,
        )
    } else {
        LinearProgressIndicator(modifier = bar, color = StampBlue, trackColor = FormBlue)
    }
    Spacer(Modifier.height(24.dp))
    Text(
        if (aiOnline) {
            tr("The words are read on this phone. Then online AI looks for questions to ask. Phone, account and ID numbers are hidden first.")
        } else {
            tr("The words are read on this phone. Nothing is sent anywhere.")
        },
        style = MaterialTheme.typography.bodyLarge,
    )
}

/** The questions in short, right under the verdict. The answers from the paper are one tap away. */
@Composable
private fun AskBeforeSigning(important: List<ImportantQuestion>) {
    Text(tr("Ask before you sign"), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
    Spacer(Modifier.height(12.dp))
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        important.forEachIndexed { i, q ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${i + 1}.", style = MaterialTheme.typography.titleLarge, color = StampBlue)
                Text(q.words, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun Verdict(facts: DocumentFacts, pages: Int) {
    val color = when (facts.type) {
        DocType.INSURANCE -> Contradicted
        DocType.FD -> Written
        DocType.UNSURE -> NotFound
    }
    Text(
        facts.type.verdict(),
        style = MaterialTheme.typography.displayLarge,
        color = color,
        modifier = Modifier.semantics { heading() },
    )
    Spacer(Modifier.height(24.dp))
    val proof = facts.typeEvidence.firstOrNull()
    if (facts.type == DocType.UNSURE || proof == null) {
        Text(
            tr("The paper does not clearly say \"fixed deposit\" or \"insurance\". Ask the bank: \"Is this a fixed deposit or an insurance policy? Please show me where it is written.\""),
            style = MaterialTheme.typography.bodyLarge,
        )
    } else {
        PaperStrip(proof)
    }
    val years = facts.paymentYears
    if (facts.type == DocType.INSURANCE && years != null) {
        Spacer(Modifier.height(36.dp))
        Text(
            mustPayFor(years.value),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(16.dp))
        PaperStrip(years.source)
    }
    Spacer(Modifier.height(32.dp))
    Text(
        if (pages == 1) {
            tr("Read from 1 page by this phone. It can make mistakes, so check the page shown.")
        } else {
            tr("Read from {0} pages by this phone. It can make mistakes, so check the page shown.", pages)
        },
        style = MaterialTheme.typography.bodyLarge,
        color = Ink.copy(alpha = 0.85f),
    )
}

/** Written words: a pale blue strip of paper with a thin border and its page number (spec section 8). */
@Composable
fun PaperStrip(line: DocLine, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .formPaper()
            .clearAndSetSemantics { contentDescription = tr("Written on page {0}: {1}", line.page, line.text) },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            tr("Page {0}", line.page),
            style = MaterialTheme.typography.labelLarge,
            color = Paper,
            modifier = Modifier.background(StampBlue, RoundedCornerShape(4.dp)).padding(horizontal = 10.dp, vertical = 2.dp),
        )
        Text("“${line.text}”", style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun Problem(title: String, help: String) {
    Text(title, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
    Spacer(Modifier.height(20.dp))
    Text(help, style = MaterialTheme.typography.bodyLarge)
}

/** The form panel at the bottom with the screen's actions, where a thumb reaches. */
@Composable
fun BottomPanel(content: @Composable () -> Unit) {
    val panel = Modifier
        .fillMaxWidth()
        .background(FormBlue)
        .drawBehind { drawLine(RuleLine, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) }
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
        .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 12.dp)
    val sideways = LocalConfiguration.current.run { screenWidthDp > screenHeightDp }
    if (!sideways) {
        Column(panel, verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
        return
    }
    // Sideways the screen is short: stacked buttons would cover half of it, so they sit in one row, same height.
    Layout(content, panel) { buttons, constraints ->
        val gap = 12.dp.roundToPx()
        val width = (constraints.maxWidth - gap * (buttons.size - 1)) / buttons.size.coerceAtLeast(1)
        val height = buttons.maxOfOrNull { it.maxIntrinsicHeight(width) } ?: 0
        val placed = buttons.map { it.measure(Constraints.fixed(width, height)) }
        layout(constraints.maxWidth, height) {
            placed.forEachIndexed { i, p -> p.place(i * (width + gap), 0) }
        }
    }
}

@Composable
fun MainButton(text: String, onClick: () -> Unit) = MainButton(text, null, onClick)

/** [icon]: a white line drawing, tinted to the button's text colour. */
@Composable
fun MainButton(text: String, @DrawableRes icon: Int?, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp), shape = FormShape) {
        icon?.let { ButtonIcon(it, Paper) }
        Text(text, style = MaterialTheme.typography.labelLarge, color = Paper, textAlign = TextAlign.Center)
    }
}

@Composable
fun SecondButton(text: String, onClick: () -> Unit, @DrawableRes icon: Int? = null) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
        shape = FormShape,
        border = BorderStroke(2.dp, StampBlue),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Paper, contentColor = StampBlue),
    ) {
        icon?.let { ButtonIcon(it, StampBlue) }
        Text(text, style = MaterialTheme.typography.labelLarge, color = StampBlue, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ButtonIcon(@DrawableRes icon: Int, tint: Color) {
    Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.padding(end = 12.dp).size(28.dp))
}

private val previewFacts = DocumentFacts(
    type = DocType.INSURANCE,
    typeEvidence = listOf(DocLine(1, "Sample Life Assured Savings Plan is a life insurance policy.")),
    paymentYears = Fact(10, DocLine(3, "Premium payment term: 10 years")),
    policyYears = null, yearlyPayment = null, maturityAmount = null, guaranteedRate = null,
    notGuaranteed = null, lockIn = null, freeWithdrawal = null, lifeCover = null,
)

@Preview(widthDp = 392, heightDp = 860)
@Composable
private fun VerdictPreview() = VaadaCheckTheme { PaperScreen(DocState.Ready(previewFacts, 5), {}, {}, {}, {}) }

@Preview(widthDp = 392, heightDp = 860, fontScale = 2f)
@Composable
private fun VerdictPreviewLargeText() = VaadaCheckTheme { PaperScreen(DocState.Ready(previewFacts, 5), {}, {}, {}, {}) }

@Preview(widthDp = 392, heightDp = 860, fontScale = 2f)
@Composable
private fun ScannerUnavailablePreview() = VaadaCheckTheme { PaperScreen(DocState.ScannerUnavailable, {}, {}, {}, {}) }

@Preview(widthDp = 392, heightDp = 860)
@Composable
private fun NoTextPreview() = VaadaCheckTheme { PaperScreen(DocState.NoText, {}, {}, {}, {}) }

@Preview(widthDp = 392, heightDp = 860, fontScale = 2f)
@Composable
private fun ReadingPreview() = VaadaCheckTheme { PaperScreen(DocState.Reading(2, 5), {}, {}, {}, {}) }

/** The common page: name at the top, scrolling form in the middle, button panel at the bottom. */
@Composable
fun FormPage(
    bottom: (@Composable () -> Unit)?,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Paper)) {
        Column(
            Modifier
                .weight(1f)
                .windowInsetsPadding(
                    if (bottom == null) WindowInsets.safeDrawing
                    else WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                )
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
        ) {
            Spacer(Modifier.height(20.dp))
            AppName()
            HorizontalDivider(Modifier.padding(top = 10.dp, bottom = 32.dp), thickness = 1.dp, color = RuleLine)
            content()
            Spacer(Modifier.height(24.dp))
        }
        if (bottom != null) BottomPanel(bottom)
    }
}
