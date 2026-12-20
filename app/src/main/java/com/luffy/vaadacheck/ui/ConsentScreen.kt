package com.luffy.vaadacheck.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.luffy.vaadacheck.core.tr
import com.luffy.vaadacheck.ui.theme.VaadaCheckTheme

/**
 * Shown every time before the microphone starts (spec section 3). The microphone permission is asked
 * only after the salesperson agrees. Whatever the answer, the Listen screen opens: without the
 * microphone it offers typing instead. [mayGoOnline]: shown even without internet now, because it can
 * come back in the middle of the talk.
 */
@Composable
fun ConsentScreen(mayGoOnline: Boolean, onAgreed: () -> Unit, onDecline: () -> Unit) {
    val context = LocalContext.current
    val askMic = rememberLauncherForActivityResult(RequestPermission()) { onAgreed() }
    FormPage(bottom = {
        MainButton(tr("Salesperson agrees")) {
            val granted = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            if (granted) onAgreed() else askMic.launch(Manifest.permission.RECORD_AUDIO)
        }
        SecondButton(tr("Don't listen"), onDecline)
    }) {
        Text(tr("Ask the salesperson first"), style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(20.dp))
        Text(
            tr("VaadaCheck will listen to this conversation and write down promises. No audio is saved."),
            style = MaterialTheme.typography.headlineMedium,
        )
        if (mayGoOnline) {
            Spacer(Modifier.height(20.dp))
            Text(
                tr("While there is internet, the words, not the sound, also go to an online AI. Phone, account and ID numbers are hidden first."),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            tr("Show this screen to the salesperson. Start only if they agree."),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Preview(widthDp = 392, heightDp = 860, fontScale = 2f)
@Composable
private fun ConsentPreview() = VaadaCheckTheme { ConsentScreen(mayGoOnline = true, {}, {}) }
