package com.luffy.vaadacheck.ai

import com.luffy.vaadacheck.core.DocLine
import com.luffy.vaadacheck.core.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiTasksTest {
    private val paper = Fixtures.SAMPLE_LIFE
    private val lockIn = paper.first { it.text.startsWith("Lock-in period") }

    @Test
    fun personalNumbersNeverLeaveThePhone() {
        assertEquals("call [hidden] or [hidden]", AiTasks.hidePersonal("call 98765 43210 or a.b@bank.in"))
        assertEquals("Aadhaar [hidden], PAN [hidden]", AiTasks.hidePersonal("Aadhaar 1234 5678 9012, PAN ABCDE1234F"))
        assertEquals("[hidden] [hidden] [hidden] [hidden]", AiTasks.hidePersonal("A1234567 ABC1234567 ABCDE 1234 F 1234.5678.9012"))
        assertEquals("amounts stay", "₹20,00,000 after 20 years, 7.1%", AiTasks.hidePersonal("₹20,00,000 after 20 years, 7.1%"))
    }

    @Test
    fun linesWithSomebodysDetailsAreLeftOut() {
        val lines = listOf(DocLine(1, "Customer Name: Kamala Devi"), DocLine(1, "Address: 12 MG Road"), DocLine(2, "Nominee Name"), DocLine(2, "Ravi Kumar"), DocLine(2, "Account No 4455"), DocLine(1, "Policy term: 20 years"))
        assertEquals("Policy term: 20 years\n", AiTasks.paperText(lines, 1000))
        assertTrue(AiTasks.paperText(paper, 200).length <= 200)
        assertTrue("lines near the question come first", AiTasks.paperText(paper, 1000, listOf(lockIn)).startsWith(lockIn.text))
    }

    @Test
    fun onlyALineThatIsReallyOnThePaperCounts() {
        assertEquals(lockIn, AiTasks.readLine("""{"quote": "${lockIn.text}"}""", paper))
        assertNull(AiTasks.readLine("""{"quote": "You can withdraw any time"}""", paper))
        assertNull("too short to prove anything", AiTasks.readLine("""{"quote": "years"}""", paper))
        assertNull(AiTasks.readLine("""{"quote": null}""", paper))
        assertNull(AiTasks.readLine("Sorry, I can't help.", paper))
    }

    @Test
    fun suggestedQuestionsNeedARealLineAndOurTone() {
        val reply = """{"q1": "When can I take my money out?", "quote1": "${lockIn.text}",
            "q2": "Is there a hidden fee somewhere?", "quote2": "A line that is not there",
            "q3": "Is this plan a scam or not?", "quote3": "${paper.last().text}"}"""
        assertEquals(listOf(SuggestedQuestion("When can I take my money out?", lockIn)), AiTasks.readQuestions(reply, paper))
        assertEquals(emptyList<SuggestedQuestion>(), AiTasks.readQuestions("not json", paper))
    }

    @Test
    fun hindiEscapesInTheReplyAreRead() {
        assertEquals(mapOf("q" to "क्या"), FlatJson.parse("{\"q\": \"\\u0915\\u094d\\u092f\\u093e\"}"))
        assertNull(FlatJson.parse("{\"q\": \"\\u09\"}"))
    }

    @Test
    fun theInstructionsAskForJson() {
        // The online service refuses its JSON mode when the instruction does not say JSON.
        listOf(AiTasks.FIND_LINE, AiTasks.suggestQuestions("Hindi", listOf("X?")), GemmaPromiseFinder.INSTRUCTION).forEach { assertTrue(it.contains("JSON")) }
        assertFalse(AiTasks.suggestQuestions("Hindi", emptyList()).contains("{0}"))
    }
}
