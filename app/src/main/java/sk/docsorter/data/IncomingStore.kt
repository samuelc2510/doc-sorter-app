package sk.docsorter.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.util.Locale
import java.util.UUID

/** Dokument, ktorý človek vložil; pracuje sa s kópiou v cache (spoľahlivé čítanie PDF aj OCR). */
data class IncomingDoc(
    val file: File,
    val displayName: String,
    val mime: String,
    val sourceUri: Uri,
) {
    val extension: String
        get() = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT).ifEmpty {
            if (mime == "application/pdf") "pdf" else "jpg"
        }
}

class IncomingStore(private val ctx: Context) {
    private val dir = File(ctx.cacheDir, "incoming").apply { mkdirs() }

    fun clearStale() {
        dir.listFiles()?.forEach { it.delete() }
    }

    /** Skopíruje vložený dokument do cache. Vráti null pre nepodporovaný alebo nečitateľný súbor. */
    fun import(uri: Uri): IncomingDoc? {
        val resolver = ctx.contentResolver
        val name = displayName(uri) ?: "dokument"
        val mime = resolver.getType(uri)?.takeIf { it != "application/octet-stream" }
            ?: guessMime(name)
            ?: return null
        if (mime != "application/pdf" && !mime.startsWith("image/")) return null

        val ext = name.substringAfterLast('.', "").ifEmpty { if (mime == "application/pdf") "pdf" else "jpg" }
        val target = File(dir, UUID.randomUUID().toString() + "." + ext)
        val input = resolver.openInputStream(uri) ?: return null
        input.use { i -> target.outputStream().use { o -> i.copyTo(o) } }
        if (target.length() == 0L) { target.delete(); return null }
        return IncomingDoc(target, name, mime, uri)
    }

    private fun displayName(uri: Uri): String? = try {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        } ?: uri.lastPathSegment
    } catch (e: Exception) {
        uri.lastPathSegment
    }

    private fun guessMime(name: String): String? = when (name.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
        "pdf" -> "application/pdf"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        else -> null
    }
}
