package com.luffy.vaadacheck.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luffy.vaadacheck.ai.GemmaState
import com.luffy.vaadacheck.core.Language
import com.luffy.vaadacheck.core.PromiseType
import com.luffy.vaadacheck.core.Status
import com.luffy.vaadacheck.core.foundPromise
import com.luffy.vaadacheck.core.plainTitle
import com.luffy.vaadacheck.core.tr
import com.luffy.vaadacheck.listen.HearProblem
import com.luffy.vaadacheck.listen.HearState
import com.luffy.vaadacheck.listen.SpeechListener
import com.luffy.vaadacheck.listen.SpeechMode
import com.luffy.vaadacheck.ui.components.AppName
import com.luffy.vaadacheck.ui.components.StatusStamp
import com.luffy.vaadacheck.ui.theme.FormBlue
import com.luffy.vaadacheck.ui.theme.Ink
import com.luffy.vaadacheck.ui.theme.LocalAnekFonts
import com.luffy.vaadacheck.ui.theme.NotFound
import com.luffy.vaadacheck.ui.theme.Paper
import com.luffy.vaadacheck.ui.theme.RuleLine
import com.luffy.vaadacheck.ui.theme.StampBlue
import com.luffy.vaadacheck.ui.theme.captionStyle
import kotlin.math.roundToInt

