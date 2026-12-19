package com.luffy.vaadacheck.core

/**
 * Finds sales promises in one spoken sentence: English, Hinglish in Latin letters, Hindi, Marathi, Bengali or
 * Kannada (the recognizers often write English words in the local script: "गारंटीड", "एफडी", "লোন", "ಲೋನ್").
 * Negation is checked first, per clause. Fixed patterns only: no AI here.
 */
object PromiseFinder {

    // Word edges that work for every script here (letters plus vowel signs).
    private const val L = "(?<![\\p{L}\\p{M}])"
    private const val R = "(?![\\p{L}\\p{M}])"
    private const val W = "[\\p{L}\\p{M}]*"
    /** Patterns are spelled the way [TextNormalizer.clean] leaves the spoken words. */
    private fun rx(pattern: String) = Regex(TextNormalizer.clean(pattern))
    private fun words(vararg w: String) = rx(L + "(" + w.joinToString("|") + ")" + R)

    private val fdTerm = rx(
        L + "(f\\.? ?d\\.?|fixed deposits?|एफ\\.? ?डी\\.?|फिक्स्ड डिपॉ[जझ]िट|फिक्स डिपॉजिट|फिक्स्ड डिपाजिट|सावधि जमा|मुदत ?ठेव|" +
            "এফ\\.? ?ডি\\.?|ফিক্সড ডিপোজিট|মেয়াদি আমানত|স্থায়ী আমানত|ಎಫ್\\.? ?ಡಿ\\.?|ಫಿಕ್ಸೆ?್?ಡ್ ಡೆಪಾಸಿಟ್|ನಿಶ್ಚಿತ ಠೇವಣಿ|ಸ್ಥಿರ ಠೇವಣಿ)" + R,
    )
    // Marathi, Bengali and Kannada join endings to the word: "एफडीसारखी", "এফডির", "ಎಫ್‌ಡಿಯಂತೆ" -> "fd" and the ending.
    private val fdWithEnding = rx(
        L + "(fd|एफ\\.? ?डी|फिक्स्ड डिपॉ[जझ]िट|मुदत ?ठेवी?|এফ\\.? ?ডি|ফিক্সড ডিপোজিট|মেয়াদি আমানত|স্থায়ী আমানত|" +
            "ಎಫ್\\.? ?ಡಿ|ಫಿಕ್ಸೆ?್?ಡ್ ಡೆಪಾಸಿಟ್|ನಿಶ್ಚಿತ ಠೇವಣಿ|ಸ್ಥಿರ ಠೇವಣಿ)(?![a-z])(?=[\\p{L}\\p{M}])",
    )

    /** Every way of saying "fixed deposit" becomes the word "fd". [text] must be normalized. */
    internal fun markFd(text: String) = fdWithEnding.replace(fdTerm.replace(text, "fd"), "fd ")

    private val clauseBreak = rx(
        "(?<!\\d)[.,]|[.,](?!\\d)|[;!?।|]+|\\s(but|lekin|magar|parantu|however|लेकिन|मगर|परंतु|पण|কিন্তু|তবে|ಆದರೆ|ಆದ್ರೆ)\\s",
    )
    private val negation = words(
        "not", "no", "never", "nahi", "nahin", "nahee", "mat", "cannot", "isn't", "aren't", "won't", "can't",
        "don't", "doesn't", "didn't", "wouldn't", "shouldn't", "नहीं", "नही", "मत", "न",
        "नाही$W", "नको$W", "नये", "नसेल", "नसते", "না", "নেই", "নয়", "নি", "${W}নি",
        "(?!ಎಲ್ಲ)${W}ಲ್ಲ", "${W}ಲ್ಲದೆ$W", "ಬೇಡ", // Kannada puts "not" at the end of the verb; "ಎಲ್ಲ" means "all"
    )
    private val years = rx("(\\d+)\\s*(years?|yrs?|saal|sal|साल|वर्ष$W|बरस|baras|বছর$W|ವರ್ಷ$W)" + R)
    private val percent = Regex("(\\d+(?:\\.\\d+)?)%")

