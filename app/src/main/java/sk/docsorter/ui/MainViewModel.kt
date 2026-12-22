package sk.docsorter.ui

import android.app.Application
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import sk.docsorter.data.DocEntry
import sk.docsorter.data.DocumentMover
import sk.docsorter.data.FileRulesCache
import sk.docsorter.data.FolderStore
import sk.docsorter.data.IncomingDoc
import sk.docsorter.data.IncomingStore
import sk.docsorter.data.IndexEntry
import sk.docsorter.data.IndexStore
import sk.docsorter.data.PeopleStore
import sk.docsorter.data.RulesOrigin
import sk.docsorter.data.RulesRepository
import sk.docsorter.data.SearchHit
import sk.docsorter.data.StoredKey
import sk.docsorter.data.TextExtractor
import sk.docsorter.data.TreeBrowser
import sk.docsorter.data.UpdateInfo
import sk.docsorter.data.Updater
import sk.docsorter.domain.ClassificationStatus
import sk.docsorter.domain.FilenameRenderer
import sk.docsorter.domain.LinkKey
import sk.docsorter.domain.Person
import sk.docsorter.domain.PersonPlacement
import sk.docsorter.domain.RuleEngine
import sk.docsorter.domain.TextNormalizer
import sk.docsorter.domain.isNewerVersion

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
    /** Priečinok bez osoby (z neho sa po zmene osoby znova skladá cesta). */
    val baseFolder: String = "",
    val person: String? = null,
)

data class UiState(
    val rootName: String? = null,
    val rules: RulesInfo? = null,
    val rulesLoading: Boolean = false,
    val processing: Int = 0,
    val proposals: List<Proposal> = emptyList(),
    val deleteOriginal: Boolean = true,
    val showWelcome: Boolean = false,
    val appVersion: String = "",
    val people: List<Person> = emptyList(),
    val personPlacement: PersonPlacement = PersonPlacement.END,
    val update: UpdateInfo? = null,
    val checkingUpdate: Boolean = false,
    val updateMessage: String? = null,
    val message: String? = null,
)

