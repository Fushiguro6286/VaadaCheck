package com.luffy.vaadacheck.core

import kotlin.math.pow

/**
 * The real yearly return: you pay [yearlyPayment] at the start of each of the first [yearsPaid] years,
 * and get one [payout] at the end of year [payoutYear].
 */
object ReturnCalculator {

    /** What the payments grow to by the end of [payoutYear] at [ratePercent] a year. */
    fun payoutAt(ratePercent: Double, yearlyPayment: Long, yearsPaid: Int, payoutYear: Int): Double {
        val g = 1 + ratePercent / 100
        return (0 until yearsPaid).sumOf { k -> yearlyPayment * g.pow(payoutYear - k) }
    }

    /** Yearly rate in percent (4.52 means 4.52%), found by bisection. Null when the numbers can't be right. */
    fun yearlyRate(yearlyPayment: Long, yearsPaid: Int, payoutYear: Int, payout: Long): Double? {
        if (yearlyPayment <= 0 || payout <= 0 || yearsPaid < 1 || yearsPaid > payoutYear) return null
        fun gap(rate: Double) = payoutAt(rate, yearlyPayment, yearsPaid, payoutYear) - payout
        var lo = -99.0 // a total loss
        var hi = 100.0 // doubling every year: anything above is not a real offer
        if (gap(hi) < 0) return null
        repeat(200) {
            val mid = (lo + hi) / 2
            if (gap(mid) < 0) lo = mid else hi = mid
        }
        return (lo + hi) / 2
    }
}