    // LIKE_FD
    private val fdWord = words("fd")
    private val likeCue = rx(
        L + "(jaisa|jaisi|jaise|जैसा|जैसी|जैसे|like|लाइक|same|सेम|similar|सिमिलर|equal|barabar|बराबर|tarah|तरह|" +
            "samajh$W|samjho|समझ$W|bilkul|बिल्कुल|बिलकुल|सारख$W|प्रमाणे$W|समजा|" +
            "মতো|মতোই|মত|মতই|মতন|একই|ತರಹ$W|ತರ|ಥರ$W|ಹಾಗೆ$W|ಹಾಗೇ|ರೀತಿ$W|ಯಂತೆ$W|ಸಮಾನ)" + R +
            "|(is|it's|its|this|yeh|ye|यह|ये) (a |an |just |bilkul )?fd" + R +
            // "Hi" and "ही" only after fd: "aaj hi FD karao" and Marathi "ही एफडी" (this FD) are no comparison.
            "|fd (hi|ही|hai|है|scheme|plan|wala|वाला|च|आहे|ই|ಯೇ|ನೇ)" + R +
            // Bengali and Kannada have no word for "is".
            "|$L(এটা|এটি|এটাই|এটাও) (একটা |একটি |একদম |আসলে )?fd$R(?! (থেকে|নিয়ে))|${L}ಇದು (1 |ಒಂದು |ನಿಜವಾಗಿ )?fd$R",
    )
    private val comparison = rx(
        L + "(than|better|zyada|jyada|ज्यादा|behtar|बेहतर|accha|अच्छा|instead|compare$W|पेक्षा$W|ऐवजी|जास्त|चांगल$W|" +
            "থেকে|চেয়ে|বেশি|ভালো|বদলে|ಗಿಂತ$W|ಬದಲು|ಬದಲಿಗೆ|ಹೆಚ್ಚು|ಉತ್ತಮ)" + R + "|ki jagah|की जगह",
    )
    private val bankDeposit = rx(
        "bank deposit|deposit scheme|deposit plan|बैंक डिपॉजिट|डिपॉजिट स्कीम|jama yojana|जमा योजना|बँक ठेव|बँकेची ठेव|ठेव योजना|" +
            "ব্যাংক ডিপোজিট|ব্যাংকের ডিপোজিট|ಬ್ಯಾಂಕ್ ಡೆಪಾಸಿಟ್|ಬ್ಯಾಂಕ್ ಠೇವಣಿ|ಠೇವಣಿ ಯೋಜನೆ",
    )

    // GUARANTEED_RETURN
    private val doubles = words(
        "double", "doubled", "डबल", "dugna", "duguna", "doguna", "दोगुना", "दुगना", "दुगुना", "दोगुने", "दुगने", "twice",
        "दुप्पट", "दामदुप्पट", "দ্বিগুণ", "দ্বিগুন", "ডবল", "ডাবল", "ಡಬಲ್", "ದುಪ್ಪಟ್ಟ$W", "ದ್ವಿಗುಣ$W", "ಎರಡರಷ್ಟ$W", "2 ಪಟ್ಟು",
    )
    private val moneyWord = rx(
        L + "(paisa|paise|पैसा|पैसे|money|amount|रकम|rakam|investment|returns?|रिटर्न|रक्कम|টাকা$W|পয়সা|রিটার্ন|ಹಣ$W|ದುಡ್ಡು|ಮೊತ್ತ)" + R +
            "|ho (ja|jaa)y?ega|हो जाएगा|हो जायेगा|become|will be|होतील|होईल|होणार|হয়ে যাবে|ಆಗುತ್ತ",
    )
    private val guaranteeCue = words(
        "guaranteed", "guarantee", "guaranty", "गारंटीड", "गारंटी", "गारंटेड", "assured", "एश्योर्ड", "अश्योर्ड",
        "pakka", "pakki", "पक्का", "पक्की", "fixed", "फिक्स्ड", "फिक्स", "sure", "श्योर", "निश्चित", "सुनिश्चित", "certain",
        "हमी", "हमी(सह|चा|ची|चे|ने)", "हमखास", "नक्की", "पक्के", "गॅरंटी$W", "गॅरेंटी$W", "खात्रीशीर", "गारंटेड",
        "গ্যারান্টি$W", "গ্যারান্টেড", "গ্যারেন্টি$W", "নিশ্চিত", "পাকা", "ফিক্সড", "ফিক্স",
        "ಗ್ಯಾರಂಟಿ$W", "ಗ್ಯಾರೆಂಟಿ$W", "ಖಚಿತ$W", "ಖಂಡಿತ$W", "ನಿಶ್ಚಿತ$W", "ಖಾತರಿ$W", "ಫಿಕ್ಸ್", "ಫಿಕ್ಸೆಡ್",
    )
    private val returnWord = words(
        "return", "returns", "रिटर्न", "interest", "byaj", "ब्याज", "munafa", "मुनाफा", "profit", "प्रॉफिट", "growth", "income",
        "परताव$W", "व्याज$W", "नफा", "রিটার্ন$W", "সুদ$W", "মুনাফা", "লাভ", "ইন্টারেস্ট", "ರಿಟರ್ನ್$W", "ಬಡ್ಡಿ$W", "ಲಾಭ$W", "ಆದಾಯ", "ಇಂಟರೆಸ್ಟ್",
    )

