package sk.docsorter.domain

import java.time.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// ---------- JSON katalóg pravidiel (GitHub) ----------

@Serializable
data class RulesConfig(
    /** Text typu "1.1"; podporuje sa hlavná verzia 1. */
    @SerialName("schema_version") val schemaVersion: String,
    @SerialName("version") val rulesVersion: String = "0",
    @SerialName("default_folder") val defaultFolder: String = "00_Nezaradene",
    /** Voliteľné regexy (ico, dic, ic_dph, iban_sk, variable_symbol, contract_number, case_number). */
    @SerialName("global_extractors") val globalExtractors: Map<String, String> = emptyMap(),
    val rules: List<Rule>,
)

@Serializable
data class Rule(
    val id: String,
    val category: String,
    val subcategory: String? = null,
    val priority: Int = 0,
    @SerialName("target_folder") val targetFolder: String,
    @SerialName("filename_template") val filenameTemplate: String = "{date}_{original}",
    val match: MatchSpec,
    /** Väzby: kanonické kľúče (ico, iban, …) aj aliasy z pravidiel (dodavatel, obchodny_pripad, …). */
    @SerialName("belongs_to") val belongsTo: List<String> = emptyList(),
)

/** Všetky texty a regexy sa porovnávajú voči NORMALIZOVANÉMU textu (lowercase, bez diakritiky). */
@Serializable
data class MatchSpec(
    @SerialName("any_keywords") val anyKeywords: List<String> = emptyList(),
    @SerialName("all_keywords") val allKeywords: List<String> = emptyList(),
    @SerialName("exclude_keywords") val excludeKeywords: List<String> = emptyList(),
    @SerialName("min_keyword_hits") val minKeywordHits: Int = 1,
    val regex: List<String> = emptyList(),
)

// ---------- Extrahované entity ----------

data class ExtractedEntities(
    val ico: List<String> = emptyList(),
    val dic: List<String> = emptyList(),
    val icDph: List<String> = emptyList(),
    val iban: List<String> = emptyList(),
    val dates: List<LocalDate> = emptyList(),
    val variableSymbols: List<String> = emptyList(),
    val contractNumbers: List<String> = emptyList(),
    val caseNumbers: List<String> = emptyList(),
    /** EČV alebo VIN (veľkými písmenami, bez medzier). */
    val vehicleKeys: List<String> = emptyList(),
    /** Rozpoznané mená osôb (napr. adresát, poistenec, pacient, podpisujúci). */
    val personNames: List<String> = emptyList(),
    /** Názov vystavovateľa / firmy / úradu / predajcu (ak sa podarí rozpoznať z textu). */
    val issuerName: String? = null,
    /** Stručný predmet / „ohľadom čoho je to“ (napr. Vec:, Predmet:, Faktúra za..., poistná zmluva). */
    val subject: String? = null,
)

// ---------- Väzby ----------

enum class LinkKeyType(val key: String) {
    ICO("ico"),
    IBAN("iban"),
    VARIABLE_SYMBOL("variable_symbol"),
    CONTRACT_NUMBER("contract_number"),
    CASE_NUMBER("case_number"),
    VEHICLE("vehicle"),
    PERSON("person");

    companion object {
        // Názvy väzieb z JSON pravidiel -> typ kľúča, ktorý vieme extrahovať z textu.
        // Neznáme názvy (uctovne_obdobie, …) sa ignorujú.
        private val aliases: Map<String, LinkKeyType> = listOf(
            "dodavatel", "zamestnavatel", "poistovna", "protistrana", "predajca", "dodavatel_energii",
            "urad", "danovy_urad", "sud_exekutor", "lekar_zariadenie", "skola", "zdravotna_poistovna",
        ).associateWith { ICO } + mapOf(
            "bankovy_ucet" to IBAN,
            "obchodny_pripad" to VARIABLE_SYMBOL,
            "cislo_zmluvy" to CONTRACT_NUMBER,
            "spisova_znacka" to CASE_NUMBER,
            "vozidlo_ecv" to VEHICLE,
            "vin" to VEHICLE,
            "osoba" to PERSON,
            "meno" to PERSON,
            "adresat" to PERSON,
            "poistenec" to PERSON,
            "pacient" to PERSON,
        )

        fun fromKey(key: String): LinkKeyType? {
            for (entry in entries) {
                if (entry.key == key) return entry
            }
            return aliases[key]
        }
    }
}

data class LinkKey(val type: LinkKeyType, val value: String)

/** Riadok pre Room tabuľku `document_links` (anotácie @Entity doplň v data vrstve). */
data class DocumentLink(
    val id: Long = 0,
    val documentId: Long,
    val keyType: LinkKeyType,
    val keyValue: String,
    val relation: String? = null, // napr. "amendment_of", "warranty_for"
)

fun ExtractedEntities.linkKeys(types: Collection<LinkKeyType>): List<LinkKey> =
    types.flatMap { type ->
        val values = when (type) {
            LinkKeyType.ICO -> ico
            LinkKeyType.IBAN -> iban
            LinkKeyType.VARIABLE_SYMBOL -> variableSymbols
            LinkKeyType.CONTRACT_NUMBER -> contractNumbers
            LinkKeyType.CASE_NUMBER -> caseNumbers
            LinkKeyType.VEHICLE -> vehicleKeys
            LinkKeyType.PERSON -> personNames
        }
        values.map { LinkKey(type, it) }
    }.distinct()
