package com.luffy.vaadacheck.core

import com.luffy.vaadacheck.core.Status.CONTRADICTED
import com.luffy.vaadacheck.core.Status.NOT_FOUND
import com.luffy.vaadacheck.core.Status.WRITTEN

/**
 * Fixed rules from spec section 6. These decide every status; nothing else does.
 * WRITTEN and CONTRADICTED always carry the document line they rest on.
 */
object PromiseChecker {
    val NO_DOCUMENT get() = tr("Scan the paper to check this")
    val FORCED_ADDON_RULE_CARD
        get() = tr("From 1 January 2027, RBI rules stop banks from forcing you to buy another product with a loan. Ask for this in writing.")

    private val guaranteedWord = Regex("guaranteed|guarantee|assured|गारंटीड|गारंटी|सुनिश्चित|हमी")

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
                        contradicted(proof, tr("The paper says this is insurance, not a fixed deposit."))
                    facts.type == DocType.FD && proof != null -> written(proof, tr("The paper says this is a fixed deposit."))
                    else -> notFound(tr("The paper does not clearly say if this is an FD or insurance. Ask the bank."))
                }
            }

            PromiseType.GUARANTEED_RETURN -> when {
                facts.notGuaranteed != null -> contradicted(facts.notGuaranteed, tr("The paper says the returns are not guaranteed."))
                p.doubles -> checkDoubles(p, facts)
                facts.guaranteedRate != null -> {
                    val g = facts.guaranteedRate
                    if (p.rate != null && g.value < p.rate) {
                        contradicted(g.source, tr("The paper guarantees only {0}% a year, not {1}%.", g.value.plain(), p.rate.plain()))
                    } else {
                        written(g.source, tr("The paper guarantees {0}% a year.", g.value.plain()))
                    }
                }
                else -> notFound(tr("The paper does not mention a guaranteed return."))
            }

            PromiseType.WITHDRAW_ANYTIME -> when {
                facts.lockIn != null -> contradicted(facts.lockIn, tr("The paper limits taking your money out early."))
                facts.freeWithdrawal != null ->
                    written(facts.freeWithdrawal, tr("The paper says you can take your money out without a penalty."))
                else -> notFound(tr("The paper does not say you can take your money out at any time."))
            }

            PromiseType.SHORT_PAYMENT -> {
                val docYears = facts.paymentYears
                when {
                    docYears == null || p.years == null -> notFound(tr("The paper does not say for how many years you must pay."))
                    docYears.value > p.years ->
                        contradicted(docYears.source, tr("The paper says you must pay every year for {0} years.", docYears.value))
                    docYears.value == 1 -> written(docYears.source, tr("The paper says you pay for 1 year."))
                    else -> written(docYears.source, tr("The paper says you pay for {0} years.", docYears.value))
                }
            }

            PromiseType.FORCED_ADDON -> notFound(FORCED_ADDON_RULE_CARD)

            PromiseType.LIFE_COVER ->
                facts.lifeCover?.let { written(it, tr("The paper mentions life cover.")) }
                    ?: notFound(tr("The paper does not mention life cover."))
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
            return CheckResult(p, NOT_FOUND, null, tr("The paper does not show a guaranteed amount to compare with what you pay."))
        }
        val total = yearly.value * payYears.value
        return if (maturity!!.value < 2 * total) {
            CheckResult(
                p, CONTRADICTED, maturity.source,
                tr(
                    "You pay {0} in total. The guaranteed amount at the end is {1}. That is not double.",
                    formatRupees(total), formatRupees(maturity.value),
                ),
            )
        } else {
            CheckResult(
                p, WRITTEN, maturity.source,
                tr("You pay {0} in total. The paper guarantees {1} at the end.", formatRupees(total), formatRupees(maturity.value)),
            )
        }
    }
}
