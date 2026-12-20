package com.luffy.vaadacheck.receipt

import com.luffy.vaadacheck.core.AiSource
import com.luffy.vaadacheck.core.CheckResult
import com.luffy.vaadacheck.core.DocumentFacts
import com.luffy.vaadacheck.core.PaperAnswer
import com.luffy.vaadacheck.core.foundPromise
import com.luffy.vaadacheck.core.plainTitle
import com.luffy.vaadacheck.core.tr
import com.luffy.vaadacheck.core.verdict
import com.luffy.vaadacheck.core.word

// Pure Kotlin, unit tested. ReceiptPdf only draws these blocks.

enum class BlockStyle { TITLE, HEADING, BODY }

data class Block(val text: String, val style: BlockStyle)

/** [confirmed]: true = the salesperson confirmed, false = did not, null = not asked. */
data class ReceiptItem(val result: CheckResult, val confirmed: Boolean?, val byAi: AiSource? = null)

/** One question of the conversation: who asked, what the salesperson answered, and what the paper says. */
data class ReceiptQuestion(val question: String, val answer: PaperAnswer, val byApp: Boolean, val reply: String?, val aiFoundLine: Boolean = false)

object ReceiptContent {
    val FOOTER get() = tr("Made by VaadaCheck from text read by a phone. It can contain mistakes. Check the original document.")

    fun build(
        madeOn: String,
        facts: DocumentFacts?,
        items: List<ReceiptItem>,
        questions: List<ReceiptQuestion> = emptyList(),
        notAsked: List<String> = emptyList(),
    ): List<Block> = buildList {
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
            item.byAi?.let { add(Block(it.foundPromise(), BlockStyle.BODY)) }
            val answer = when (item.confirmed) {
                true -> tr("The salesperson confirmed this promise.")
                false -> tr("The salesperson did not confirm this promise.")
                null -> tr("The salesperson was not asked.")
            }
            add(Block(answer, BlockStyle.BODY))
        }
        if (questions.isNotEmpty()) add(Block(tr("Questions and answers"), BlockStyle.HEADING))
        questions.forEach { q ->
            add(Block((if (q.byApp) tr("VaadaCheck asked") else tr("You asked")) + ": “${q.question}”", BlockStyle.BODY))
            if (q.reply != null) add(Block(tr("They said") + ": “${q.reply}”", BlockStyle.BODY))
            else if (q.byApp) add(Block(tr("No answer was heard."), BlockStyle.BODY))
            val line = q.answer.line
            add(Block(if (line == null) q.answer.words else tr("Written on page {0}: {1}", line.page, "“${line.text}”"), BlockStyle.BODY))
            if (q.aiFoundLine) add(Block(tr("AI found this line. Check it on the paper."), BlockStyle.BODY))
        }
        if (notAsked.isNotEmpty()) {
            add(Block(tr("Important questions nobody asked"), BlockStyle.HEADING))
            notAsked.forEach { add(Block("- $it", BlockStyle.BODY)) }
        }
    }
}
