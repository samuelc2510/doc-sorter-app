package sk.docsorter.domain

class RegexTimeoutException : RuntimeException("Regex exceeded time budget")

/** CharSequence, ktorá prerušuje backtracking po vypršaní limitu (poistka proti ReDoS). */
private class DeadlineCharSequence(
    private val inner: CharSequence,
    private val deadlineNanos: Long,
) : CharSequence {
    private var counter = 0
    override val length: Int get() = inner.length
    override fun get(index: Int): Char {
        if ((++counter and 0x3FF) == 0 && System.nanoTime() > deadlineNanos) throw RegexTimeoutException()
        return inner[index]
    }
    override fun subSequence(startIndex: Int, endIndex: Int): CharSequence =
        DeadlineCharSequence(inner.subSequence(startIndex, endIndex), deadlineNanos)
    override fun toString(): String = inner.toString()
}

object SafeRegex {
    const val MAX_PATTERN_LENGTH = 200

    // zachytí napr. (a+)+, (.*)*, (x+){2,}
    private val nestedQuantifier =
        Regex("""\((?:[^()\\]|\\.)*[+*](?:[^()\\]|\\.)*\)\s*(?:[+*]|\{\d*,\d*\})""")

    /** Vráti text chyby alebo null, ak je vzor v poriadku. Heuristika; runtime timeout je druhá vrstva. */
    fun validate(pattern: String): String? {
        if (pattern.isBlank()) return "prázdny regex"
        if (pattern.length > MAX_PATTERN_LENGTH) return "regex je príliš dlhý"
        if (nestedQuantifier.containsMatchIn(pattern)) return "vnorené kvantifikátory (riziko ReDoS)"
        return try {
            Regex(pattern, RegexOption.IGNORE_CASE); null
        } catch (e: Exception) {
            "neplatný regex: ${e.message?.lineSequence()?.firstOrNull()}"
        }
    }

    fun compileOrNull(pattern: String): Regex? =
        if (validate(pattern) == null) Regex(pattern, RegexOption.IGNORE_CASE) else null

    /** Timeout = žiadna zhoda (dokument tým nie je zaradený podľa tohto regexu). */
    fun containsMatch(regex: Regex, text: String, timeoutMs: Long = 50): Boolean = try {
        regex.containsMatchIn(DeadlineCharSequence(text, System.nanoTime() + timeoutMs * 1_000_000))
    } catch (e: RegexTimeoutException) {
        false
    }

    /** Hodnoty zhôd (skupina 1, ak existuje, inak celá zhoda); pri timeoute prázdny zoznam. */
    fun findAllValues(regex: Regex, text: String, timeoutMs: Long = 100): List<String> = try {
        regex.findAll(DeadlineCharSequence(text, System.nanoTime() + timeoutMs * 1_000_000))
            .map { m -> m.groupValues.getOrNull(1)?.takeIf { it.isNotEmpty() } ?: m.value }
            .toList()
    } catch (e: RegexTimeoutException) {
        emptyList()
    }
}
