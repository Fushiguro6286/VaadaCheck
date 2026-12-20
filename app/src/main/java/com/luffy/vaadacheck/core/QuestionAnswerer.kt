package com.luffy.vaadacheck.core

/** What the paper says about a question. [line] is null when nothing on the paper answers it. */
data class PaperAnswer(val words: String, val line: DocLine?)

/** What a question is about. Each topic points at one fact or one kind of line on the paper. */
enum class Topic { INSURED, CANCEL, LEAVING, CHARGES, RETURNS, NOMINEE, COVER, PAY_YEARS, MATURITY, YEARLY, POLICY_YEARS, PRODUCT }

/** A question every customer should ask before signing. [text] is English; the screen shows tr() of it. */
data class KeyQuestion(val text: String, val topic: Topic)

private val WHAT_IS_IT = KeyQuestion("Is this an FD or insurance?", Topic.PRODUCT)
private val FOR_INSURANCE = listOf(
    WHAT_IS_IT,
    KeyQuestion("For how many years must I pay?", Topic.PAY_YEARS),
    KeyQuestion("What do I get back if I stop after two years?", Topic.LEAVING),
    KeyQuestion("Is the return guaranteed, and where is it written?", Topic.RETURNS),
    KeyQuestion("What charges are cut from my money?", Topic.CHARGES),
    KeyQuestion("If I change my mind, how many days do I have to cancel?", Topic.CANCEL),
)
private val FOR_FD = listOf(
    WHAT_IS_IT,
    KeyQuestion("What is the interest rate, and is it fixed?", Topic.RETURNS),
    KeyQuestion("What is the penalty if I break this FD early?", Topic.LEAVING),
    KeyQuestion("Is this deposit insured by DICGC?", Topic.INSURED),
    KeyQuestion("Who is the nominee on this form?", Topic.NOMINEE),
)
val ALL_KEY_QUESTIONS = (FOR_INSURANCE + FOR_FD).distinct()

