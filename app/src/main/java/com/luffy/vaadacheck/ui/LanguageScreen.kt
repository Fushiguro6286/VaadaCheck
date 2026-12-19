package com.luffy.vaadacheck.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.luffy.vaadacheck.core.Lang
import com.luffy.vaadacheck.core.Language
import com.luffy.vaadacheck.core.tr
import com.luffy.vaadacheck.ui.theme.StampBlue

/** Each language in its own script, so people find theirs without reading any other. One tap sets it and goes back. */
@Composable
fun LanguageScreen(onPick: (Lang) -> Unit) {
    val now = remember { Language.current }
    FormPage(bottom = null) {
        Text(tr("Choose your language"), style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(24.dp))
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Lang.entries.forEach { ChoiceButton(it.ownName, selected = it == now, color = StampBlue) { onPick(it) } }
        }
        Spacer(Modifier.height(24.dp))
        Text(
            tr("Papers can be in English, Hindi or Marathi. This app cannot read printed Bengali or Kannada."),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}
