package sk.docsorter.domain

import java.math.BigInteger
import java.time.DateTimeException
import java.time.LocalDate

/** Pracuje nad už NORMALIZOVANÝM textom (TextNormalizer.normalize) a voliteľne nad pôvodným OCR textom. */
class EntityExtractor(private val custom: Map<String, Regex> = emptyMap()) {

    fun extract(normalized: String, rawText: String = normalized): ExtractedEntities {
        val n = normalized
        val ibanBuiltin = IBAN.values(n) { it.filter { c -> !c.isWhitespace() }.uppercase() }
            .filter { isValidIban(it) }
        val persons = extractPersonNames(rawText)
        val issuer = extractIssuerName(rawText)
        val subject = extractSubject(rawText, n)

        return ExtractedEntities(
            ico = ICO.values(n) { it.filter(Char::isDigit) }
                .orCustom("ico", n) { it.filter(Char::isDigit) },
            dic = DIC.values(n) { it }.orCustom("dic", n) { it.filter(Char::isDigit) },
            icDph = IC_DPH.values(n) { it.filter { c -> !c.isWhitespace() }.uppercase() }
                .orCustom("ic_dph", n) { it.filter { c -> !c.isWhitespace() }.uppercase() },
            iban = ibanBuiltin
                .orCustom("iban_sk", n) { it.filter { c -> !c.isWhitespace() }.uppercase() }
                .filter { isValidIban(it) },
            dates = DATE.findAll(n).mapNotNull { m ->
                try {
                    LocalDate.of(m.groupValues[3].toInt(), m.groupValues[2].toInt(), m.groupValues[1].toInt())
                } catch (e: DateTimeException) { null }
            }.distinct().toList(),
            variableSymbols = VS.values(n) { it }.orCustom("variable_symbol", n) { it },
            contractNumbers = CONTRACT.values(n) { it.uppercase() }
                .orCustom("contract_number", n) { it.uppercase() },
            caseNumbers = (CASE_LABELLED.values(n) { tidyCase(it) } +
                CASE_EX.values(n) { tidyCase(it) }).distinct()
                .orCustom("case_number", n) { tidyCase(it) },
            vehicleKeys = (PLATE.values(n) { it.filter { c -> !c.isWhitespace() }.uppercase() } +
                VIN.values(n) { it.uppercase() }).distinct(),
            personNames = persons,
            issuerName = issuer,
            subject = subject,
        )
    }

    private fun extractPersonNames(rawText: String): List<String> {
        val found = mutableListOf<String>()
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }

        for (line in lines) {
            PERSON_LABEL.findAll(line).forEach { m ->
                val cand = tidyPersonName(m.groupValues[1])
                if (isLikelyPersonName(cand)) found.add(cand)
            }
        }

        // Fallback: titul + Meno Priezvisko (napr. Ing. Jozef Novák, MUDr. Jana Kováčová)
        for (line in lines.take(40)) {
            PERSON_TITLE.findAll(line).forEach { m ->
                val cand = tidyPersonName(m.groupValues[1])
                if (isLikelyPersonName(cand)) found.add(cand)
            }
        }

