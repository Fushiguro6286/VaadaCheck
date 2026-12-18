package com.luffy.vaadacheck.ai

import com.luffy.vaadacheck.ai.GemmaPromiseFinder.Verdict
import com.luffy.vaadacheck.core.Promise
import com.luffy.vaadacheck.core.PromiseType
import org.junit.Assert.assertEquals
import org.junit.Test

class GemmaPromiseFinderTest {
    private val s = "Arre sir, paisa kabhi bhi nikaal lo, koi dikkat nahi"

    private fun read(reply: String, sentence: String = s) = GemmaPromiseFinder.read(reply, sentence)

    @Test fun goodReplyGivesPromiseWithWholeSentence() = assertEquals(
        Verdict.Found(Promise(PromiseType.WITHDRAW_ANYTIME, s, null, null)),
        read("""{"type": "WITHDRAW_ANYTIME", "quote": "paisa kabhi bhi nikaal lo", "rate": null, "years": null}"""),
    )

    @Test fun codeFenceAroundJsonIsAccepted() = assertEquals(
        PromiseType.WITHDRAW_ANYTIME,
        (read("```json\n{\"type\":\"WITHDRAW_ANYTIME\",\"quote\":\"kabhi bhi nikaal lo\",\"rate\":null,\"years\":null}\n```") as Verdict.Found).promise.type,
    )

    @Test fun noneIsNone() = assertEquals(Verdict.None, read("""{"type": "NONE", "quote": "", "rate": null, "years": null}"""))

    @Test fun brokenJsonIsRejected() {
        assertEquals(Verdict.Rejected, read("""{"type": "WITHDRAW_ANYTIME", "quote": "paisa"""))
        assertEquals(Verdict.Rejected, read("Sure! Here is the JSON: {\"type\": \"NONE\"}"))
        assertEquals(Verdict.Rejected, read("""{"type": {"a": 1}}"""))
        assertEquals(Verdict.Rejected, read(""))
    }

    @Test fun unknownTypeIsRejected() =
        assertEquals(Verdict.Rejected, read("""{"type": "FRAUD", "quote": "paisa", "rate": null, "years": null}"""))

    @Test fun quoteNotInSentenceIsRejected() =
        assertEquals(Verdict.Rejected, read("""{"type": "WITHDRAW_ANYTIME", "quote": "withdraw any time", "rate": null, "years": null}"""))

    @Test fun rateIsKeptOnlyWhenTheSentenceSaysIt() {
        val said = "Sir yeh plan pakka 8 percent dega"
        val r = read("""{"type": "GUARANTEED_RETURN", "quote": "pakka 8 percent dega", "rate": 8, "years": null}""", said)
        assertEquals(8.0, (r as Verdict.Found).promise.rate)
        val added = read("""{"type": "GUARANTEED_RETURN", "quote": "pakka 8 percent dega", "rate": 12, "years": 5}""", said)
        assertEquals(null, (added as Verdict.Found).promise.rate)
        assertEquals(null, added.promise.years)
    }

    @Test fun quoteMayDifferInSpacesAndCase() = assertEquals(
        PromiseType.WITHDRAW_ANYTIME,
        (read("""{"type": "WITHDRAW_ANYTIME", "quote": "Paisa  KABHI bhi", "rate": null, "years": null}""") as Verdict.Found).promise.type,
    )

    @Test
    fun firstObjectStopsAtTheFirstWholeObject() {
        val obj = """{"type": "NONE", "quote": "", "rate": null, "years": null}"""
        assertEquals(obj, GemmaPromiseFinder.firstObject("```json\n$obj\n```\nThe sentence has no promise."))
        assertEquals(null, GemmaPromiseFinder.firstObject("""```json\n{"type": "NONE", "quote": "a"""))
        assertEquals(null, GemmaPromiseFinder.firstObject("no json yet"))
        val brace = """{"type": "LIKE_FD", "quote": "a } b", "rate": null, "years": null}"""
        assertEquals(brace, GemmaPromiseFinder.firstObject(brace + " more"))
    }
}
