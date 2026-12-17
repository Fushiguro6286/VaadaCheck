package com.luffy.vaadacheck.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.luffy.vaadacheck.ui.theme.LocalAnekFonts
import com.luffy.vaadacheck.ui.theme.Paper
import com.luffy.vaadacheck.ui.theme.RuleLine
import com.luffy.vaadacheck.ui.theme.StampBlue

@Composable
fun SampleScreen(onPick: (Sample) -> Unit) {
    Column(Modifier.fillMaxSize().background(Paper)) {
        Column(
            Modifier
                .weight(1f)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
        ) {
            Spacer(Modifier.height(20.dp))
            Text(
                "VaadaCheck",
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = LocalAnekFonts.current.heavyCondensed),
                color = StampBlue,
            )
            HorizontalDivider(Modifier.padding(top = 10.dp, bottom = 32.dp), thickness = 1.dp, color = RuleLine)
            Text("Try a sample paper", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(20.dp))
            Text(
                "These papers are made up for practice. The phone reads them exactly like a scanned paper, " +
                    "so you see the same answer a real paper would get.",
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        BottomPanel {
            MainButton("Sample Life insurance paper", { onPick(Sample.LIFE) })
            SecondButton("Sample Bank FD receipt", { onPick(Sample.BANK) })
        }
    }
}
