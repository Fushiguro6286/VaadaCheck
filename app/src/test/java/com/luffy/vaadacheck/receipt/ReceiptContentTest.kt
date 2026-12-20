package com.luffy.vaadacheck.receipt

import com.luffy.vaadacheck.core.DocumentAnalyzer
import com.luffy.vaadacheck.core.Fixtures
import com.luffy.vaadacheck.core.PaperAnswer
import com.luffy.vaadacheck.core.PromiseChecker
import com.luffy.vaadacheck.core.PromiseFinder
import com.luffy.vaadacheck.core.QuestionAnswerer
import com.luffy.vaadacheck.core.formatYearlyRate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptContentTest {
    private val facts = DocumentAnalyzer.analyze(Fixtures.SAMPLE_LIFE)
    private val demo = PromiseFinder.find("Sir this is just like an FD, 12% guaranteed milega")
        .map { PromiseChecker.check(it, facts) }

    @Test
    fun demoReceiptHasStatusPageAndConfirmation() {
        val text = ReceiptContent.build("17 Dec 2026 at 9:15 AM", facts, demo.map { ReceiptItem(it, false) })
            .joinToString("\n") { it.text }
        assertTrue(text.contains("Made on 17 Dec 2026 at 9:15 AM"))
        assertTrue(text.contains("The paper: This is NOT an FD. It is insurance."))
        assertTrue(text.contains("CONTRADICTED. The paper says the returns are not guaranteed."))
        assertTrue(text.contains("Written on page 5: “Returns are not guaranteed."))
        assertTrue(text.contains("Written on page 1:"))
        assertEquals(2, Regex("did not confirm this promise").findAll(text).count())
        listOf("fraud", "scam", "don't buy").forEach { assertFalse(text.lowercase().contains(it)) }
    }

    @Test
    fun noPaperAndNoPromisesSayBothPlainly() {
        val text = ReceiptContent.build("now", null, emptyList()).joinToString("\n") { it.text }
        assertTrue(text.contains("No paper was scanned."))
        assertTrue(text.contains("No promises were heard."))
    }

    @Test
    fun notAskedIsNotShownAsConfirmed() {
        val text = ReceiptContent.build("now", facts, listOf(ReceiptItem(demo.first(), null))).joinToString("\n") { it.text }
        assertTrue(text.contains("was not asked."))
        assertFalse(text.contains("confirmed this promise"))
    }

    @Test
    fun theConversationIsInTheReceipt() {
        val q = "What do I get back if I stop after two years?"
        val answer = QuestionAnswerer.answer(q, facts, Fixtures.SAMPLE_LIFE)
        val text = ReceiptContent.build(
            "now", facts, emptyList(),
            questions = listOf(ReceiptQuestion(q, answer, byApp = true, reply = "Aapko sab paisa wapas milega"), ReceiptQuestion("Is there tax?", PaperAnswer(QuestionAnswerer.NOT_FOUND, null), byApp = false, reply = null)),
            notAsked = listOf("What charges are cut from my money?"),
        ).joinToString("\n") { it.text }
        assertTrue(text, text.contains("VaadaCheck asked: “$q”\nThey said: “Aapko sab paisa wapas milega”\nWritten on page 5:"))
        assertTrue(text, text.contains("You asked: “Is there tax?”\nNot found on the paper."))
        assertTrue(text, text.contains("Important questions nobody asked\n- What charges are cut from my money?"))
    }

    @Test
    fun sampleRealReturnShowsAsFourPointFive() = assertEquals("4.5% a year", formatYearlyRate(4.52))
}
