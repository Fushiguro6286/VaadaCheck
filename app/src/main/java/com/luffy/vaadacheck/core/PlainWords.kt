package com.luffy.vaadacheck.core

import java.util.Locale

// Plain words for people (spec section 8), shared by the screens and the receipt so they always agree.

fun DocType.verdict(): String = when (this) {
    DocType.INSURANCE -> tr("This is NOT an FD. It is insurance.")
    DocType.FD -> tr("This is an FD.")
    DocType.UNSURE -> tr("Not sure. Ask the bank.")
}

/** The promise in plain words, as the salesperson meant it. */
fun Promise.plainTitle(): String = when (type) {
    PromiseType.LIKE_FD -> tr("It is like an FD")
    PromiseType.GUARANTEED_RETURN -> when {
        doubles -> tr("Your money will double")
        rate != null -> tr("{0}% return, guaranteed", rate.plain())
        else -> tr("Guaranteed return")
    }
    PromiseType.WITHDRAW_ANYTIME -> tr("Take your money out any time")
    PromiseType.SHORT_PAYMENT -> if (years == 1) tr("You pay only once") else tr("You pay for only {0} years", years ?: "")
    PromiseType.FORCED_ADDON -> tr("You must buy this to get the loan")
    PromiseType.LIFE_COVER -> tr("It includes life cover")
}

fun Status.word(): String = when (this) {
    Status.WRITTEN -> tr("Written")
    Status.NOT_FOUND -> tr("Not found")
    Status.CONTRADICTED -> tr("Contradicted")
}

/** 12.0 -> "12", 7.1 -> "7.1". */
fun Double.plain(): String = if (this % 1.0 == 0.0) toLong().toString() else toString()

/** One decimal place, as spec section 6 asks: "4.5% a year". */
fun formatYearlyRate(rate: Double): String = tr("{0}% a year", String.format(Locale.US, "%.1f", rate))

/** Read aloud when a promise is Contradicted (spec section 19): what was said, then the paper's own line and page. */
fun CheckResult.spokenReply(): String {
    val said = promise.plainTitle()
    return evidence?.let { tr("They said: {0}. The paper says, on page {1}: {2}.", said, it.page, it.forReading()) }
        ?: tr("They said: {0}. {1}", said, explanation)
}

/** The line without its own full stop: the sentence around it brings one. */
private fun DocLine.forReading() = text.trim().trimEnd('.', '।')

fun mustPayFor(years: Int): String = if (years == 1) tr("You must pay once.") else tr("You must pay every year for {0} years.", years)

/** Read aloud when the customer asked something (spec section 19). */
fun PaperAnswer.spoken(): String {
    if (line == null) return words
    val paper = tr("The paper says, on page {0}: {1}.", line.page, line.forReading())
    return if (words == QuestionAnswerer.PAPER_SAYS) paper else "$paper $words"
}

/** Shown on a promise card and in the receipt when AI, not the fixed patterns, found the promise. */
fun AiSource.foundPromise(): String = when (this) {
    AiSource.PHONE -> tr("Found by the AI on this phone. The same fixed rules checked it.")
    AiSource.ONLINE -> tr("Found by online AI. The same fixed rules checked it.")
}
