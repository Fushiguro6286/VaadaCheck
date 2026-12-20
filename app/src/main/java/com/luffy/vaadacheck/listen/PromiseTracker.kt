package com.luffy.vaadacheck.listen

import com.luffy.vaadacheck.core.AiSource
import com.luffy.vaadacheck.core.Promise
import com.luffy.vaadacheck.core.PromiseFinder
import com.luffy.vaadacheck.core.PromiseLog
import com.luffy.vaadacheck.core.PromiseType

// Pure Kotlin, unit tested. Speech arrives as growing partial results, then one final result per sentence.

/** [byAi]: found by AI, not by the fixed patterns. The fixed rules still decide its status. */
data class HeardPromise(val id: Long, val promise: Promise, val byAi: AiSource? = null)

/** Turns partial and final speech into one list of promises, newest first, without duplicates. */
class PromiseTracker {
    private val log = PromiseLog()
    private val inThisSentence = mutableMapOf<PromiseType, Long>()
    private var nextId = 1L

    var heard: List<HeardPromise> = emptyList()
        private set

    /** Returns the ids of promises heard for the first time. */
    fun hear(text: String, final: Boolean): List<Long> {
        val new = mutableListOf<Long>()
        for (p in PromiseFinder.find(text)) {
            val id = inThisSentence[p.type]
            if (id != null) {
                // Same sentence, still being heard: keep one card and give it the latest words and number.
                log.accept(p)
                heard = heard.map { if (it.id == id) it.copy(promise = p) else it }
            } else if (log.accept(p)) {
                val h = HeardPromise(nextId++, p)
                inThisSentence[p.type] = h.id
                heard = listOf(h) + heard
                new += h.id
            }
        }
        if (final) inThisSentence.clear()
        return new
    }

    /** A promise AI found in a finished sentence where the patterns found nothing. Null if already heard. */
    fun addFromAi(p: Promise, source: AiSource): Long? {
        if (!log.accept(p)) return null
        val h = HeardPromise(nextId++, p, byAi = source)
        heard = listOf(h) + heard
        return h.id
    }

    /** The user says it was heard wrongly. It can be heard again later. */
    fun remove(id: Long) {
        val h = heard.find { it.id == id } ?: return
        heard = heard - h
        log.forget(h.promise.type)
        inThisSentence.values.remove(id)
    }

    fun clear() {
        heard = emptyList()
        log.clear()
        inThisSentence.clear()
    }
}