    // WITHDRAW_ANYTIME
    private const val LOCK = "(lock[- ]?in|लॉक[- ]?इन|लॉकइन|লক[- ]?ইন|ಲಾಕ್[- ]?ಇನ್)"
    private val noLockIn = rx(
        L + "(no|koi|without|bina|zero|nil|बिना|कोई|नो)\\s+([\\p{L}\\p{M}-]+\\s+)?" + LOCK +
            "|" + LOCK + "(\\s+[\\p{L}\\p{M}]+){0,2}\\s+(nahi|nahin|नहीं|नही|not|नाही|নেই|ಇಲ್ಲ)" + R,
    )
    private val anytime = rx(
        "kabhi bhi|kabhi bhee|कभी भी|any ?time|whenever|jab chah(o|e|en)|jab bhi|जब चाहो|जब चाहें|जब चाहे|जब भी|एनी ?टाइम|" +
            "कधीही|केव्हाही|(हवे|हवं|पाहिजे) तेव्हा|যে ?কোনো? সময়|যখন (খুশি|ইচ্ছা|ইচ্ছে|চান|দরকার)|" +
            "ಯಾವಾಗ ಬೇಕ|ಯಾವ ಸಮಯದಲ್ಲಾದರೂ|ಯಾವುದೇ ಸಮಯ|ಎನಿ ?ಟೈಮ್",
    )
    private val withdrawWord = rx(
        "nikaal|nikal|निकाल|withdraw|विदड्रॉ|विड्रॉ|wapas|vapas|वापस|paisa|paise|पैसा|पैसे|money|le sakte|ले सकते|" +
            "काढ|परत|টাকা|তুল|তোল|ফেরত|ಹಣ|ದುಡ್ಡು|ತೆಗೆ|ವಾಪಸ್|ಹಿಂಪಡೆ",
    )

    // SHORT_PAYMENT
    private val oneTime = rx(
        L + "(once|single|एकदा|एकदाच|একবার|একবারই|ಒಮ್ಮೆ|ಒಂದೇ (ಬಾರಿ|ಸಲ))" + R +
            "|1 (hi )?(baar|bar|time)" + R + "|1 (ही )?(बार|वेळ)" + R + "|1 (বার|ಬಾರಿ|ಸಲ)" + R,
    )
    private val onlyCue = rx(
        L + "(sirf|bas|only|just|keval|kewal|सिर्फ|बस|केवल|ओनली|फक्त|केवळ|শুধু|শুধুমাত্র|মাত্র|কেবল|ಮಾತ್ರ|ಕೇವಲ|ಬರೀ)" + R +
            "|then relax|" + oneTime.pattern,
    )
    private val payWord = rx(
        L + "(bhar[a-z]*|de(na|ni|ne)|do|pay|paying|paid|premium|प्रीमियम|भर$W|दे(ना|नी|ने)|jama|जमा|invest[a-z]*|इन्वेस्ट|" +
            "द्याय$W|द्याव$W|हप्त$W|দিতে|দেবেন|দেওয়া|দিলেই|জমা|প্রিমিয়াম|ভরতে|ಕಟ್ಟ$W|ಪಾವತಿ$W|ಕೊಡ$W|ಪ್ರೀಮಿಯಂ|ಪ್ರೀಮಿಯಮ್|ತುಂಬ$W)" + R,
    )
    /** "Ek baar form bhar dijiye", "loan ke liye yeh documents zaroori hain": paperwork, not a promise. */
    private val paperwork = rx(
        L + "(forms?|sign|signature|documents?|papers?|kagaz$W|kaagaz$W|aadhaa?r|pan card|फॉर्म|फार्म|साइन|कागज$W|दस्तावेज$W|डॉक्यूमेंट$W|" +
            "आधार|सही|कागद$W|ফর্ম$W|সই|কাগজ$W|আধার|ডকুমেন্ট$W|ಫಾರ್ಮ್$W|ಸಹಿ|ಕಾಗದ$W|ದಾಖಲ$W|ಆಧಾರ್)" + R,
    )

