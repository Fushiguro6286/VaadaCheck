package com.luffy.vaadacheck.receipt

import com.luffy.vaadacheck.core.CheckResult
import com.luffy.vaadacheck.core.DocumentFacts
import com.luffy.vaadacheck.core.plainTitle
import com.luffy.vaadacheck.core.verdict
import com.luffy.vaadacheck.core.word

// Pure Kotlin, unit tested. ReceiptPdf only draws these blocks.

enum class BlockStyle { TITLE, HEADING, BODY }

data class Block(val text: String, val style: BlockStyle)

/** [confirmed]: true = the salesperson confirmed, false = did not, null = not asked. */
data class ReceiptItem(val result: CheckResult, val confirmed: Boolean?, val byAi: Boolean = false)

object ReceiptContent {
    const val FOOTER = "Made by VaadaCheck from text read by a phone. It can contain mistakes. Check the original document."

    fun build(madeOn: String, facts: DocumentFacts?, items: List<ReceiptItem>): List<Block> = buildList {
        add(Block("Vaada Receipt", BlockStyle.TITLE))
        add(Block("Made on $madeOn", BlockStyle.BODY))
        add(Block("The paper: " + (facts?.type?.verdict() ?: "No paper was scanned."), BlockStyle.BODY))
        if (items.isEmpty()) add(Block("No promises were heard.", BlockStyle.BODY))
        items.forEachIndexed { i, item ->
            val r = item.result
            add(Block("${i + 1}. ${r.promise.plainTitle()}", BlockStyle.HEADING))
            add(Block("They said: “${r.promise.spokenText}”", BlockStyle.BODY))
            add(Block("${r.status.word().uppercase()}. ${r.explanation}", BlockStyle.BODY))
            r.evidence?.let { add(Block("Written on page ${it.page}: “${it.text}”", BlockStyle.BODY)) }
            if (item.byAi) add(Block("Found by the AI on this phone. The same fixed rules checked it.", BlockStyle.BODY))
            val answer = when (item.confirmed) {
                true -> "confirmed this promise."
                false -> "did not confirm this promise."
                null -> "was not asked."
            }
            add(Block("The salesperson $answer", BlockStyle.BODY))
        }
    }
}
