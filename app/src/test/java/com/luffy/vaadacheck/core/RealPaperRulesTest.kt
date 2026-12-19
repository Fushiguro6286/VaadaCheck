package com.luffy.vaadacheck.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * The rules on the words the phone read from real public papers (spec section 19). Those words are in
 * real-docs/phone/, which is never in git (RealPaperTest on the phone writes them), so on another
 * computer these tests are skipped. Each check below is a mistake seen on a real paper on 19 Dec.
 */
class RealPaperRulesTest {
    private val dir = File("../real-docs/phone")

    private fun read(name: String): DocumentFacts {
        val f = File(dir, "$name.ocr.txt")
        assumeTrue("$f is only on the developer's computer", f.isFile)
        val lines = f.readLines().filter { '\t' in it }.map { DocLine(it.substringBefore('\t').toInt(), it.substringAfter('\t')) }
        return DocumentAnalyzer.analyze(lines)
    }

    @Test
    fun everyPaperGetsTheRightType() {
        val files = dir.listFiles { f -> f.name.endsWith(".ocr.txt") }.orEmpty()
        assumeTrue(files.isNotEmpty())
        files.forEach {
            val name = it.name.removeSuffix(".ocr.txt")
            val expected = if (name.startsWith("ins-")) DocType.INSURANCE else DocType.FD
            assertEquals(name, expected, read(name).type)
        }
    }

    @Test
    fun longFdTerms_bankPolicyWordsDoNotMakeItUnsure() = assertEquals(DocType.FD, read("fd-ujjivan-terms").type)

    @Test
    fun taxPenaltyIsNotAnEarlyWithdrawalPenalty() {
        val lock = read("fd-ujjivan-terms").lockIn
        assertNotEquals("a tax clause, page 2", 2, lock?.page)
    }

    @Test
    fun handingInTheDepositCertificateIsNotALockIn() {
        val lock = read("fd-ujjivan-terms").lockIn
        assertEquals(false, lock?.text?.contains("certificate", ignoreCase = true))
    }

    @Test
    fun ocrDotInAnAmountIsNotTwentyThreeRupees() = assertNull(read("ins-kotak-guaranteed-savings").maturityAmount?.takeIf { it.value < 1000 })

    @Test
    fun maturityIsNotTakenFromAPremiumLine() {
        val f = read("ins-indiafirst-guaranteed-benefit")
        assertNotEquals(f.yearlyPayment?.value, f.maturityAmount?.value)
    }

    @Test
    fun tableHeaderWithBothTermsGivesNoPolicyYears() = assertNull(read("ins-kotak-guaranteed-savings").policyYears)

    @Test
    fun aMinimumForRidersIsNotThePaymentTerm() = assertNull(read("ins-lic-new-endowment").paymentYears)

    @Test
    fun proofNamesTheProduct_notTheAgents() =
        assertEquals("LIC's NEW ENDOWMENT PLAN", read("ins-lic-new-endowment").typeEvidence.first().text)
}
