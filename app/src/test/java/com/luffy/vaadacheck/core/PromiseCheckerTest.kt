package com.luffy.vaadacheck.core

import com.luffy.vaadacheck.core.PromiseType.FORCED_ADDON
import com.luffy.vaadacheck.core.PromiseType.GUARANTEED_RETURN
import com.luffy.vaadacheck.core.PromiseType.LIFE_COVER
import com.luffy.vaadacheck.core.PromiseType.LIKE_FD
import com.luffy.vaadacheck.core.PromiseType.SHORT_PAYMENT
import com.luffy.vaadacheck.core.PromiseType.WITHDRAW_ANYTIME
import com.luffy.vaadacheck.core.Status.CONTRADICTED
import com.luffy.vaadacheck.core.Status.NOT_FOUND
import com.luffy.vaadacheck.core.Status.WRITTEN
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PromiseCheckerTest {
    private val life = DocumentAnalyzer.analyze(Fixtures.SAMPLE_LIFE)
    private val bank = DocumentAnalyzer.analyze(Fixtures.SAMPLE_BANK)
    private val unsure = DocumentAnalyzer.analyze(Fixtures.UNCLEAR_BROCHURE)

    private fun p(type: PromiseType, rate: Double? = null, years: Int? = null, doubles: Boolean = false) =
        Promise(type, "said", rate, years, doubles)

    private fun check(promise: Promise, facts: DocumentFacts?) = PromiseChecker.check(promise, facts)

    @Test
    fun noDocument_everythingNotFound() {
        PromiseType.entries.forEach {
            val r = check(p(it, rate = 12.0, years = 3), null)
            assertEquals(NOT_FOUND, r.status)
            assertEquals("Scan the paper to check this", r.explanation)
            assertNull(r.evidence)
        }
    }

    @Test
    fun likeFd() {
        check(p(LIKE_FD), life).let { assertEquals(CONTRADICTED, it.status); assertEquals(1, it.evidence!!.page) }
        assertEquals(WRITTEN, check(p(LIKE_FD), bank).status)
        assertEquals(NOT_FOUND, check(p(LIKE_FD), unsure).status)
    }

    @Test
    fun guaranteedReturn() {
        check(p(GUARANTEED_RETURN, rate = 12.0), life).let {
            assertEquals(CONTRADICTED, it.status)
            assertEquals(5, it.evidence!!.page) // "Returns are not guaranteed"
        }
        assertEquals(CONTRADICTED, check(p(GUARANTEED_RETURN, rate = 12.0), bank).status) // 7.10% < 12%
        check(p(GUARANTEED_RETURN, rate = 7.0), bank).let {
            assertEquals(WRITTEN, it.status)
            assertEquals("Rate of interest: 7.10% per year", it.evidence!!.text)
        }
        assertEquals(WRITTEN, check(p(GUARANTEED_RETURN), bank).status) // "assured", no number
        assertEquals(NOT_FOUND, check(p(GUARANTEED_RETURN, rate = 12.0), unsure).status)
    }

    @Test
    fun moneyDoubles() {
        assertEquals(CONTRADICTED, check(p(GUARANTEED_RETURN, doubles = true), life).status) // not guaranteed
        val income = DocumentAnalyzer.analyze(Fixtures.GUARANTEED_INCOME) // pays 2,50,000, gets 4,00,000
        check(p(GUARANTEED_RETURN, doubles = true), income).let {
            assertEquals(CONTRADICTED, it.status)
            assertEquals("Guaranteed maturity amount: ₹4,00,000", it.evidence!!.text)
        }
        val doubled = DocumentAnalyzer.analyze(
            Fixtures.doc(
                """
                --- page 1
                Sample Guaranteed Income Insurance Plan, policyholder copy
                Annual premium: ₹50,000
                Premium payment term: 5 years
                Guaranteed maturity amount: ₹5,00,000
                """
            )
        )
        assertEquals(WRITTEN, check(p(GUARANTEED_RETURN, doubles = true), doubled).status)
        assertEquals(NOT_FOUND, check(p(GUARANTEED_RETURN, doubles = true), unsure).status)
    }

    @Test
    fun withdrawAnytime() {
        assertEquals(CONTRADICTED, check(p(WITHDRAW_ANYTIME), life).status)
        assertEquals(CONTRADICTED, check(p(WITHDRAW_ANYTIME), bank).status) // penalty line
        assertEquals(WRITTEN, check(p(WITHDRAW_ANYTIME), DocumentAnalyzer.analyze(Fixtures.TERM_DEPOSIT_SENIOR)).status)
        assertEquals(NOT_FOUND, check(p(WITHDRAW_ANYTIME), unsure).status)
    }

    @Test
    fun shortPayment() {
        check(p(SHORT_PAYMENT, years = 3), life).let {
            assertEquals(CONTRADICTED, it.status)
            assertEquals(3, it.evidence!!.page)
            assertEquals("The paper says you must pay every year for 10 years.", it.explanation)
        }
        assertEquals(WRITTEN, check(p(SHORT_PAYMENT, years = 10), life).status)
        assertEquals(WRITTEN, check(p(SHORT_PAYMENT, years = 12), life).status)
        assertEquals(NOT_FOUND, check(p(SHORT_PAYMENT, years = 3), bank).status)
    }

    @Test
    fun forcedAddon_neverDecided_showsRuleCard() {
        listOf(life, bank, unsure).forEach {
            val r = check(p(FORCED_ADDON), it)
            assertEquals(NOT_FOUND, r.status)
            assertEquals(PromiseChecker.FORCED_ADDON_RULE_CARD, r.explanation)
        }
    }

    @Test
    fun lifeCover() {
        check(p(LIFE_COVER), life).let { assertEquals(WRITTEN, it.status); assertEquals(2, it.evidence!!.page) }
        assertEquals(NOT_FOUND, check(p(LIFE_COVER), bank).status)
    }

    @Test
    fun writtenAlwaysHasALine_andWordsStayNeutral() {
        val banned = listOf("don't buy", "do not buy", "fraud", "scam")
        Fixtures.ALL.forEach { (_, v) ->
            val facts = DocumentAnalyzer.analyze(v.first)
            PromiseType.entries.forEach { type ->
                listOf(null, 5.0, 12.0).forEach { rate ->
                    listOf(null, 1, 3, 20).forEach { years ->
                        listOf(false, true).forEach { doubles ->
                            val r = check(Promise(type, "x", rate, years, doubles), facts)
                            if (r.status == WRITTEN) assertNotNull("WRITTEN without a line: $r", r.evidence)
                            if (r.status == CONTRADICTED) assertNotNull("CONTRADICTED without a line: $r", r.evidence)
                            banned.forEach { word -> assertFalse(r.explanation, r.explanation.lowercase().contains(word)) }
                        }
                    }
                }
            }
        }
    }

    /** Spec section 16, steps 1-3, on the core alone. */
    @Test
    fun demo_sampleLifeAndTheSpokenSentence() {
        val found = PromiseFinder.find("Sir, this is just like an FD, 12% guaranteed.")
        val results = found.map { check(it, life) }
        assertEquals(listOf(CONTRADICTED, CONTRADICTED), results.map { it.status })
        assertEquals(10, life.paymentYears!!.value)
        assertEquals(3, life.paymentYears!!.source.page)
        val rate = ReturnCalculator.yearlyRate(
            life.yearlyPayment!!.value, life.paymentYears!!.value, life.policyYears!!.value, life.maturityAmount!!.value,
        )!!
        assertEquals("4.5", "%.1f".format(java.util.Locale.ROOT, rate))
    }

    @Test
    fun spokenReply_saysThePromiseThenThePapersLineAndPage() {
        val result = check(p(GUARANTEED_RETURN, rate = 12.0), life)
        assertEquals(CONTRADICTED, result.status)
        assertEquals(
            "They said: 12% return, guaranteed. The paper says, on page 5: Returns are not guaranteed. The maturity amount depends on the bonus declared by the company.",
            result.spokenReply(),
        )
    }
}
