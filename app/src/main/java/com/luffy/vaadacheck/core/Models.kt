package com.luffy.vaadacheck.core

// Spec section 5. Pure Kotlin: no Android imports anywhere in core/.

data class DocLine(val page: Int, val text: String)

enum class DocType { FD, INSURANCE, UNSURE }

data class Fact<T>(val value: T, val source: DocLine)

data class DocumentFacts(
    val type: DocType,
    val typeEvidence: List<DocLine>,
    val paymentYears: Fact<Int>?,
    val policyYears: Fact<Int>?,
    val yearlyPayment: Fact<Long>?,
    val maturityAmount: Fact<Long>?,
    val guaranteedRate: Fact<Double>?,
    val notGuaranteed: DocLine?,
    val lockIn: DocLine?,
    val freeWithdrawal: DocLine?,
    val lifeCover: DocLine?,
)

enum class PromiseType { LIKE_FD, GUARANTEED_RETURN, WITHDRAW_ANYTIME, SHORT_PAYMENT, FORCED_ADDON, LIFE_COVER }

data class Promise(
    val type: PromiseType,
    val spokenText: String,
    val rate: Double?,
    val years: Int?,
    val doubles: Boolean = false,
)

enum class Status { WRITTEN, NOT_FOUND, CONTRADICTED }

data class CheckResult(val promise: Promise, val status: Status, val evidence: DocLine?, val explanation: String)

/** Which AI helped: the one on this phone or the online one. Neither ever decides a status. */
enum class AiSource { PHONE, ONLINE }
