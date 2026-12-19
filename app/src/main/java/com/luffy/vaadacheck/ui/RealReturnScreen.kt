package com.luffy.vaadacheck.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.luffy.vaadacheck.core.DocumentFacts
import com.luffy.vaadacheck.core.Fact
import com.luffy.vaadacheck.core.ReturnCalculator
import com.luffy.vaadacheck.core.formatRupees
import com.luffy.vaadacheck.core.formatYearlyRate
import com.luffy.vaadacheck.core.plain
import com.luffy.vaadacheck.core.tr
import com.luffy.vaadacheck.ui.theme.FormBlue
import com.luffy.vaadacheck.ui.theme.Ink
import com.luffy.vaadacheck.ui.theme.Paper
import com.luffy.vaadacheck.ui.theme.StampBlue

/**
 * Spec section 8, screen 7. Filled from the paper when it says the numbers, and editable by hand.
 * [promisedRate] is the highest guaranteed rate the salesperson said, if any.
 */
@Composable
fun RealReturnScreen(facts: DocumentFacts?, promisedRate: Double?, onReceipt: () -> Unit) {
    var yearly by rememberSaveable { mutableStateOf(facts?.yearlyPayment?.value?.toString() ?: "") }
    var years by rememberSaveable { mutableStateOf(facts?.paymentYears?.value?.toString() ?: "") }
    var payoutYear by rememberSaveable { mutableStateOf(facts?.policyYears?.value?.toString() ?: "") }
    var payout by rememberSaveable { mutableStateOf(facts?.maturityAmount?.value?.toString() ?: "") }

    val p = yearly.toLongOrNull()
    val y = years.toIntOrNull()
    val t = payoutYear.toIntOrNull()
    val m = payout.toLongOrNull()
    val rate = if (p != null && y != null && t != null && m != null) ReturnCalculator.yearlyRate(p, y, t, m) else null

    FormPage(bottom = { MainButton(tr("Make the Vaada Receipt"), onReceipt) }) {
        Text(tr("What you really earn"), style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(24.dp))
        Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
            when {
                rate != null -> {
                    Text(formatYearlyRate(rate), style = MaterialTheme.typography.displayLarge, color = StampBlue)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        tr("You pay {0} every year for {1} years and get {2} after {3} years.", formatRupees(p!!), y!!, formatRupees(m!!), t!!),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                listOf(yearly, years, payoutYear, payout).any { it.isEmpty() } ->
                    Text(tr("Fill in all four numbers from the paper."), style = MaterialTheme.typography.headlineMedium)
                else -> Text(
                    tr("These numbers don't fit together. The payout year must be the last year you pay, or later."),
                    style = MaterialTheme.typography.headlineMedium,
                )
            }
            if (rate != null && promisedRate != null && promisedRate > rate) {
                val atPromised = ReturnCalculator.payoutAt(promisedRate, p!!, y!!, t!!).toLong()
                Spacer(Modifier.height(16.dp))
                RateBar(tr("They said {0}%", promisedRate.plain()), 1f, StampBlue, StampBlue)
                Spacer(Modifier.height(10.dp))
                RateBar(tr("The paper: {0}", formatYearlyRate(rate)), (rate / promisedRate).toFloat(), FormBlue, StampBlue)
                Spacer(Modifier.height(20.dp))
                Text(
                    tr("At {0}% a year you would get {1}, not {2}.", promisedRate.plain(), formatRupees(atPromised), formatRupees(m!!)),
                    style = MaterialTheme.typography.headlineMedium,
                )
            }
        }
        val notGuaranteed = facts?.notGuaranteed
        if (rate != null && notGuaranteed != null) {
            Spacer(Modifier.height(20.dp))
            Text(tr("Even this amount is not promised:"), style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(10.dp))
            PaperStrip(notGuaranteed)
        }

        Spacer(Modifier.height(32.dp))
        Text(tr("The numbers"), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(8.dp))
        Text(tr("Taken from the paper where it says them. Change any number to match your paper."), style = MaterialTheme.typography.bodyLarge)
        Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
            Spacer(Modifier.height(2.dp))
            NumberField(tr("You pay every year (₹)"), yearly, facts?.yearlyPayment) { yearly = it }
            NumberField(tr("For how many years"), years, facts?.paymentYears) { years = it }
            NumberField(tr("Money comes after (years)"), payoutYear, facts?.policyYears) { payoutYear = it }
            NumberField(tr("Amount you get then (₹)"), payout, facts?.maturityAmount) { payout = it }
        }
    }
}

/** One rate as a bar, [share] of the promised one. Said is solid blue, written is pale blue, as everywhere else. */
@Composable
private fun RateBar(words: String, share: Float, fill: Color, edge: Color) {
    Text(words, style = MaterialTheme.typography.titleLarge)
    Box(
        Modifier
            .padding(top = 4.dp)
            .fillMaxWidth(share.coerceIn(0.01f, 1f))
            .height(26.dp)
            .background(fill)
            .border(2.dp, edge),
    )
}

@Composable
private fun NumberField(label: String, value: String, fromPaper: Fact<out Number>?, onChange: (String) -> Unit) {
    val same = fromPaper != null && fromPaper.value.toString() == value
    // The result above changes height as numbers are typed; keep the field being edited on screen.
    val keepVisible = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(value) { if (focused) keepVisible.bringIntoView() }
    // The label sits above the box, not inside its border: at 200% text a floating label wraps into the line above.
    Column(Modifier.bringIntoViewRequester(keepVisible), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = Ink)
        OutlinedTextField(
            value = value,
            // Digits only: "1,00,000" typed with commas still works.
            onValueChange = { onChange(it.filter(Char::isDigit).take(12)) },
            textStyle = MaterialTheme.typography.headlineMedium,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }.semantics { contentDescription = label },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Paper, unfocusedContainerColor = Paper,
                focusedBorderColor = StampBlue, unfocusedBorderColor = StampBlue,
            ),
        )
        Text(
            when {
                same -> tr("From page {0} of the paper", fromPaper!!.source.page)
                fromPaper != null -> tr("Changed by you. The paper says {0}.", fromPaper.value)
                else -> tr("Not found on the paper. Type it in.")
            },
            style = MaterialTheme.typography.bodyLarge,
            color = Ink,
        )
    }
}
