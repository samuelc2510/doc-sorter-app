package sk.docsorter.domain

import kotlin.math.abs

data class Person(val first: String, val last: String) {
    val display: String get() = "$first $last".trim()
}

/** Kde sa v ceste vytvorí priečinok osoby. */
enum class PersonPlacement {
    /** Bez delenia podľa osôb. */
    OFF,
    /** V každom priečinku na konci: Dokumenty/Financie/Faktury/2024/Ján Novák */
    END,
    /** Hore pod hlavným priečinkom: Dokumenty/Ján Novák/Financie/Faktury/2024 */
    TOP,
}

/** Hľadá v texte dokumentu osobu zo zoznamu (meno + priezvisko blízko seba, v ľubovoľnom poradí a páde). */
object PersonMatcher {
    /** Kmeň slova kvôli skloňovaniu: Nováková/Novákovej -> "novako", Ján/Jána -> "jan". */
    private fun stem(token: String): String {
        val t = TextNormalizer.normalize(token)
        return when {
            t.length >= 7 -> t.dropLast(2)
            t.length >= 5 -> t.dropLast(1)
            else -> t
        }
    }

    private fun starts(text: String, stem: String): List<Int> {
        if (stem.isEmpty()) return emptyList()
        val out = mutableListOf<Int>()
        var i = text.indexOf(stem)
        while (i >= 0) {
            if (i == 0 || !text[i - 1].isLetterOrDigit()) out += i // ľavá hranica slova
            i = text.indexOf(stem, i + 1)
        }
        return out
    }

    /** [text] musí byť normalizovaný (TextNormalizer). Pri viacerých zhodách vyhráva presnejšia a skoršia. */
    fun find(text: String, people: List<Person>, window: Int = 60): Person? {
        var best: Person? = null
        var bestScore = 0
        var bestSpec = 0
        var bestPos = Int.MAX_VALUE
        for (p in people) {
            val fs = stem(p.first)
            val ls = stem(p.last)
            val f = starts(text, fs)
            val l = starts(text, ls)
            if (f.isEmpty() || l.isEmpty()) continue
            var score = 0
            var pos = Int.MAX_VALUE
            for (i in f) for (j in l) {
                if (i != j && abs(i - j) <= window) {
                    score++
                    pos = minOf(pos, minOf(i, j))
                }
            }
            if (score == 0) continue
            val spec = fs.length + ls.length
            val better = score > bestScore ||
                (score == bestScore && (spec > bestSpec || (spec == bestSpec && pos < bestPos)))
            if (better) { best = p; bestScore = score; bestSpec = spec; bestPos = pos }
        }
        return best
    }
}