@Composable
fun ListenScreen(session: SessionViewModel, onScan: () -> Unit, onRealReturn: () -> Unit, onReceipt: () -> Unit) {
    val context = LocalContext.current
    val hear by session.hearState.collectAsStateWithLifecycle()
    val captions by session.captions.collectAsStateWithLifecycle()
    val promises by session.promises.collectAsStateWithLifecycle()
    val doc by session.doc.collectAsStateWithLifecycle()
    val speaking by session.speaking.collectAsStateWithLifecycle()
    val questions by session.questions.collectAsStateWithLifecycle()
    val asking by session.asking.collectAsStateWithLifecycle()
    var typing by rememberSaveable { mutableStateOf(false) }
    var typingQuestion by rememberSaveable { mutableStateOf(false) }
    val important by session.important.collectAsStateWithLifecycle()
    val autoAsk by session.autoAsk.collectAsStateWithLifecycle()
    val aiOnline by session.aiOnline.collectAsStateWithLifecycle()
    LaunchedEffect(typing) { session.typing = typing }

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
    val gemmaState by session.gemma.state.collectAsStateWithLifecycle()

    val scroll = rememberScrollState()
    LaunchedEffect(promises.firstOrNull()?.id, questions.firstOrNull()?.id) { scroll.animateScrollTo(0) }

    val speechTag by session.speechTag.collectAsStateWithLifecycle()
    val speech = if (speechTag == SpeechListener.HINDI) tr("Hindi") else Language.current.ownName
    val typeInstead = { typingQuestion = false; typing = true }
    val typeButton = @Composable {
        if (asking) {
            SecondButton(tr("Type my question"), {
                session.setAsking(false) // the microphone goes back to the salesperson
                typingQuestion = true
                typing = true
            })
        } else {
            SecondButton(tr("Type what they said"), typeInstead)
        }
    }
    // With large text four buttons would cover half the screen: typing moves up into the scrolling part.
    val bigText = LocalDensity.current.fontScale > BIG_TEXT
    val noMic = !allowed || hear == HearState.Failed(HearProblem.NO_MIC_PERMISSION)
    val listening = !noMic && (hear is HearState.Listening || hear == HearState.Starting)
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
                AppName()
                ModeBadge(if (noMic) HearState.Off else hear, aiOnline)
            }
            HorizontalDivider(Modifier.padding(top = 10.dp, bottom = 24.dp), thickness = 1.dp, color = RuleLine)
            val aiLine = when {
                aiOnline -> tr("Online AI also checks the words.")
                gemmaState is GemmaState.Ready -> tr("The AI on this phone also checks the words.")
                else -> null
            }
            if (aiLine != null) {
                Text(aiLine, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(16.dp))
            }

            CaptionArea(captions, if (noMic) null else hear, asking)
            val problem = when {
                noMic -> problemText(HearState.Failed(HearProblem.NO_MIC_PERMISSION), speech)
                // The microphone is paused meanwhile, so the app never captions its own voice.
                speaking -> tr("Reading aloud what the paper says. Listening again after that.")
                else -> problemText(hear, speech)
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

            if (listening && bigText && !typing) {
                Spacer(Modifier.height(20.dp))
                typeButton()
            }

            if (promises.isNotEmpty() || questions.isNotEmpty()) {
                Spacer(Modifier.height(32.dp))
                val counts = listOfNotNull(
                    promises.size.takeIf { it > 0 }?.let { if (it == 1) tr("1 promise") else tr("{0} promises", it) },
                    questions.size.takeIf { it > 0 }?.let { if (it == 1) tr("1 question") else tr("{0} questions", it) },
                )
                Text(
                    counts.joinToString(", "),
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.holdPlace(scroll).semantics { heading() },
                )
                if (doc !is DocState.Ready) {
                    Spacer(Modifier.height(12.dp))
                    Text(tr("No paper scanned yet, so these can't be checked."), style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(12.dp))
                    SecondButton(tr("Scan the paper"), onScan)
                }
                questions.filter { it.afterPromise >= (promises.firstOrNull()?.id ?: 0) }.forEach { q -> QuestionCard(q) { session.removeQuestion(q.id) } }
                promises.forEachIndexed { i, item ->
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
                    // Questions asked before this promise and after the one below it.
                    val older = promises.getOrNull(i + 1)?.id ?: 0
                    questions.filter { it.afterPromise in older..<item.id }.forEach { q -> QuestionCard(q) { session.removeQuestion(q.id) } }
                }
                Spacer(Modifier.height(28.dp))
                SecondButton(tr("Make the Vaada Receipt"), onReceipt)
            }
            Spacer(Modifier.height(32.dp))
            StillToAsk(important, autoAsk, busy = speaking || asking, session)
            Spacer(Modifier.height(24.dp))
        }

        BottomPanel {
            if (typing) {
                TypeBox(
                    question = typingQuestion,
                    onCheck = { if (typingQuestion) session.ask(it) else session.typed(it) },
                    onClose = { typing = false },
                )
            } else {
                when {
                    noMic -> {
                        MainButton(tr("Open settings")) {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                            )
                        }
                        SecondButton(tr("Type what they said"), typeInstead)
                    }
                    // Same rows while reading aloud: a panel that grows afterwards would cover a button being tapped.
                    listening -> {
                        TalkButtons(asking, onPick = { session.setAsking(it) })
                        if (speaking) {
                            MainButton(tr("Stop reading aloud")) { session.stopReading() }
                        } else {
                            MainButton(tr("Stop listening")) { session.stopListening() }
                        }
                        if (!bigText) typeButton()
                    }
                    speaking -> {
                        MainButton(tr("Stop reading aloud")) { session.stopReading() }
                        SecondButton(tr("Type what they said"), typeInstead)
                    }
                    hear == HearState.NeedsDownload && Build.VERSION.SDK_INT >= 33 -> {
                        MainButton(tr("Download {0} speech", speech)) { session.downloadSpeech() }
                        SecondButton(tr("Type what they said"), typeInstead)
                    }
                    hear == HearState.Downloading && Build.VERSION.SDK_INT >= 33 -> {
                        MainButton(tr("Check again")) { session.checkSpeechAgain() }
                        SecondButton(tr("Type what they said"), typeInstead)
                    }
                    hear == HearState.AskOnline -> {
                        MainButton(tr("Use online speech")) { session.useOnlineSpeech() }
                        // Most salespeople also speak Hindi, and that can work without internet.
                        if (speechTag != SpeechListener.HINDI) {
                            SecondButton(tr("Listen in Hindi on this phone"), { session.listenInHindi() })
                        }
                        SecondButton(tr("Type what they said"), typeInstead)
                    }
                    hear == HearState.Failed(HearProblem.NO_SPEECH_SERVICE) -> MainButton(tr("Type what they said"), typeInstead)
                    else -> {
                        MainButton(tr("Listen again")) { session.startListening() }
                        SecondButton(tr("Type what they said"), typeInstead)
                    }
                }
            }
        }
    }
}

private const val BIG_TEXT = 1.3f

/**
 * Captions and the "Reading aloud" box above the cards grow and vanish by themselves. The page scrolls
 * along, so a button does not move under the finger. At the very top there is nothing to scroll back.
 */
