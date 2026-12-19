package com.luffy.vaadacheck.scan

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.mlkit.vision.documentscanner.GmsDocumentScanner
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import java.io.File

/**
 * The ML Kit document scanner. It runs inside Google Play services, so the app needs no camera permission.
 * Play services downloads it the first time; [prepare] asks for that download early, while the phone is online.
 */
object DocumentScanner {
    const val MAX_PAGES = 10

    private val options = GmsDocumentScannerOptions.Builder()
        .setGalleryImportAllowed(true)
        .setPageLimit(MAX_PAGES)
        .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
        .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
        .build()

    fun client(): GmsDocumentScanner = GmsDocumentScanning.getClient(options)

    /** Download the scanner now if needed, so it also works later in airplane mode. Fails quietly offline. */
    fun prepare(context: Context) {
        ModuleInstall.getClient(context).installModules(ModuleInstallRequest.newBuilder().addApi(client()).build())
    }

    fun pageUris(data: Intent?): List<Uri> =
        GmsDocumentScanningResult.fromActivityResultIntent(data)?.pages.orEmpty().map { it.imageUri }

    /**
     * Deletes a scanned page image once its words are read (spec section 11).
     * Only files inside this app's own storage are touched, never a photo from the gallery.
     */
    fun deletePage(context: Context, uri: Uri) {
        runCatching {
            when (uri.scheme) {
                "file" -> {
                    val file = File(requireNotNull(uri.path)).canonicalFile
                    val ours = listOf(context.cacheDir, context.filesDir).map { it.canonicalPath + File.separator }
                    if (ours.any { file.path.startsWith(it) }) file.delete()
                }
                "content" -> if (uri.authority?.startsWith(context.packageName) == true) {
                    context.contentResolver.delete(uri, null, null)
                }
            }
        }
    }
}
