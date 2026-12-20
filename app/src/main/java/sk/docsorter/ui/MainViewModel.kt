package sk.docsorter.ui

import android.app.Application
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import sk.docsorter.data.DocumentMover
import sk.docsorter.data.FileRulesCache
import sk.docsorter.data.FolderStore
import sk.docsorter.data.IndexEntry
import sk.docsorter.data.IndexStore
import sk.docsorter.data.RulesOrigin
import sk.docsorter.data.RulesRepository
import sk.docsorter.data.StoredKey
import sk.docsorter.data.TextExtractor
import sk.docsorter.domain.ClassificationStatus
import sk.docsorter.domain.FilenameRenderer
import sk.docsorter.domain.LinkKey
import sk.docsorter.domain.RuleEngine

data class RulesInfo(val version: String, val count: Int, val origin: RulesOrigin, val warning: String?)

data class Proposal(
    val id: String,
    val name: String,
    val status: ClassificationStatus,
    val reason: String?,
    val category: String?,
    val ruleId: String?,
    val folder: String,
    val newName: String,
    val keys: List<LinkKey>,
    val related: List<String>,
)

data class UiState(
    val rootName: String? = null,
    val rules: RulesInfo? = null,
    val rulesLoading: Boolean = false,
    val scanning: Boolean = false,
    val proposals: List<Proposal> = emptyList(),
    val message: String? = null,
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx = app.applicationContext
    private val folders = FolderStore(ctx)
    private val mover = DocumentMover(ctx)
    private val extractor = TextExtractor(ctx)
    private val index = IndexStore(File(ctx.filesDir, "index.json"))
    private val repo = RulesRepository(
        client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build(),
        cache = FileRulesCache(File(ctx.filesDir, "rules")),
        assetsJson = { ctx.assets.open("sk-official-docs.json").bufferedReader().use { it.readText() } },
    )

    private var engine: RuleEngine? = null
    private val files = mutableMapOf<String, DocumentFile>()

    private val _state = MutableStateFlow(UiState(rootName = rootDoc()?.name))
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        syncRules() // pravidlá sa pri každom štarte kontrolujú na GitHube (ETag = lacné)
    }

    private fun rootDoc(): DocumentFile? =
        folders.rootUri?.takeIf { folders.hasPermission(it) }?.let(mover::root)

    private fun post(msg: String) = _state.update { it.copy(message = msg) }
    fun dismissMessage() = _state.update { it.copy(message = null) }

    fun setRoot(uri: android.net.Uri) {
        folders.rootUri = uri
        _state.update { it.copy(rootName = rootDoc()?.name, proposals = emptyList()) }
    }

    fun syncRules() {
        viewModelScope.launch { loadRules(force = true) }
    }

    private suspend fun loadRules(force: Boolean): Boolean {
        _state.update { it.copy(rulesLoading = true) }
        return try {
            val r = repo.load(force)
            engine = RuleEngine(r.config)
            _state.update {
                it.copy(
                    rulesLoading = false,
                    rules = RulesInfo(r.config.rulesVersion, r.config.rules.size, r.origin, r.warning),
                )
            }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(rulesLoading = false, message = "Pravidlá sa nepodarilo načítať: ${e.message}") }
            false
        }
    }

    fun scan() {
        val root = rootDoc() ?: run { post("Najprv vyber koreňový priečinok"); return }
        viewModelScope.launch {
            _state.update { it.copy(scanning = true, proposals = emptyList()) }
            files.clear()
            if (engine == null && !loadRules(force = false)) {
                _state.update { it.copy(scanning = false) }
                return@launch
            }
            val eng = engine!!
            val inbox = withContext(Dispatchers.IO) { mover.listInbox(root) }
            if (inbox.isEmpty()) post("Priečinok Inbox je prázdny – vlož doň PDF alebo fotky dokumentov")
            for (file in inbox) {
                val proposal = withContext(Dispatchers.IO) { buildProposal(eng, file) }
                files[proposal.id] = file
                _state.update { it.copy(proposals = it.proposals + proposal) }
            }
            _state.update { it.copy(scanning = false) }
        }
    }

    private suspend fun buildProposal(eng: RuleEngine, file: DocumentFile): Proposal {
        val name = file.name ?: "dokument"
        val text = extractor.extract(file.uri, file.type)
        val r = eng.classify(text)
        val rc = FilenameRenderer.context(r.entities, name, docSubtype = r.matchedKeywords.firstOrNull())
        val ext = name.substringAfterLast('.', "")
        return Proposal(
            id = UUID.randomUUID().toString(),
            name = name,
            status = r.status,
            reason = r.reviewReason,
            category = listOfNotNull(r.category, r.subcategory).joinToString(" / ").ifEmpty { null },
            ruleId = r.rule?.id,
            folder = FilenameRenderer.renderFolder(r.targetFolderTemplate, rc).ifEmpty { "00_Nezaradene" },
            newName = r.filenameTemplate?.let { FilenameRenderer.renderFileName(it, rc, ext) } ?: name,
            keys = r.linkKeys,
            related = index.findRelated(r.linkKeys).map { it.path },
        )
    }

    fun skip(id: String) {
        files.remove(id)
        _state.update { s -> s.copy(proposals = s.proposals.filterNot { it.id == id }) }
    }

    fun edit(id: String, folder: String, newName: String) {
        val cleanFolder = FilenameRenderer.renderFolder(folder, emptyMap()).ifEmpty { "00_Nezaradene" }
        val cleanName = FilenameRenderer.sanitize(newName).ifEmpty { return }
        _state.update { s ->
            s.copy(proposals = s.proposals.map {
                if (it.id == id) it.copy(folder = cleanFolder, newName = cleanName, status = ClassificationStatus.CLASSIFIED, reason = null) else it
            })
        }
    }

    fun confirm(id: String) {
        viewModelScope.launch { moveOne(id)?.let { post(it) } }
    }

    fun confirmAllClassified() {
        viewModelScope.launch {
            val ids = _state.value.proposals.filter { it.status == ClassificationStatus.CLASSIFIED }.map { it.id }
            var errors = 0
            ids.forEach { if (moveOne(it, reportSuccess = false) != null) errors++ }
            post(if (errors == 0) "Presunutých: ${ids.size}" else "Presunutých: ${ids.size - errors}, chýb: $errors")
        }
    }

    /** Vráti text správy (úspech/chyba) alebo null pri tichom úspechu. */
    private suspend fun moveOne(id: String, reportSuccess: Boolean = true): String? {
        val p = _state.value.proposals.firstOrNull { it.id == id } ?: return null
        val file = files[id] ?: return "Súbor sa už nenašiel"
        val root = rootDoc() ?: return "Koreňový priečinok nie je dostupný"
        return try {
            val path = withContext(Dispatchers.IO) { mover.move(file, root, p.folder, p.newName) }
            index.add(
                IndexEntry(
                    path = path,
                    originalName = p.name,
                    category = p.category,
                    ruleId = p.ruleId,
                    movedAtEpochMs = System.currentTimeMillis(),
                    keys = p.keys.map { StoredKey(it.type.key, it.value) },
                ),
            )
            files.remove(id)
            _state.update { s -> s.copy(proposals = s.proposals.filterNot { it.id == id }) }
            if (reportSuccess) "Presunuté do $path" else null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (reportSuccess) "Presun zlyhal: ${e.message}" else "chyba"
        }
    }
}
