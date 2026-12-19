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
        // Marathi. "तेरा" (13) is left out: in Hindi it means "yours".
        mapOf(
            "दोन" to 2, "पाच" to 5, "सहा" to 6, "नऊ" to 9, "दहा" to 10, "अकरा" to 11, "बारा" to 12, "चौदा" to 14,
            "पंधरा" to 15, "सोळा" to 16, "सतरा" to 17, "अठरा" to 18, "एकोणीस" to 19, "वीस" to 20,
        ).forEach { (w, v) -> put(w, v) }
        // Bengali. "নয়" (9) is left out: it also means "not".
        mapOf(
            "এক" to 1, "দুই" to 2, "তিন" to 3, "চার" to 4, "পাঁচ" to 5, "ছয়" to 6, "সাত" to 7, "আট" to 8, "দশ" to 10,
            "এগারো" to 11, "বারো" to 12, "তেরো" to 13, "চৌদ্দ" to 14, "পনেরো" to 15, "ষোলো" to 16, "সতেরো" to 17,
            "আঠারো" to 18, "উনিশ" to 19, "কুড়ি" to 20, "বিশ" to 20,
        ).forEach { (w, v) -> put(clean(w), v) }
        listOf(
            "ಒಂದು", "ಎರಡು", "ಮೂರು", "ನಾಲ್ಕು", "ಐದು", "ಆರು", "ಏಳು", "ಎಂಟು", "ಒಂಬತ್ತು", "ಹತ್ತು", "ಹನ್ನೊಂದು", "ಹನ್ನೆರಡು",
            "ಹದಿಮೂರು", "ಹದಿನಾಲ್ಕು", "ಹದಿನೈದು", "ಹದಿನಾರು", "ಹದಿನೇಳು", "ಹದಿನೆಂಟು", "ಹತ್ತೊಂಬತ್ತು", "ಇಪ್ಪತ್ತು",
        ).forEachIndexed { i, w -> put(clean(w), i + 1) }
    }

    private val word = Regex("[\\p{L}\\p{M}]+")
    private val doAsTwo = Regex("(?<![a-z])do (?=(saal|sal|baar|bar|years?|%|lakh)(?![a-z]))")
    private val percentWords = Regex("(?<![a-z])(per ?cent|pct)(?![a-z])|परसेंट|पर्सेंट|परसेन्ट|प्रतिशत|टक्के|" +
        "শতাংশ|পার্সেন্ট|পারসেন্ট|ಪರ್ಸೆಂಟ್|ಪ್ರತಿಶತ")
    /** Kannada says it the other way round: "ಶೇಕಡಾ 12". */
    private val percentBefore = Regex("(ಶೇಕಡಾ|ಶೇಕಡ|ಶೇ\\.?) ?(\\d+(?:\\.\\d+)?)")
    private val spaceBeforePercent = Regex("(\\d) +%")

    /** Spelling clean-up: drop the Devanagari and Bengali nukta (ज़ -> ज), chandrabindu -> anusvara, no zero-width joiners. */
    fun clean(s: String): String {
        val d = Normalizer.normalize(s, Normalizer.Form.NFD)
            .replace("\u093C", "").replace("\u09BC", "")
            .replace('ँ', 'ं')
            .replace("‌", "").replace("‍", "")
        return Normalizer.normalize(d, Normalizer.Form.NFC)
    }

    fun normalize(text: String): String {
        var s = clean(text).lowercase()
        s = buildString(s.length) {
            for (c in s) append(c.digitToIntOrNull()?.let { '0' + it } ?: c) // digits of every script
        }
        s = s.replace(Regex("\\s+"), " ").trim()
        s = doAsTwo.replace(s, "2 ")
        s = word.replace(s) { m -> numberWords[m.value]?.toString() ?: m.value }
        s = percentWords.replace(s, "%")
        s = percentBefore.replace(s, "$2%")
        s = spaceBeforePercent.replace(s, "$1%")
        return s
    }

    // Currency mark, then a number (Indian commas or plain/decimal), then an optional lakh/crore unit.
    private val amount = Regex(
        "(₹|(?<![a-z])rs\\.?|(?<![a-z])inr|रु\\.?|रुपये)?\\s*(\\d{1,3}(?:,\\d{2,3})+|\\d+(?:\\.\\d+)?)\\s*" +
            "(lakhs?|lacs?|crores?|cr(?![a-z])|लाख|करोड|कोटी)?",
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
