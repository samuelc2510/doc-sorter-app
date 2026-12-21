package sk.docsorter.domain

/** Názvy priečinkov bez číslovania ("11_Zmluvy_ostatne" -> "Zmluvy ostatne"). */
object FolderNames {
    private val numbering = Regex("^\\d{1,3}[_\\-. ]+(?=\\S)")
    private val spaces = Regex("\\s+")

    fun stripNumbering(name: String): String = name.replaceFirst(numbering, "")

    fun prettify(name: String): String = spaces.replace(name.replace('_', ' '), " ").trim()

    fun clean(name: String): String = prettify(stripNumbering(name))

    /**
     * Odstráni segmenty, ktoré opakujú názov rodiča (aj bez čísla/diakritiky): koreň "Dokumenty" + cesta
     * "Dokumenty/Financie" -> ["Financie"]; "Faktury/Faktury" -> ["Faktury"]. Zabraňuje vnoreným duplicitám.
     */
    fun relativeSegments(rootName: String, segments: List<String>): List<String> {
        val out = mutableListOf<String>()
        var parent = rootName
        for (seg in segments) {
            if (seg.isBlank()) continue
            if (key(seg) == key(parent)) continue
            out += seg
            parent = seg
        }
        return out
    }

    /** Kľúč na porovnanie existujúceho priečinka s novým (bez čísla, diakritiky a veľkosti písmen). */
    fun key(name: String): String = TextNormalizer.normalize(clean(name))
}
