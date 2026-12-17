package com.luffy.vaadacheck.core

import java.math.BigDecimal
import java.text.Normalizer

/**
 * Makes paper and speech text comparable: lowercase, single spaces, ASCII digits,
 * number words as digits, "percent" as "%", and one spelling for Devanagari variants.
 */
object TextNormalizer {

    private val numberWords: Map<String, Int> = buildMap {
        listOf(
            "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve",
            "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen", "twenty",
        ).forEachIndexed { i, w -> put(w, i + 1) }
        // Hinglish in Latin letters. "do" (two) is handled separately: it also means "give".
        mapOf(
            "ek" to 1, "teen" to 3, "char" to 4, "chaar" to 4, "paanch" to 5, "panch" to 5, "chhe" to 6,
            "chhah" to 6, "chah" to 6, "saat" to 7, "aath" to 8, "nau" to 9, "das" to 10, "gyarah" to 11,
            "gyara" to 11, "barah" to 12, "baarah" to 12, "baara" to 12, "terah" to 13, "chaudah" to 14,
            "pandrah" to 15, "solah" to 16, "satrah" to 17, "atharah" to 18, "athara" to 18, "unnis" to 19,
            "unees" to 19, "bees" to 20,
        ).forEach { (w, v) -> put(w, v) }
        // Hindi in Devanagari, written the way clean() leaves it (no nukta, anusvara for chandrabindu).
        listOf(
            "एक", "दो", "तीन", "चार", "पांच", "छह", "सात", "आठ", "नौ", "दस", "ग्यारह", "बारह", "तेरह",
            "चौदह", "पंद्रह", "सोलह", "सत्रह", "अठारह", "उन्नीस", "बीस",
        ).forEachIndexed { i, w -> put(w, i + 1) }
        put("छः", 6); put("छे", 6); put("पन्द्रह", 15)
    }

    private val word = Regex("[\\p{L}\\p{M}]+")
    private val doAsTwo = Regex("(?<![a-z])do (?=(saal|sal|baar|bar|years?|%|lakh)(?![a-z]))")
    private val percentWords = Regex("(?<![a-z])(per ?cent|pct)(?![a-z])|परसेंट|पर्सेंट|परसेन्ट|प्रतिशत")
    private val spaceBeforePercent = Regex("(\\d) +%")

    /** Devanagari spelling clean-up: drop nukta (ज़ -> ज), chandrabindu -> anusvara, no zero-width joiners. */
    fun clean(s: String): String {
        val d = Normalizer.normalize(s, Normalizer.Form.NFD)
            .replace("़", "")
            .replace('ँ', 'ं')
            .replace("‌", "").replace("‍", "")
        return Normalizer.normalize(d, Normalizer.Form.NFC)
    }

    fun normalize(text: String): String {
        var s = clean(text).lowercase()
        s = buildString(s.length) {
            for (c in s) append(if (c in '०'..'९') '0' + (c - '०') else c)
        }
        s = s.replace(Regex("\\s+"), " ").trim()
        s = doAsTwo.replace(s, "2 ")
        s = word.replace(s) { m -> numberWords[m.value]?.toString() ?: m.value }
        s = percentWords.replace(s, "%")
        s = spaceBeforePercent.replace(s, "$1%")
        return s
    }

    // Currency mark, then a number (Indian commas or plain/decimal), then an optional lakh/crore unit.
    private val amount = Regex(
        "(₹|(?<![a-z])rs\\.?|(?<![a-z])inr|रु\\.?|रुपये)?\\s*(\\d{1,3}(?:,\\d{2,3})+|\\d+(?:\\.\\d+)?)\\s*" +
            "(lakhs?|lacs?|crores?|cr(?![a-z])|लाख|करोड)?",
    )

    /**
     * Rupee amounts in a text, in order. A bare number counts only with commas and at least 1,000,
     * so years, percentages and codes are never read as money.
     */
    fun amounts(text: String): List<Long> = amount.findAll(normalize(text)).mapNotNull { m ->
        val currency = m.groupValues[1].isNotEmpty()
        val digits = m.groupValues[2]
        val unit = m.groupValues[3]
        val value = BigDecimal(digits.replace(",", ""))
        val factor = when {
            unit.isEmpty() -> BigDecimal.ONE
            unit.startsWith("l") || unit == "लाख" -> BigDecimal(1_00_000)
            else -> BigDecimal(1_00_00_000)
        }
        val rupees = value.multiply(factor).toLong()
        val looksLikeMoney = currency || unit.isNotEmpty() || (digits.contains(',') && rupees >= 1000)
        rupees.takeIf { looksLikeMoney && it > 0 }
    }.toList()
}

/** "₹20,00,000": Indian digit grouping (last three digits, then pairs). */
fun formatRupees(amount: Long): String {
    val digits = amount.toString()
    if (digits.length <= 3) return "₹$digits"
    val head = digits.dropLast(3)
    val groups = head.reversed().chunked(2).joinToString(",").reversed()
    return "₹$groups,${digits.takeLast(3)}"
}
