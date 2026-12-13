package com.jagica.bookshelf.scan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.jagica.bookshelf.data.Item
import com.jagica.bookshelf.data.ItemRepository
import com.jagica.bookshelf.lookup.Codes
import com.jagica.bookshelf.lookup.Draft
import com.jagica.bookshelf.lookup.Drafts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max

/** Result of a scan: the item is already in the collection, or a new draft. */
sealed interface ScanResult {
    data class Existing(val id: Long, val title: String) : ScanResult
    data class New(val draft: Draft) : ScanResult
}

/** Barcode → online lookup; photo → barcode or OCR. Image work runs on the phone. */
object Scanner {
    private const val MAX_SIDE = 1600

    val barcodeOptions: BarcodeScannerOptions = BarcodeScannerOptions.Builder()
        .setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E)
        .build()

    /** Rotates upright and shrinks to at most MAX_SIDE pixels. */
    fun prepare(src: Bitmap, rotationDegrees: Int): Bitmap {
        val scale = MAX_SIDE.toFloat() / max(src.width, src.height)
        val m = Matrix()
        if (scale < 1f) m.postScale(scale, scale)
        if (rotationDegrees != 0) m.postRotate(rotationDegrees.toFloat())
        return if (m.isIdentity) src else Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    }

    /** Loads a gallery image, reading EXIF rotation, without loading a huge bitmap. */
    suspend fun load(context: Context, uri: Uri): Bitmap = withContext(Dispatchers.IO) {
        val cr = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
        val bmp = cr.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error("Cannot read this image")
        val rotation = cr.openInputStream(uri)?.use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } ?: 0
        prepare(bmp, rotation)
    }

    /** Saves a cover photo; returns its file name. */
    suspend fun save(bitmap: Bitmap, dir: File): String = withContext(Dispatchers.IO) {
        val name = "photo-${UUID.randomUUID()}.jpg"
        File(dir, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        name
    }

    suspend fun readBarcode(bitmap: Bitmap): String? = suspendCancellableCoroutine { cont ->
        val scanner = BarcodeScanning.getClient(barcodeOptions)
        scanner.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { codes ->
                scanner.close()
                cont.resume(codes.firstNotNullOfOrNull { b -> b.rawValue?.let(Codes::normalise) })
            }
            .addOnFailureListener { scanner.close(); cont.resume(null) }
    }

    suspend fun readText(bitmap: Bitmap): List<OcrLine> = suspendCancellableCoroutine { cont ->
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { text ->
                val lines = text.textBlocks.flatMap { it.lines }
                    .map { OcrLine(it.text, it.boundingBox?.height() ?: 0) }
                recognizer.close()
                cont.resume(lines)
            }
            .addOnFailureListener { e ->
                recognizer.close()
                cont.resumeWithException(e)
            }
    }

    /** A barcode read live by the camera. */
    suspend fun fromCode(code: String, repo: ItemRepository): ScanResult {
        repo.dao.byCode(code)?.let { return ScanResult.Existing(it.id, it.label()) }
        return ScanResult.New(Drafts.fromCode(code, repo.coversDir))
    }

    /** A photo: barcode first, then ISBN in the text, then a guess from the cover text. */
    suspend fun fromPhoto(bitmap: Bitmap, repo: ItemRepository): ScanResult {
        val code = readBarcode(bitmap)
        val lines = if (code == null) readText(bitmap) else emptyList()
        val guess = CoverParser.parse(lines)
        val found = code ?: guess.code
        if (found != null) repo.dao.byCode(found)?.let { return ScanResult.Existing(it.id, it.label()) }
        val photo = save(bitmap, repo.coversDir)
        val fromText = Item(title = guess.title, creator = guess.creator)
        if (found != null) {
            val d = Drafts.fromCode(found, repo.coversDir, userPhoto = photo, fallback = fromText)
            return ScanResult.New(d)
        }
        return ScanResult.New(
            Draft(fromText.copy(photo = photo), "Read from the photo. Please check every field.", false)
        )
    }
}