        return found.distinct().take(5)
    }

    private fun extractIssuerName(rawText: String): String? {
        val lines = rawText.lines().map { it.trim() }.filter { it.length in 3..90 }
        for (line in lines.take(15)) {
            if (COMPANY_SUFFIX.containsMatchIn(line)) {
                val cleaned = ISSUER_TAIL.replace(line, "")
                    .let { ISSUER_LABEL.replace(it, "") }
                    .trim(' ', ',', '-', ':')
                if (cleaned.length >= 3) return cleaned.take(60)
            }
        }
        val authority = lines.firstOrNull { l ->
            val low = TextNormalizer.normalize(l)
            low.contains("danovy urad") || low.contains("socialna poistovna") ||
                low.contains("zdravotna poistovna") || low.contains("ministerstvo") ||
                low.contains("mestsky urad") || low.contains("obecny urad") || low.contains("polic")
        }
        return authority?.take(60)
    }

    private fun extractSubject(rawText: String, normalized: String): String? {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        for (line in lines.take(35)) {
            val m = SUBJECT_LINE.find(line)
            if (m != null) {
                val v = m.groupValues[1].trim().trimEnd('.', ';')
                if (v.length >= 3) return v.take(80)
            }
        }
        // Heuristika pre bežné dokumenty, keď riadok „Vec:“ chýba
        val hints = listOf(
            "faktura" to "Faktura",
            "vyuctovanie" to "Vyuctovanie",
            "upomienka" to "Upomienka",
            "poistna zmluva" to "Poistna zmluva",
            "zmluva" to "Zmluva",
            "rozhodnutie" to "Rozhodnutie",
            "predvolanie" to "Predvolanie",
            "potvrdenie" to "Potvrdenie",
            "recept" to "Lekarsky predpis",
            "vykaz" to "Vykaz",
            "pokladnicny doklad" to "Pokladnicny doklad",
        )
        for ((needle, label) in hints) {
            if (normalized.contains(needle)) return label
        }
        return null
    }

    private fun tidyPersonName(s: String): String =
        BLANKS.replace(s, " ").trim()

    private fun isLikelyPersonName(s: String): Boolean {
        val parts = s.split(' ')
        if (parts.size < 2) return false
        val low = TextNormalizer.normalize(s)
        val banned = setOf(
            "slovenska republika", "danovy urad", "socialna poistovna", "zdravotna poistovna",
            "variabilny symbol", "cislo zmluvy", "spisova znacka", "datum splatnosti",
            "celkova suma", "dodavatel", "odberatel", "bankovy ucet",
        )
        return low !in banned
    }

    /** Vstavané (prísnejšie) extraktory majú prednosť; regex z JSON pravidiel sa použije, ak nič nenašli. */
    private fun List<String>.orCustom(key: String, text: String, map: (String) -> String): List<String> {
        if (isNotEmpty()) return this
        val rx = custom[key] ?: return emptyList()
        return SafeRegex.findAllValues(rx, text).map(map).filter { v -> v.isNotEmpty() }.distinct()
    }

    private fun Regex.values(text: String, map: (String) -> String): List<String> =
        findAll(text).map { map(it.groupValues[1]) }.filter { it.isNotEmpty() }.distinct().toList()

    private fun tidyCase(s: String) = BLANKS.replace(s.uppercase(), " ").trim()

    companion object {
        private const val CAP = "A-ZÁČĎÉÍĽĹŇÓÔŔŠŤÚÝŽ"
        private const val LOW = "a-záäčďéíľĺňóôŕšťúýž"
        private const val NAME = "[$CAP][$LOW]+"

        /** Štítok sa porovnáva bez ohľadu na veľkosť písmen, samotné meno musí začínať veľkým písmenom. */
        private val PERSON_LABEL = Regex(
            """(?iu:\b(?:meno(?:\s+a\s+priezvisko)?|adres[aá]t|poistenec|pacient|klient|odberate[lľ]|zamestnanec|žiadate[lľ]|podpisuj[uú]ci|podpis)\s*:?\s*)($NAME(?:\s+$NAME){1,2})""",
        )
        private val PERSON_TITLE = Regex(
            """\b(?:Bc\.|Mgr\.|Ing\.|JUDr\.|MUDr\.|MVDr\.|PhDr\.|RNDr\.|PaedDr\.|Prof\.|Doc\.)\s+($NAME\s+$NAME(?:-$NAME)?)""",
        )
        private val COMPANY_SUFFIX = Regex(
            """(?i)\b(s\.\s*r\.\s*o\.?|a\.\s*s\.?|k\.\s*s\.?|v\.\s*o\.\s*s\.?|n\.\s*o\.?)(?=\s|,|$)""",
        )
        private val ISSUER_TAIL = Regex("""(?iu)\b(i[čc]o|di[čc]|i[čc]\s*dph|iban|tel\.?|e-?mail)\b.*$""")
        private val ISSUER_LABEL = Regex("""(?iu)^(?:dod[aá]vate[lľ]|vystavil|pred[aá]vaj[uú]ci)\s*:\s*""")
        private val SUBJECT_LINE = Regex("""(?iu)^(?:vec|predmet|oh[lľ]adom|t[eé]ma|popis)\b(?:\s*:\s*|\s+)(.+)$""")
        private val BLANKS = Regex("""\s+""")

        fun fromConfig(config: RulesConfig): EntityExtractor = EntityExtractor(
            config.globalExtractors.mapNotNull { (k, p) -> SafeRegex.compileOrNull(p)?.let { k to it } }.toMap(),
        )

        private val ICO = Regex("""\bico\s*:?\s*(\d{2}\s?\d{3}\s?\d{3})\b""")
        private val DIC = Regex("""\bdic\s*:?\s*(\d{10})\b""")
        private val IC_DPH = Regex("""\bic\s?dph\s*:?\s*(sk\s?\d{10})\b""")
        private val IBAN = Regex("""\b((?:sk|cz)\d{2}(?:\s?\d{4}){5})\b""")
        private val DATE = Regex("""\b(\d{1,2})\.\s?(\d{1,2})\.\s?(\d{4})\b""")
        private val VS = Regex("""\b(?:variabilny\s+symbol|var\.?\s*symbol|vs)\s*:?\s*(\d{1,10})\b""")
        private val CONTRACT = Regex(
            """(?:cislo\s+zmluvy|zmluv[a-z]{1,3}\s+c\.?)\s*:?\s*([a-z0-9][a-z0-9/\-]{2,24})"""
        )
        private val CASE_LABELLED = Regex(
            """(?:sp\.?\s?zn\.?|spisova\s+znacka)\s*:?\s*([0-9a-z]{1,6}(?:\s[a-z]{1,4})?\s?\d{1,6}/\d{2,4})"""
        )
        private val CASE_EX = Regex("""\b(\d{1,3}\s?ex\s?\d{1,6}/\d{2,4})\b""")
        private val PLATE = Regex("""\b(?:ecv|evc)\s*:?\s*([a-z]{2}\s?\d{3}\s?[a-z]{2})\b""")
        private val VIN = Regex("""\bvin\s*:?\s*([a-hj-npr-z0-9]{17})\b""")

        fun isValidIban(iban: String): Boolean {
            if (iban.length < 15) return false
            val rearranged = iban.substring(4) + iban.substring(0, 4)
            val digits = buildString {
                rearranged.forEach { c ->
                    if (c.isDigit()) append(c) else append(c.uppercaseChar() - 'A' + 10)
                }
            }
            return BigInteger(digits).mod(BigInteger.valueOf(97)) == BigInteger.ONE
        }
    }
}
