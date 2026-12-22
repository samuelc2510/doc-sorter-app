package sk.docsorter.domain

enum class ClassificationStatus { CLASSIFIED, NEEDS_REVIEW }

data class RuleMatch(
    val rule: Rule,
    val matchedKeywords: List<String>,
    val regexHits: Int,
) {
    val totalHits: Int get() = matchedKeywords.size + regexHits
}

data class ClassificationResult(
    val rule: Rule?,
    /** Šablóna cieľového priečinka (placeholdery dopĺňa FilenameRenderer) alebo default_folder. */
    val targetFolderTemplate: String,
    val filenameTemplate: String?,
    val status: ClassificationStatus,
    val reviewReason: String?,
    val matchedKeywords: List<String>,
    val alternatives: List<RuleMatch>,
    val entities: ExtractedEntities,
    val person: Person? = null,
    val linkKeys: List<LinkKey>,
) {
    val category: String? get() = rule?.category
    val subcategory: String? get() = rule?.subcategory
}

internal fun containsPhrase(text: String, phrase: String): Boolean {
    var i = text.indexOf(phrase)
    while (i >= 0) {
        // ľavá hranica slova; pravá je voľná kvôli slovenskému skloňovaniu (zmluve/zmluvy…)
        if (i == 0 || !text[i - 1].isLetterOrDigit()) return true
        i = text.indexOf(phrase, i + 1)
    }
    return false
}

private class CompiledRule(val rule: Rule) {
    private val any = norm(rule.match.anyKeywords)
    private val all = norm(rule.match.allKeywords)
    private val exclude = norm(rule.match.excludeKeywords)
    private val regexes = rule.match.regex.mapNotNull(SafeRegex::compileOrNull)

    private fun norm(list: List<String>) =
        list.map(TextNormalizer::normalize).filter { it.isNotEmpty() }

    fun evaluate(text: String): RuleMatch? {
        if (exclude.any { containsPhrase(text, it) }) return null
        if (!all.all { containsPhrase(text, it) }) return null
        val matched = any.filter { containsPhrase(text, it) }
        val regexHits = regexes.count { SafeRegex.containsMatch(it, text) }
        val hits = matched.size + regexHits + all.size
        if (hits < rule.match.minKeywordHits) return null
        return RuleMatch(rule, all + matched, regexHits)
    }
}

class RuleEngine(
    private val config: RulesConfig,
    private val extractor: EntityExtractor = EntityExtractor.fromConfig(config),
) {
    private val compiled = config.rules.map(::CompiledRule)

    fun classify(rawText: String, people: List<Person> = emptyList()): ClassificationResult {
        val text = TextNormalizer.normalize(rawText)
        val entities = extractor.extract(text)
        val person = PersonMatcher.find(text, people)

        if (text.length < MIN_TEXT_LENGTH) {
            return fallback(entities, "Text je prázdny alebo nečitateľný (skontroluj sken)", person)
        }

        val matches = compiled.mapNotNull { it.evaluate(text) }
            .sortedWith(compareByDescending<RuleMatch> { it.rule.priority }.thenByDescending { it.totalHits })

        val best = matches.firstOrNull()
            ?: return fallback(entities, "Žiadne pravidlo nedosiahlo prah zhody", person)

        val second = matches.getOrNull(1)
        val ambiguous = second != null &&
            second.rule.priority == best.rule.priority &&
            second.totalHits == best.totalHits &&
            second.rule.category != best.rule.category

        val types = best.rule.belongsTo.mapNotNull(LinkKeyType::fromKey)
        return ClassificationResult(
            rule = best.rule,
            targetFolderTemplate = best.rule.targetFolder,
            filenameTemplate = best.rule.filenameTemplate,
            status = if (ambiguous) ClassificationStatus.NEEDS_REVIEW else ClassificationStatus.CLASSIFIED,
            reviewReason = if (ambiguous) "Viaceré pravidlá s rovnakou prioritou a skóre" else null,
            matchedKeywords = best.matchedKeywords,
            alternatives = matches.drop(1).take(3),
            entities = entities,
            linkKeys = entities.linkKeys(types),
            person = person,
        )
    }

    private fun fallback(entities: ExtractedEntities, reason: String, person: Person?) = ClassificationResult(
        rule = null,
        targetFolderTemplate = config.defaultFolder,
        filenameTemplate = null,
        status = ClassificationStatus.NEEDS_REVIEW,
        reviewReason = reason,
        matchedKeywords = emptyList(),
        alternatives = emptyList(),
        entities = entities,
        linkKeys = emptyList(),
        person = person,
    )

    companion object {
        const val MIN_TEXT_LENGTH = 40
    }
}
