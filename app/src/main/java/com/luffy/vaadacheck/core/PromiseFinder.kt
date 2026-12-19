package com.luffy.vaadacheck.core

/**
 * Finds sales promises in one spoken sentence: English, Hinglish in Latin letters, or Devanagari
 * (the Hindi recognizer often writes English words in Devanagari: "गारंटीड", "एफडी", "लाइक").
 * Negation is checked first, per clause. Fixed patterns only: no AI here.
 */
object PromiseFinder {

    // Word edges that work for Latin and Devanagari (letters plus vowel signs).
    private const val L = "(?<![\\p{L}\\p{M}])"
    private const val R = "(?![\\p{L}\\p{M}])"
    private const val W = "[\\p{L}\\p{M}]*"
    private fun words(vararg w: String) = Regex(L + "(" + w.joinToString("|") + ")" + R)

    internal val fdTerm = Regex(
        L + "(f\\.? ?d\\.?|fixed deposits?|एफ\\.? ?डी\\.?|फिक्स्ड डिपॉजिट|फिक्स डिपॉजिट|फिक्स्ड डिपाजिट|सावधि जमा)" + R,
    )
    private val clauseBreak = Regex(
        "(?<!\\d)[.,]|[.,](?!\\d)|[;!?।|]+|\\s(but|lekin|magar|parantu|however|लेकिन|मगर|परंतु)\\s",
    )
    private val negation = words(
        "not", "no", "never", "nahi", "nahin", "nahee", "mat", "cannot", "isn't", "aren't", "won't", "can't",
        "don't", "doesn't", "didn't", "wouldn't", "shouldn't", "नहीं", "नही", "मत", "न",
    )
    private val years = Regex("(\\d+)\\s*(years?|yrs?|saal|sal|साल|वर्षों|वर्ष|बरस|baras)" + R)
    private val percent = Regex("(\\d+(?:\\.\\d+)?)%")

    // LIKE_FD
    private val fdWord = words("fd")
    private val likeCue = Regex(
        L + "(jaisa|jaisi|jaise|जैसा|जैसी|जैसे|like|लाइक|same|सेम|similar|सिमिलर|equal|barabar|बराबर|hi|ही|tarah|तरह|" +
            "samajh$W|samjho|समझ$W|bilkul|बिल्कुल|बिलकुल)" + R +
            "|(is|it's|its|this|yeh|ye|यह|ये) (a |an |just |bilkul )?fd" + R + "|fd (hai|है|scheme|plan|wala|वाला)" + R,
    )
    private val comparison = Regex(
        L + "(than|better|zyada|jyada|ज्यादा|behtar|बेहतर|accha|अच्छा|instead|compare$W)" + R + "|ki jagah|की जगह",
    )
    private val bankDeposit = Regex("bank deposit|deposit scheme|deposit plan|बैंक डिपॉजिट|डिपॉजिट स्कीम|jama yojana|जमा योजना")

    // GUARANTEED_RETURN
    private val doubles = words(
        "double", "doubled", "डबल", "dugna", "duguna", "doguna", "दोगुना", "दुगना", "दुगुना", "दोगुने", "दुगने", "twice",
    )
    private val moneyWord = Regex(
        L + "(paisa|paise|पैसा|पैसे|money|amount|रकम|rakam|investment|returns?|रिटर्न)" + R +
            "|ho (ja|jaa)y?ega|हो जाएगा|हो जायेगा|become|will be",
    )
    private val guaranteeCue = words(
        "guaranteed", "guarantee", "guaranty", "गारंटीड", "गारंटी", "गारंटेड", "assured", "एश्योर्ड", "अश्योर्ड",
        "pakka", "pakki", "पक्का", "पक्की", "fixed", "फिक्स्ड", "फिक्स", "sure", "श्योर", "निश्चित", "सुनिश्चित", "certain",
    )
    private val returnWord = words(
        "return", "returns", "रिटर्न", "interest", "byaj", "ब्याज", "munafa", "मुनाफा", "profit", "प्रॉफिट", "growth", "income",
    )

    // WITHDRAW_ANYTIME
    private const val LOCK = "(lock[- ]?in|लॉक[- ]?इन|लॉकइन)"
    private val noLockIn = Regex(
        L + "(no|koi|without|bina|zero|nil|बिना|कोई|नो)\\s+([\\p{L}\\p{M}-]+\\s+)?" + LOCK +
            "|" + LOCK + "(\\s+[\\p{L}\\p{M}]+){0,2}\\s+(nahi|nahin|नहीं|नही|not)" + R,
    )
    private val anytime = Regex(
        "kabhi bhi|kabhi bhee|कभी भी|any ?time|whenever|jab chah(o|e|en)|jab bhi|जब चाहो|जब चाहें|जब चाहे|जब भी|एनी ?टाइम",
    )
    private val withdrawWord = Regex(
        "nikaal|nikal|निकाल|withdraw|विदड्रॉ|विड्रॉ|wapas|vapas|वापस|paisa|paise|पैसा|पैसे|money|le sakte|ले सकते",
    )

