package com.luffy.vaadacheck.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.luffy.vaadacheck.core.Status
import com.luffy.vaadacheck.ui.components.StatusStamp
import com.luffy.vaadacheck.ui.theme.Paper

/**
 * shortcut: stands in for Scan, Listen and Sample until steps 3 and 4 replace it.
 * It shows the three stamps so they can be judged on the phone. Delete it in step 4.
 */
@Composable
fun NotBuiltYetScreen(what: String, step: Int, onBack: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(Paper)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Text("$what is built in step $step.", style = MaterialTheme.typography.headlineMedium)
        Text("This is how its results will be stamped:", style = MaterialTheme.typography.bodyLarge)
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            StatusStamp(Status.CONTRADICTED, tilt = -4f)
            StatusStamp(Status.NOT_FOUND, tilt = 3f)
            StatusStamp(Status.WRITTEN, tilt = -5f)
        }
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp), shape = FormShape) {
            Text("Back", style = MaterialTheme.typography.labelLarge, color = Paper)
        }
    }
}
