package com.luffy.vaadacheck.receipt

import com.luffy.vaadacheck.core.CheckResult
import com.luffy.vaadacheck.core.DocumentFacts
import com.luffy.vaadacheck.core.plainTitle
import com.luffy.vaadacheck.core.tr
import com.luffy.vaadacheck.core.verdict
import com.luffy.vaadacheck.core.word

// Pure Kotlin, unit tested. ReceiptPdf only draws these blocks.

enum class BlockStyle { TITLE, HEADING, BODY }

data class Block(val text: String, val style: BlockStyle)

/** [confirmed]: true = the salesperson confirmed, false = did not, null = not asked. */
data class ReceiptItem(val result: CheckResult, val confirmed: Boolean?, val byAi: Boolean = false)

object ReceiptContent {
    val FOOTER get() = tr("Made by VaadaCheck from text read by a phone. It can contain mistakes. Check the original document.")

    fun build(madeOn: String, facts: DocumentFacts?, items: List<ReceiptItem>): List<Block> = buildList {
        add(Block(tr("Vaada Receipt"), BlockStyle.TITLE))
        add(Block(tr("Made on {0}", madeOn), BlockStyle.BODY))
        add(Block(tr("The paper: {0}", facts?.type?.verdict() ?: tr("No paper was scanned.")), BlockStyle.BODY))
        if (items.isEmpty()) add(Block(tr("No promises were heard."), BlockStyle.BODY))
        items.forEachIndexed { i, item ->
            val r = item.result
            add(Block("${i + 1}. ${r.promise.plainTitle()}", BlockStyle.HEADING))
            add(Block(tr("They said") + ": “${r.promise.spokenText}”", BlockStyle.BODY))
            add(Block("${r.status.word().uppercase()}. ${r.explanation}", BlockStyle.BODY))
            r.evidence?.let { add(Block(tr("Written on page {0}: {1}", it.page, "“${it.text}”"), BlockStyle.BODY)) }
            if (item.byAi) add(Block(tr("Found by the AI on this phone. The same fixed rules checked it."), BlockStyle.BODY))
            val answer = when (item.confirmed) {
                true -> tr("The salesperson confirmed this promise.")
                false -> tr("The salesperson did not confirm this promise.")
                null -> tr("The salesperson was not asked.")
            }
            add(Block(answer, BlockStyle.BODY))
        }
    }
}
