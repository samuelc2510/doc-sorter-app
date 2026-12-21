package sk.docsorter.data

import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import sk.docsorter.domain.LinkKey

@Serializable
data class StoredKey(val type: String, val value: String)

/** Záznam o presunutom dokumente (audit log + väzbové kľúče). Ukladá sa len lokálne a šifrovane. */
@Serializable
data class IndexEntry(
    val path: String,
    val originalName: String,
    val category: String?,
    val ruleId: String?,
    val movedAtEpochMs: Long,
    val keys: List<StoredKey>,
    val person: String? = null,
)

class IndexStore(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true }
    private val entries: MutableList<IndexEntry> = runCatching {
        val raw = LocalVaultCrypto.readDecryptedText(file)
        if (!raw.isNullOrBlank()) {
            json.decodeFromString(ListSerializer(IndexEntry.serializer()), raw)
        } else {
            emptyList()
        }
    }.getOrDefault(emptyList()).toMutableList()

    @Synchronized
    fun add(entry: IndexEntry) {
        entries.add(entry)
        val encoded = json.encodeToString(ListSerializer(IndexEntry.serializer()), entries.toList())
        LocalVaultCrypto.writeEncryptedText(file, encoded)
    }

    @Synchronized
    fun all(): List<IndexEntry> = entries.toList()

    /** Už zaradené dokumenty, ktoré zdieľajú aspoň jeden väzbový kľúč. */
    @Synchronized
    fun findRelated(keys: List<LinkKey>): List<IndexEntry> {
        val wanted = keys.map { StoredKey(it.type.key, it.value) }.toSet()
        if (wanted.isEmpty()) return emptyList()
        return entries.filter { e -> e.keys.any { it in wanted } }.takeLast(5)
    }
}
