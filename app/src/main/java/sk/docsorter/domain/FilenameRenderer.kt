package sk.docsorter.domain

import java.time.LocalDate

/**
 * Placeholdery: {date} {year} {month} {day} {issuer} {person} {topic}|{subject} {ico}
 * {variable_symbol}|{vs} {contract_number}|{contract} {case_number}|{case} {iban_sk}|{iban}
 * {doc_subtype} {original}
 * Chýbajúce hodnoty sa vynechajú a oddeľovače sa zlúčia.
 */
object FilenameRenderer {
    private val placeholder = Regex("\{([a-z_]+)\}")
    private val slashes = Regex("[\\/]")
    private val forbidden = Regex("[:*?"<>|\p{Cntrl}]")
    private val spaces = Regex("\s+")
    private val underscores = Regex("_+")

    fun context(
        e: ExtractedEntities,
        originalName: String,
        today: LocalDate = LocalDate.now(),
        docSubtype: String? = null,
    ): Map<String, String> = buildMap {
        val date = e.dates.firstOrNull() ?: today
        put("date", date.toString())
        put("year", date.year.toString())
        put("month", "%02d".format(date.monthValue))
        put("day", "%02d".format(date.dayOfMonth))
        // {issuer}: preferuj rozpoznaný názov vystavovateľa, inak IČO
        val issuer = e.issuerName?.takeIf { it.isNotBlank() } ?: e.ico.firstOrNull()
        issuer?.let { put("issuer", it) }
        e.ico.firstOrNull()?.let { put("ico", it) }
        e.personNames.firstOrNull()?.let { put("person", it) }
        e.subject?.takeIf { it.isNotBlank() }?.let {
            put("subject", it)
            put("topic", it)
        }
        e.variableSymbols.firstOrNull()?.let { put("vs", it); put("variable_symbol", it) }
        e.contractNumbers.firstOrNull()?.let { put("contract", it); put("contract_number", it) }
        e.caseNumbers.firstOrNull()?.let { put("case", it); put("case_number", it) }
        e.iban.firstOrNull()?.let { put("iban", it); put("iban_sk", it) }
        docSubtype?.takeIf { it.isNotBlank() }?.let { put("doc_subtype", it) }
        put("original", originalName.substringBeforeLast('.'))
    }

    fun sanitize(s: String): String =
        forbidden.replace(slashes.replace(s, "-"), "")
            .trim()
            .let { spaces.replace(it, "_") }
            .let { underscores.replace(it, "_") }
            .trim('_', '.', ' ')
            .take(120)

    private fun segment(template: String, ctx: Map<String, String>) =
        sanitize(placeholder.replace(template) { ctx[it.groupValues[1]].orEmpty() })

    private fun sanitizeFolder(s: String): String =
        forbidden.replace(slashes.replace(s, "-"), "")
            .let { FolderNames.prettify(it) }
            .trim('.', ' ')
            .take(100)

    /** Priečinky bez číslovania; podčiarkovníky sa zmenia na medzery ("Danovy_urad" -> "Danovy urad"). */
    fun renderFolder(template: String, ctx: Map<String, String>): String =
        template.split('/')
            .map { FolderNames.stripNumbering(it) }
            .map { seg -> sanitizeFolder(placeholder.replace(seg) { ctx[it.groupValues[1]].orEmpty() }) }
            .filter { it.isNotEmpty() && it != ".." && it != "." }
            .joinToString("/")

    fun renderFileName(template: String, ctx: Map<String, String>, extension: String): String {
        val base = segment(template, ctx).ifEmpty { sanitize(ctx["original"] ?: "dokument") }
        return if (extension.isEmpty()) base else "$base.$extension"
    }

    /** Kolízie: názov.pdf -> názov_1.pdf -> názov_2.pdf … */
    fun resolveCollision(name: String, exists: (String) -> Boolean): String {
        if (!exists(name)) return name
        val base = name.substringBeforeLast('.', name)
        val ext = if ('.' in name) "." + name.substringAfterLast('.') else ""
        var n = 1
        while (exists("${base}_$n$ext")) n++
        return "${base}_$n$ext"
    }
}
