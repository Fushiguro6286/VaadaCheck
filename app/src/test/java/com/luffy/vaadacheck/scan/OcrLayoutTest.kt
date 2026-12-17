package com.luffy.vaadacheck.scan

import org.junit.Assert.assertEquals
import org.junit.Test

class OcrLayoutTest {
    private fun line(text: String, l: Int, t: Int, r: Int, b: Int) = OcrLine(text, Box(l, t, r, b))

    @Test
    fun hindiLineReplacesLatinNonsenseAtTheSameSpot() {
        val latin = listOf(line("Returns are not guaranteed.", 0, 0, 500, 40), line("Rzt8 l mrt0 ag", 0, 60, 300, 100))
        val devanagari = listOf(line("Returns are not guaranteed.", 0, 0, 500, 40), line("रिटर्न की गारंटी नहीं है।", 0, 60, 310, 100))
        val merged = OcrLayout.merge(latin, devanagari).map { it.text }.sorted()
        assertEquals(listOf("Returns are not guaranteed.", "रिटर्न की गारंटी नहीं है।").sorted(), merged)
    }

    @Test
    fun keepsALineOnlyTheDevanagariModelSaw() {
        val merged = OcrLayout.merge(emptyList(), listOf(line("UIN: 999N000V01", 0, 0, 300, 40)))
        assertEquals(listOf("UIN: 999N000V01"), merged.map { it.text })
    }

    @Test
    fun tableRowBecomesOneLine_inReadingOrder() {
        val rows = OcrLayout.rows(
            listOf(
                line("10 years", 600, 205, 760, 245),
                line("Policy term: 20 years", 50, 300, 400, 340),
                line("Premium payment term", 50, 200, 400, 240),
            ),
        )
        assertEquals(listOf("Premium payment term 10 years", "Policy term: 20 years"), rows)
    }

    @Test
    fun wrappedParagraphStaysTwoLines() {
        val rows = OcrLayout.rows(
            listOf(line("Lock-in period: 5 years. If you stop paying", 50, 100, 900, 140), line("surrender value.", 50, 150, 300, 190)),
        )
        assertEquals(2, rows.size)
    }
}
