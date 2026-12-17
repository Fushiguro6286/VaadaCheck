package com.luffy.vaadacheck.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class DocumentTypeTest(private val name: String, private val lines: List<DocLine>, private val expected: DocType) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun data() = Fixtures.ALL.map { (name, v) -> arrayOf(name, v.first, v.second) }
    }

    @Test
    fun type() = assertEquals(expected, DocumentAnalyzer.analyze(lines).type)
}

class DocumentAnalyzerTest {
    @Test
    fun specTarget_atLeast9Of10() {
        val right = Fixtures.ALL.count { (_, v) -> DocumentAnalyzer.analyze(v.first).type == v.second }
        println("DocumentAnalyzer: $right/10 documents typed correctly")
        assertTrue(right >= 9)
    }

    @Test
    fun sampleLife_allFactsWithTheirPages() {
        val f = DocumentAnalyzer.analyze(Fixtures.SAMPLE_LIFE)
        assertEquals(DocType.INSURANCE, f.type)
        assertEquals(1, f.typeEvidence.first().page)
        assertEquals("Sample Life Assured Savings Plan is a life insurance policy.", f.typeEvidence.first().text)
        assertEquals(10, f.paymentYears!!.value)
        assertEquals(3, f.paymentYears!!.source.page)
        assertEquals(20, f.policyYears!!.value)
        assertEquals(1_00_000L, f.yearlyPayment!!.value)
        assertEquals(4, f.yearlyPayment!!.source.page)
        assertEquals(20_00_000L, f.maturityAmount!!.value)
        assertEquals(4, f.maturityAmount!!.source.page)
        assertNull(f.guaranteedRate)
        assertEquals(5, f.notGuaranteed!!.page)
        assertEquals(5, f.lockIn!!.page)
        assertNull(f.freeWithdrawal)
        assertEquals(2, f.lifeCover!!.page)
    }

    @Test
    fun sampleBank_facts() {
        val f = DocumentAnalyzer.analyze(Fixtures.SAMPLE_BANK)
        assertEquals(DocType.FD, f.type)
        assertEquals(7.10, f.guaranteedRate!!.value, 1e-9)
        assertEquals(1_23_500L, f.maturityAmount!!.value)
        assertEquals("Premature withdrawal is allowed with a penalty of 1%.", f.lockIn!!.text)
        assertNull(f.lifeCover)
        assertNull(f.notGuaranteed)
    }

    @Test
    fun notAFixedDeposit_countsForInsurance_andIsShownFirst() {
        val f = DocumentAnalyzer.analyze(Fixtures.ENDOWMENT_NOT_FD)
        assertEquals(DocType.INSURANCE, f.type)
        assertEquals("This policy is not a fixed deposit and is not covered by DICGC.", f.typeEvidence.first().text)
    }

    @Test
    fun hindiFacts() {
        val f = DocumentAnalyzer.analyze(Fixtures.JEEVAN_HINDI)
        assertEquals(12, f.paymentYears!!.value)
        assertEquals(15, f.policyYears!!.value)
        assertEquals(25_000L, f.yearlyPayment!!.value)
        assertEquals(1, f.lifeCover!!.page)
        val ulip = DocumentAnalyzer.analyze(Fixtures.ULIP_HINDI)
        assertEquals(7, ulip.paymentYears!!.value)
        assertEquals(3, ulip.lockIn!!.page)
        assertEquals("Returns are subject to market risks.", ulip.notGuaranteed!!.text)
        val fd = DocumentAnalyzer.analyze(Fixtures.FD_HINDI)
        assertEquals(7.25, fd.guaranteedRate!!.value, 1e-9)
        assertEquals(2, fd.lockIn!!.page)
    }

    @Test
    fun freeWithdrawalIsNotALockIn() {
        val f = DocumentAnalyzer.analyze(Fixtures.TERM_DEPOSIT_SENIOR)
        assertEquals("No penalty on premature withdrawal for senior citizens.", f.freeWithdrawal!!.text)
        assertNull(f.lockIn)
    }

    @Test
    fun twoLinesDisagree_factIsLeftEmpty() {
        val f = DocumentAnalyzer.analyze(
            Fixtures.doc(
                """
                --- page 1
                Life insurance policy. Premium payment term: 10 years
                --- page 2
                Premium payment term: 12 years
                Annual premium: ₹1,00,000
                """
            )
        )
        assertNull(f.paymentYears)
        assertEquals(1_00_000L, f.yearlyPayment!!.value)
    }

    @Test
    fun tableRowSplitByOcr_readsTheNextLine() {
        val f = DocumentAnalyzer.analyze(
            Fixtures.doc(
                """
                --- page 1
                Life insurance policy
                Premium payment term
                10 years
                """
            )
        )
        assertEquals(10, f.paymentYears!!.value)
        assertEquals("Premium payment term", f.paymentYears!!.source.text)
    }

    @Test
    fun emptyDocument_isUnsure() {
        val f = DocumentAnalyzer.analyze(emptyList())
        assertEquals(DocType.UNSURE, f.type)
        assertTrue(f.typeEvidence.isEmpty())
    }
}
