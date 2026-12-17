package com.luffy.vaadacheck.core

import com.luffy.vaadacheck.core.Status.CONTRADICTED
import com.luffy.vaadacheck.core.Status.NOT_FOUND
import com.luffy.vaadacheck.core.Status.WRITTEN

/**
 * Fixed rules from spec section 6. These decide every status; nothing else does.
 * WRITTEN and CONTRADICTED always carry the document line they rest on.
 */
object PromiseChecker {
    const val NO_DOCUMENT = "Scan the paper to check this"
    const val FORCED_ADDON_RULE_CARD =
        "From 1 January 2027, RBI rules stop banks from forcing you to buy another product with a loan. " +
            "Ask for this in writing."

    private val guaranteedWord = Regex("guaranteed|guarantee|assured|गारंटीड|गारंटी|सुनिश्चित")

    fun check(p: Promise, facts: DocumentFacts?): CheckResult {
        if (facts == null) return CheckResult(p, NOT_FOUND, null, NO_DOCUMENT)
        fun written(line: DocLine, why: String) = CheckResult(p, WRITTEN, line, why)
        fun contradicted(line: DocLine, why: String) = CheckResult(p, CONTRADICTED, line, why)
        fun notFound(why: String) = CheckResult(p, NOT_FOUND, null, why)

        return when (p.type) {
            PromiseType.LIKE_FD -> {
                val proof = facts.typeEvidence.firstOrNull()
                when {
                    facts.type == DocType.INSURANCE && proof != null ->
                        contradicted(proof, "The paper says this is insurance, not a fixed deposit.")
                    facts.type == DocType.FD && proof != null -> written(proof, "The paper says this is a fixed deposit.")
                    else -> notFound("The paper does not clearly say if this is an FD or insurance. Ask the bank.")
                }
            }

            PromiseType.GUARANTEED_RETURN -> when {
                facts.notGuaranteed != null -> contradicted(facts.notGuaranteed, "The paper says the returns are not guaranteed.")
                p.doubles -> checkDoubles(p, facts)
                facts.guaranteedRate != null -> {
                    val g = facts.guaranteedRate
                    if (p.rate != null && g.value < p.rate) {
                        contradicted(g.source, "The paper guarantees only ${pct(g.value)} a year, not ${pct(p.rate)}.")
                    } else {
                        written(g.source, "The paper guarantees ${pct(g.value)} a year.")
                    }
                }
                else -> notFound("The paper does not mention a guaranteed return.")
            }

            PromiseType.WITHDRAW_ANYTIME -> when {
                facts.lockIn != null -> contradicted(facts.lockIn, "The paper limits taking your money out early.")
                facts.freeWithdrawal != null ->
                    written(facts.freeWithdrawal, "The paper says you can take your money out without a penalty.")
                else -> notFound("The paper does not say you can take your money out at any time.")
            }

            PromiseType.SHORT_PAYMENT -> {
                val docYears = facts.paymentYears
                when {
                    docYears == null || p.years == null -> notFound("The paper does not say for how many years you must pay.")
                    docYears.value > p.years ->
                        contradicted(docYears.source, "The paper says you must pay every year for ${years(docYears.value)}.")
                    else -> written(docYears.source, "The paper says you pay for ${years(docYears.value)}.")
                }
            }

            PromiseType.FORCED_ADDON -> notFound(FORCED_ADDON_RULE_CARD)

            PromiseType.LIFE_COVER ->
                facts.lifeCover?.let { written(it, "The paper mentions life cover.") }
                    ?: notFound("The paper does not mention life cover.")
        }
    }

    /** "Money doubles": compare the guaranteed amount at the end with twice everything paid. */
    private fun checkDoubles(p: Promise, f: DocumentFacts): CheckResult {
        val maturity = f.maturityAmount
        val yearly = f.yearlyPayment
        val payYears = f.paymentYears
        val guaranteed = maturity != null && (
            f.type == DocType.FD || (
                guaranteedWord.containsMatchIn(TextNormalizer.normalize(maturity.source.text)) &&
                    !DocumentAnalyzer.notGuaranteedRe.containsMatchIn(TextNormalizer.normalize(maturity.source.text))
                )
            )
        if (!guaranteed || yearly == null || payYears == null) {
            return CheckResult(p, NOT_FOUND, null, "The paper does not show a guaranteed amount to compare with what you pay.")
        }
        val total = yearly.value * payYears.value
        return if (maturity!!.value < 2 * total) {
            CheckResult(
                p, CONTRADICTED, maturity.source,
                "You pay ${formatRupees(total)} in total. The guaranteed amount at the end is " +
                    "${formatRupees(maturity.value)}. That is not double.",
            )
        } else {
            CheckResult(
                p, WRITTEN, maturity.source,
                "You pay ${formatRupees(total)} in total. The paper guarantees ${formatRupees(maturity.value)} at the end.",
            )
        }
    }

    private fun pct(v: Double) = if (v % 1.0 == 0.0) "${v.toLong()}%" else "$v%"
    private fun years(n: Int) = if (n == 1) "1 year" else "$n years"
}
