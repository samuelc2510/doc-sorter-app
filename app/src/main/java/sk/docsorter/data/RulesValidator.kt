package sk.docsorter.data

import kotlinx.serialization.json.Json
import sk.docsorter.domain.RulesConfig
import sk.docsorter.domain.SafeRegex

class RulesValidationException(message: String) : Exception(message)

object RulesValidator {
    const val SUPPORTED_MAJOR = 1
    const val MAX_JSON_BYTES = 1_000_000
    private const val MAX_RULES = 500
    private const val MAX_LIST = 200
    private const val MAX_KEYWORD = 100

    private val json = Json { ignoreUnknownKeys = true }

    fun parse(raw: String): RulesConfig {
        if (raw.length > MAX_JSON_BYTES) throw RulesValidationException("JSON je príliš veľký")
        val config = try {
            json.decodeFromString(RulesConfig.serializer(), raw)
        } catch (e: IllegalArgumentException) { // vrátane SerializationException
            throw RulesValidationException("Neplatný JSON: ${e.message?.lineSequence()?.firstOrNull()}")
        }
        validate(config)
        return config
    }

    fun validate(c: RulesConfig) {
        fun fail(msg: String): Nothing = throw RulesValidationException(msg)
        fun safePath(p: String) = p.isNotBlank() && !p.startsWith("/") && !p.contains("\\") &&
            p.split('/').none { it == ".." }

        if (c.schemaVersion.substringBefore('.').toIntOrNull() != SUPPORTED_MAJOR) {
            fail("Nepodporovaná schema_version ${c.schemaVersion}")
        }
        if (c.rules.isEmpty() || c.rules.size > MAX_RULES) fail("Neplatný počet pravidiel")
        if (!safePath(c.defaultFolder)) fail("Nebezpečný default_folder")
        if (c.rules.map { it.id }.toSet().size != c.rules.size) fail("Duplicitné id pravidiel")

        c.globalExtractors.forEach { (k, p) -> SafeRegex.validate(p)?.let { fail("[extractor $k] $it") } }

        for (r in c.rules) {
            if (r.id.isBlank()) fail("Pravidlo bez id")
            if (!safePath(r.targetFolder)) fail("[${r.id}] nebezpečný target_folder")
            val m = r.match
            if (m.anyKeywords.isEmpty() && m.allKeywords.isEmpty() && m.regex.isEmpty()) {
                fail("[${r.id}] pravidlo nemá žiadne podmienky")
            }
            if (m.minKeywordHits !in 1..20) fail("[${r.id}] min_keyword_hits mimo rozsahu")
            listOf(m.anyKeywords, m.allKeywords, m.excludeKeywords, m.regex).forEach { l ->
                if (l.size > MAX_LIST) fail("[${r.id}] príliš dlhý zoznam")
            }
            (m.anyKeywords + m.allKeywords + m.excludeKeywords).forEach {
                if (it.length > MAX_KEYWORD) fail("[${r.id}] príliš dlhé kľúčové slovo")
            }
            m.regex.forEach { p -> SafeRegex.validate(p)?.let { fail("[${r.id}] $it") } }
        }
    }
}
