package com.luffy.vaadacheck.core

/** What the paper says about a question. [line] is null when nothing on the paper answers it. */
data class PaperAnswer(val words: String, val line: DocLine?)

/** The three questions to ask (spec section 8, screen 6). English here; the screen shows tr() of each. */
val QUESTIONS = listOf(
    "Is this an FD or insurance?",
    "For how many years must I pay?",
    "What do I get back if I stop after two years?",
)

/**
 * Answers the customer's own question from the paper (spec section 19). Fixed rules only.
 * Common questions in the app's five languages point at a fact, which already carries its line and page.
 * Any other question needs one line that holds every important word of it. Otherwise: not found.
 */
object QuestionAnswerer {
    val NOT_FOUND get() = tr("Not found on the paper. Ask the bank to show you where it is written.")
    val NO_DOCUMENT get() = tr("Scan the paper first. Then VaadaCheck can look for the answer.")
    val PAPER_SAYS get() = tr("The paper says:")

    private const val L = "(?<![\\p{L}\\p{M}])"
    private const val R = "(?![\\p{L}\\p{M}])"
    private const val W = "[\\p{L}\\p{M}]*"
    private fun words(w: String) = Regex(TextNormalizer.clean("$L($w)$R"))

    private val leaving = words(
        "stop|stopping|withdraw|withdrawal|surrender|lock[- ]?in|close|cancel|break|take (my |the )?money (out|back)|get (my |the )?money back|" +
            "beech me(in)?|bich me(in)?|band|nikaal[a-z]*|nikal[a-z]*|tod(na|ni|ne|un|du|de|o)|" +
            "बीच में|बंद|निकाल[\\p{L}\\p{M}]*|तोड[\\p{L}\\p{M}]*|लॉक[- ]?इन|विड्रॉ|सरेंडर|कैंसल|" +
            "काढ$W|मध्येच|थांब$W|रद्द|বন্ধ|তুল$W|তোলা|মাঝখানে|ভাঙ$W|বাতিল|লক[- ]?ইন|" +
            "ನಿಲ್ಲಿಸ$W|ಮಧ್ಯದಲ್ಲಿ|ತೆಗೆಯ$W|ತೆಗೆದರೆ|ಮುರಿ$W|ರದ್ದು$W|ಹಿಂಪಡೆ$W|ಲಾಕ್[- ]?ಇನ್",
    )
    private val returns = words(
        "guarantee|guaranteed|guaranty|assured|pakka|sure|interest|rate|returns?|byaj|" +
            "गारंटी|गारंटीड|पक्का|ब्याज|रेट|रिटर्न|इंटरेस्ट|हमी|हमी(चा|ची|चे)|व्याज$W|परताव$W|नक्की|गॅरंटी$W|" +
            "গ্যারান্টি$W|সুদ$W|রিটার্ন$W|নিশ্চিত|ಗ್ಯಾರಂಟಿ$W|ಬಡ್ಡಿ$W|ರಿಟರ್ನ್$W|ಖಚಿತ$W",
    )
    private val cover = words("life cover|cover|covered|die|dies|death|maut|mrityu|लाइफ कवर|कवर|मौत|मृत्यु|जीवन बीमा|" +
        "लाइफ कव्हर|कव्हर|मृत्यू$W|जीवन विमा|মৃত্যু$W|মারা|কভার|জীবন বীমা|ಸಾವು|ಸತ್ತರೆ|ತೀರಿಕೊಂಡರೆ|ಕವರ್|ಜೀವ ವಿಮೆ$W")
    private val pay = words(
        "pay|paying|premium|deposit|invest|bhar[a-z]*|dena|deni|dene|jama|installments?|kist|" +
            "भर[\\p{L}\\p{M}]*|देना|देनी|देने|प्रीमियम|जमा|किस्त|हप्त$W|द्याव$W|" +
            "দিতে|দেব|দেবো|জমা|প্রিমিয়াম|কিস্তি|ಕಟ್ಟ$W|ಪಾವತಿ$W|ಕೊಡ$W|ಪ್ರೀಮಿಯಂ|ಕಂತು",
    )
    private val howLong = words(
        "how long|how many (years?|times)|when|till when|kitne (saal|sal|baar|time)|kab|kab tak|" +
            "कितने (साल|वर्ष|बार|टाइम)|कब|कब तक|किती (वर्ष$W|वेळा)|कधी|कधीपर्यंत|केव्हा|" +
            "কত ?(বছর|দিন|বার)$W|কবে|ಎಷ್ಟು (ವರ್ಷ|ದಿನ|ಬಾರಿ|ಸಲ)$W|ಯಾವಾಗ",
    )
    private val howMuch = words("how much|what amount|kitna|kitni|kitne|कितना|कितनी|कितने|किती|কত|কতটা|ಎಷ್ಟು")
    private val receive = words("get|receive|maturity|mature|end|milega|milegi|milenge|wapas|vapas|मिलेगा|मिलेगी|मिलेंगे|वापस|मैच्योरिटी|परिपक्वता|" +
        "मिळ$W|परत|পাব$W|পাও$W|ফেরত|ಸಿಗ$W|ವಾಪಸ್|ಬರುತ್ತ$W")
    private val product = words("fd|insurance|policy|deposit|बीमा|इंश्योरेंस|इन्श्योरेंस|पॉलिसी|विमा|বীমা|বিমা|পলিসি|ইন্সুরেন্স|ವಿಮ$W|ಪಾಲಿಸಿ$W")
    private val whatIsIt = words(
        "is (this|it|that)|what is this|or|ya|kya|hai|really|या|क्या|है|आहे|की|का|काय|কি|কী|না|নাকি|এটা|এটি|ಇದು|ಏನು|ಅಥವಾ",
    )

