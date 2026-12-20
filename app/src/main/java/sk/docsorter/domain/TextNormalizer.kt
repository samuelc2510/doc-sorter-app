package sk.docsorter.domain

import java.text.Normalizer
import java.util.Locale

object TextNormalizer {
    private val marks = Regex("\\p{Mn}+")
    private val whitespace = Regex("\\s+")

    /** lowercase + odstránenie diakritiky + zjednotenie medzier. */
    fun normalize(input: String): String {
        val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
        return marks.replace(decomposed, "")
            .lowercase(Locale.ROOT)
            .let { whitespace.replace(it, " ") }
            .trim()
    }
}
