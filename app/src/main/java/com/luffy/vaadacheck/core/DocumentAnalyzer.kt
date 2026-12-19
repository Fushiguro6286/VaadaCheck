package com.luffy.vaadacheck.core

/**
 * Reads the scanned lines and decides FD, insurance or unsure, and pulls out the facts.
 * Every fact keeps the exact line and page it came from. If two lines give different values, the fact stays empty.
 */
object DocumentAnalyzer {

    private val INSURANCE_WORDS = listOf(
        "insurance", "premium", "policy", "policyholder", "sum assured", "life assured", "irdai", "uin", "ulip", "endowment plan",
        "बीमा", "प्रीमियम", "बीमित राशि", "विमा", "विमाधारक", "पॉलिसी",
    )
    private val FD_WORDS = listOf(
        "fixed deposit", "term deposit", "deposit receipt", "rate of interest", "dicgc", "premature withdrawal",
        "सावधि जमा", "फिक्स्ड डिपॉज़िट", "मुदत ठेव", "फिक्स्ड डिपॉझिट", "ठेव पावती", "व्याज दर", "व्याजदर",
    )
    /** Words that make a readable proof line for the Verdict screen. */
    private val STRONG = setOf("insurance", "endowment plan", "बीमा", "विमा", "मुदत ठेव", "fixed deposit", "term deposit", "सावधि जमा", "फिक्स्ड डिपॉज़िट")
    private const val NOT_FD = "not a fixed deposit"

    // "This is not a fixed deposit" is evidence for insurance, not for FD.
    private val notFd = Regex(
        "not (a |an )?(fd|fixed deposit|bank deposit|term deposit|deposit)(?![a-z])|not (covered|insured) (by|under) dicgc|" +
            "(एफडी|सावधि जमा|फिक्स्ड डिपॉजिट|जमा) नहीं|(एफडी|ठेव) नाही",
    )

    private fun phrase(w: String): Regex {
        val n = TextNormalizer.normalize(w)
        return if (n.first() in 'a'..'z') Regex("(?<![a-z])${Regex.escape(n)}(?![a-z])") else Regex(Regex.escape(n))
    }

    private val insuranceRegex = INSURANCE_WORDS.associateWith(::phrase)
    private val fdRegex = FD_WORDS.associateWith(::phrase)

    private val years = Regex("(\\d+)\\s*(years?|yrs?|saal|sal|साल|वर्षों|वर्ष|बरस|baras)(?![a-z])")
    private val rate = Regex("(\\d+(?:\\.\\d+)?)\\s*%")

