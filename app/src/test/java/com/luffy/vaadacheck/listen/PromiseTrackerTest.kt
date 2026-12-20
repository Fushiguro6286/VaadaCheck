package com.luffy.vaadacheck.listen

import com.luffy.vaadacheck.core.AiSource
import com.luffy.vaadacheck.core.PromiseType.GUARANTEED_RETURN
import com.luffy.vaadacheck.core.PromiseType.LIKE_FD
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PromiseTrackerTest {
    private fun PromiseTracker.types() = heard.map { it.promise.type to it.promise.rate }

    @Test
    fun growingPartialsGiveOneCardPerPromise() {
        val t = PromiseTracker()
        t.hear("sir this is just like an FD", final = false)
        t.hear("sir this is just like an FD 12% guaranteed", final = false)
        t.hear("sir this is just like an FD 12% guaranteed milega", final = true)
        assertEquals(listOf(GUARANTEED_RETURN to 12.0, LIKE_FD to null), t.types())
    }

    @Test
    fun aNumberThatChangesWhileHeardUpdatesTheSameCard() {
        val t = PromiseTracker()
        t.hear("guaranteed 1%", final = false)
        val newIds = t.hear("guaranteed 12% return", final = true)
        assertEquals(listOf(GUARANTEED_RETURN to 12.0), t.types())
        assertTrue(newIds.isEmpty())
    }

    @Test
    fun repeatedLaterOnlyWhenTheNumberChanges() {
        val t = PromiseTracker()
        t.hear("12% guaranteed milega", final = true)
        assertTrue(t.hear("haan sir, 12% guaranteed", final = true).isEmpty())
        assertEquals(1, t.hear("actually 15% guaranteed milega", final = true).size)
        assertEquals(listOf(GUARANTEED_RETURN to 15.0, GUARANTEED_RETURN to 12.0), t.types())
    }

    @Test
    fun removedPromiseCanBeHeardAgain() {
        val t = PromiseTracker()
        val id = t.hear("this is just like an FD", final = true).single()
        t.remove(id)
        assertTrue(t.heard.isEmpty())
        assertEquals(1, t.hear("this is just like an FD", final = true).size)
    }

    @Test
    fun negatedSentenceGivesNoCard() {
        val t = PromiseTracker()
        t.hear("returns are not guaranteed", final = true)
        assertTrue(t.heard.isEmpty())
    }

    @Test
    fun aiPromiseIsMarkedAndNotAddedTwice() {
        val t = PromiseTracker()
        val p = com.luffy.vaadacheck.core.Promise(com.luffy.vaadacheck.core.PromiseType.WITHDRAW_ANYTIME, "paisa kabhi bhi nikaal lo", null, null)
        val id = t.addFromAi(p, AiSource.ONLINE)
        assertTrue(id != null && t.heard.single().byAi == AiSource.ONLINE)
        assertTrue(t.addFromAi(p, AiSource.ONLINE) == null)
        assertTrue(t.heard.size == 1)
    }
}
