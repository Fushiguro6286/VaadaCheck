package com.luffy.vaadacheck.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.luffy.vaadacheck.ui.theme.LocalAnekFonts
import com.luffy.vaadacheck.ui.theme.Paper
import com.luffy.vaadacheck.ui.theme.RuleLine
import com.luffy.vaadacheck.ui.theme.StampBlue
import com.luffy.vaadacheck.ui.theme.VaadaCheckTheme

/**
 * Shown every time before the microphone starts (spec section 3). The microphone permission is asked
 * only after the salesperson agrees. Whatever the answer, the Listen screen opens: without the
 * microphone it offers typing instead.
 */
@Composable
fun ConsentScreen(onAgreed: () -> Unit, onDecline: () -> Unit) {
    val context = LocalContext.current
    val askMic = rememberLauncherForActivityResult(RequestPermission()) { onAgreed() }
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
            Text("Ask the salesperson first", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(20.dp))
            Text(
                "VaadaCheck will listen to this conversation and write down promises. No audio is saved.",
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(Modifier.height(20.dp))
            Text(
                "Show this screen to the salesperson. Start only if they agree.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(24.dp))
        }
        BottomPanel {
            MainButton("Salesperson agrees") {
                val granted = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                if (granted) onAgreed() else askMic.launch(Manifest.permission.RECORD_AUDIO)
            }
            SecondButton("Don't listen", onDecline)
        }
    }
}

@Preview(widthDp = 392, heightDp = 860, fontScale = 2f)
@Composable
private fun ConsentPreview() = VaadaCheckTheme { ConsentScreen({}, {}) }