@Composable
private fun Modifier.holdPlace(scroll: ScrollState): Modifier {
    val last = remember { intArrayOf(-1, 0) } // place on the page, scroll position
    return onGloballyPositioned {
        val y = it.positionInParent().y.roundToInt()
        if (last[0] >= 0 && y != last[0] && last[1] > 0 && !scroll.isScrollInProgress) {
            scroll.dispatchRawDelta((last[1] + y - last[0] - scroll.value).toFloat())
        }
        last[0] = y
        last[1] = scroll.value
    }
}

/** [speech]: the language being listened for, in the reader's own words. */
private fun problemText(hear: HearState, speech: String): String? = when (hear) {
    HearState.NeedsDownload ->
        tr("{0} speech is not on this phone yet. Download it once while you have internet. After that it works without internet.", speech)
    HearState.Downloading ->
        tr("Downloading {0} speech. Keep the internet on. When it is done, tap Check again.", speech)
    HearState.AskOnline ->
        tr("This phone can't turn {0} speech into text by itself. Google's online service can, but then the sound of this conversation is sent to Google. VaadaCheck saves nothing.", speech)
    is HearState.Failed -> when (hear.problem) {
        HearProblem.NO_MIC_PERMISSION ->
            tr("VaadaCheck needs the microphone to hear the salesperson. Allow it in Settings, or type what they said.")
        HearProblem.MIC_NOT_WORKING ->
            tr("The microphone is not working. Another app may be using it. Close that app, then tap Listen again.")
        HearProblem.NO_INTERNET -> tr("Online speech needs the internet. Connect, then tap Listen again. Or type what they said.")
        HearProblem.NO_SPEECH_SERVICE -> tr("This phone has no speech service. Type what they said instead.")
    }
    else -> null
}