    private val payTermKw = Regex(
        "premium payment term|premium paying term|payment term|paying term|(?<![a-z])ppt(?![a-z])|pay (the )?premiums?|" +
            "प्रीमियम भुगतान|भुगतान अवधि|(हप्ता|हप्ते|प्रीमियम) (भरण्याचा|भरणा) कालावधी",
    )
    private val policyTermKw = Regex("policy term|term of the policy|policy period|पॉलिसी अवधि|पालिसी अवधि|पॉलिसी(चा)? कालावधी|पॉलिसी(ची)? मुदत")
    private val yearlyKw = Regex(
        "annual premium|yearly premium|annuali[sz]ed premium|premium per (year|annum)|वार्षिक प्रीमियम|सालाना प्रीमियम|" +
            "वार्षिक (विमा )?हप्ता",
    )
    private val maturityKw = Regex("maturity|परिपक्वता|मुदतपूर्ती")
    private val rateKw = Regex("guaranteed|guarantee|assured|गारंटीड|गारंटी|सुनिश्चित|rate of interest|interest rate|ब्याज|व्याज|हमी")
    private val rateExclude = Regex("penalty|withdraw|loan|जुर्मान|निकासी|ऋण|दंड|मुदतपूर्व|कर्ज")
    val notGuaranteedRe = Regex(
        "not (be )?guaranteed|non[- ]?guaranteed|not assured|no guarantee|गारंटी नहीं|गारंटीड नहीं|सुनिश्चित नहीं|" +
            "market risk|बाजार जोखिम|हमी[\\p{L}\\p{M} ]{0,20}नाही|बाजारातील जोखीम|बाजार जोखीम",
    )
    private val freeRe = Regex(
        "no penalty|without (any )?penalty|nil penalty|penalty[- ]free|no lock[- ]?in|withdraw (at )?any ?time|" +
            "free withdrawal|बिना (किसी )?जुर्मान|कोई जुर्माना नहीं|कभी भी निकाल|" +
            "दंडाशिवाय|दंड [\\p{L}\\p{M} ]{0,20}नाही|दंड नाही|(कधीही|केव्हाही) (पैसे )?काढ",
    )
    private val lockRe = Regex(
        "lock[- ]?in|surrender|discontinu|withdrawal (is )?not allowed|cannot withdraw|can not withdraw|" +
            "not permitted|लॉक[- ]?इन|सरेंडर|जुर्मान|दंड|समर्पण|काढता येणार नाही|काढता येत नाही",
    )
    // "Penalty" alone also appears in tax and late-payment clauses: count it only with a rate or an early-exit word.
    private val exitPenaltyRe = Regex("(?<![a-z])penalty(?![a-z])")
    // "The deposit certificate must be surrendered" means handing in the paper, not a lock-in (real FD terms, 19 Dec).
    private val paperHandedInRe = Regex("surrender\\w*.{0,40}(certificate|receipt|advice|passbook)|(certificate|receipt|advice|passbook).{0,40}surrender")
    private val exitWordsRe = Regex("\\d\\s*%|premature|withdraw|closure|clos(e|ing) (the )?(deposit|account)|encash|break")
    private val lifeRe = Regex(
        "life cover|sum assured|death benefit|life insurance cover|risk cover|जीवन बीमा|बीमित राशि|मृत्यु लाभ|लाइफ कवर|" +
            "जीवन विमा|आयुर्विमा|विमा रक्कम|मृत्यू लाभ",
    )

    private class Line(val src: DocLine, val n: String)

    fun analyze(lines: List<DocLine>): DocumentFacts {
        val ls = lines.map { Line(it, TextNormalizer.normalize(it.text)) }

        val insHits = linkedMapOf<String, MutableList<Line>>()
        val fdHits = linkedMapOf<String, MutableList<Line>>()
        for (l in ls) {
            val deniesFd = notFd.containsMatchIn(l.n)
            if (deniesFd) insHits.getOrPut(NOT_FD) { mutableListOf() } += l
            insuranceRegex.forEach { (w, r) -> if (r.containsMatchIn(l.n)) insHits.getOrPut(w) { mutableListOf() } += l }
            if (!deniesFd) fdRegex.forEach { (w, r) -> if (r.containsMatchIn(l.n)) fdHits.getOrPut(w) { mutableListOf() } += l }
        }
        // At least two different words for a side, and twice as many lines as the other side. Counting lines,
        // not only words, matters for long real papers: a bank's FD terms say "policy" (the bank's own) a few
        // times but "term deposit" on 150 lines (seen on a real 17-page FD terms paper).
        val insLines = insHits.values.flatten().toSet().size
        val fdLines = fdHits.values.flatten().toSet().size
        val type = when {
            insHits.size >= 2 && insLines >= 2 * fdLines -> DocType.INSURANCE
            fdHits.size >= 2 && fdLines >= 2 * insLines -> DocType.FD
            else -> DocType.UNSURE
        }
        val evidence = when (type) {
            DocType.INSURANCE -> rankEvidence(ls, insHits)
            DocType.FD -> rankEvidence(ls, fdHits)
            DocType.UNSURE -> emptyList()
        }

        fun <T> each(read: (Int, Line) -> Pair<T, DocLine>?) = ls.indices.mapNotNull { read(it, ls[it]) }

        return DocumentFacts(
            type = type,
            typeEvidence = evidence,
            paymentYears = agree(each { i, _ -> valueAfter(ls, i, payTermKw, ::firstYears) }),
            policyYears = agree(each { i, _ -> valueAfter(ls, i, policyTermKw, ::firstYears) }),
            yearlyPayment = agree(each { i, _ -> valueAfter(ls, i, yearlyKw, ::money) }),
            // "Sum Assured at Maturity for an Annual Premium of ₹50,000": that amount is the premium, not the maturity.
            maturityAmount = agree(each { i, l -> if (yearlyKw.containsMatchIn(l.n)) null else valueAfter(ls, i, maturityKw, ::money) }),
            guaranteedRate = agree(each { _, l ->
                if (!rateKw.containsMatchIn(l.n) || rateExclude.containsMatchIn(l.n) || notGuaranteedRe.containsMatchIn(l.n)) null
                else rate.find(l.n)?.groupValues?.get(1)?.toDouble()?.takeIf { it in 0.01..50.0 }?.let { it to l.src }
            }),
            notGuaranteed = ls.firstOrNull { notGuaranteedRe.containsMatchIn(it.n) }?.src,
            lockIn = ls.firstOrNull {
                ((lockRe.containsMatchIn(it.n) && !paperHandedInRe.containsMatchIn(it.n)) ||
                    (exitPenaltyRe.containsMatchIn(it.n) && exitWordsRe.containsMatchIn(it.n))) &&
                    !freeRe.containsMatchIn(it.n)
            }?.src,
            freeWithdrawal = ls.firstOrNull { freeRe.containsMatchIn(it.n) }?.src,
            lifeCover = ls.firstOrNull { lifeRe.containsMatchIn(it.n) }?.src,
        )
    }

