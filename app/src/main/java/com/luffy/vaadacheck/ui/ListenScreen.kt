package com.luffy.vaadacheck.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luffy.vaadacheck.ai.GemmaState
import com.luffy.vaadacheck.core.PromiseType
import com.luffy.vaadacheck.core.plainTitle
import com.luffy.vaadacheck.core.Status
import com.luffy.vaadacheck.listen.HearProblem
import com.luffy.vaadacheck.listen.HearState
import com.luffy.vaadacheck.listen.SpeechMode
import com.luffy.vaadacheck.ui.components.StatusStamp
import com.luffy.vaadacheck.ui.theme.FormBlue
import com.luffy.vaadacheck.ui.theme.Ink
import com.luffy.vaadacheck.ui.theme.LocalAnekFonts
import com.luffy.vaadacheck.ui.theme.NotFound
import com.luffy.vaadacheck.ui.theme.Paper
import com.luffy.vaadacheck.ui.theme.RuleLine
import com.luffy.vaadacheck.ui.theme.StampBlue
import com.luffy.vaadacheck.ui.theme.captionStyle

@Composable
fun ListenScreen(session: SessionViewModel, onScan: () -> Unit, onRealReturn: () -> Unit, onReceipt: () -> Unit) {
    val context = LocalContext.current
    val hear by session.hearState.collectAsStateWithLifecycle()
    val captions by session.captions.collectAsStateWithLifecycle()
    val promises by session.promises.collectAsStateWithLifecycle()
    val doc by session.doc.collectAsStateWithLifecycle()
    val speaking by session.speaking.collectAsStateWithLifecycle()
    var typing by rememberSaveable { mutableStateOf(false) }

    fun micAllowed() = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    var allowed by remember { mutableStateOf(micAllowed()) }
    // Back from Settings, the permission may have changed.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { allowed = micAllowed() }
    LaunchedEffect(allowed) { if (allowed) session.startListening() }
    // The microphone never runs in the background or after leaving this screen (spec section 12).
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { session.stopListening() }
    DisposableEffect(Unit) {
        session.listenScreen(open = true)
        onDispose {
            session.stopListening()
            session.listenScreen(open = false)
        }
    }
    val gemmaOn by session.gemmaOn.collectAsStateWithLifecycle()
    val gemmaState by session.gemma.state.collectAsStateWithLifecycle()

    val scroll = rememberScrollState()
    LaunchedEffect(promises.firstOrNull()?.id) { scroll.animateScrollTo(0) }

    val noMic = !allowed || hear == HearState.Failed(HearProblem.NO_MIC_PERMISSION)
    Column(Modifier.fillMaxSize().background(Paper)) {
        Column(
            Modifier
                .weight(1f)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .verticalScroll(scroll)
                .padding(horizontal = 24.dp),
        ) {
            Spacer(Modifier.height(20.dp))
            // With large text the badge moves to its own line instead of squeezing the name.
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "VaadaCheck",
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = LocalAnekFonts.current.heavyCondensed),
                    color = StampBlue,
                )
                ModeBadge(if (noMic) HearState.Off else hear)
            }
            HorizontalDivider(Modifier.padding(top = 10.dp, bottom = 24.dp), thickness = 1.dp, color = RuleLine)
            if (gemmaOn) {
                Text(gemmaLine(gemmaState), style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(16.dp))
            }

            CaptionArea(captions, if (noMic) null else hear)
            val problem = when {
                noMic -> PROBLEM_NO_MIC
                // The microphone is paused meanwhile, so the app never captions its own voice.
                speaking -> "Reading aloud what the paper says. Listening again after that."
                else -> problemText(hear)
            }
            if (problem != null) {
                Spacer(Modifier.height(20.dp))
                Text(
                    problem,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(FormBlue, FormShape)
                        .border(1.dp, RuleLine, FormShape)
                        .padding(18.dp),
                )
            }

            if (promises.isNotEmpty()) {
                Spacer(Modifier.height(32.dp))
                Text(
                    if (promises.size == 1) "1 promise" else "${promises.size} promises",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.semantics { heading() },
                )
                if (doc !is DocState.Ready) {
                    Spacer(Modifier.height(12.dp))
                    Text("No paper scanned yet, so these can't be checked.", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(12.dp))
                    SecondButton("Scan the paper", onScan)
                }
                promises.forEach { item ->
                    key(item.id) {
                        Spacer(Modifier.height(20.dp))
                        PromiseCard(
                            item,
                            onLanded = { session.contradictedStampLanded(item.id) },
                            onRemove = { session.removePromise(item.id) },
                            onRealReturn = if (doc is DocState.Ready && item.result.promise.type == PromiseType.GUARANTEED_RETURN) {
                                onRealReturn
                            } else {
                                null
                            },
                        )
                    }
                }
                Spacer(Modifier.height(28.dp))
                SecondButton("Make the Vaada Receipt", onReceipt)
            }
            Spacer(Modifier.height(24.dp))
        }

        BottomPanel {
            if (typing) {
                TypeBox(onCheck = { session.typed(it) }, onClose = { typing = false })
            } else {
                val typeInstead = { typing = true }
                when {
                    noMic -> {
                        MainButton("Open settings") {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                            )
                        }
                        SecondButton("Type what they said", typeInstead)
                    }
                    speaking -> {
                        MainButton("Stop reading aloud") { session.stopReading() }
                        SecondButton("Type what they said", typeInstead)
                    }
                    hear is HearState.Listening || hear == HearState.Starting -> {
                        MainButton("Stop listening") { session.stopListening() }
                        SecondButton("Type what they said", typeInstead)
                    }
                    hear == HearState.NeedsHindi && Build.VERSION.SDK_INT >= 33 -> {
                        MainButton("Download Hindi speech") { session.downloadHindi() }
                        SecondButton("Type what they said", typeInstead)
                    }
                    hear == HearState.DownloadingHindi && Build.VERSION.SDK_INT >= 33 -> {
                        MainButton("Check again") { session.checkHindiAgain() }
                        SecondButton("Type what they said", typeInstead)
                    }
                    hear == HearState.AskOnline -> {
                        MainButton("Use online speech") { session.useOnlineSpeech() }
                        SecondButton("Type what they said", typeInstead)
                    }
                    hear == HearState.Failed(HearProblem.NO_SPEECH_SERVICE) -> MainButton("Type what they said", typeInstead)
                    else -> {
                        MainButton("Listen again") { session.startListening() }
                        SecondButton("Type what they said", typeInstead)
                    }
                }
            }
        }
    }
}

