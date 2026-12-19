package com.luffy.vaadacheck.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
fun SampleScreen(onPick: (Sample) -> Unit) {
    FormPage(bottom = {
        MainButton("Sample Life insurance paper", { onPick(Sample.LIFE) })
        SecondButton("Sample Bank FD receipt", { onPick(Sample.BANK) })
    }) {
        Text("Try a sample paper", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(20.dp))
        Text(
            "These papers are made up for practice. The phone reads them exactly like a scanned paper, " +
                "so you see the same answer a real paper would get.",
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}
