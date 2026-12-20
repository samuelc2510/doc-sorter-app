package sk.docsorter.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/** Offline OCR (ML Kit). PDF sa vykreslí po stranách a rozpozná sa rovnako ako fotka. */
class TextExtractor {
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    suspend fun extract(file: File, mime: String): String = try {
        when {
            mime == "application/pdf" -> pdf(file)
            mime.startsWith("image/") -> image(file)
            else -> ""
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        "" // nečitateľný súbor -> prázdny text -> NEEDS_REVIEW
    }

    private suspend fun recognize(bitmap: Bitmap, rotationDegrees: Int = 0): String =
        recognizer.process(InputImage.fromBitmap(bitmap, rotationDegrees)).await().text

    private fun exifRotation(file: File): Int = try {
        when (ExifInterface(file.absolutePath).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
    } catch (e: Exception) {
        0
    }

    private suspend fun image(file: File): String {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_SIDE) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return ""
        return try { recognize(bmp, exifRotation(file)) } finally { bmp.recycle() }
    }

    private suspend fun pdf(file: File): String {
        val out = StringBuilder()
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            val renderer = PdfRenderer(fd)
            try {
                val pages = minOf(renderer.pageCount, MAX_PDF_PAGES)
                for (i in 0 until pages) {
                    val page = renderer.openPage(i)
                    val bmp = try {
                        val scale = minOf(3f, MAX_SIDE.toFloat() / maxOf(page.width, page.height))
                        Bitmap.createBitmap(
                            (page.width * scale).toInt().coerceAtLeast(1),
                            (page.height * scale).toInt().coerceAtLeast(1),
                            Bitmap.Config.ARGB_8888,
                        ).also {
                            it.eraseColor(Color.WHITE)
                            page.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        }
                    } finally {
                        page.close()
                    }
                    try { out.append(recognize(bmp)).append('\n') } finally { bmp.recycle() }
                }
            } finally {
                renderer.close()
            }
        }
        return out.toString()
    }

    companion object {
        private const val MAX_PDF_PAGES = 3
        private const val MAX_SIDE = 3000
    }
}
