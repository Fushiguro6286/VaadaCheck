package com.luffy.vaadacheck.core

import com.luffy.vaadacheck.core.PromiseType.FORCED_ADDON
import com.luffy.vaadacheck.core.PromiseType.GUARANTEED_RETURN
import com.luffy.vaadacheck.core.PromiseType.LIFE_COVER
import com.luffy.vaadacheck.core.PromiseType.LIKE_FD
import com.luffy.vaadacheck.core.PromiseType.SHORT_PAYMENT
import com.luffy.vaadacheck.core.PromiseType.WITHDRAW_ANYTIME
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Expected result for one spec test line. */
data class Expect(val type: PromiseType, val rate: Double? = null, val years: Int? = null, val doubles: Boolean = false)

/** The 30 promise lines from spec section 7. A line counts as found when a promise has the right type and numbers. */
val PROMISE_LINES: List<Pair<String, Expect>> = listOf(
    "Sir, yeh bilkul FD jaisa hai." to Expect(LIKE_FD),
    "This is just like a fixed deposit." to Expect(LIKE_FD),
    "Samajh lijiye FD hi hai, bas naam alag hai." to Expect(LIKE_FD),
    "सर यह बिल्कुल एफडी जैसा है" to Expect(LIKE_FD),
    "It is a bank deposit scheme, ma'am." to Expect(LIKE_FD),
    "एक तरह का फिक्स्ड डिपॉजिट ही है" to Expect(LIKE_FD),
    "Sir, 12% guaranteed milega." to Expect(GUARANTEED_RETURN, rate = 12.0),
    "सर 12% गारंटीड मिलेगा" to Expect(GUARANTEED_RETURN, rate = 12.0),
    "You will get a fixed 10 percent return every year." to Expect(GUARANTEED_RETURN, rate = 10.0),
    "Paisa double ho jayega, pakka." to Expect(GUARANTEED_RETURN, doubles = true),
    "बारह परसेंट पक्का रिटर्न है" to Expect(GUARANTEED_RETURN, rate = 12.0),
    "Returns are 100 percent assured." to Expect(GUARANTEED_RETURN),
    "Paise kabhi bhi nikaal sakte ho." to Expect(WITHDRAW_ANYTIME),
    "पैसे कभी भी निकाल सकते हैं" to Expect(WITHDRAW_ANYTIME),
    "You can withdraw any time, no charges." to Expect(WITHDRAW_ANYTIME),
    "Koi lock-in nahi hai." to Expect(WITHDRAW_ANYTIME),
    "जब चाहो तब पैसा वापस मिल जाएगा" to Expect(WITHDRAW_ANYTIME),
    "There is no lock-in period at all." to Expect(WITHDRAW_ANYTIME),
    "Sirf teen saal paisa bharna hai." to Expect(SHORT_PAYMENT, years = 3),
    "सिर्फ तीन साल प्रीमियम देना है" to Expect(SHORT_PAYMENT, years = 3),
    "You only pay for three years." to Expect(SHORT_PAYMENT, years = 3),
    "Bas ek baar paisa dena hai." to Expect(SHORT_PAYMENT, years = 1),
    "एक ही बार पैसा देना है" to Expect(SHORT_PAYMENT, years = 1),
    "Pay for 5 years only, then relax." to Expect(SHORT_PAYMENT, years = 5),
    "Loan ke liye yeh insurance lena zaroori hai." to Expect(FORCED_ADDON),
    "लोन के लिए यह इंश्योरेंस लेना जरूरी है" to Expect(FORCED_ADDON),
    "You must buy this policy to get the loan." to Expect(FORCED_ADDON),
    "Locker chahiye to policy leni padegi." to Expect(FORCED_ADDON),
    "इसके बिना लोन पास नहीं होगा" to Expect(FORCED_ADDON),
    "Without this insurance the loan will not be approved." to Expect(FORCED_ADDON),
)

/** Safe lines from spec section 7: must give no promise at all. */
val SAFE_LINES = listOf(
    "Returns are not guaranteed, they depend on the market.",
    "Aap paanch saal se pehle paise nahi nikaal sakte.",
    "यह एफडी नहीं है, यह इंश्योरेंस है",
    "You have to pay for ten years.",
    "Insurance lena zaroori nahi hai.",
    "Please sign here, sir.",
    "There is a lock-in period of five years.",
    "Aapka account number bata dijiye.",
)

