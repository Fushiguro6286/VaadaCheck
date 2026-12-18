package com.luffy.vaadacheck.scan

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.luffy.vaadacheck.MainActivity
import androidx.test.platform.app.InstrumentationRegistry
import com.google.mlkit.vision.common.InputImage
import com.luffy.vaadacheck.core.DocType
import com.luffy.vaadacheck.core.DocumentAnalyzer
import com.luffy.vaadacheck.core.Promise
import com.luffy.vaadacheck.core.PromiseChecker
import com.luffy.vaadacheck.core.PromiseType
import com.luffy.vaadacheck.core.plainTitle
import com.luffy.vaadacheck.core.word
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Real public FD and insurance papers (spec section 19), read on the phone exactly like "Try a sample":
 * each PDF page becomes an image, ML Kit reads it, the fixed rules decide. The PDFs are never in git:
 * copy them into the app's files/real-docs with adb first (README). Skipped when the folder is missing.
 *
 * The file name says the right answer: "ins-..." is insurance, "fd-..." is a fixed deposit.
 * Writes report.txt and the words read from each paper (*.ocr.txt) next to the PDFs, for checking by hand.
 */
@RunWith(AndroidJUnit4::class)
class RealPaperTest {
    @Test
    // On a worker thread: on the test runner's own thread ML Kit's replies never arrived (stuck on page 6 of one form).
    fun realPapersGetTheRightAnswer() = runBlocking(Dispatchers.Default) {
        val dir = File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "real-docs")
        // One paper per run when the "pdf" argument is given, so each paper gets a fresh process.
        val only = InstrumentationRegistry.getArguments().getString("pdf")
        val pdfs = dir.listFiles { f -> f.extension == "pdf" && (only == null || f.name == only) }?.sortedBy { it.name }.orEmpty()
        assumeTrue("No real papers on this phone", pdfs.isNotEmpty())
        // Keep the app on screen: this vivo phone freezes a process with no visible screen (cgroup.freeze = 1),
        // which stopped the reading half-way. A customer always has the app on screen while it reads.
        val screen = ActivityScenario.launch(MainActivity::class.java)

        val promises = listOf(
            Promise(PromiseType.LIKE_FD, "test", null, null),
            Promise(PromiseType.GUARANTEED_RETURN, "test", 12.0, null),
            Promise(PromiseType.WITHDRAW_ANYTIME, "test", null, null),
            Promise(PromiseType.LIFE_COVER, "test", null, null),
        )
        // Watchdog: when no page finishes for 40 s, write every thread's stack, to see where reading stops.
        val lastStep = java.util.concurrent.atomic.AtomicLong(System.currentTimeMillis())
        Thread {
            while (true) {
                Thread.sleep(5_000)
                if (System.currentTimeMillis() - lastStep.get() > 40_000) {
                    File(dir, "stacks.txt").writeText(Thread.getAllStackTraces().entries.joinToString("\n\n") { (t, st) ->
                        "${t.name} ${t.state}\n" + st.joinToString("\n") { "    at $it" }
                    })
                    return@Thread
                }
            }
        }.apply { isDaemon = true }.start()
        val report = StringBuilder()
        val wrong = mutableListOf<String>()
        TextReader().use { reader ->
            for (pdf in pdfs) {
                val expected = when {
                    pdf.name.startsWith("ins-") -> DocType.INSURANCE
                    pdf.name.startsWith("fd-") -> DocType.FD
                    else -> null
                }
                val start = System.currentTimeMillis()
                val progress = File(dir, "progress.txt")
                val stuck = mutableListOf<Int>()
                // The document scanner takes at most 10 pages, so a customer's scan is never longer.
                val lines = forEachPdfPage(pdf, maxPages = 10) { i, count, page ->
                    progress.appendText("${pdf.name} page ${i + 1}/$count start ${System.currentTimeMillis() - start} ms\n")
                    // A page that takes over a minute is reported, not waited for forever.
                    (withTimeoutOrNull(60_000) { reader.readPage(InputImage.fromBitmap(page, 0), i + 1) } ?: emptyList<com.luffy.vaadacheck.core.DocLine>().also { stuck += i + 1 })
                        .also { progress.appendText("  done, ${it.size} lines\n"); lastStep.set(System.currentTimeMillis()) }
                }
                val ms = System.currentTimeMillis() - start
                val all = lines.flatten()
                File(dir, "${pdf.nameWithoutExtension}.ocr.txt").writeText(all.joinToString("\n") { "${it.page}\t${it.text}" })
                val facts = DocumentAnalyzer.analyze(all)
                val ok = expected == null || facts.type == expected
                if (!ok) wrong += "${pdf.name}: expected $expected, got ${facts.type}"

                report.appendLine("## ${pdf.name}: ${if (ok) "RIGHT" else "WRONG"} (expected $expected)")
                report.appendLine("Pages: ${lines.size}, read in ${ms / 1000.0} s, ${all.size} lines" + if (stuck.isEmpty()) "" else ", pages not read in 60 s: $stuck")
                report.appendLine("Answer: ${facts.type}")
                facts.typeEvidence.forEach { report.appendLine("  proof p${it.page}: ${it.text}") }
                fun <T> fact(name: String, f: com.luffy.vaadacheck.core.Fact<T>?) =
                    report.appendLine("$name: ${f?.let { "${it.value} (p${it.source.page}: ${it.source.text})" } ?: "-"}")
                fact("Payment years", facts.paymentYears)
                fact("Policy years", facts.policyYears)
                fact("Yearly payment", facts.yearlyPayment)
                fact("Maturity amount", facts.maturityAmount)
                fact("Guaranteed rate", facts.guaranteedRate)
                listOf(
                    "Not guaranteed" to facts.notGuaranteed, "Lock-in" to facts.lockIn,
                    "Free withdrawal" to facts.freeWithdrawal, "Life cover" to facts.lifeCover,
                ).forEach { (name, l) -> report.appendLine("$name: ${l?.let { "p${it.page}: ${it.text}" } ?: "-"}") }
                promises.forEach {
                    val r = PromiseChecker.check(it, facts)
                    report.appendLine("If they say \"${it.plainTitle()}\": ${r.status.word()} ${r.evidence?.let { e -> "(p${e.page}: ${e.text})" } ?: ""}")
                }
                report.appendLine()
            }
        }
        report.appendLine("${pdfs.size - wrong.size} of ${pdfs.size} papers right")
        screen.close()
        File(dir, if (only == null) "report.txt" else "report-${only.removeSuffix(".pdf")}.txt").writeText(report.toString())
        assertTrue(wrong.joinToString("; "), wrong.isEmpty())
    }
}