data class FilesState(
    val rootId: String? = null,
    /** documentId priečinka -> jeho obsah (načítava sa postupne pri rozbalení). */
    val children: Map<String, List<DocEntry>> = emptyMap(),
    val expanded: Set<String> = emptySet(),
    val loadingIds: Set<String> = emptySet(),
    val error: String? = null,
    val query: String = "",
    val results: List<SearchHit> = emptyList(),
    val searching: Boolean = false,
    val searchNote: String? = null,
    val revealId: String? = null,
    val highlightId: String? = null,
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx = app.applicationContext
    private val folders = FolderStore(ctx)
    private val mover = DocumentMover(ctx)
    private val incoming = IncomingStore(ctx)
    private val peopleStore = PeopleStore(ctx)
    private val extractor = TextExtractor()
    private val index = IndexStore(File(ctx.filesDir, "index.json"))
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
    private val updater = Updater(ctx, http)
    private val repo = RulesRepository(
        client = http,
        cache = FileRulesCache(File(ctx.filesDir, "rules")),
        assetsJson = { ctx.assets.open("sk-official-docs.json").bufferedReader().use { it.readText() } },
    )

    private var engine: RuleEngine? = null
    private val sources = mutableMapOf<String, IncomingDoc>()

    private val _state = MutableStateFlow(
        UiState(
            rootName = rootDoc()?.name,
            deleteOriginal = folders.deleteOriginal,
            showWelcome = !folders.onboardingDone,
            appVersion = updater.currentVersion(),
            people = peopleStore.people,
            personPlacement = peopleStore.placement,
        ),
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        incoming.clearStale()
        checkUpdate(silent = true)
        syncRules() // pravidlá sa pri každom štarte kontrolujú na GitHube (ETag = lacné)
    }

    private fun rootDoc(): DocumentFile? =
        folders.rootUri?.takeIf { folders.hasPermission(it) }?.let(mover::root)

    private fun post(msg: String) = _state.update { it.copy(message = msg) }
    fun dismissMessage() = _state.update { it.copy(message = null) }

    fun setRoot(uri: Uri) {
        folders.rootUri = uri
        _state.update { it.copy(rootName = rootDoc()?.name) }
        searchJob?.cancel()
        _files.value = FilesState()
    }

    fun finishWelcome() {
        folders.onboardingDone = true
        _state.update { it.copy(showWelcome = false) }
    }

    fun openWelcome() = _state.update { it.copy(showWelcome = true) }

    fun checkUpdate(silent: Boolean = false) {
        viewModelScope.launch {
            _state.update { it.copy(checkingUpdate = true, updateMessage = if (silent) it.updateMessage else null) }
            val r = withContext(Dispatchers.IO) { runCatching { updater.fetchLatest() } }
            val info = r.getOrNull()
            _state.update {
                val newer = info != null && isNewerVersion(info.version, it.appVersion)
                it.copy(
                    checkingUpdate = false,
                    update = if (newer) info else null,
                    updateMessage = when {
                        silent -> it.updateMessage
                        r.isFailure -> "Kontrola zlyhala: ${r.exceptionOrNull()?.message}"
                        info == null -> "Na GitHube zatiaľ nie je žiadne vydanie (repozitár musí byť verejný)"
                        newer -> "Dostupná je verzia ${info.version}"
                        else -> "Máš najnovšiu verziu (${it.appVersion})"
                    },
                )
            }
        }
    }

    fun installUpdate() {
        val info = _state.value.update ?: return
        val msg = runCatching { updater.startDownload(info) }.getOrElse { "Aktualizáciu sa nepodarilo spustiť: ${it.message}" }
        _state.update { it.copy(updateMessage = msg) }
    }

    fun setDeleteOriginal(value: Boolean) {
        folders.deleteOriginal = value
        _state.update { it.copy(deleteOriginal = value) }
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

    /** Dokumenty, ktoré človek vložil (výber súborov alebo zdieľanie z inej aplikácie). */
    fun addDocuments(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(processing = it.processing + uris.size) }
            if (engine == null) loadRules(force = false)
            val eng = engine
            if (eng == null) {
                _state.update { it.copy(processing = (it.processing - uris.size).coerceAtLeast(0)) }
                return@launch
            }
            var skipped = 0
            for (uri in uris) {
                val doc = withContext(Dispatchers.IO) { runCatching { incoming.import(uri) }.getOrNull() }
                if (doc == null) {
                    skipped++
                } else {
                    val proposal = withContext(Dispatchers.IO) { buildProposal(eng, doc) }
                    sources[proposal.id] = doc
                    _state.update { it.copy(proposals = it.proposals + proposal) }
                }
                _state.update { it.copy(processing = (it.processing - 1).coerceAtLeast(0)) }
            }
            if (skipped > 0) post("Nepodporovaný alebo nečitateľný súbor: $skipped (podporované sú PDF a obrázky)")
        }
    }

    private suspend fun buildProposal(eng: RuleEngine, doc: IncomingDoc): Proposal {
        val name = doc.displayName
        val text = extractor.extract(doc.file, doc.mime)
        val r = eng.classify(text, peopleStore.people)
        val rc = FilenameRenderer.context(
            r.entities, name, docSubtype = r.matchedKeywords.firstOrNull(), person = r.person?.display,
        )
        val baseFolder = FilenameRenderer.renderFolder(r.targetFolderTemplate, rc).ifEmpty { "Nezaradene" }
        val ext = doc.extension
        val keepName = if (name.contains('.')) name else "$name.$ext"
        return Proposal(
            id = UUID.randomUUID().toString(),
            name = name,
            status = r.status,
            reason = r.reviewReason,
            category = listOfNotNull(r.category, r.subcategory).joinToString(" / ").ifEmpty { null },
            ruleId = r.rule?.id,
            folder = FilenameRenderer.withPerson(baseFolder, r.person?.display, peopleStore.placement),
            newName = r.filenameTemplate?.let { FilenameRenderer.renderFileName(it, rc, ext) } ?: keepName,
            keys = r.linkKeys,
            related = index.findRelated(r.linkKeys).map { it.path },
            baseFolder = baseFolder,
            person = r.person?.display,
        )
    }

    // ---------- Osoby ----------
    fun addPerson(first: String, last: String) {
        val p = Person(first.trim(), last.trim())
        if (p.first.isEmpty() || p.last.isEmpty()) return
        val list = (_state.value.people + p).distinctBy { it.display.lowercase() }
        peopleStore.people = list
        _state.update { it.copy(people = list) }
    }

    fun removePerson(index: Int) {
        val list = _state.value.people.toMutableList().also { if (index in it.indices) it.removeAt(index) }
        peopleStore.people = list
        _state.update { it.copy(people = list) }
    }

    fun setPlacement(placement: PersonPlacement) {
        peopleStore.placement = placement
        _state.update { s ->
            s.copy(
                personPlacement = placement,
                proposals = s.proposals.map { p ->
                    if (p.baseFolder.isEmpty()) p else p.copy(folder = FilenameRenderer.withPerson(p.baseFolder, p.person, placement))
                },
            )
        }
    }

    /** Ručné priradenie (alebo zrušenie) osoby k čakajúcemu dokumentu. */
    fun assignPerson(id: String, person: String?) {
        val placement = peopleStore.placement
        _state.update { s ->
            s.copy(
                proposals = s.proposals.map { p ->
                    if (p.id == id) {
                        p.copy(person = person, folder = FilenameRenderer.withPerson(p.baseFolder.ifEmpty { p.folder }, person, placement))
                    } else p
                },
            )
        }
    }

    fun cleanEmptyFolders() {
        val tree = treeUri() ?: run { post("Najprv vyber cieľový priečinok"); return }
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching { browser.deleteEmptyFolders(tree, browser.rootDocumentId(tree)) }
            }
            post(
                r.fold(
                    onSuccess = { if (it == 0) "Nenašiel som žiadne prázdne priečinky" else "Odstránených prázdnych priečinkov: $it" },
                    onFailure = { "Čistenie zlyhalo: ${it.message}" },
                ),
            )
            _files.update { it.copy(children = emptyMap(), expanded = emptySet()) }
            loadFiles()
        }
    }

    fun skip(id: String) {
        sources.remove(id)?.file?.delete()
        _state.update { s -> s.copy(proposals = s.proposals.filterNot { it.id == id }) }
    }

    fun edit(id: String, folder: String, newName: String) {
        val cleanFolder = FilenameRenderer.renderFolder(folder, emptyMap()).ifEmpty { "Nezaradene" }
        val cleanName = FilenameRenderer.sanitize(newName)
        if (cleanName.isEmpty()) return
        _state.update { s ->
            s.copy(
                proposals = s.proposals.map {
                    if (it.id == id) {
                        it.copy(
                            folder = cleanFolder, baseFolder = cleanFolder, person = null, newName = cleanName,
                            status = ClassificationStatus.CLASSIFIED, reason = null,
                        )
                    } else it
                },
            )
        }
    }

    fun confirm(id: String) {
        viewModelScope.launch { moveOne(id)?.let { post(it) } }
    }

    fun confirmAllClassified() {
        viewModelScope.launch {
            val ids = _state.value.proposals.filter { it.status == ClassificationStatus.CLASSIFIED }.map { it.id }
            var errors = 0
            ids.forEach { if (moveOne(it, report = false) != null) errors++ }
            post(if (errors == 0) "Uložených: ${ids.size}" else "Uložených: ${ids.size - errors}, chýb: $errors")
        }
    }

    /** Vráti text správy (úspech/chyba) alebo null pri tichom úspechu. */
    private suspend fun moveOne(id: String, report: Boolean = true): String? {
        val p = _state.value.proposals.firstOrNull { it.id == id } ?: return null
        val doc = sources[id] ?: return "Dokument sa už nenašiel"
        val root = rootDoc() ?: return "Najprv vyber cieľový priečinok"
        return try {
            val path = withContext(Dispatchers.IO) { mover.store(doc.file, doc.mime, root, p.folder, p.newName) }
            val wantDelete = _state.value.deleteOriginal
            val deleted = wantDelete && withContext(Dispatchers.IO) { mover.deleteOriginal(doc.sourceUri) }
            doc.file.delete()
            sources.remove(id)
            index.add(
                IndexEntry(
                    path = path,
                    originalName = p.name,
                    category = p.category,
                    ruleId = p.ruleId,
                    movedAtEpochMs = System.currentTimeMillis(),
                    keys = p.keys.map { StoredKey(it.type.key, it.value) },
                    person = p.person,
                ),
            )
            _state.update { s -> s.copy(proposals = s.proposals.filterNot { it.id == id }) }
            if (!report) null
            else "Uložené do $path" + if (wantDelete && !deleted) " (originál ostal na pôvodnom mieste)" else ""
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (report) "Uloženie zlyhalo: ${e.message}" else "chyba"
        }
    }

    // ---------- Strom priečinkov a vyhľadávanie ----------
    private val browser = TreeBrowser(ctx)
    private val _files = MutableStateFlow(FilesState())
    val files: StateFlow<FilesState> = _files.asStateFlow()
    private var listJob: Job? = null
    private var searchJob: Job? = null

    private fun treeUri(): Uri? = folders.rootUri?.takeIf { folders.hasPermission(it) }

    private fun pathOfFolder(f: FilesState, id: String): String =
        if (id == f.rootId) "" else f.children.values.asSequence().flatten().firstOrNull { it.documentId == id }?.path ?: ""

    /** Obnoví koreň a všetky rozbalené priečinky (rozbalenie sa zachová). */
    fun loadFiles() {
        val tree = treeUri() ?: run { _files.value = FilesState(); return }
        val rootId = browser.rootDocumentId(tree)
        val snapshot = _files.value.copy(rootId = rootId)
        val ids = (listOf(rootId) + snapshot.expanded).distinct()
        val paths = ids.associateWith { pathOfFolder(snapshot, it) }
        _files.update { it.copy(rootId = rootId, loadingIds = ids.toSet(), error = null, highlightId = null) }
        listJob?.cancel()
        listJob = viewModelScope.launch {
            val results = withContext(Dispatchers.IO) {
                ids.map { id -> id to runCatching { browser.list(tree, id, paths[id] ?: "") } }
            }
            _files.update { cur ->
                val ok = results.filter { it.second.isSuccess }.associate { it.first to it.second.getOrThrow() }
                val failure = results.firstOrNull { it.second.isFailure }?.second?.exceptionOrNull()
                cur.copy(
                    children = cur.children + ok,
                    loadingIds = emptySet(),
                    error = failure?.let { e -> "Priečinok sa nepodarilo načítať: ${e.message}" },
                )
            }
        }
    }

    fun toggleFolder(e: DocEntry) {
        val f = _files.value
        if (e.documentId in f.expanded) {
            _files.update { it.copy(expanded = it.expanded - e.documentId) }
            return
        }
        _files.update { it.copy(expanded = it.expanded + e.documentId) }
        if (!f.children.containsKey(e.documentId)) loadChildren(e)
    }

    private fun loadChildren(e: DocEntry) {
        val tree = treeUri() ?: return
        _files.update { it.copy(loadingIds = it.loadingIds + e.documentId) }
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { browser.list(tree, e.documentId, e.path) } }
            _files.update {
                it.copy(
                    children = r.getOrNull()?.let { list -> it.children + (e.documentId to list) } ?: it.children,
                    loadingIds = it.loadingIds - e.documentId,
                    error = r.exceptionOrNull()?.let { ex -> "Priečinok sa nepodarilo načítať: ${ex.message}" },
                )
            }
        }
    }

    fun collapseAll() = _files.update { it.copy(expanded = emptySet(), highlightId = null) }

    fun consumeReveal() = _files.update { it.copy(revealId = null) }

    /** Zobrazí súbor/priečinok z výsledkov hľadania v strome (rozbalí cestu k nemu). */
    fun reveal(entry: DocEntry) {
        val tree = treeUri() ?: return
        clearSearch()
        viewModelScope.launch {
            val rootId = browser.rootDocumentId(tree)
            val loaded = mutableMapOf<String, List<DocEntry>>()
            val toExpand = mutableSetOf<String>()
            withContext(Dispatchers.IO) {
                fun childrenOf(id: String, path: String): List<DocEntry>? =
                    _files.value.children[id] ?: loaded[id]
                        ?: runCatching { browser.list(tree, id, path) }.getOrNull()?.also { loaded[id] = it }
                var curId = rootId
                var curPath = ""
                for (seg in entry.parentPath.split('/').filter { it.isNotEmpty() }) {
                    val kids = childrenOf(curId, curPath) ?: break
                    val dir = kids.firstOrNull { it.isDirectory && it.name == seg } ?: break
                    toExpand += dir.documentId
                    curId = dir.documentId
                    curPath = dir.path
                }
                childrenOf(curId, curPath)
            }
            _files.update {
                it.copy(
                    rootId = rootId,
                    children = it.children + loaded,
                    expanded = it.expanded + toExpand + (if (entry.isDirectory) setOf(entry.documentId) else emptySet()),
                    revealId = entry.documentId,
                    highlightId = entry.documentId,
                )
            }
            if (entry.isDirectory && !_files.value.children.containsKey(entry.documentId)) loadChildren(entry)
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        _files.update { it.copy(query = "", results = emptyList(), searching = false, searchNote = null) }
    }

    /** Hľadá vo všetkých uložených dokumentoch (názov + zapamätané údaje: kategória, IČO, VS, číslo zmluvy…). */
    fun setQuery(q: String) {
        _files.update { it.copy(query = q) }
        searchJob?.cancel()
        val tokens = TextNormalizer.normalize(q).split(' ').filter { it.isNotEmpty() }
        if (tokens.isEmpty()) {
            _files.update { it.copy(results = emptyList(), searching = false, searchNote = null) }
            return
        }
        val tree = treeUri() ?: return
        searchJob = viewModelScope.launch {
            delay(300)
            _files.update { it.copy(searching = true, error = null) }
            val meta = index.all().associateBy { it.path }
            val result = withContext(Dispatchers.IO) {
                runCatching { browser.search(tree, browser.rootDocumentId(tree), "", tokens, meta) }
            }
            val r = result.getOrNull()
            _files.update {
                it.copy(
                    results = r?.hits ?: emptyList(),
                    searching = false,
                    searchNote = if (r?.truncated == true) "Zobrazených je prvých ${r.hits.size} výsledkov – spresni hľadanie" else null,
                    error = result.exceptionOrNull()?.let { e -> "Hľadanie zlyhalo: ${e.message}" },
                )
            }
        }
    }
}
