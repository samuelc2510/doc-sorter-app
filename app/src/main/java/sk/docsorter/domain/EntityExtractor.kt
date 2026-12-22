package sk.docsorter.domain

import java.math.BigInteger
import java.time.DateTimeException
import java.time.LocalDate

/** Pracuje nad už NORMALIZOVANÝM textom (TextNormalizer.normalize). */
class EntityExtractor(private val custom: Map<String, Regex> = emptyMap()) {

    fun extract(normalized: String): ExtractedEntities {
        val n = normalized
        val ibanBuiltin = IBAN.values(n) { it.filter { c -> !c.isWhitespace() }.uppercase() }
            .filter { isValidIban(it) }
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
        )
    }

    /** Vstavané (prísnejšie) extraktory majú prednosť; regex z JSON pravidiel sa použije, ak nič nenašli. */
    private fun List<String>.orCustom(key: String, text: String, map: (String) -> String): List<String> {
        if (isNotEmpty()) return this
        val rx = custom[key] ?: return emptyList()
        return SafeRegex.findAllValues(rx, text).map(map).filter { v -> v.isNotEmpty() }.distinct()
    }

    private fun Regex.values(text: String, map: (String) -> String): List<String> =
        findAll(text).map { map(it.groupValues[1]) }.filter { it.isNotEmpty() }.distinct().toList()

    private fun tidyCase(s: String) = s.uppercase().replace(Regex("\\s+"), " ").trim()

    companion object {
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
