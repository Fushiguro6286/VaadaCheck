package com.luffy.vaadacheck.ai

import com.luffy.vaadacheck.core.Promise
import com.luffy.vaadacheck.core.PromiseType

// Pure Kotlin, unit tested. The AI (Gemma on the phone, or the online one) only suggests a promise; this file decides if the suggestion is usable.

object GemmaPromiseFinder {
    /** Spec section 10, word for word. The sentence goes in the user turn, as data. */
    const val INSTRUCTION =
        "You find sales promises in one sentence from an Indian bank. The sentence can be Hindi, English or Hinglish.\n" +
            "Reply with JSON only: {\"type\": \"...\", \"quote\": \"...\", \"rate\": null, \"years\": null}\n" +
            "type is one of LIKE_FD, GUARANTEED_RETURN, WITHDRAW_ANYTIME, SHORT_PAYMENT, FORCED_ADDON, LIFE_COVER, NONE.\n" +
            "quote must be copied exactly from the sentence. If the sentence denies the promise, use NONE. If unsure, use NONE."

    sealed interface Verdict {
        data class Found(val promise: Promise) : Verdict
        data object None : Verdict
        /** Broken JSON, unknown type, or a quote that is not in the sentence. */
        data object Rejected : Verdict
    }

    fun read(reply: String, sentence: String): Verdict {
        val obj = FlatJson.parse(stripFence(reply)) ?: return Verdict.Rejected
        val type = obj["type"] as? String ?: return Verdict.Rejected
        if (type == "NONE") return Verdict.None
        val promiseType = PromiseType.entries.find { it.name == type } ?: return Verdict.Rejected
        val quote = (obj["quote"] as? String)?.let(::squash)
        if (quote.isNullOrEmpty() || !squash(sentence).contains(quote, ignoreCase = true)) return Verdict.Rejected
        // Numbers are kept only if the sentence itself has them: Gemma must not add a rate nobody said.
        val rate = (obj["rate"] as? Double)?.takeIf { it > 0 && it <= 100 && saysNumber(sentence, it) }
        val years = (obj["years"] as? Double)?.takeIf { it % 1.0 == 0.0 && it in 1.0..60.0 && saysNumber(sentence, it) }?.toInt()
        return Verdict.Found(Promise(promiseType, sentence, rate, years))
    }

    /** The first complete flat JSON object in a reply, or null while it is still being written. */
    fun firstObject(reply: String): String? {
        val start = reply.indexOf('{')
        if (start < 0) return null
        var end = reply.indexOf('}', start)
        while (end >= 0) {
            val candidate = reply.substring(start, end + 1)
            if (FlatJson.parse(candidate) != null) return candidate
            end = reply.indexOf('}', end + 1)
        }
        return null
    }

    private fun stripFence(s: String) = s.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()

    private fun squash(s: String) = s.trim().replace(Regex("\\s+"), " ")

    private fun saysNumber(sentence: String, n: Double): Boolean =
        Regex("\\d+(?:\\.\\d+)?").findAll(sentence).any { it.value.toDouble() == n }
}

/**
 * Parses one flat JSON object whose values are strings, numbers, true/false or null.
 * Returns null for anything else, including nested objects and text around the object.
 */
internal object FlatJson {
    fun parse(s: String): Map<String, Any?>? {
        var i = 0
        fun ws() { while (i < s.length && s[i].isWhitespace()) i++ }
        fun str(): String? {
            if (i >= s.length || s[i] != '"') return null
            i++
            val b = StringBuilder()
            while (i < s.length) {
                val c = s[i++]
                when {
                    c == '"' -> return b.toString()
                    c == '\\' && i < s.length -> when (val e = s[i++]) {
                        '"', '\\', '/' -> b.append(e)
                        'n' -> b.append('\n')
                        't' -> b.append('\t')
                        'u' -> {
                            b.append((s.substring(i, minOf(i + 4, s.length)).takeIf { it.length == 4 }?.toIntOrNull(16) ?: return null).toChar())
                            i += 4
                        }
                        else -> return null
                    }
                    else -> b.append(c)
                }
            }
            return null
        }
        val out = LinkedHashMap<String, Any?>()
        ws()
        if (i >= s.length || s[i++] != '{') return null
        ws()
        if (i < s.length && s[i] == '}') { i++; ws(); return if (i == s.length) out else null }
        while (true) {
            ws()
            val key = str() ?: return null
            ws()
            if (i >= s.length || s[i++] != ':') return null
            ws()
            val value: Any? = when {
                i < s.length && s[i] == '"' -> str() ?: return null
                s.startsWith("null", i) -> { i += 4; null }
                s.startsWith("true", i) -> { i += 4; true }
                s.startsWith("false", i) -> { i += 5; false }
                else -> Regex("-?\\d+(?:\\.\\d+)?").matchAt(s, i)?.let { i += it.value.length; it.value.toDouble() } ?: return null
            }
            out[key] = value
            ws()
            if (i >= s.length) return null
            when (s[i++]) {
                ',' -> continue
                '}' -> { ws(); return if (i == s.length) out else null }
                else -> return null
            }
        }
    }
}
