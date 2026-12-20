package com.luffy.vaadacheck.core

import com.luffy.vaadacheck.core.PromiseType.FORCED_ADDON
import com.luffy.vaadacheck.core.PromiseType.GUARANTEED_RETURN
import com.luffy.vaadacheck.core.PromiseType.LIFE_COVER
import com.luffy.vaadacheck.core.PromiseType.LIKE_FD
import com.luffy.vaadacheck.core.PromiseType.SHORT_PAYMENT
import com.luffy.vaadacheck.core.PromiseType.WITHDRAW_ANYTIME
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The five languages (spec section 19): every text is translated, and Marathi, Bengali and Kannada speech is understood. */
class LanguagesTest {
    private val others = Lang.entries - Lang.EN

    @After
    fun backToEnglish() { Language.current = Lang.EN }

    private fun <T> inLanguage(lang: Lang, block: () -> T): T {
        Language.current = lang
        return try { block() } finally { Language.current = Lang.EN }
    }

    // ------------------------------------------------------------ the table

    /** Every text written as tr("...") in the app, so a new text without a translation fails here. */
    private val usedInApp: Set<String> by lazy {
        val root = listOf(File("src/main/java"), File("app/src/main/java")).first { it.exists() }
        val call = Regex("(?<![A-Za-z])tr\\(\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
        root.walk().filter { it.extension == "kt" && it.name !in setOf("Translations.kt", "Language.kt") }
            .flatMap { f -> call.findAll(f.readText()).map { it.groupValues[1].replace("\\\"", "\"").replace("\\n", "\n") } }
            .toSet() + ALL_KEY_QUESTIONS.map { it.text }
    }

    @Test
    fun everyTextInTheAppIsTranslated() {
        assertTrue("the search for tr() found almost nothing", usedInApp.size > 100)
        assertEquals(emptySet<String>(), usedInApp - TRANSLATIONS.keys)
        assertEquals("translations nobody uses", emptySet<String>(), TRANSLATIONS.keys - usedInApp)
    }

    @Test
    fun translationsKeepTheirPlaceholdersAndScript() {
        val slot = Regex("\\{\\d\\}")
        val script = mapOf(Lang.HI to '\u0900'..'\u097F', Lang.MR to '\u0900'..'\u097F', Lang.BN to '\u0980'..'\u09FF', Lang.KN to '\u0C80'..'\u0CFF')
        // The danda is shared by Hindi and Bengali.
        val indic = Regex("[\u0900-\u0963\u0966-\u0DFF]")
        TRANSLATIONS.forEach { (en, all) ->
            others.forEach { lang ->
                val words = all.getValue(lang)
                assertEquals("$lang: $en", slot.findAll(en).map { it.value }.toSet(), slot.findAll(words).map { it.value }.toSet())
                assertTrue("$lang has another script's letters: $words", indic.findAll(words).all { it.value[0] in script.getValue(lang) })
                assertTrue("$lang is empty for $en", words.isNotBlank())
            }
        }
    }

    @Test
    fun valuesWithDollarSignsAndBracesAreSafe() = inLanguage(Lang.HI) {
        assertEquals("कागज़: \$1 {0}", tr("The paper: {0}", "\$1 {0}"))
    }

    // ------------------------------------------------------------ what the salesperson says

    private val lines: Map<Lang, List<Pair<String, Expect>>> = mapOf(
        Lang.MR to listOf(
            "सर, हे अगदी एफडीसारखे आहे" to Expect(LIKE_FD),
            "ही एफडीच आहे, फक्त नाव वेगळे आहे" to Expect(LIKE_FD),
            "हे फिक्स्ड डिपॉझिट प्रमाणेच आहे" to Expect(LIKE_FD),
            "बारा टक्के हमी मिळेल" to Expect(GUARANTEED_RETURN, rate = 12.0),
            "१२% गॅरंटीड परतावा आहे" to Expect(GUARANTEED_RETURN, rate = 12.0),
            "तुमचे पैसे दुप्पट होतील" to Expect(GUARANTEED_RETURN, doubles = true),
            "नक्की परतावा मिळतो" to Expect(GUARANTEED_RETURN),
            "पैसे कधीही काढता येतात" to Expect(WITHDRAW_ANYTIME),
            "कोणताही लॉक-इन नाही" to Expect(WITHDRAW_ANYTIME),
            "फक्त तीन वर्षे पैसे भरायचे" to Expect(SHORT_PAYMENT, years = 3),
            "पैसे एकदाच भरायचे आहेत" to Expect(SHORT_PAYMENT, years = 1),
            "कर्जासाठी हा विमा घ्यावाच लागेल" to Expect(FORCED_ADDON),
            "विम्याशिवाय कर्ज मिळणार नाही" to Expect(FORCED_ADDON),
        ),
        Lang.BN to listOf(
            "স্যার, এটা একদম এফডির মতো" to Expect(LIKE_FD),
            "এটা এফডি" to Expect(LIKE_FD),
            "ফিক্সড ডিপোজিটের মতোই" to Expect(LIKE_FD),
            "১২% গ্যারান্টি পাবেন" to Expect(GUARANTEED_RETURN, rate = 12.0),
            "বারো শতাংশ নিশ্চিত রিটার্ন" to Expect(GUARANTEED_RETURN, rate = 12.0),
            "আপনার টাকা দ্বিগুণ হয়ে যাবে" to Expect(GUARANTEED_RETURN, doubles = true),
            "যেকোনো সময় টাকা তুলতে পারবেন" to Expect(WITHDRAW_ANYTIME),
            "কোনো লক-ইন নেই" to Expect(WITHDRAW_ANYTIME),
            "শুধু তিন বছর টাকা দিতে হবে" to Expect(SHORT_PAYMENT, years = 3),
            "টাকা একবারই দিতে হবে" to Expect(SHORT_PAYMENT, years = 1),
            "লোনের জন্য এই বীমা নিতেই হবে" to Expect(FORCED_ADDON),
            "এটা ছাড়া লোন পাশ হবে না" to Expect(FORCED_ADDON),
        ),
        Lang.KN to listOf(
            "ಸರ್, ಇದು ಎಫ್‌ಡಿ ತರಹವೇ" to Expect(LIKE_FD),
            "ಇದು ಎಫ್‌ಡಿಯಂತೆ ಇದೆ" to Expect(LIKE_FD),
            "ಇದು ಫಿಕ್ಸೆಡ್ ಡೆಪಾಸಿಟ್ ಹಾಗೆ" to Expect(LIKE_FD),
            "12% ಗ್ಯಾರಂಟಿ ಸಿಗುತ್ತದೆ" to Expect(GUARANTEED_RETURN, rate = 12.0),
            "ಶೇಕಡಾ ಹನ್ನೆರಡು ಖಚಿತ ಬಡ್ಡಿ" to Expect(GUARANTEED_RETURN, rate = 12.0),
            "ನಿಮ್ಮ ಹಣ ಎರಡರಷ್ಟಾಗುತ್ತದೆ" to Expect(GUARANTEED_RETURN, doubles = true),
            "ಯಾವಾಗ ಬೇಕಾದರೂ ಹಣ ತೆಗೆಯಬಹುದು" to Expect(WITHDRAW_ANYTIME),
            "ಯಾವುದೇ ಲಾಕ್ ಇನ್ ಇಲ್ಲ" to Expect(WITHDRAW_ANYTIME),
            "ಕೇವಲ ಮೂರು ವರ್ಷ ಹಣ ಕಟ್ಟಿದರೆ ಸಾಕು" to Expect(SHORT_PAYMENT, years = 3),
            "ಒಂದೇ ಬಾರಿ ಹಣ ಕಟ್ಟಬೇಕು" to Expect(SHORT_PAYMENT, years = 1),
            "ಸಾಲಕ್ಕೆ ಈ ವಿಮೆ ತೆಗೆದುಕೊಳ್ಳಲೇಬೇಕು" to Expect(FORCED_ADDON),
            "ವಿಮೆ ಇಲ್ಲದೆ ಲೋನ್ ಸಿಗುವುದಿಲ್ಲ" to Expect(FORCED_ADDON),
        ),
    )

    private val safe = mapOf(
        Lang.MR to listOf(
            "ही एफडी नाही, हा विमा आहे", "परताव्याची हमी नाही", "पाच वर्षांआधी पैसे काढता येत नाहीत",
            "दहा वर्षे पैसे भरावे लागतील", "विमा घेणे गरजेचे नाही", "कृपया इथे सही करा", "तुमची ही एफडी संपली",
            "एकदा फॉर्म भरा", "कर्जासाठी हे कागद आवश्यक आहेत", "एफडीपेक्षा जास्त परतावा मिळेल", "पाच वर्षांचा लॉक-इन आहे",
        ),
        Lang.BN to listOf(
            "এটা এফডি নয়, এটা বীমা", "রিটার্নের গ্যারান্টি নেই", "পাঁচ বছরের আগে টাকা তোলা যাবে না",
            "দশ বছর টাকা দিতে হবে", "বীমা নেওয়া জরুরি নয়", "এখানে সই করুন", "এটা কি এফডি?",
            "একবার ফর্ম জমা দিন", "লোনের জন্য এই কাগজ জরুরি", "এটা এফডি থেকে ভালো", "পাঁচ বছরের লক-ইন আছে",
        ),
        Lang.KN to listOf(
            "ಇದು ಎಫ್‌ಡಿ ಅಲ್ಲ, ಇದು ವಿಮೆ", "ರಿಟರ್ನ್‌ಗೆ ಗ್ಯಾರಂಟಿ ಇಲ್ಲ", "ಐದು ವರ್ಷದ ಮೊದಲು ಹಣ ತೆಗೆಯಲು ಆಗುವುದಿಲ್ಲ",
            "ಹತ್ತು ವರ್ಷ ಹಣ ಕಟ್ಟಬೇಕು", "ವಿಮೆ ಕಡ್ಡಾಯ ಅಲ್ಲ", "ಇಲ್ಲಿ ಸಹಿ ಮಾಡಿ", "ನಿಮಗೆ ಲೋನ್ ಬೇಕು ಅಲ್ವಾ",
            "ಒಮ್ಮೆ ಫಾರ್ಮ್ ತುಂಬಿ", "ಸಾಲಕ್ಕೆ ಇದು ಕಡ್ಡಾಯ ದಾಖಲೆ", "ಎಫ್‌ಡಿಗಿಂತ ಹೆಚ್ಚು ಲಾಭ", "ಐದು ವರ್ಷದ ಲಾಕ್ ಇನ್ ಇದೆ",
        ),
        Lang.HI to listOf(
            "एक बार फॉर्म भर दीजिए", "Sir ek baar form bhar dijiye", "लोन के लिए ये कागज जरूरी हैं", "आज ही एफडी करा लीजिए",
        ),
    )

    @Test
    fun findsPromisesInEachLanguage() = lines.forEach { (lang, all) ->
        val missed = all.filterNot { (line, e) -> matches(PromiseFinder.find(line), e) }
        println("PromiseFinder $lang: ${all.size - missed.size}/${all.size} promise lines found")
        assertEquals("$lang missed", emptyList<Any>(), missed.map { it to PromiseFinder.find(it.first) })
        all.forEach { (line, e) ->
            assertEquals("extra promises in: $line", emptyList<Promise>(), PromiseFinder.find(line).filter { it.type != e.type })
        }
    }

    @Test
    fun noFalseAlertsInEachLanguage() = safe.forEach { (lang, all) ->
        val alerts = all.map { it to PromiseFinder.find(it) }.filter { it.second.isNotEmpty() }
        println("PromiseFinder $lang: ${alerts.size}/${all.size} safe lines alerted")
        assertEquals(emptyList<Any>(), alerts)
    }

    /** Reading our own words for a promise aloud must give the same promise: checks the words and the rules together. */
    @Test
    fun ourOwnWordsForEachPromiseAreUnderstood() {
        val all = listOf(
            Promise(LIKE_FD, "", null, null), Promise(GUARANTEED_RETURN, "", 12.0, null), Promise(GUARANTEED_RETURN, "", null, null),
            Promise(GUARANTEED_RETURN, "", null, null, doubles = true), Promise(WITHDRAW_ANYTIME, "", null, null),
            Promise(SHORT_PAYMENT, "", null, 1), Promise(SHORT_PAYMENT, "", null, 3), Promise(FORCED_ADDON, "", null, null),
            Promise(LIFE_COVER, "", null, null),
        )
        others.forEach { lang ->
            all.forEach { p ->
                val said = inLanguage(lang) { p.plainTitle() }
                assertTrue("$lang: $said -> ${PromiseFinder.find(said)}", matches(PromiseFinder.find(said), Expect(p.type, p.rate, p.years, p.doubles)))
            }
        }
    }

    // ------------------------------------------------------------ what the customer asks

    @Test
    fun importantQuestionsGiveTheSameLineInEveryLanguage() {
        val facts = DocumentAnalyzer.analyze(Fixtures.SAMPLE_LIFE)
        ALL_KEY_QUESTIONS.forEach { (q, topic) ->
            val expected = QuestionAnswerer.answer(q, facts, Fixtures.SAMPLE_LIFE).line
            assertEquals(q, topic, QuestionAnswerer.topicAsked(q))
            others.forEach { lang -> assertEquals("$lang: $q", topic, QuestionAnswerer.topicAsked(inLanguage(lang) { tr(q) })) }
            others.forEach { lang ->
                val asked = inLanguage(lang) { tr(q) }
                assertEquals("$lang: $asked", expected, QuestionAnswerer.answer(asked, facts, Fixtures.SAMPLE_LIFE).line)
            }
        }
    }

    @Test
    fun moreQuestionsInEachLanguage() {
        val facts = DocumentAnalyzer.analyze(Fixtures.SAMPLE_LIFE)
        fun line(q: String) = QuestionAnswerer.answer(q, facts, Fixtures.SAMPLE_LIFE).line
        listOf("परताव्याची हमी आहे का?", "রিটার্নের গ্যারান্টি আছে?", "ಬಡ್ಡಿ ಗ್ಯಾರಂಟಿ ಇದೆಯೇ?").forEach { assertEquals(it, facts.notGuaranteed, line(it)) }
        listOf("मृत्यू झाला तर काय मिळेल?", "মৃত্যু হলে কী পাব?", "ಸತ್ತರೆ ಏನು ಸಿಗುತ್ತದೆ?").forEach { assertEquals(it, facts.lifeCover, line(it)) }
        listOf("दरवर्षी किती पैसे भरायचे?", "প্রতি বছর কত টাকা দিতে হবে?", "ಪ್ರತಿ ವರ್ಷ ಎಷ್ಟು ಹಣ ಕಟ್ಟಬೇಕು?").forEach { assertEquals(it, facts.yearlyPayment?.source, line(it)) }
        listOf("बँक कुठे आहे?", "ব্যাংক কোথায়?", "ಬ್ಯಾಂಕ್ ಎಲ್ಲಿ ಇದೆ?").forEach { assertEquals(it, null, line(it)) }
    }

    @Test
    fun answersAreInTheChosenLanguageButThePaperIsQuotedAsPrinted() {
        val facts = DocumentAnalyzer.analyze(Fixtures.SAMPLE_LIFE)
        val r = PromiseChecker.check(Promise(LIKE_FD, "एफडी जैसा", null, null), facts)
        val reply = inLanguage(Lang.HI) { PromiseChecker.check(r.promise, facts).spokenReply() }
        assertTrue(reply, reply.startsWith("उन्होंने कहा: यह एफडी जैसा है। कागज़ में पेज "))
        assertTrue(reply, reply.contains(r.evidence!!.text.trimEnd('.')))
    }

    // ------------------------------------------------------------ Marathi papers

    private val marathiPolicy = Fixtures.doc(
        """
        --- page 1
        जीवन विमा पॉलिसी
        विमाधारकाचे नाव: नमुना
        ही पॉलिसी मुदत ठेव नाही.
        --- page 2
        वार्षिक हप्ता: ₹50,000
        हप्ता भरण्याचा कालावधी: 10 वर्षे
        पॉलिसी कालावधी: 20 वर्षे
        --- page 3
        परताव्याची हमी दिलेली नाही.
        पाच वर्षांपर्यंत समर्पण मूल्य मिळणार नाही.
        """,
    )
    private val marathiFd = Fixtures.doc(
        """
        --- page 1
        मुदत ठेव पावती
        ठेव रक्कम: ₹1,00,000
        व्याज दर: 7.1% प्रति वर्ष
        --- page 2
        मुदतपूर्व काढल्यास 1% दंड लागेल.
        DICGC कडून ₹5 लाखांपर्यंत विमा संरक्षण.
        """,
    )

    @Test
    fun marathiInsurancePaper() {
        val f = DocumentAnalyzer.analyze(marathiPolicy)
        assertEquals(DocType.INSURANCE, f.type)
        assertEquals("ही पॉलिसी मुदत ठेव नाही.", f.typeEvidence.first().text)
        assertEquals(10, f.paymentYears?.value)
        assertEquals(20, f.policyYears?.value)
        assertEquals(50_000L, f.yearlyPayment?.value)
        assertEquals(3, f.notGuaranteed?.page)
        assertEquals("पाच वर्षांपर्यंत समर्पण मूल्य मिळणार नाही.", f.lockIn?.text)
    }

    @Test
    fun marathiFdPaper() {
        val f = DocumentAnalyzer.analyze(marathiFd)
        assertEquals(DocType.FD, f.type)
        assertEquals(7.1, f.guaranteedRate!!.value, 0.001)
        assertEquals(2, f.lockIn?.page)
        assertEquals("deposit insurance is not life cover", null, f.lifeCover)
    }
}
