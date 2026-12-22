package sk.docsorter.domain

import java.time.LocalDate

/**
 * Placeholdery: {date} {year} {month} {day} {issuer} {ico} {variable_symbol}|{vs} {contract_number}|{contract}
 * {case_number}|{case} {iban_sk}|{iban} {doc_subtype} {original}
 * Chýbajúce hodnoty sa vynechajú a oddeľovače sa zlúčia.
 */
object FilenameRenderer {
    private val placeholder = Regex("\\{([a-z_]+)\\}")
    private val slashes = Regex("[\\\\/]")
    private val forbidden = Regex("[:*?\"<>|\\p{Cntrl}]")
    private val spaces = Regex("\\s+")
    private val underscores = Regex("_+")

    fun context(
        e: ExtractedEntities,
        originalName: String,
        today: LocalDate = LocalDate.now(),
        docSubtype: String? = null,
        person: String? = null,
    ): Map<String, String> = buildMap {
        val date = e.dates.firstOrNull() ?: today
        put("date", date.toString())
        put("year", date.year.toString())
        put("month", "%02d".format(date.monthValue))
        put("day", "%02d".format(date.dayOfMonth))
        // {issuer}: bez rozpoznania názvu firmy sa použije IČO vystavovateľa
        e.ico.firstOrNull()?.let { put("ico", it); put("issuer", it) }
        e.variableSymbols.firstOrNull()?.let { put("vs", it); put("variable_symbol", it) }
        e.contractNumbers.firstOrNull()?.let { put("contract", it); put("contract_number", it) }
        e.caseNumbers.firstOrNull()?.let { put("case", it); put("case_number", it) }
        e.iban.firstOrNull()?.let { put("iban", it); put("iban_sk", it) }
        person?.takeIf { it.isNotBlank() }?.let { put("person", it) }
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

    fun folderSegment(s: String): String = sanitizeFolder(s)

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

    /** Pridá priečinok osoby podľa nastavenia (na koniec alebo hore pod hlavný priečinok). */
    fun withPerson(folder: String, person: String?, placement: PersonPlacement): String {
        if (person.isNullOrBlank() || placement == PersonPlacement.OFF) return folder
        val seg = sanitizeFolder(person)
        if (seg.isEmpty()) return folder
        val parts = folder.split('/').filter { it.isNotEmpty() }
        val result = when (placement) {
            PersonPlacement.TOP -> if (parts.size >= 2) listOf(parts.first(), seg) + parts.drop(1) else parts + seg
            else -> parts + seg
        }
        return result.joinToString("/")
    }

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