    /** "This is not a fixed deposit" lines first, then lines with a plain word like "insurance", in page order. */
    private fun rankEvidence(all: List<Line>, hits: Map<String, List<Line>>): List<DocLine> {
        val notFdLines = hits[NOT_FD].orEmpty().toSet()
        val strongLines = hits.filterKeys { it in STRONG }.values.flatten().toSet()
        return hits.values.flatten().distinct()
            .sortedWith(
                compareBy<Line>({ if (it in notFdLines) 0 else if (it in strongLines) 1 else 2 }, { all.indexOf(it) }),
            )
            .take(3)
            .map { it.src }
    }

    /** A limit ("at least five years", "up to 10 years") is a rule for all policies, not this policy's term. */
    private val limitRe = Regex("at least|minimum|(?<![a-z])min\\.|maximum|(?<![a-z])max\\.|up ?to|not (exceed|more than|less than)|" +
        "कम से कम|न्यूनतम|अधिकतम|किमान|कमीत कमी|कमाल|जास्तीत जास्त")

    private fun firstYears(s: String): Int? {
        val m = years.find(s) ?: return null
        if (limitRe.containsMatchIn(s.substring(0, m.range.first))) return null
        return m.groupValues[1].toIntOrNull()?.takeIf { it in 1..100 }
    }

    /** OCR can turn "23,78,430" into "23.78,430" = ₹23. No premium or maturity is under ₹1,000. */
    private fun money(s: String): Long? = TextNormalizer.amounts(s).firstOrNull()?.takeIf { it >= 1_000 }

    /**
     * The value written after [keyword] on line [i]. When the line is only a short label (OCR often splits
     * a table row in two), the value may be on the next line of the same page. The fact points at the label line.
     */
    private fun <T> valueAfter(ls: List<Line>, i: Int, keyword: Regex, read: (String) -> T?): Pair<T, DocLine>? {
        val l = ls[i]
        val m = keyword.find(l.n) ?: return null
        read(l.n.substring(m.range.last + 1))?.let { return it to l.src }
        val next = ls.getOrNull(i + 1) ?: return null
        // A table header with both terms ("PPT Policy Term") has its numbers in columns we can't match up.
        val twoTerms = payTermKw.containsMatchIn(l.n) && policyTermKw.containsMatchIn(l.n)
        val labelOnly = l.n.none { it.isDigit() } && l.n.split(' ').size <= 6 && !twoTerms
        if (labelOnly && next.src.page == l.src.page) read(next.n)?.let { return it to l.src }
        return null
    }

    private fun <T> agree(found: List<Pair<T, DocLine>>): Fact<T>? =
        if (found.isNotEmpty() && found.map { it.first }.distinct().size == 1) Fact(found[0].first, found[0].second) else null
}
