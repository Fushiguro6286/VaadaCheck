package com.luffy.vaadacheck.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.luffy.vaadacheck.core.plainTitle
import com.luffy.vaadacheck.core.tr
import com.luffy.vaadacheck.receipt.ReceiptPdf
import com.luffy.vaadacheck.ui.components.StatusStamp
import com.luffy.vaadacheck.ui.theme.Contradicted
import com.luffy.vaadacheck.ui.theme.Paper
import com.luffy.vaadacheck.ui.theme.RuleLine
import com.luffy.vaadacheck.ui.theme.Written
import kotlinx.coroutines.launch

/** Spec section 8, screen 8: the salesperson confirms or doesn't confirm each promise, then the PDF is shared. */
@Composable
fun ReceiptScreen(session: SessionViewModel, promises: List<CheckedPromise>, confirmations: Map<Long, Boolean>, questions: List<AnsweredQuestion>, onListen: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var failed by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }

    FormPage(bottom = {
        if (failed) Text(tr("The PDF could not be made. Try again."), style = MaterialTheme.typography.bodyLarge, color = Contradicted)
        MainButton(if (working) tr("Making the PDF") else tr("Share PDF")) {
            if (working) return@MainButton
            working = true
            scope.launch {
                val file = session.writeReceipt()
                failed = file == null
                working = false
                if (file != null) ReceiptPdf.share(context, file)
            }
        }
        if (promises.isEmpty()) SecondButton(tr("Listen to the promise"), onListen)
    }) {
        Text(tr("Vaada Receipt"), style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(16.dp))
        if (promises.isEmpty()) {
            Text(
                tr("No promises were heard yet. You can still share a receipt that says so, or listen first."),
                style = MaterialTheme.typography.bodyLarge,
            )
        } else {
            Text(
                tr("Give the phone to the salesperson. For each promise, they tap I confirm or I don't confirm."),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        promises.forEach { item ->
            Spacer(Modifier.height(24.dp))
            Column(
                Modifier.fillMaxWidth().border(1.dp, RuleLine, FormShape).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                val r = item.result
                Text(r.promise.plainTitle(), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                SpeechBubble(r.promise.spokenText)
                StatusStamp(r.status, tilt = if (item.id % 2 == 0L) 3f else -4f)
                r.evidence?.let { PaperStrip(it) }
                val answer = confirmations[item.id]
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ChoiceButton(tr("I confirm"), selected = answer == true, color = Written) { session.confirm(item.id, true) }
                    ChoiceButton(tr("I don't confirm"), selected = answer == false, color = Contradicted) { session.confirm(item.id, false) }
                }
            }
        }
        if (questions.isNotEmpty()) {
            Spacer(Modifier.height(32.dp))
            Text(tr("Questions and answers"), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(8.dp))
            Text(tr("These are in the PDF too."), style = MaterialTheme.typography.bodyLarge)
            questions.reversed().forEach { QuestionCard(it, onRemove = null) }
        }
    }
}

/** Anek has no tick character, so it is drawn. */
@Composable
fun Tick() = Canvas(Modifier.size(22.dp)) {
    val tick = Path().apply {
        moveTo(size.width * 0.12f, size.height * 0.55f)
        lineTo(size.width * 0.42f, size.height * 0.82f)
        lineTo(size.width * 0.9f, size.height * 0.2f)
    }
    drawPath(tick, Paper, style = Stroke(width = size.width * 0.16f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** A radio-style choice drawn as a big button: filled when chosen, filled and ticked when chosen (not colour alone). */
@Composable
fun ChoiceButton(text: String, selected: Boolean, color: Color, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        shape = FormShape,
        border = BorderStroke(2.dp, color),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (selected) color else Paper,
            contentColor = if (selected) Paper else color,
        ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selected) {
                Tick()
                Spacer(Modifier.width(10.dp))
            }
            Text(text, style = MaterialTheme.typography.labelLarge, color = if (selected) Paper else color, textAlign = TextAlign.Center)
        }
    }
}
