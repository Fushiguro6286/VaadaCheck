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
    fun onlyLinesAboutTheProductGoOnline() {
        val person = listOf(
            "Customer Name: Kamala Devi", "Name: Kamala Devi", "Nominee: Ravi Kumar", "Full Name", "Kamala Devi", "Address: 12 MG Road",
            "Flat 4, Shanti Nagar", "Pune", "Account No 4455", "Policy number: 77881", "नाम: कमला देवी", "कमला देवी",
            "Policy holder Ravi Kumar", "Depositor Ravi Kumar", "Life Assured Ravi Kumar", "New Market, Pune", "दरबार गली", "दिनेश कुमार",
            "Nominee", "पता: 12 गांधी रोड", "Pune 411001",
            "Nominee details", "Sl Name Age Share", "Ravi Kumar 45 years 100%", "Sita Devi, 41 years, sister, 50%", "रवि कुमार 45 वर्ष 100%", "रवि कुमार शर्मा 45 वर्ष पुत्र हिस्सा 100%", "संतोष पाटील 45 वर्षे भाऊ वाटा 50%",
        )
        val product = listOf("Policy term: 20 years", "Premium allocation charge: 5%", "ब्याज दर: 7.1%", "You get 90% of it back after 5 full years")
        val lines = (person + product).mapIndexed { i, t -> DocLine(i, t) }
        assertEquals(product.joinToString("\n", postfix = "\n"), AiTasks.paperText(lines, 1000))
        assertTrue(AiTasks.paperText(paper, 200).length <= 200)
        assertTrue("lines near the question come first", AiTasks.paperText(paper, 1000, listOf(lockIn)).startsWith(lockIn.text))
    }

    @Test
    fun sentencesWithSomebodysDetailsStayOnThePhone() {
        listOf("My account number is 4455", "मेरा नाम कमला है", "Aapka OTP bataiye", "Write your address here", "Mera naam Kamala hai", "मेरा पता: पुणे")
            .forEach { assertFalse(it, AiTasks.mayGoOnline(it)) }
        listOf("It is government backed, nothing can go wrong", "इसमें कोई जोखिम नहीं है", "What happens to the bonus?")
            .forEach { assertTrue(it, AiTasks.mayGoOnline(it)) }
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