/** The important questions nobody asked yet. The app can ask them aloud, by itself when the talk goes quiet (spec section 19). */
@Composable
private fun StillToAsk(important: List<ImportantQuestion>, autoAsk: Boolean, busy: Boolean, session: SessionViewModel) {
    var noVoice by remember { mutableStateOf(false) }
    val next = important.firstOrNull { !it.asked }
    Column(
        Modifier.fillMaxWidth().border(1.dp, RuleLine, FormShape).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(tr("Ask before you sign"), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        Text(
            tr("{0} of {1} important questions asked", important.count { it.asked }, important.size),
            style = MaterialTheme.typography.bodyLarge,
        )
        if (next != null) {
            Text(next.words, style = MaterialTheme.typography.titleLarge)
            if (noVoice) {
                Text(
                    tr("The {0} voice is not on this phone. Download it once while you have internet.", Language.current.ownName),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            if (!busy) SecondButton(tr("Ask it for me"), { noVoice = !session.askNextImportant() })
            Row(
                Modifier.fillMaxWidth().heightIn(min = 64.dp)
                    .toggleable(value = autoAsk, role = Role.Switch, onValueChange = session::setAutoAsk),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(tr("If I forget, ask by itself when it is quiet"), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Switch(checked = autoAsk, onCheckedChange = null)
            }
        }
    }
}

/**
 * Always true to what is happening (spec section 3): "On this phone" only when neither sound nor words leave
 * it, "Online AI" when the words do, "Online" when the sound does, or "Not listening".
 */
@Composable
private fun ModeBadge(hear: HearState, aiOnline: Boolean) {
    val listening = hear as? HearState.Listening
    val (words, color) = when (listening?.mode) {
        SpeechMode.ON_DEVICE -> if (aiOnline) tr("Online AI") to NotFound else tr("On this phone") to StampBlue
        SpeechMode.ONLINE -> tr("Online") to NotFound
        null -> tr("Not listening") to Ink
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
private fun CaptionArea(captions: Captions, hear: HearState?, asking: Boolean) {
    val style = captionStyle(LocalAnekFonts.current)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        captions.done.forEach { Text(it, style = style, color = Ink.copy(alpha = 0.6f)) }
        when {
            captions.now.isNotEmpty() -> Text(captions.now, style = style)
            asking -> Text(tr("Ask your question now."), style = style)
            hear is HearState.Listening && captions.done.isEmpty() ->
                Text(tr("Listening. Ask the salesperson to explain the plan."), style = style)
            hear == HearState.Starting -> Text(tr("Starting the microphone."), style = style)
            hear == HearState.Off && captions.done.isEmpty() -> Text(tr("Not listening"), style = style)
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
        item.byAi?.let { Text(it.foundPromise(), style = MaterialTheme.typography.bodyLarge) }
        onRealReturn?.let { SecondButton(tr("What you really earn"), it) }
        RemoveButton(onRemove)
    }
}

/** The two talk buttons (spec section 19): whose words come next. The chosen one is filled and ticked. */
@Composable
private fun TalkButtons(asking: Boolean, onPick: (Boolean) -> Unit) {
    val both = listOf(tr("Salesperson speaking") to false, tr("I'm asking") to true)
    // Side by side when the words fit, one above the other with large text.
    if (LocalDensity.current.fontScale <= BIG_TEXT) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            both.forEach { (text, ask) -> TalkButton(text, asking == ask, Modifier.weight(if (ask) 1f else 1.35f).fillMaxHeight()) { onPick(ask) } }
        }
    } else {
        Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            both.forEach { (text, ask) -> TalkButton(text, asking == ask, Modifier.fillMaxWidth()) { onPick(ask) } }
        }
    }
}

@Composable
private fun TalkButton(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .heightIn(min = 64.dp)
            .background(if (selected) Ink else Paper, FormShape)
            .border(2.dp, Ink, FormShape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) Tick()
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) Paper else Ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

/** A question from the customer or the app, the salesperson's answer, and the paper's own line. No stamp: stamps are only for promises. */
@Composable
fun QuestionCard(item: AnsweredQuestion, onRemove: (() -> Unit)?) = key("question", item.id) {
    Spacer(Modifier.height(20.dp))
    Column(
        Modifier
            .fillMaxWidth()
            .border(1.dp, RuleLine, FormShape)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .border(2.dp, StampBlue, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 4.dp, bottomStart = 18.dp))
                .padding(horizontal = 18.dp, vertical = 14.dp)
                .semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(if (item.byApp) tr("VaadaCheck asked") else tr("You asked"), style = MaterialTheme.typography.labelLarge, color = StampBlue)
            Text("“${item.question}”", style = MaterialTheme.typography.bodyLarge)
        }
        when {
            item.reply != null -> SpeechBubble(item.reply)
            // Without a remove button this is the receipt: nobody is listening any more.
            item.byApp -> Text(if (onRemove != null) tr("Waiting for the answer.") else tr("No answer was heard."), style = MaterialTheme.typography.bodyLarge)
        }
        Text(
            if (item.searching) tr("AI is looking on the paper.") else item.answer.words,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        item.answer.line?.let { PaperStrip(it) }
        if (!item.byApp && item.aiLine != null && item.answer.line == item.aiLine) {
            Text(tr("AI found this line. Check it on the paper."), style = MaterialTheme.typography.bodyLarge)
        }
        onRemove?.let { RemoveButton(it) }
    }
}

@Composable
private fun RemoveButton(onRemove: () -> Unit) {
    TextButton(onClick = onRemove, modifier = Modifier.heightIn(min = 56.dp), shape = FormShape) {
        Text(
            tr("Heard wrongly? Remove"),
            style = MaterialTheme.typography.labelLarge.copy(textDecoration = TextDecoration.Underline),
            color = StampBlue,
        )
    }
}

/** Spoken words: a solid blue speech bubble, so "said" never looks like "written" (spec section 8). */
@Composable
fun SpeechBubble(text: String, label: String = tr("They said")) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(StampBlue, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 4.dp))
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = Paper.copy(alpha = 0.85f))
        Text("“$text”", style = MaterialTheme.typography.bodyLarge, color = Paper)
    }
}

@Composable
private fun TypeBox(question: Boolean, onCheck: (String) -> Unit, onClose: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text(if (question) tr("What do you want to ask?") else tr("What did they say?"), style = MaterialTheme.typography.bodyLarge) },
        textStyle = MaterialTheme.typography.bodyLarge,
        minLines = 2,
        modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Paper, unfocusedContainerColor = Paper,
            focusedBorderColor = StampBlue, unfocusedBorderColor = StampBlue,
            focusedLabelColor = StampBlue, unfocusedLabelColor = Ink,
        ),
    )
    MainButton(if (question) tr("Find it on the paper") else tr("Check what they said")) {
        onCheck(text)
        text = ""
    }
    TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = FormShape) {
        Text(tr("Close typing"), style = MaterialTheme.typography.labelLarge, color = StampBlue)
    }
}
