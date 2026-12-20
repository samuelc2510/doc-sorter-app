package sk.docsorter.data

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import sk.docsorter.domain.FilenameRenderer

class DocumentMover(private val ctx: Context) {

    fun root(uri: Uri): DocumentFile? = DocumentFile.fromTreeUri(ctx, uri)

    /** Vráti podporované súbory (PDF/JPG/PNG) z podpriečinka „Inbox“ (vytvorí ho, ak chýba). */
    fun listInbox(root: DocumentFile): List<DocumentFile> {
        val inbox = root.findFile(INBOX)?.takeIf { it.isDirectory }
            ?: root.createDirectory(INBOX)
            ?: return emptyList()
        return inbox.listFiles()
            .filter { it.isFile && (it.type == "application/pdf" || it.type?.startsWith("image/") == true) }
            .sortedBy { it.name }
    }

    private fun ensureFolder(root: DocumentFile, path: String): DocumentFile {
        var cur = root
        path.split('/').filter { it.isNotBlank() }.forEach { seg ->
            cur = cur.findFile(seg)?.takeIf { it.isDirectory }
                ?: cur.createDirectory(seg)
                ?: error("Nepodarilo sa vytvoriť priečinok $seg")
        }
        return cur
    }

    /**
     * Bezpečný presun: skopíruje, overí veľkosť a až potom zmaže originál.
     * Vráti relatívnu cestu nového súboru.
     */
    fun move(file: DocumentFile, root: DocumentFile, folderPath: String, fileName: String): String {
        val dir = ensureFolder(root, folderPath)
        val finalName = FilenameRenderer.resolveCollision(fileName) { dir.findFile(it) != null }
        val dest = dir.createFile(file.type ?: "application/octet-stream", finalName)
            ?: error("Nepodarilo sa vytvoriť cieľový súbor")
        try {
            val input = ctx.contentResolver.openInputStream(file.uri) ?: error("Nedá sa čítať originál")
            val output = ctx.contentResolver.openOutputStream(dest.uri) ?: error("Nedá sa zapisovať")
            input.use { i -> output.use { o -> i.copyTo(o) } }
            if (dest.length() != file.length()) error("Kontrola veľkosti zlyhala")
        } catch (e: Exception) {
            dest.delete()
            throw e
        }
        if (!file.delete()) error("Súbor je skopírovaný, ale originál v Inboxe sa nepodarilo zmazať")
        return folderPath.trim('/') + "/" + (dest.name ?: finalName)
    }

    companion object {
        const val INBOX = "Inbox"
    }
}
