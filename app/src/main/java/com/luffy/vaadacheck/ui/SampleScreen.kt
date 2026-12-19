package com.luffy.vaadacheck.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.luffy.vaadacheck.core.tr
import com.luffy.vaadacheck.scan.DocumentScanner

@Composable
fun SampleScreen(onPick: (Sample) -> Unit) {
    val assets = LocalContext.current.assets
    val real = remember {
        val there = assets.list("papers").orEmpty().toSet()
        Sample.entries.filter { it.paperName != null && it.asset.substringAfter('/') in there }
    }
    FormPage(bottom = {
        MainButton(tr("Sample Life insurance paper"), { onPick(Sample.LIFE) })
        SecondButton(tr("Sample Bank FD receipt"), { onPick(Sample.BANK) })
    }) {
        Text(tr("Try a sample paper"), style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(20.dp))
        if (real.isNotEmpty()) {
            Text(tr("Real papers"), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(12.dp))
            Text(
                tr("Banks and insurers published these on their own websites. VaadaCheck is not connected to them. The phone reads the first {0} pages.", DocumentScanner.MAX_PAGES),
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                tr("Then listen, and say a promise such as: {0}. Or: {1}.", tr("It is like an FD"), tr("Take your money out any time")),
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(20.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                real.forEach { SecondButton(it.paperName!!, { onPick(it) }) }
            }
            Spacer(Modifier.height(32.dp))
        }
        Text(
            tr("Sample Life and Sample Bank are made up for practice. The phone reads them exactly like a scanned paper, so you see the same answer a real paper would get."),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}
