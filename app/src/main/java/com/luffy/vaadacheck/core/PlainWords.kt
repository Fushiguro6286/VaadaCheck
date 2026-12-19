package com.luffy.vaadacheck.core

import java.util.Locale

// Plain words for people (spec section 8), shared by the screens and the receipt so they always agree.

fun DocType.verdict(): String = when (this) {
    DocType.INSURANCE -> "This is NOT an FD. It is insurance."
    DocType.FD -> "This is an FD."
    DocType.UNSURE -> "Not sure. Ask the bank."
}

/** The promise in plain words, as the salesperson meant it. */
fun Promise.plainTitle(): String = when (type) {
    PromiseType.LIKE_FD -> "It is like an FD"
    PromiseType.GUARANTEED_RETURN -> when {
        doubles -> "Your money will double"
        rate != null -> "${rate.plain()}% return, guaranteed"
        else -> "Guaranteed return"
    }
    PromiseType.WITHDRAW_ANYTIME -> "Take your money out any time"
    PromiseType.SHORT_PAYMENT -> if (years == 1) "You pay only once" else "You pay for only $years years"
    PromiseType.FORCED_ADDON -> "You must buy this to get the loan"
    PromiseType.LIFE_COVER -> "It includes life cover"
}

fun Status.word(): String = when (this) {
    Status.WRITTEN -> "Written"
    Status.NOT_FOUND -> "Not found"
    Status.CONTRADICTED -> "Contradicted"
}

/** 12.0 -> "12", 7.1 -> "7.1". */
fun Double.plain(): String = if (this % 1.0 == 0.0) toLong().toString() else toString()

/** One decimal place, as spec section 6 asks: "4.5% a year". */
fun formatYearlyRate(rate: Double): String = String.format(Locale.US, "%.1f%% a year", rate)

/** Read aloud when a promise is Contradicted (spec section 19): what was said, then the paper's own line and page. */
fun CheckResult.spokenReply(): String {
    val said = "They said: ${promise.plainTitle()}."
    return evidence?.let { "$said The paper says, on page ${it.page}: ${it.text.trim().trimEnd('.')}." } ?: "$said $explanation"
}

fun mustPayFor(years: Int): String = if (years == 1) "You must pay once." else "You must pay every year for $years years."

/** Read aloud when the customer asked something (spec section 19). */
fun PaperAnswer.spoken(): String {
    if (line == null) return words
    val paper = "The paper says, on page ${line.page}: ${line.text.trim().trimEnd('.')}."
    return if (words == QuestionAnswerer.PAPER_SAYS) paper else "$paper $words"
}
