package com.luffy.vaadacheck.receipt

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.luffy.vaadacheck.core.tr
import com.luffy.vaadacheck.ui.theme.anekTypeface
import java.io.File

/** Draws the receipt blocks on A4 pages with Android's PdfDocument (spec section 4). */
object ReceiptPdf {
    private const val PAGE_W = 595 // A4 in PDF points
    private const val PAGE_H = 842
    private const val MARGIN = 48f
    private const val FOOTER_SPACE = 70f

    fun receiptsDir(context: Context) = File(context.cacheDir, "receipts")

    /** Writes a fresh receipt. Older receipts are removed first: only one exists at a time. */
    fun write(context: Context, blocks: List<Block>): File {
        val dir = receiptsDir(context).apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "vaada-receipt.pdf")

        fun paint(weight: Int, width: Int, size: Float, color: Int) = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            typeface = anekTypeface(context, weight, width)
            textSize = size
            this.color = color
            fontFeatureSettings = "'liga' 0" // keeps "fi" as two letters, so the PDF text can be searched and read aloud
        }
        val ink = Color.rgb(0x18, 0x24, 0x5C)
        val paints = mapOf(
            BlockStyle.TITLE to paint(800, 75, 30f, Color.rgb(0x22, 0x35, 0x9A)),
            BlockStyle.HEADING to paint(600, 100, 15f, ink),
            BlockStyle.BODY to paint(400, 100, 12f, ink),
        )
        val footerPaint = paint(400, 100, 9f, ink)
        val width = (PAGE_W - 2 * MARGIN).toInt()
        fun layout(text: String, p: TextPaint) =
            StaticLayout.Builder.obtain(text, 0, text.length, p, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(2f, 1.1f)
                .build()

        val pdf = PdfDocument()
        try {
            var pageNo = 0
            var page: PdfDocument.Page? = null
            var y = 0f
            fun finishPage() {
                val p = page ?: return
                val footer = layout(ReceiptContent.FOOTER + "   " + tr("Page {0}", pageNo), footerPaint)
                p.canvas.save()
                p.canvas.translate(MARGIN, PAGE_H - MARGIN - footer.height)
                footer.draw(p.canvas)
                p.canvas.restore()
                pdf.finishPage(p)
                page = null
            }
            fun newPage() {
                finishPage()
                pageNo++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo).create())
                y = MARGIN
            }

            newPage()
            for (b in blocks) {
                val l = layout(b.text, paints.getValue(b.style))
                val gapBefore = if (b.style == BlockStyle.HEADING) 18f else 6f
                // shortcut: a single block taller than a page would run over the footer; spoken sentences are far shorter.
                if (y + gapBefore + l.height > PAGE_H - FOOTER_SPACE) newPage() else y += gapBefore
                val c = page!!.canvas
                c.save()
                c.translate(MARGIN, y)
                l.draw(c)
                c.restore()
                y += l.height
            }
            finishPage()
            file.outputStream().use { pdf.writeTo(it) }
        } finally {
            pdf.close()
        }
        return file
    }

    /** Opens the share sheet. The other app gets temporary read access to this one file only. */
    fun share(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.receipts", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("application/pdf")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri("Vaada Receipt", uri)
        context.startActivity(
            Intent.createChooser(send, tr("Share the Vaada Receipt")).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
        )
    }
}
