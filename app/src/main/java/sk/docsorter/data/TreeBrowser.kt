package sk.docsorter.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.text.Collator
import java.util.Locale
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import sk.docsorter.domain.TextNormalizer

data class DocEntry(
    val uri: Uri,
    val documentId: String,
    val name: String,
    val mime: String,
    val size: Long,
    val modified: Long,
    /** Cesta relatívne ku koreňovému priečinku, napr. "Dokumenty/Financie/faktura.pdf". */
    val path: String,
) {
    val isDirectory: Boolean get() = mime == DocumentsContract.Document.MIME_TYPE_DIR
    val parentPath: String get() = path.substringBeforeLast('/', "")
}

data class SearchHit(val entry: DocEntry, val note: String?)
data class SearchResult(val hits: List<SearchHit>, val truncated: Boolean)

/** Rýchle čítanie priečinkov cez SAF (jeden dotaz na priečinok) a vyhľadávanie v strome. */
class TreeBrowser(private val ctx: Context) {
    private val collator = Collator.getInstance(Locale.forLanguageTag("sk-SK"))

    fun rootDocumentId(tree: Uri): String = DocumentsContract.getTreeDocumentId(tree)

    fun list(tree: Uri, parentDocId: String, parentPath: String, includeHidden: Boolean = false): List<DocEntry> {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        val out = mutableListOf<DocEntry>()
        ctx.contentResolver.query(children, projection, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0) ?: continue
                val name = c.getString(1) ?: continue
                if (!includeHidden && name.startsWith(".")) continue
                val mime = c.getString(2) ?: "application/octet-stream"
                val size = if (c.isNull(3)) 0L else c.getLong(3)
                val modified = if (c.isNull(4)) 0L else c.getLong(4)
                out += DocEntry(
                    uri = DocumentsContract.buildDocumentUriUsingTree(tree, id),
                    documentId = id,
                    name = name,
                    mime = mime,
                    size = size,
                    modified = modified,
                    path = if (parentPath.isEmpty()) name else "$parentPath/$name",
                )
            }
        }
        return out.sortedWith(
            compareByDescending<DocEntry> { it.isDirectory }.thenComparator { a, b -> collator.compare(a.name, b.name) },
        )
    }

    /**
     * Prehľadá strom od [startDocId] (do šírky). Hľadá v názve súboru/priečinka a v údajoch, ktoré si
     * aplikácia zapamätala pri ukladaní (kategória, pôvodný názov, IČO, VS, číslo zmluvy…).
     * Všetky slová dotazu musia sa nájsť (bez ohľadu na diakritiku a veľkosť písmen).
     */
    suspend fun search(
        tree: Uri,
        startDocId: String,
        startPath: String,
        tokens: List<String>,
        meta: Map<String, IndexEntry>,
        limit: Int = 200,
    ): SearchResult {
        val hits = mutableListOf<SearchHit>()
        val queue = ArrayDeque<Pair<String, String>>()
        queue.add(startDocId to startPath)
        var visited = 0
        while (queue.isNotEmpty()) {
            if (visited >= MAX_DIRS) return SearchResult(hits, true)
            currentCoroutineContext().ensureActive()
            val (docId, path) = queue.removeFirst()
            visited++
            val entries = try { list(tree, docId, path) } catch (e: Exception) { emptyList() }
            for (e in entries) {
                if (e.isDirectory) queue.add(e.documentId to e.path)
                val nameNorm = TextNormalizer.normalize(e.name)
                val m = meta[e.path]
                val metaNorm = m?.let { TextNormalizer.normalize(metaText(it)) } ?: ""
                val nameMatches = tokens.all { nameNorm.contains(it) }
                val metaMatches = !nameMatches && metaNorm.isNotEmpty() &&
                    tokens.all { nameNorm.contains(it) || metaNorm.contains(it) }
                if (nameMatches || metaMatches) {
                    hits += SearchHit(e, if (metaMatches && m != null) metaSummary(m) else null)
                    if (hits.size >= limit) return SearchResult(hits, true)
                }
            }
        }
        return SearchResult(hits, false)
    }

    /**
     * Zmaže prázdne priečinky (aj reťaz vnorených, napr. Inbox/Inbox/Inbox). Skryté súbory sa počítajú ako obsah,
     * takže priečinok s čímkoľvek vo vnútri ostane. Koreňový priečinok sa nemaže. Vráti počet zmazaných.
     */
    suspend fun deleteEmptyFolders(tree: Uri, rootId: String): Int {
        var deleted = 0
        suspend fun clean(docId: String): Boolean {
            currentCoroutineContext().ensureActive()
            var remaining = 0
            for (k in list(tree, docId, "", includeHidden = true)) {
                if (k.isDirectory && clean(k.documentId)) {
                    val ok = try { DocumentsContract.deleteDocument(ctx.contentResolver, k.uri) } catch (e: Exception) { false }
                    if (ok) deleted++ else remaining++
                } else {
                    remaining++
                }
            }
            return remaining == 0
        }
        clean(rootId)
        return deleted
    }

    private fun metaText(m: IndexEntry): String =
        (listOfNotNull(m.originalName, m.category, m.person) + m.keys.map { it.value }).joinToString(" ")

    private fun metaSummary(m: IndexEntry): String =
        (listOfNotNull(m.category, m.person) + m.keys.map { "${it.type} ${it.value}" }).joinToString(" · ")

    companion object {
        private const val MAX_DIRS = 3000
    }
}
