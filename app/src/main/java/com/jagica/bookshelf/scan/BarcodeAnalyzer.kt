package com.jagica.bookshelf.scan

import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.jagica.bookshelf.lookup.Codes

/**
 * Reads EAN/UPC barcodes from the live camera. [onCode] runs on the main thread
 * with a valid, normalised code. Set [paused] while a code is being handled.
 */
class BarcodeAnalyzer(private val onCode: (String) -> Unit) : ImageAnalysis.Analyzer {
    private val scanner = BarcodeScanning.getClient(Scanner.barcodeOptions)

    @Volatile var paused = false

    @androidx.annotation.OptIn(ExperimentalGetImage::class)
    override fun analyze(proxy: ImageProxy) {
        val media = proxy.image
        if (media == null || paused) { proxy.close(); return }
        val input = InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees)
        scanner.process(input)
            .addOnSuccessListener { codes ->
                val code = codes.firstNotNullOfOrNull { b -> b.rawValue?.let(Codes::normalise) }
                if (code != null && !paused) onCode(code)
            }
            .addOnCompleteListener { proxy.close() }
    }

    fun close() = scanner.close()
}