private const val PROBLEM_NO_MIC =
    "VaadaCheck needs the microphone to hear the salesperson. Allow it in Settings, or type what they said."

private fun problemText(hear: HearState): String? = when (hear) {
    HearState.NeedsHindi ->
        "Hindi speech is not on this phone yet. Download it once while you have internet. After that it works without internet."
    HearState.DownloadingHindi ->
        "Downloading Hindi speech. Keep the internet on. When it is done, tap Check again."
    HearState.AskOnline ->
        "This phone can't turn speech into text by itself. Google's online service can, but then the sound of this " +
            "conversation is sent to Google. VaadaCheck saves nothing."
    is HearState.Failed -> when (hear.problem) {
        HearProblem.NO_MIC_PERMISSION -> PROBLEM_NO_MIC
        HearProblem.MIC_NOT_WORKING ->
            "The microphone is not working. Another app may be using it. Close that app, then tap Listen again."
        HearProblem.NO_INTERNET -> "Online speech needs the internet. Connect, then tap Listen again. Or type what they said."
        HearProblem.NO_SPEECH_SERVICE -> "This phone has no speech service. Type what they said instead."
    }
    else -> null
}

/** Always true to what is happening (spec section 3): "On this phone", "Online" or "Not listening". */
@Composable
private fun ModeBadge(hear: HearState) {
    val listening = hear as? HearState.Listening
    val (words, color) = when (listening?.mode) {
        SpeechMode.ON_DEVICE -> "On this phone" to StampBlue
        SpeechMode.ONLINE -> "Online" to NotFound
        null -> "Not listening" to Ink
    }
    Row(
        Modifier
            .border(2.dp, color, RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (listening != null) {
            Box(Modifier.size(10.dp).background(color, CircleShape))
            Spacer(Modifier.width(8.dp))
        }
        Text(words, style = MaterialTheme.typography.labelLarge, color = color)
    }
}

@Composable
private fun CaptionArea(captions: Captions, hear: HearState?) {
    val style = captionStyle(LocalAnekFonts.current)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        captions.done.forEach { Text(it, style = style, color = Ink.copy(alpha = 0.6f)) }
        when {
            captions.now.isNotEmpty() -> Text(captions.now, style = style)
            hear is HearState.Listening && captions.done.isEmpty() ->
                Text("Listening. Ask the salesperson to explain the plan.", style = style)
            hear == HearState.Starting -> Text("Starting the microphone.", style = style)
            hear == HearState.Off && captions.done.isEmpty() -> Text("Not listening.", style = style)
        }
    }
}