fun matches(found: List<Promise>, e: Expect) = found.any {
    it.type == e.type && it.rate == e.rate && it.years == e.years && it.doubles == e.doubles
}

@RunWith(Parameterized::class)
class PromiseLineTest(private val line: String, private val expect: Expect) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{index}: {0}")
        fun data() = PROMISE_LINES.map { arrayOf(it.first, it.second) }
    }

    @Test
    fun findsPromise() {
        val found = PromiseFinder.find(line)
        assertTrue("expected $expect, got $found", matches(found, expect))
    }
}

@RunWith(Parameterized::class)
class SafeLineTest(private val line: String) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{index}: {0}")
        fun data() = SAFE_LINES.map { arrayOf(it) }
    }

    @Test
    fun noAlert() = assertEquals(emptyList<Promise>(), PromiseFinder.find(line))
}

class PromiseFinderTest {
    @Test
    fun specTarget_atLeast24Of30_andZeroFalseAlerts() {
        val hits = PROMISE_LINES.count { (line, e) -> matches(PromiseFinder.find(line), e) }
        val falseAlerts = SAFE_LINES.count { PromiseFinder.find(it).isNotEmpty() }
        println("PromiseFinder: $hits/30 promise lines found, $falseAlerts/8 safe lines alerted")
        assertTrue("only $hits of 30 found", hits >= 24)
        assertEquals(0, falseAlerts)
    }

    @Test
    fun noExtraTypesOnPromiseLines() {
        PROMISE_LINES.forEach { (line, e) ->
            val extra = PromiseFinder.find(line).filter { it.type != e.type }
            assertEquals("extra promises in: $line", emptyList<Promise>(), extra)
        }
    }

    @Test
    fun lifeCover() = assertTrue(PromiseFinder.find("Life cover bhi included hai.").any { it.type == LIFE_COVER })

    @Test
    fun demoSentence_findsBothPromises() {
        val found = PromiseFinder.find("Sir, this is just like an FD, 12% guaranteed.")
        assertTrue(matches(found, Expect(LIKE_FD)))
        assertTrue(matches(found, Expect(GUARANTEED_RETURN, rate = 12.0)))
    }

    @Test
    fun demoSentence_asTheHindiRecognizerWritesIt() {
        // hi-IN speech often writes English words in Devanagari.
        val found = PromiseFinder.find("सर दिस इज जस्ट लाइक एन एफडी 12% गारंटीड")
        assertTrue(found.toString(), matches(found, Expect(LIKE_FD)))
        assertTrue(found.toString(), matches(found, Expect(GUARANTEED_RETURN, rate = 12.0)))
    }

    @Test
    fun keepsTheSpokenText() {
        val line = "Sir, 12% guaranteed milega."
        assertEquals(line, PromiseFinder.find(line).single().spokenText)
    }

    @Test
    fun everydayLinesAreNotPromises() {
        listOf(
            "Aapki FD mature ho gayi hai.",
            "Bas yahan sign kar do.",
            "You must repay the loan on time.",
            "Main 100% sure hoon.",
            "Is this better than an FD?",
            "Sir, FD se zyada return milega.",
        ).forEach { assertEquals(it, emptyList<Promise>(), PromiseFinder.find(it)) }
    }

    @Test
    fun hundredPercentIsNotARate() = assertNull(PromiseFinder.find("Returns are 100 percent assured.").single().rate)
}

class PromiseLogTest {
    @Test
    fun sameTypeOnlyAgainWhenTheNumberChanges() {
        val log = PromiseLog()
        val p12 = Promise(GUARANTEED_RETURN, "12% guaranteed", 12.0, null)
        assertTrue(log.accept(p12))
        assertFalse(log.accept(p12.copy(spokenText = "12 percent pakka")))
        assertTrue(log.accept(p12.copy(rate = 15.0)))
        assertTrue(log.accept(Promise(LIKE_FD, "FD jaisa", null, null)))
    }

    @Test
    fun forgottenPromiseCanBeHeardAgain() {
        val log = PromiseLog()
        val p = Promise(LIKE_FD, "FD jaisa", null, null)
        log.accept(p)
        log.forget(LIKE_FD)
        assertTrue(log.accept(p))
    }
}
