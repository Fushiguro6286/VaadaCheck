package com.luffy.vaadacheck.scan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.luffy.vaadacheck.core.DocLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Reads the words on a page with the on-device Latin and Devanagari models (both bundled in the app). */
class TextReader : Closeable {
    private val latin = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val devanagari = TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())

    suspend fun readPage(image: InputImage, page: Int): List<DocLine> = coroutineScope {
        val a = async { latin.process(image).await() }
        val b = async { devanagari.process(image).await() }
        OcrLayout.rows(OcrLayout.merge(a.await().ocrLines(), b.await().ocrLines())).map { DocLine(page, it) }
    }

    override fun close() {
        latin.close()
        devanagari.close()
    }
}

private fun Text.ocrLines(): List<OcrLine> = textBlocks.flatMap { it.lines }.mapNotNull { l ->
    l.boundingBox?.let { OcrLine(l.text, Box(it.left, it.top, it.right, it.bottom)) }
}

suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
    addOnCanceledListener { cont.cancel() }
}

/**
 * Turns each page of a bundled sample PDF into a white page image, one at a time, so a sample goes
 * through exactly the same reading as a camera scan. The temporary copy is deleted at the end.
 */
suspend fun <T> forEachPdfPage(
    context: Context,
    assetPath: String,
    onPage: suspend (index: Int, count: Int, page: Bitmap) -> T,
): List<T> {
    val file = File(context.cacheDir, "sample-reading.pdf")
    return try {
        withContext(Dispatchers.IO) { context.assets.open(assetPath).use { input -> file.outputStream().use { input.copyTo(it) } } }
        forEachPdfPage(file, DocumentScanner.MAX_PAGES, onPage)
    } finally {
        file.delete()
    }
}

/** Same as above for a PDF file: the user's own PDF, whole, and the real-paper test on the phone. */
suspend fun <T> forEachPdfPage(
    file: File,
    maxPages: Int = Int.MAX_VALUE,
    onPage: suspend (index: Int, count: Int, page: Bitmap) -> T,
): List<T> =
    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
        PdfRenderer(fd).use { pdf ->
            val count = minOf(pdf.pageCount, maxPages)
            (0 until count).map { i ->
                val bitmap = withContext(Dispatchers.Default) {
                    pdf.openPage(i).use { page ->
                        val width = 1240 // A4 at 150 dpi: letters are well above ML Kit's 16 px minimum
                        val height = width * page.height / page.width
                        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                            it.eraseColor(Color.WHITE)
                            page.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        }
                    }
                }
                try {
                    onPage(i, count, bitmap)
                } finally {
                    bitmap.recycle()
                }
            }
        }
    }