@Composable
private fun PromiseCard(item: CheckedPromise, onLanded: () -> Unit, onRemove: () -> Unit, onRealReturn: (() -> Unit)?) {
    val r = item.result
    Column(
        Modifier
            .fillMaxWidth()
            .border(1.dp, RuleLine, FormShape)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(r.promise.plainTitle(), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        SpeechBubble(r.promise.spokenText)
        // Keyed by status: when a scan changes the answer, the new stamp lands.
        key(r.status) {
            Box(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                StatusStamp(
                    r.status,
                    tilt = if (item.id % 2 == 0L) 3f else -4f,
                    onLanded = { if (r.status == Status.CONTRADICTED) onLanded() },
                )
            }
        }
        Text(r.explanation, style = MaterialTheme.typography.bodyLarge)
        r.evidence?.let { PaperStrip(it) }
        if (item.byAi) Text(AI_FOUND, style = MaterialTheme.typography.bodyLarge)
        onRealReturn?.let { SecondButton("What you really earn", it) }
        TextButton(onClick = onRemove, modifier = Modifier.heightIn(min = 56.dp), shape = FormShape) {
            Text(
                "Heard wrongly? Remove",
                style = MaterialTheme.typography.labelLarge.copy(textDecoration = TextDecoration.Underline),
                color = StampBlue,
            )
        }
    }
}

/** Spoken words: a solid blue speech bubble, so "said" never looks like "written" (spec section 8). */
@Composable
fun SpeechBubble(text: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(StampBlue, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 4.dp))
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("They said", style = MaterialTheme.typography.labelLarge, color = Paper.copy(alpha = 0.85f))
        Text("“$text”", style = MaterialTheme.typography.bodyLarge, color = Paper)
    }
}

@Composable
private fun TypeBox(onCheck: (String) -> Unit, onClose: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text("What did they say?", style = MaterialTheme.typography.bodyLarge) },
        textStyle = MaterialTheme.typography.bodyLarge,
        minLines = 2,
        modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Paper, unfocusedContainerColor = Paper,
            focusedBorderColor = StampBlue, unfocusedBorderColor = StampBlue,
            focusedLabelColor = StampBlue, unfocusedLabelColor = Ink,
        ),
    )
    MainButton("Check what they said") {
        onCheck(text)
        text = ""
    }
    TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = FormShape) {
        Text("Close typing", style = MaterialTheme.typography.labelLarge, color = StampBlue)
    }
}

const val AI_FOUND = "Found by the AI on this phone. The same fixed rules checked it."

/** One plain line about the extra Gemma check, shown only when it is switched on. */
fun gemmaLine(state: GemmaState): String = when (state) {
    GemmaState.Off, GemmaState.Loading -> "Extra AI check: getting ready. Checking already works without it."
    is GemmaState.Ready -> "Extra AI check: on, on this phone."
    GemmaState.NoModel -> "Extra AI check: the Gemma file is not on this phone. Checking works without it."
    GemmaState.Failed -> "Extra AI check: could not start. Checking works without it."
}
