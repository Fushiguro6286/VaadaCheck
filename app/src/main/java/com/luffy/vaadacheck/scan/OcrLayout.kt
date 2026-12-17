package com.luffy.vaadacheck.scan

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

// Pure Kotlin (no Android types), so the page layout rules are unit tested on the computer.

data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val height get() = bottom - top
    val centerY get() = (top + bottom) / 2
    val area get() = (right - left).toLong() * (bottom - top)
    fun overlap(o: Box): Long {
        val w = min(right, o.right) - max(left, o.left)
        val h = min(bottom, o.bottom) - max(top, o.top)
        return if (w > 0 && h > 0) w.toLong() * h else 0
    }
}

data class OcrLine(val text: String, val box: Box)

object OcrLayout {
    private fun hasDevanagari(s: String) = s.any { it in 'ऀ'..'ॿ' }
    private fun sameSpot(a: Box, b: Box) = a.overlap(b) * 2 > min(a.area, b.area)

    /**
     * One page read by both recognizers. The Latin model turns Hindi into nonsense, so where the Devanagari
     * model found Hindi, its line wins. Everywhere else the Latin model's line wins.
     */
    fun merge(latin: List<OcrLine>, devanagari: List<OcrLine>): List<OcrLine> {
        val hindi = devanagari.filter { hasDevanagari(it.text) }
        val latinKept = latin.filter { l -> hindi.none { sameSpot(it.box, l.box) } }
        val onlyDevanagariSaw = devanagari.filter { d ->
            !hasDevanagari(d.text) && (latinKept + hindi).none { sameSpot(it.box, d.box) }
        }
        return latinKept + hindi + onlyDevanagariSaw
    }

    /**
     * Reading order, top to bottom. Pieces on the same row become one line, because OCR splits a
     * table row like "Premium payment term | 10 years" into two pieces.
     */
    fun rows(lines: List<OcrLine>): List<String> {
        val rows = mutableListOf<MutableList<OcrLine>>()
        for (l in lines.filter { it.text.isNotBlank() }.sortedBy { it.box.top }) {
            val row = rows.lastOrNull()
            val first = row?.first()
            if (first != null && abs(l.box.centerY - first.box.centerY) * 2 < min(first.box.height, l.box.height)) {
                row += l
            } else {
                rows += mutableListOf(l)
            }
        }
        return rows.map { r -> r.sortedBy { it.box.left }.joinToString(" ") { it.text.trim() } }
    }
}
