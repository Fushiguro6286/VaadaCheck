package com.luffy.vaadacheck

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Numbers measured on this phone in this run of the app (spec section 12). Timings only, never words or amounts. */
data class PerfNumbers(
    val appOpenMs: Long? = null,
    val pageReadMs: List<Long> = emptyList(),
    val speechToVibrationMs: Long? = null,
    val listenMinutes: Double = 0.0,
    val memoryStartMb: Int? = null,
    val memoryNowMb: Int? = null,
    val memoryPeakMb: Int? = null,
    val gemmaChecks: Int = 0,
    val gemmaFound: Int = 0,
    val gemmaRejected: Int = 0,
    val gemmaSkipped: Int = 0,
    val gemmaLastMs: Long? = null,
    val onlineReplies: Int = 0,
    val onlineFailed: Int = 0,
    val onlineLastMs: Long? = null,
)

object Perf {
    private val _numbers = MutableStateFlow(PerfNumbers())
    val numbers: StateFlow<PerfNumbers> = _numbers.asStateFlow()

    fun update(change: (PerfNumbers) -> PerfNumbers) = _numbers.update(change)
}
