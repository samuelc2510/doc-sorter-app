package sk.docsorter.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/** Offline OCR (ML Kit). PDF sa vykreslí po stranách a rozpozná sa rovnako ako obrázok. */
class TextExtractor(private val ctx: Context) {
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    suspend fun extract(uri: Uri, mime: String?): String = try {
        when {
            mime == "application/pdf" -> pdf(uri)
            mime?.startsWith("image/") == true -> image(uri)
            else -> ""
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        "" // nečitateľný súbor -> prázdny text -> NEEDS_REVIEW
    }

    private suspend fun recognize(bitmap: Bitmap): String =
        recognizer.process(InputImage.fromBitmap(bitmap, 0)).await().text

    private suspend fun image(uri: Uri): String {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_SIDE) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: return ""
        return try { recognize(bmp) } finally { bmp.recycle() }
    }

    private suspend fun pdf(uri: Uri): String {
        val pfd = ctx.contentResolver.openFileDescriptor(uri, "r") ?: return ""
        val out = StringBuilder()
        pfd.use { fd ->
            val renderer = PdfRenderer(fd)
            try {
                val pages = minOf(renderer.pageCount, MAX_PDF_PAGES)
                for (i in 0 until pages) {
                    val page = renderer.openPage(i)
                    val bmp = try {
                        val scale = 3f
                        Bitmap.createBitmap(
                            (page.width * scale).toInt(), (page.height * scale).toInt(), Bitmap.Config.ARGB_8888,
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