    // SHORT_PAYMENT
    private val oneTime = Regex(L + "(once|single)" + R + "|1 (hi )?(baar|bar|time)" + R + "|1 (ही )?बार" + R)
    private val onlyCue = Regex(
        L + "(sirf|bas|only|just|keval|kewal|सिर्फ|बस|केवल|ओनली)" + R + "|then relax|" + oneTime.pattern,
    )
    private val payWord = Regex(
        L + "(bhar[a-z]*|de(na|ni|ne)|do|pay|paying|paid|premium|प्रीमियम|भर$W|दे(ना|नी|ने)|jama|जमा|invest[a-z]*|इन्वेस्ट)" + R,
    )

    // FORCED_ADDON
    private val loanContext = words("loan", "लोन", "ऋण", "locker", "लॉकर", "account", "अकाउंट", "खाता", "credit card", "क्रेडिट कार्ड")
    private val product = words(
        "insurance", "policy", "plan", "इंश्योरेंस", "इन्श्योरेंस", "इंशोरेंस", "इंश्यूरेंस", "पॉलिसी", "पालिसी", "बीमा", "प्लान",
        "yeh", "ye", "this", "it", "isko", "iske", "isse", "ise", "इसके", "इसे", "इसको", "इससे", "यह", "ये",
    )
    private val must = Regex(
        L + "(zaroori|zaruri|jaroori|jaruri|जरूरी|आवश्यक|must|required|compulsory|mandatory|necessary|condition|शर्त|sharat|" +
            "pad(egi|ega|enge)|पडेगी|पडेगा|पडेंगे)" + R +
            "|have to|has to|need to|(lena|leni) (hoga|hogi|hi)|(लेना|लेनी) (होगा|होगी|ही)",
    )
    private val without = words("bina", "बिना", "without")

    // LIFE_COVER
    private val lifeCover = Regex(
        "life cover|life insurance|insurance cover|death benefit|risk cover|लाइफ कवर|जीवन बीमा|लाइफ इंश्योरेंस|बीमा कवर|मृत्यु लाभ",
    )

    fun find(sentence: String): List<Promise> {
        val text = fdTerm.replace(TextNormalizer.normalize(sentence), "fd")
        val clauses = text.split(clauseBreak).map { it.trim() }.filter { it.isNotEmpty() }
        // Each clause on its own, and the whole sentence when nothing in it is negated
        // ("12% milega, guaranteed" splits the cue from the number).
        val parts = if (negation.containsMatchIn(text)) clauses else clauses + text
        return parts.flatMap { inClause(it, sentence) }.distinctBy { listOf(it.type, it.rate, it.years, it.doubles) }
    }

    private fun inClause(c: String, spoken: String): List<Promise> {
        val negated = negation.containsMatchIn(c)
        val out = mutableListOf<Promise>()
        fun add(type: PromiseType, rate: Double? = null, years: Int? = null, doubles: Boolean = false) {
            out += Promise(type, spoken, rate, years, doubles)
        }

        if (!negated && ((fdWord.containsMatchIn(c) && likeCue.containsMatchIn(c) && !comparison.containsMatchIn(c)) ||
                bankDeposit.containsMatchIn(c))
        ) add(PromiseType.LIKE_FD)

        // A percentage above 50 is "100% sure", not a rate.
        val rate = percent.findAll(c).map { it.groupValues[1].toDouble() }.firstOrNull { it <= 50.0 }
        if (!negated && doubles.containsMatchIn(c) && moneyWord.containsMatchIn(c)) {
            add(PromiseType.GUARANTEED_RETURN, doubles = true)
        } else if (!negated && guaranteeCue.containsMatchIn(c) && (rate != null || returnWord.containsMatchIn(c))) {
            add(PromiseType.GUARANTEED_RETURN, rate = rate)
        }

        // "No lock-in" is the promise itself, so it is checked before negation.
        if (noLockIn.containsMatchIn(c) || (!negated && anytime.containsMatchIn(c) && withdrawWord.containsMatchIn(c))) {
            add(PromiseType.WITHDRAW_ANYTIME)
        }

        if (!negated && onlyCue.containsMatchIn(c) && payWord.containsMatchIn(c)) {
            val y = years.find(c)?.groupValues?.get(1)?.toIntOrNull() ?: if (oneTime.containsMatchIn(c)) 1 else null
            if (y != null) add(PromiseType.SHORT_PAYMENT, years = y)
        }

        // "Without this, no loan" is a double negative, so it is a forced add-on.
        if (loanContext.containsMatchIn(c) && product.containsMatchIn(c) &&
            ((without.containsMatchIn(c) && negated) || (!negated && must.containsMatchIn(c)))
        ) add(PromiseType.FORCED_ADDON)

        if (!negated && lifeCover.containsMatchIn(c)) add(PromiseType.LIFE_COVER)
        return out
    }
}

/** One listening session: the same promise type is reported again only when its number changes. */
class PromiseLog {
    private val seen = mutableMapOf<PromiseType, List<Any?>>()

    /** True when [p] is new and should be shown. */
    fun accept(p: Promise): Boolean {
        val key = listOf(p.rate, p.years, p.doubles)
        if (seen[p.type] == key) return false
        seen[p.type] = key
        return true
    }

    /** After the user deletes a wrongly heard promise, it may be heard again. */
    fun forget(type: PromiseType) {
        seen.remove(type)
    }

    fun clear() = seen.clear()
}
