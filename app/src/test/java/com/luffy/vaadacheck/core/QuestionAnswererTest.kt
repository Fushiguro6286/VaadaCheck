package com.luffy.vaadacheck.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestionAnswererTest {
    private val life = Fixtures.SAMPLE_LIFE
    private val lifeFacts = DocumentAnalyzer.analyze(life)
    private fun onLife(q: String) = QuestionAnswerer.answer(q, lifeFacts, life)

    /** Each question, and words that must be in the line that answers it. All three forms: English, Hinglish, Devanagari. */
    @Test
    fun commonQuestionsPointAtTheRightLine() {
        val cases = listOf(
            "Is this an FD or insurance?" to "life insurance policy",
            "Kya yeh FD hai?" to "life insurance policy",
            "क्या यह एफडी है" to "life insurance policy",
            "For how many years must I pay?" to "payment term: 10",
            "Kitne saal paisa bharna hai?" to "payment term: 10",
            "कितने साल पैसा देना है" to "payment term: 10",
            "How much do I have to pay every year?" to "₹1,00,000",
            "Premium kitna hai?" to "₹1,00,000",
            "कितना प्रीमियम देना है" to "₹1,00,000",
            "How much will I get at the end?" to "₹20,00,000",
            "Aakhir mein kitna milega?" to "₹20,00,000",
            "When will I get my money?" to "Policy term: 20",
            "पैसा कब मिलेगा" to "Policy term: 20",
            "Is the return guaranteed?" to "not guaranteed",
            "Guarantee hai kya?" to "not guaranteed",
            "इसमें गारंटी है क्या" to "not guaranteed",
            "What do I get back if I stop after two years?" to "Lock-in period",
            "Beech mein paise nikaal sakte hain?" to "Lock-in period",
            "बीच में पैसे निकाल सकते हैं क्या" to "Lock-in period",
            "Is there any life cover?" to "Life cover",
            "Who is the nominee?" to "nominee gets",
            "नॉमिनी को क्या मिलेगा" to "nominee gets",
            "What is the UIN?" to "999N000V01",
        )
        val wrong = cases.filterNot { (q, expected) -> onLife(q).line?.text?.contains(expected) == true }
        assertEquals(wrong.joinToString { "${it.first} -> ${onLife(it.first).line?.text}" }, 0, wrong.size)
    }

    @Test
    fun everyAnswerQuotesALineOfThePaper() =
        listOf("Is this an FD?", "Who is the nominee?", "Is it guaranteed?").forEach { assertTrue(onLife(it).line in life) }

    @Test
    fun whatThePaperDoesNotSayIsNotFound() = listOf(
        "Is there tax on this?", "Can my son open the locker?", "How are you today?", "क्या टैक्स लगेगा", "What?", "",
    ).forEach { assertEquals(it, PaperAnswer(QuestionAnswerer.NOT_FOUND, null), onLife(it)) }

    /** A question about a fact the paper does not have must not be answered from some other line. */
    @Test
    fun missingFactIsNotFound() {
        val brochure = Fixtures.UNCLEAR_BROCHURE
        val a = QuestionAnswerer.answer("How much will I get at the end?", DocumentAnalyzer.analyze(brochure), brochure)
        assertEquals(PaperAnswer(QuestionAnswerer.NOT_FOUND, null), a)
    }

    @Test
    fun unclearPaper_saysNotSure() {
        val brochure = Fixtures.UNCLEAR_BROCHURE
        val a = QuestionAnswerer.answer("Is this an FD?", DocumentAnalyzer.analyze(brochure), brochure)
        assertEquals("Not sure. Ask the bank.", a.words)
        assertNull(a.line)
    }

    @Test
    fun noPaperYet() = assertEquals(PaperAnswer(QuestionAnswerer.NO_DOCUMENT, null), QuestionAnswerer.answer("Is this an FD?", null))

    @Test
    fun linesForTheNewImportantQuestions() {
        val paper = listOf(
            "Policy administration charges", "Premium allocation charge: 5% of the premium", "Free look period: 30 days from receipt",
            "Nominee: to be filled in", "Deposits are insured by DICGC up to 5 lakh rupees",
        ).mapIndexed { i, t -> DocLine(i + 1, t) }
        val facts = DocumentAnalyzer.analyze(paper)
        fun page(q: String) = QuestionAnswerer.answer(q, facts, paper).line?.page
        assertEquals("a line with a number beats a heading", 2, page("What charges are cut from my money?"))
        assertEquals(3, page("If I change my mind, how many days do I have to cancel?"))
        assertEquals(4, page("Who is the nominee on this form?"))
        assertEquals(5, page("Is this deposit insured by DICGC?"))
    }

    @Test
    fun aPromiseIsNotAQuestion() {
        listOf("Sir, 12% guaranteed milega.", "You can withdraw any time, no charges.", "सर 12% गारंटीड मिलेगा", "Sirf teen saal paisa bharna hai.")
            .forEach { assertNull(it, QuestionAnswerer.topicAsked(it)) }
        assertEquals(Topic.RETURNS, QuestionAnswerer.topicAsked("Guarantee hai kya"))
        assertEquals(Topic.PAY_YEARS, QuestionAnswerer.topicAsked("कितने साल पैसा देना है"))
    }

    @Test
    fun questionsFitTheKindOfPaper() {
        assertTrue(keyQuestions(DocType.FD).any { it.topic == Topic.INSURED } && keyQuestions(DocType.FD).none { it.topic == Topic.PAY_YEARS })
        assertEquals(keyQuestions(DocType.INSURANCE), keyQuestions(null))
    }

    @Test
    fun readAloud() {
        assertEquals("The paper says, on page 3: Premium payment term: 10 years. You must pay every year for 10 years.", onLife("How many years must I pay?").spoken())
        assertEquals("The paper says, on page 5: ${life.first { "guaranteed" in it.text }.text}", onLife("Is it guaranteed?").spoken())
        assertEquals(QuestionAnswerer.NOT_FOUND, onLife("Is there tax on this?").spoken())
    }
}
