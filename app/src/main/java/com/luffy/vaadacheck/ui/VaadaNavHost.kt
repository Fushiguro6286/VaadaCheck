package com.luffy.vaadacheck.ui

import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.luffy.vaadacheck.scan.DocumentScanner

object Routes {
    const val HOME = "home"
    const val PAPER = "paper"
    const val CONSENT = "consent"
    const val LISTEN = "listen"
    const val SAMPLE = "sample"
    const val QUESTIONS = "questions"
    const val REAL_RETURN = "real-return"
    const val RECEIPT = "receipt"
    const val DIAGNOSTICS = "diagnostics"
    const val LANGUAGE = "language"
    const val AI = "ai"
}

@Composable
fun VaadaNavHost(session: SessionViewModel = viewModel()) {
    val nav = rememberNavController()
    val activity = LocalActivity.current
    fun showPaper() = nav.navigate(Routes.PAPER) {
        popUpTo(Routes.HOME)
        launchSingleTop = true
    }

    // Cancelled scan: the scanner closes and the user is back where they were.
    val scanLauncher = rememberLauncherForActivityResult(StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            session.readScan(DocumentScanner.pageUris(result.data))
            showPaper()
        }
    }
    val startScan: () -> Unit = {
        if (activity == null) {
            session.scannerFailed()
            showPaper()
        } else {
            DocumentScanner.client().getStartScanIntent(activity)
                .addOnSuccessListener { scanLauncher.launch(IntentSenderRequest.Builder(it).build()) }
                .addOnFailureListener {
                    session.scannerFailed()
                    showPaper()
                }
        }
    }

    val pdfLauncher = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) {
            session.readPdf(uri)
            showPaper()
        }
    }

    // Words may go to the online AI only after the user agreed, so the first paper or talk waits for that answer.
    var afterAnswer by remember { mutableStateOf<(() -> Unit)?>(null) }
    fun withAiAnswer(next: () -> Unit) {
        if (session.mustAskAboutOnlineAi()) {
            afterAnswer = next
            nav.navigate(Routes.AI)
        } else {
            next()
        }
    }

    NavHost(navController = nav, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                onScan = { withAiAnswer(startScan) },
                onListen = { withAiAnswer { nav.navigate(Routes.CONSENT) } },
                onSample = { withAiAnswer { nav.navigate(Routes.SAMPLE) } },
                onPdf = { withAiAnswer { pdfLauncher.launch(arrayOf("application/pdf")) } },
                onLanguage = { nav.navigate(Routes.LANGUAGE) },
                onAi = {
                    afterAnswer = null
                    nav.navigate(Routes.AI)
                },
                onDiagnostics = { nav.navigate(Routes.DIAGNOSTICS) },
            )
        }
        // Every other screen is built again when it opens, so it always shows the language chosen here.
        composable(Routes.LANGUAGE) {
            LanguageScreen(onPick = {
                session.setLanguage(it)
                nav.popBackStack(Routes.HOME, inclusive = false)
            })
        }
        composable(Routes.AI) {
            AiScreen(session, onDone = {
                nav.popBackStack(Routes.HOME, inclusive = false)
                afterAnswer?.invoke()
                afterAnswer = null
            })
        }
        composable(Routes.DIAGNOSTICS) { DiagnosticsScreen(session) }
        composable(Routes.SAMPLE) {
            SampleScreen(onPick = {
                session.readSample(it)
                showPaper()
            })
        }
        composable(Routes.PAPER) {
            val state by session.doc.collectAsStateWithLifecycle()
            val important by session.important.collectAsStateWithLifecycle()
            val aiOnline by session.aiOnline.collectAsStateWithLifecycle()
            PaperScreen(
                state = state,
                important = important,
                aiOnline = aiOnline,
                onScan = startScan,
                onSample = { nav.navigate(Routes.SAMPLE) },
                onListen = { nav.navigate(Routes.CONSENT) },
                onDeleteEverything = {
                    session.deleteEverything()
                    nav.popBackStack(Routes.HOME, inclusive = false)
                },
                onQuestions = { nav.navigate(Routes.QUESTIONS) },
                onRealReturn = { nav.navigate(Routes.REAL_RETURN) },
            )
        }
        // Consent is asked every time, before the microphone starts.
        composable(Routes.CONSENT) {
            val choice by session.onlineChoice.collectAsStateWithLifecycle()
            ConsentScreen(
                mayGoOnline = session.onlineAiConfigured && choice == true,
                onAgreed = { nav.navigate(Routes.LISTEN) { popUpTo(Routes.CONSENT) { inclusive = true } } },
                onDecline = { nav.popBackStack() },
            )
        }
        composable(Routes.LISTEN) {
            ListenScreen(
                session,
                onScan = startScan,
                onRealReturn = { nav.navigate(Routes.REAL_RETURN) },
                onReceipt = { nav.navigate(Routes.RECEIPT) { popUpTo(Routes.RECEIPT) { inclusive = true } } },
            )
        }
        composable(Routes.QUESTIONS) {
            val important by session.important.collectAsStateWithLifecycle()
            QuestionsScreen(important)
        }
        composable(Routes.REAL_RETURN) {
            val doc by session.doc.collectAsStateWithLifecycle()
            val promises by session.promises.collectAsStateWithLifecycle()
            RealReturnScreen(
                facts = (doc as? DocState.Ready)?.facts,
                promisedRate = promises.mapNotNull { it.result.promise.rate }.maxOrNull(),
                onReceipt = { nav.navigate(Routes.RECEIPT) { popUpTo(Routes.RECEIPT) { inclusive = true } } },
            )
        }
        composable(Routes.RECEIPT) {
            val promises by session.promises.collectAsStateWithLifecycle()
            val confirmations by session.confirmations.collectAsStateWithLifecycle()
            val questions by session.questions.collectAsStateWithLifecycle()
            ReceiptScreen(session, promises, confirmations, questions, onListen = { nav.navigate(Routes.CONSENT) })
        }
    }
}