    // FORCED_ADDON
    private val loanContext = words("loan", "लोन", "ऋण", "locker", "लॉकर", "account", "अकाउंट", "खाता", "credit card", "क्रेडिट कार्ड",
        "कर्ज$W", "लोन$W", "खाते", "লোন$W", "ঋণ$W", "লকার$W", "অ্যাকাউন্ট", "ಲೋನ್$W", "ಸಾಲ", "ಸಾಲ(ಕ್ಕೆ|ದ|ಕ್ಕಾಗಿ)", "ಲಾಕರ್$W", "ಖಾತೆ$W")
    private val product = words(
        "insurance", "policy", "plan", "इंश्योरेंस", "इन्श्योरेंस", "इंशोरेंस", "इंश्यूरेंस", "पॉलिसी", "पालिसी", "बीमा", "प्लान",
        "विमा", "विम्या$W", "इन्शुरन्स", "इन्श्युरन्स", "प्लॅन", "বীমা", "বিমা", "ইন্সুরেন্স", "ইন্স্যুরেন্স", "ইনস্যুরেন্স", "পলিসি$W", "প্ল্যান",
        "ವಿಮೆ$W", "ವಿಮಾ", "ಇನ್ಶೂರೆನ್ಸ್", "ಇನ್ಸೂರೆನ್ಸ್", "ಪಾಲಿಸಿ$W", "ಪ್ಲಾನ್",
    )
    private val thisThing = words(
        "yeh", "ye", "this", "it", "isko", "iske", "isse", "ise", "इसके", "इसे", "इसको", "इससे", "यह", "ये",
        "हे", "याशिवाय", "এটা", "এটি", "এই", "ಇದು", "ಇದನ್ನು", "ಇದಿಲ್ಲದೆ",
    )
    private val must = rx(
        L + "(zaroori|zaruri|jaroori|jaruri|जरूरी|आवश्यक|must|required|compulsory|mandatory|necessary|condition|शर्त|sharat|" +
            "pad(egi|ega|enge)|पडेगी|पडेगा|पडेंगे|" +
            "गरजेच$W|बंधनकारक|अनिवार्य|घ्याव$W|घ्यायल$W|বাধ্যতামূলক|জরুরি|আবশ্যক|নিতেই|কিনতেই|নিতে হবে|করতে হবে|করাতে হবে|" +
            "ಕಡ್ಡಾಯ$W|ಅಗತ್ಯ|ಅವಶ್ಯಕ|${W}ಲೇಬೇಕು|${W}ಳ್ಳಬೇಕು|ತಗೋಬೇಕು|ಮಾಡಿಸಬೇಕು)" + R +
            "|have to|has to|need to|(lena|leni) (hoga|hogi|hi)|(लेना|लेनी) (होगा|होगी|ही)",
    )
    private val without = words("bina", "बिना", "without", "${W}शिवाय", "ছাড়া", "${W}ಲ್ಲದೆ", "ಇಲ್ಲದಿದ್ದರೆ")

    // LIFE_COVER
    private val lifeCover = rx(
        "life cover|life insurance|insurance cover|death benefit|risk cover|लाइफ कवर|जीवन बीमा|लाइफ इंश्योरेंस|बीमा कवर|मृत्यु लाभ|" +
            "जीवन विमा|आयुर्विमा|लाइफ कव्हर|জীবন ?(বীমা|বিমা)|লাইফ কভার|ಜೀವ ವಿಮ|ಲೈಫ್ ಕವರ್",
    )

    fun find(sentence: String): List<Promise> {
        val text = markFd(TextNormalizer.normalize(sentence))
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

        val aboutPaperwork = paperwork.containsMatchIn(c)
        if (!negated && !aboutPaperwork && onlyCue.containsMatchIn(c) && payWord.containsMatchIn(c)) {
            val y = years.find(c)?.groupValues?.get(1)?.toIntOrNull() ?: if (oneTime.containsMatchIn(c)) 1 else null
            if (y != null) add(PromiseType.SHORT_PAYMENT, years = y)
        }

        // "Without this, no loan" is a double negative, so it is a forced add-on.
        val named = product.containsMatchIn(c) || (thisThing.containsMatchIn(c) && !aboutPaperwork)
        if (loanContext.containsMatchIn(c) && named &&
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