    fun answer(question: String, facts: DocumentFacts?, lines: List<DocLine> = emptyList()): PaperAnswer {
        if (facts == null) return PaperAnswer(NO_DOCUMENT, null)
        val q = PromiseFinder.markFd(TextNormalizer.normalize(question))
        fun asks(r: Regex) = r.containsMatchIn(q)
        fun quote(line: DocLine?) = line?.let { PaperAnswer(PAPER_SAYS, it) } ?: PaperAnswer(NOT_FOUND, null)

        return when {
            asks(leaving) -> quote(facts.lockIn ?: facts.freeWithdrawal)
            asks(returns) -> quote(facts.notGuaranteed ?: facts.guaranteedRate?.source)
            asks(cover) -> quote(facts.lifeCover)
            asks(howLong) && asks(pay) ->
                facts.paymentYears?.let { PaperAnswer(mustPayFor(it.value), it.source) } ?: quote(null)
            asks(howMuch) && asks(receive) -> quote(facts.maturityAmount?.source)
            asks(howMuch) && asks(pay) -> quote(facts.yearlyPayment?.source)
            asks(howLong) -> quote(facts.policyYears?.source)
            asks(product) && asks(whatIsIt) -> PaperAnswer(facts.type.verdict(), facts.typeEvidence.firstOrNull())
            else -> quote(lineWithEveryWord(q, lines))
        }
    }

    // Question words and small words that say nothing about the subject.
    private val small = (
        "the a an is are was it this that these those what which who whom whose where why how when will would can could " +
            "should shall do does did have has had i me my mine we our you your he she they them of on in at to for from with " +
            "about and or if any there here be been tell say says said written paper show please sir madam much many more bank " +
            "kya hai hain ho hoga hogi kaun kaunsa kaise kahan kyun ka ki ke ko se mein me par aur ya yeh ye woh wo mera meri mere " +
            "mujhe isme ismein iska iski iske batao bataiye likha milega milegi milenge lagega lagegi kitna kitne kitni koi kuch " +
            "क्या है हैं हो होगा होगी कौन कौनसा कैसे कहां क्यों का की के को से में पर और या यह ये वह वो मेरा मेरी मेरे मुझे इसमें इसका " +
            "इसकी इसके बताओ बताइए लिखा मिलेगा मिलेगी मिलेंगे लगेगा लगेगी कितना कितने कितनी कोई कुछ सर मैडम बैंक पेपर " +
            "आहे आहेत असेल काय कोण कोणता कोणती कसे कुठे का ही हे हा मला माझा माझी माझे मी तुम्ही यात याचा याची याचे किती मिळेल लागेल सांगा " +
            "এটা এটি এতে এর কি কী কে কোন কোনো কীভাবে কোথায় কেন আমি আমার আমাকে আপনি আছে হবে লাগবে কত বলুন " +
            "ಇದು ಇದರ ಇದರಲ್ಲಿ ಏನು ಯಾರು ಯಾವ ಯಾವುದು ಹೇಗೆ ಎಲ್ಲಿ ಏಕೆ ನಾನು ನನ್ನ ನನಗೆ ನೀವು ಇದೆ ಇದೆಯೇ ಇದೆಯಾ ಎಷ್ಟು ಹೇಳಿ"
        ).split(' ').map(TextNormalizer::clean).toSet()

    /** The recognizers write these English words in the local script; papers print them in English. */
    private val printedAs = mapOf(
        "nominee" to "नॉमिनी নমিনি ನಾಮಿನಿ", "tax" to "टैक्स टॅक्स ট্যাক্স ಟ್ಯಾಕ್ಸ್ ತೆರಿಗೆ", "charge" to "चार्ज चार्जेस চার্জ ಚಾರ್ಜ್ ಶುಲ್ಕ",
        "bonus" to "बोनस বোনাস ಬೋನಸ್", "loan" to "लोन লোন ಲೋನ್ ಸಾಲ",
    ).flatMap { (english, said) -> said.split(' ').map { TextNormalizer.clean(it) to english } }.toMap()
    private val token = Regex("[\\p{L}\\p{M}\\d]+")

    private fun lineWithEveryWord(q: String, lines: List<DocLine>): DocLine? {
        val important = token.findAll(q).map { it.value }.filter { it !in small && it.length > 1 }
            .map { w -> (printedAs[w] ?: w).let { if (it.length > 4) it.removeSuffix("s") else it } }.distinct()
            .map { Regex(L + Regex.escape(it)) }.toList()
        if (important.isEmpty()) return null
        return lines.firstOrNull { l -> TextNormalizer.normalize(l.text).let { n -> important.all { it.containsMatchIn(n) } } }
    }
}