/** Without a clear FD paper the insurance list is asked: it holds the questions that protect the customer. */
fun keyQuestions(type: DocType?): List<KeyQuestion> = if (type == DocType.FD) FOR_FD else FOR_INSURANCE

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

    private val insured = words("dicgc|डीआईसीजीसी|डीआयसीजीसी|ডিআইসিজিসি|ಡಿಐಸಿಜಿಸಿ")
    private val mindChange = words(
        "free[- ]?look|cooling[- ]?off|chang(e|ed) my mind|mann? badal[a-z]*|फ्री[- ]?लुक|मन बदल$W|इरादा बदल$W|विचार बदल$W|" +
            "মত বদল$W|মন বদল$W|ফ্রি[- ]?লুক|ಮನಸ್ಸು ಬದಲ$W|ಫ್ರೀ[- ]?ಲುಕ್",
    )
    private val charges = words(
        "charges?|fees?|commission|deducted|shulk|चार्ज$W|शुल्क$W|फीस|कमीशन|कमिशन|कटौती|চার্জ$W|ফি|কমিশন|ಶುಲ್ಕ$W|ಚಾರ್ಜ್$W|ಕಮಿಷನ್",
    )
    private val nominee = words("nominee|nomination|नॉमिनी|नामांकित$W|वारस$W|নমিনি$W|ನಾಮಿನಿ$W")
    private val leaving = words(
        "penalty|मोड$W|दंड|जुर्माना|জরিমানা|ದಂಡ$W|stop|stopping|withdraw|withdrawal|surrender|lock[- ]?in|close|cancel|break|take (my |the )?money (out|back)|get (my |the )?money back|" +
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

    // Lines of the paper, in the languages papers are read in: English, Hindi, Marathi.
    private val chargesLine = words("charges?|fees?|commission|deducted|deductions?|शुल्क|प्रभार|कटौती|कमीशन|कमिशन")
    private val cancelLine = words("free[- ]?look|cooling[- ]?off|फ्री[- ]?लुक|निःशुल्क अवलोकन")
    private val nomineeLine = words("nominees?|nomination|नॉमिनी|नामिती|नामांकन|नामनिर्देशन|नामांकित$W")
    private val insuredLine = words("dicgc|deposit insurance")

    /** A sentence only counts as a question when it sounds like one: the salesperson uses the same words to sell. */
    private val questionWords = words(
        "what|which|how|when|who|whose|why|is (it|this|that|there|the)|are (there|the|you)|can (i|we)|will (i|it|you)|do (i|we|you)|does (it|this)|" +
            "kya|kitn[a-z]*|kab|kaun|kaise|kyun?|क्या|कितन$W|कब|कौन|कैसे|क्यों|काय|का|किती|कधी|कोण$W|कसे|" +
            "কি|কী|কত$W|কবে|কে|কোন|কেন|ಏನು|ಎಷ್ಟು|ಯಾವಾಗ|ಯಾರು|ಯಾವ$W|ಹೇಗೆ|ಏಕೆ",
    )

    private fun topic(q: String): Topic? {
        fun asks(r: Regex) = r.containsMatchIn(q)
        return when {
            asks(insured) -> Topic.INSURED
            asks(mindChange) -> Topic.CANCEL
            asks(leaving) -> Topic.LEAVING
            asks(charges) -> Topic.CHARGES
            asks(returns) -> Topic.RETURNS
            asks(nominee) -> Topic.NOMINEE
            asks(cover) -> Topic.COVER
            asks(howLong) && asks(pay) -> Topic.PAY_YEARS
            asks(howMuch) && asks(receive) -> Topic.MATURITY
            asks(howMuch) && asks(pay) -> Topic.YEARLY
            asks(howLong) -> Topic.POLICY_YEARS
            asks(product) && asks(whatIsIt) -> Topic.PRODUCT
            else -> null
        }
    }

    private fun clean(question: String) = PromiseFinder.markFd(TextNormalizer.normalize(question))

    fun topicOf(question: String): Topic? = topic(clean(question))

    /** The topic of a question heard in the conversation, or null when the sentence is not a question. */
    fun topicAsked(sentence: String): Topic? =
        if ('?' in sentence || questionWords.containsMatchIn(TextNormalizer.normalize(sentence))) topicOf(sentence) else null

    fun answer(question: String, facts: DocumentFacts?, lines: List<DocLine> = emptyList()): PaperAnswer {
        if (facts == null) return PaperAnswer(NO_DOCUMENT, null)
        val q = clean(question)
        fun quote(line: DocLine?) = line?.let { PaperAnswer(PAPER_SAYS, it) } ?: PaperAnswer(NOT_FOUND, null)
        fun having(r: Regex) = lines.filter { r.containsMatchIn(TextNormalizer.normalize(it.text)) }

        return when (topic(q)) {
            Topic.INSURED -> quote(having(insuredLine).firstOrNull())
            Topic.CANCEL -> quote(having(cancelLine).firstOrNull())
            Topic.LEAVING -> quote(facts.lockIn ?: facts.freeWithdrawal)
            // A line with a number says more about charges than a heading does.
            Topic.CHARGES -> quote(having(chargesLine).let { all -> all.firstOrNull { l -> l.text.any(Char::isDigit) } ?: all.firstOrNull() })
            Topic.RETURNS -> quote(facts.notGuaranteed ?: facts.guaranteedRate?.source)
            Topic.NOMINEE -> quote(having(nomineeLine).firstOrNull())
            Topic.COVER -> quote(facts.lifeCover)
            Topic.PAY_YEARS -> facts.paymentYears?.let { PaperAnswer(mustPayFor(it.value), it.source) } ?: quote(null)
            Topic.MATURITY -> quote(facts.maturityAmount?.source)
            Topic.YEARLY -> quote(facts.yearlyPayment?.source)
            Topic.POLICY_YEARS -> quote(facts.policyYears?.source)
            Topic.PRODUCT -> PaperAnswer(facts.type.verdict(), facts.typeEvidence.firstOrNull())
            null -> quote(lineWithEveryWord(q, lines))
        }
    }

    /** Lines that share words with the question, best first. The AI on the phone can only read a few lines. */
    fun nearbyLines(question: String, lines: List<DocLine>, max: Int): List<DocLine> {
        val important = importantWords(clean(question))
        return lines.map { l -> TextNormalizer.normalize(l.text).let { n -> l to important.count { it.containsMatchIn(n) } } }
            .filter { it.second > 0 }.sortedByDescending { it.second }.take(max).map { it.first }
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

    private fun importantWords(q: String): List<Regex> =
        token.findAll(q).map { it.value }.filter { it !in small && it.length > 1 }
            .map { w -> (printedAs[w] ?: w).let { if (it.length > 4) it.removeSuffix("s") else it } }.distinct()
            .map { Regex(L + Regex.escape(it)) }.toList()

    private fun lineWithEveryWord(q: String, lines: List<DocLine>): DocLine? {
        val important = importantWords(q)
        if (important.isEmpty()) return null
        return lines.firstOrNull { l -> TextNormalizer.normalize(l.text).let { n -> important.all { it.containsMatchIn(n) } } }
    }
}
