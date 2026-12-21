package sk.docsorter.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import java.io.File
import sk.docsorter.domain.FilenameRenderer
import sk.docsorter.domain.FolderNames

class DocumentMover(private val ctx: Context) {

    fun root(uri: Uri): DocumentFile? = DocumentFile.fromTreeUri(ctx, uri)

    /**
     * Vráti cieľový priečinok a jeho cestu relatívne ku koreňu. Segmenty, ktoré opakujú názov rodiča
     * (Dokumenty/Dokumenty, Inbox/Inbox), sa preskočia, takže sa nevytvárajú vnorené duplicity.
     */
    private fun ensureFolder(root: DocumentFile, path: String): Pair<DocumentFile, String> {
        val segments = FolderNames.relativeSegments(root.name ?: "", path.split('/'))
        var cur = root
        for (seg in segments) {
            cur = findDir(cur, seg)
                ?: cur.createDirectory(seg)
                ?: error("Nepodarilo sa vytvoriť priečinok $seg")
        }
        return cur to segments.joinToString("/")
    }

    /** Existujúci priečinok sa použije aj vtedy, keď sa líši len číslovaním/veľkosťou písmen. */
    private fun findDir(parent: DocumentFile, name: String): DocumentFile? {
        parent.findFile(name)?.takeIf { it.isDirectory }?.let { return it }
        val want = FolderNames.key(name)
        return parent.listFiles().firstOrNull { it.isDirectory && FolderNames.key(it.name ?: "") == want }
    }

    /** Uloží súbor do cieľového priečinka (vytvorí podpriečinky, ošetrí kolízie) a overí veľkosť. */
    fun store(source: File, mime: String, root: DocumentFile, folderPath: String, fileName: String): String {
        val (dir, relPath) = ensureFolder(root, folderPath)
        val finalName = FilenameRenderer.resolveCollision(fileName) { dir.findFile(it) != null }
        val dest = dir.createFile(mime, finalName) ?: error("Nepodarilo sa vytvoriť cieľový súbor")
        try {
            val output = ctx.contentResolver.openOutputStream(dest.uri) ?: error("Nedá sa zapisovať")
            source.inputStream().use { i -> output.use { o -> i.copyTo(o) } }
            val len = dest.length()
            if (len != 0L && len != source.length()) error("Kontrola veľkosti zlyhala")
        } catch (e: Exception) {
            dest.delete()
            throw e
        }
        val name = dest.name ?: finalName
        return if (relPath.isEmpty()) name else "$relPath/$name"
    }

    /** Best effort: originál sa zmaže len po úspešnom uložení; ak to zdroj nedovolí, ostane. */
    fun deleteOriginal(uri: Uri): Boolean = try {
        DocumentsContract.deleteDocument(ctx.contentResolver, uri)
    } catch (e: Exception) {
        false
    }
}
