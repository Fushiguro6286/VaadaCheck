package com.luffy.vaadacheck.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TextNormalizerTest {
    private fun n(s: String) = TextNormalizer.normalize(s)

    @Test fun lowercaseAndSpaces() = assertEquals("sir, yeh fd hai", n("  Sir,   Yeh FD  hai "))
    @Test fun devanagariDigits() = assertEquals("12% गारंटीड", n("१२% गारंटीड"))
    @Test fun joinsPercent() = assertEquals("12% return", n("12 % return"))
    @Test fun percentWords() {
        assertEquals("10% return", n("10 percent return"))
        assertEquals("12%", n("बारह परसेंट"))
        assertEquals("7%", n("सात प्रतिशत"))
    }
    @Test fun numberWords() {
        assertEquals("3 years", n("three years"))
        assertEquals("sirf 3 saal", n("Sirf teen saal"))
        assertEquals("सिर्फ 3 साल", n("सिर्फ तीन साल"))
        assertEquals("12 saal", n("barah saal"))
        assertEquals("20", n("twenty"))
        assertEquals("2 saal", n("do saal"))
        assertEquals("yahan sign kar do", n("yahan sign kar do"))
    }
    @Test fun devanagariSpellingVariants() {
        assertEquals(n("जरूरी"), n("ज़रूरी"))
        assertEquals(n("पांच"), n("पाँच"))
    }
    @Test fun indianAmounts() {
        assertEquals(listOf(1_00_000L), TextNormalizer.amounts("1,00,000"))
        assertEquals(listOf(1_00_000L), TextNormalizer.amounts("₹1 lakh"))
        assertEquals(listOf(1_00_000L), TextNormalizer.amounts("1 लाख"))
        assertEquals(listOf(50_000L), TextNormalizer.amounts("Rs. 50,000"))
        assertEquals(listOf(1_50_000L), TextNormalizer.amounts("₹1.5 lakh"))
        assertEquals(listOf(2_00_00_000L), TextNormalizer.amounts("2 crore"))
        assertEquals(listOf(10_00_000L, 10_00_000L), TextNormalizer.amounts("₹10,00,000 (₹10 lakh)"))
        assertEquals(emptyList<Long>(), TextNormalizer.amounts("UIN: 999N000V01, 20 years, 7.10%"))
    }
    @Test fun formatRupees() {
        assertEquals("₹20,00,000", formatRupees(20_00_000))
        assertEquals("₹1,23,500", formatRupees(1_23_500))
        assertEquals("₹500", formatRupees(500))
        assertEquals("₹6,10,40,000", formatRupees(6_10_40_000))
    }
}

class ReturnCalculatorTest {
    private fun rate(pay: Long, years: Int, payoutYear: Int, payout: Long) =
        ReturnCalculator.yearlyRate(pay, years, payoutYear, payout)!!

    // Spec section 6: exact test values.
    @Test fun row1() = assertEquals(4.52, rate(1_00_000, 10, 20, 20_00_000), 0.005)
    @Test fun row2() = assertEquals(6.01, rate(50_000, 5, 10, 4_00_000), 0.005)
    @Test fun row3() = assertEquals(7.18, rate(1_00_000, 1, 10, 2_00_000), 0.005)
    @Test fun row4() = assertEquals(0.00, rate(1_00_000, 10, 10, 10_00_000), 0.005)

    @Test fun payoutAt12Percent_is61point04Lakh() =
        assertEquals(61.04, ReturnCalculator.payoutAt(12.0, 1_00_000, 10, 20) / 1_00_000, 0.005)

    @Test fun lossIsANegativeRate() = assertEquals(true, rate(1_00_000, 10, 10, 8_00_000) < 0)

    @Test fun badInput_noAnswer() {
        assertNull(ReturnCalculator.yearlyRate(0, 10, 20, 20_00_000))
        assertNull(ReturnCalculator.yearlyRate(1_00_000, 0, 20, 20_00_000))
        assertNull(ReturnCalculator.yearlyRate(1_00_000, 21, 20, 20_00_000))
        assertNull(ReturnCalculator.yearlyRate(1_00_000, 10, 20, 0))
    }
}
