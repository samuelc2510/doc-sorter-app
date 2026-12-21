package sk.docsorter.data

import java.io.File
import java.io.IOException
import java.util.Properties
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import sk.docsorter.domain.RulesConfig

enum class RulesOrigin { NETWORK, CACHE_NOT_MODIFIED, CACHE, ASSETS }

data class RulesLoadResult(
    val config: RulesConfig,
    val origin: RulesOrigin,
    /** Dôvod, prečo sa nepodarilo použiť sieť (zobraz na obrazovke „Pravidlá a sync“). */
    val warning: String? = null,
)

interface RulesCache {
    fun readRules(): String?
    fun writeRules(json: String)
    var etag: String?
    var lastFetchEpochMs: Long
}

class FileRulesCache(private val dir: File) : RulesCache {
    private val rulesFile = File(dir, "rules.json")
    private val metaFile = File(dir, "rules.meta")

    init { dir.mkdirs() }

    private fun meta() = Properties().apply {
        if (metaFile.exists()) metaFile.inputStream().use(::load)
    }

    private fun saveMeta(p: Properties) {
        val tmp = File(dir, "rules.meta.tmp")
        tmp.outputStream().use { p.store(it, null) }
        tmp.renameTo(metaFile)
    }

    override fun readRules(): String? = rulesFile.takeIf { it.exists() }?.readText()

    override fun writeRules(json: String) { // atomický zápis
        val tmp = File(dir, "rules.json.tmp")
        tmp.writeText(json)
        if (!tmp.renameTo(rulesFile)) { rulesFile.delete(); tmp.renameTo(rulesFile) }
    }

    override var etag: String?
        get() = meta().getProperty("etag")
        set(v) = saveMeta(meta().apply { if (v == null) remove("etag") else setProperty("etag", v) })

    override var lastFetchEpochMs: Long
        get() = meta().getProperty("last_fetch")?.toLongOrNull() ?: 0L
        set(v) = saveMeta(meta().apply { setProperty("last_fetch", v.toString()) })
}

class RulesRepository(
    private val client: OkHttpClient,
    private val cache: RulesCache,
    /** Načíta assets/sk-official-docs.json, napr. { context.assets.open(..).bufferedReader().readText() } */
    private val assetsJson: () -> String,
    private val url: String = DEFAULT_URL,
    private val clock: () -> Long = System::currentTimeMillis,
    private val minRefreshIntervalMs: Long = 24L * 60 * 60 * 1000,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private sealed interface Fetch {
        data class Fresh(val config: RulesConfig) : Fetch
        data object NotModified : Fetch
        data class Failed(val reason: String) : Fetch
    }

    suspend fun load(forceRefresh: Boolean = false): RulesLoadResult = withContext(dispatcher) {
        val cached = cache.readRules()?.let { runCatching { RulesValidator.parse(it) }.getOrNull() }
        val due = forceRefresh || cached == null ||
            clock() - cache.lastFetchEpochMs >= minRefreshIntervalMs

        var warning: String? = null
        if (due) {
            when (val r = fetch(sendEtag = cached != null)) {
                is Fetch.Fresh -> return@withContext RulesLoadResult(r.config, RulesOrigin.NETWORK)
                Fetch.NotModified -> {
                    cache.lastFetchEpochMs = clock()
                    if (cached != null) return@withContext RulesLoadResult(cached, RulesOrigin.CACHE_NOT_MODIFIED)
                }
                is Fetch.Failed -> warning = r.reason
            }
        }
        if (cached != null) return@withContext RulesLoadResult(cached, RulesOrigin.CACHE, warning)
        RulesLoadResult(RulesValidator.parse(assetsJson()), RulesOrigin.ASSETS, warning)
    }

    private fun fetch(sendEtag: Boolean): Fetch = run {
        try {
        val parsed = url.toHttpUrlOrNull()
        if (parsed == null || !parsed.isHttps || parsed.host !in ALLOWED_HOSTS) {
            return Fetch.Failed("Neplatný alebo nebezpečný URL zdroj")
        }
        val request = Request.Builder().url(parsed).apply {
            if (sendEtag) cache.etag?.let { header("If-None-Match", it) }
        }.build()
        client.newCall(request).execute().use { resp ->
            when {
                resp.code == 304 -> Fetch.NotModified
                !resp.isSuccessful -> Fetch.Failed("HTTP ${resp.code}")
                else -> {
                    val source = resp.body!!.source()
                    source.request(RulesValidator.MAX_JSON_BYTES + 1L)
                    if (source.buffer.size > RulesValidator.MAX_JSON_BYTES) {
                        Fetch.Failed("Odpoveď je príliš veľká")
                    } else {
                        val text = source.buffer.readUtf8()
                        val config = RulesValidator.parse(text) // validácia PRED prepísaním cache
                        cache.writeRules(text)
                        cache.etag = resp.header("ETag")
                        cache.lastFetchEpochMs = clock()
                        Fetch.Fresh(config)
                    }
                }
            }
        }
    } catch (e: IOException) {
        Fetch.Failed("Sieť nedostupná")
    } catch (e: RulesValidationException) {
        Fetch.Failed("Neplatné pravidlá: ${e.message}")
    }
    }

    companion object {
        private val ALLOWED_HOSTS = setOf("raw.githubusercontent.com")
        const val DEFAULT_URL =
            "https://raw.githubusercontent.com/samuelc2510/doc-sorter-rules/rules/sk-official-docs.json"
    }
}
