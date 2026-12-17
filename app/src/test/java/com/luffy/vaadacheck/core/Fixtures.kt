package com.luffy.vaadacheck.core

/**
 * Ten short documents as OCR would give them: one DocLine per printed line, with its page.
 * "--- page N" starts a new page. 5 insurance, 4 FD, 1 unclear (spec section 7).
 * SAMPLE_LIFE and SAMPLE_BANK hold the same text as the printable samples in samples/ (step 3).
 */
object Fixtures {
    fun doc(text: String): List<DocLine> {
        var page = 1
        val out = mutableListOf<DocLine>()
        text.trimIndent().lines().forEach { raw ->
            val line = raw.trim()
            when {
                line.startsWith("--- page ") -> page = line.removePrefix("--- page ").trim().toInt()
                line.isNotEmpty() -> out += DocLine(page, line)
            }
        }
        return out
    }

    val SAMPLE_LIFE = doc(
        """
        --- page 1
        SAMPLE - NOT A REAL DOCUMENT
        Sample Life Ltd.
        Policy Document
        Sample Life Assured Savings Plan is a life insurance policy.
        UIN: 999N000V01
        Name of the policyholder: ____________
        --- page 2
        SAMPLE - NOT A REAL DOCUMENT
        Life cover: the sum assured on death is ₹10,00,000 (₹10 lakh).
        If the life assured dies during the policy term, the nominee gets the sum assured.
        --- page 3
        SAMPLE - NOT A REAL DOCUMENT
        Premium payment term: 10 years
        You must pay the premium every year for 10 years.
        Policy term: 20 years
        --- page 4
        SAMPLE - NOT A REAL DOCUMENT
        Annual premium: ₹1,00,000
        Benefit illustration
        Illustrated maturity amount after 20 years: ₹20,00,000
        --- page 5
        SAMPLE - NOT A REAL DOCUMENT
        Returns are not guaranteed. The maturity amount depends on the bonus declared by the company.
        रिटर्न की गारंटी नहीं है।
        Lock-in period: 5 years. If you stop paying before 5 years, you get no surrender value.
        """
    )

    val ULIP_HINDI = doc(
        """
        --- page 1
        यूनिट लिंक्ड बीमा योजना (ULIP)
        IRDAI पंजीकरण संख्या 999
        --- page 2
        वार्षिक प्रीमियम: ₹50,000
        प्रीमियम भुगतान अवधि: 7 वर्ष
        Returns are subject to market risks.
        --- page 3
        5 वर्ष की लॉक-इन अवधि है।
        """
    )

    val ENDOWMENT_NOT_FD = doc(
        """
        --- page 1
        Sample Endowment Plan
        This policy is not a fixed deposit and is not covered by DICGC.
        Sum assured: ₹5,00,000
        --- page 2
        Premium payment term: 15 years
        Surrender charges apply if you stop the policy early.
        """
    )

    val GUARANTEED_INCOME = doc(
        """
        --- page 1
        Sample Guaranteed Income Insurance Plan
        Policyholder copy
        --- page 2
        Annual premium: ₹50,000
        Premium payment term: 5 years
        Policy term: 10 years
        Guaranteed maturity amount: ₹4,00,000
        """
    )

    val JEEVAN_HINDI = doc(
        """
        --- page 1
        जीवन बीमा पॉलिसी
        बीमित राशि: ₹5 लाख
        --- page 2
        वार्षिक प्रीमियम: ₹25,000
        प्रीमियम भुगतान अवधि: 12 वर्ष
        पॉलिसी अवधि: 15 वर्ष
        IRDAI Regn. No. 999
        """
    )

    val SAMPLE_BANK = doc(
        """
        --- page 1
        SAMPLE - NOT A REAL DOCUMENT
        Sample Bank
        Fixed Deposit Receipt
        Deposit amount: ₹1,00,000
        Period: 3 years
        Rate of interest: 7.10% per year
        Maturity amount: ₹1,23,500
        --- page 2
        SAMPLE - NOT A REAL DOCUMENT
        Premature withdrawal is allowed with a penalty of 1%.
        Deposits are insured by DICGC (Deposit Insurance and Credit Guarantee Corporation) up to ₹5 lakh.
        """
    )

    val FD_HINDI = doc(
        """
        --- page 1
        सावधि जमा रसीद
        फिक्स्ड डिपॉज़िट
        ब्याज दर: 7.25% प्रति वर्ष
        --- page 2
        समय से पहले निकासी पर 0.5% जुर्माना लगेगा।
        DICGC द्वारा ₹5 लाख तक सुरक्षित।
        """
    )

    val TERM_DEPOSIT_SENIOR = doc(
        """
        --- page 1
        Term Deposit Advice
        Rate of interest: 7.5% per year
        No penalty on premature withdrawal for senior citizens.
        """
    )

    val TAX_SAVER_FD = doc(
        """
        --- page 1
        Tax Saver Fixed Deposit
        Term deposit with a lock-in period of 5 years
        Premature withdrawal is not allowed.
        Rate of interest: 6.5% per year
        """
    )

    val UNCLEAR_BROCHURE = doc(
        """
        --- page 1
        Sample Investment Plan
        Invest ₹1 lakh and grow your money.
        As per bank policy, ask your relationship manager for details.
        """
    )

    val ALL: List<Pair<String, Pair<List<DocLine>, DocType>>> = listOf(
        "sample life" to (SAMPLE_LIFE to DocType.INSURANCE),
        "ulip hindi" to (ULIP_HINDI to DocType.INSURANCE),
        "endowment not fd" to (ENDOWMENT_NOT_FD to DocType.INSURANCE),
        "guaranteed income" to (GUARANTEED_INCOME to DocType.INSURANCE),
        "jeevan hindi" to (JEEVAN_HINDI to DocType.INSURANCE),
        "sample bank" to (SAMPLE_BANK to DocType.FD),
        "fd hindi" to (FD_HINDI to DocType.FD),
        "term deposit senior" to (TERM_DEPOSIT_SENIOR to DocType.FD),
        "tax saver fd" to (TAX_SAVER_FD to DocType.FD),
        "unclear brochure" to (UNCLEAR_BROCHURE to DocType.UNSURE),
    )
}
