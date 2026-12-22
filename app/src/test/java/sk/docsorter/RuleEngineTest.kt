package sk.docsorter

import java.io.File
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import sk.docsorter.data.RulesValidationException
import sk.docsorter.data.RulesValidator
import sk.docsorter.domain.ClassificationStatus
import sk.docsorter.domain.EntityExtractor
import sk.docsorter.domain.FilenameRenderer
import sk.docsorter.domain.FolderNames
import sk.docsorter.domain.LinkKey
import sk.docsorter.domain.LinkKeyType
import sk.docsorter.domain.Person
import sk.docsorter.domain.PersonMatcher
import sk.docsorter.domain.PersonPlacement
import sk.docsorter.domain.RuleEngine
import sk.docsorter.domain.SafeRegex
import sk.docsorter.domain.TextNormalizer
import sk.docsorter.domain.isNewerVersion

class RuleEngineTest {
    // Testuje sa priamo produkčný JSON (kópia súboru z GitHubu), takže test overuje aj jeho validitu.
    private val rulesFile = File("src/main/assets/sk-official-docs.json")
    private val config = RulesValidator.parse(rulesFile.readText())
    private val engine = RuleEngine(config)

    private val taxInvoice = """
        Daňová faktúra č. 2024015
        Dodávateľ: ACME s.r.o.  IČO: 12 345 678  DIČ: 2020123456  IČ DPH: SK2020123456
        Dátum dodania: 05.03.2024  Dátum splatnosti: 19.03.2024
        Variabilný symbol: 2024015
        IBAN: SK31 1200 0000 1987 4263 7541
        Celkom na úhradu: 120,00 EUR
    """.trimIndent()

    private val proforma = """
        Proforma faktúra č. PF2024001
        Dodávateľ: ACME s.r.o.  IČO: 12 345 678
        Variabilný symbol: 2024001  Dátum splatnosti: 19.03.2024
        Toto nie je daňový doklad. Po úhrade vystavíme faktúru.
    """.trimIndent()

    private val executionOrder = """
        Exekútorský úrad Bratislava, JUDr. Ján Novák, súdny exekútor
        EXEKUČNÝ PRÍKAZ
        Sp. zn.: 123 EX 456/2023
        Oprávnený: Banka a.s.   Povinný: Ján Príklad
        Povinný je povinný uhradiť pohľadávku v plnej výške do 15 dní.
    """.trimIndent()

    private val amendment = """
        Dodatok č. 1 k Zmluve č. 2023/045 o poskytovaní služieb
        Zmluvné strany sa dohodli na zmene čl. IV tak, že cena sa upravuje.
        IČO: 12 345 678
    """.trimIndent()

    @Test fun `danova faktura sa zaradi do faktur`() {
        val r = engine.classify(taxInvoice)
        assertEquals("fin_invoice_tax", r.rule?.id)
        assertEquals(ClassificationStatus.CLASSIFIED, r.status)
        assertEquals(listOf("12345678"), r.entities.ico)
        assertEquals(listOf("SK2020123456"), r.entities.icDph)
        assertEquals(listOf("SK3112000000198742637541"), r.entities.iban)
        assertEquals(listOf("2024015"), r.entities.variableSymbols)
        assertTrue(LinkKey(LinkKeyType.ICO, "12345678") in r.linkKeys)          // belongs_to: dodavatel
        assertTrue(LinkKey(LinkKeyType.VARIABLE_SYMBOL, "2024015") in r.linkKeys) // obchodny_pripad
    }

    @Test fun `proforma nie je danova faktura`() {
        val r = engine.classify(proforma)
        assertEquals("fin_invoice_proforma", r.rule?.id)
        assertTrue(r.alternatives.none { it.rule.id == "fin_invoice_tax" })
    }

    @Test fun `exekucny prikaz ide medzi sudy a exekucie a extrahuje spisovu znacku`() {
        val r = engine.classify(executionOrder)
        assertEquals("gov_court_execution", r.rule?.id)
        assertEquals(listOf("123 EX 456/2023"), r.entities.caseNumbers)
        assertTrue(LinkKey(LinkKeyType.CASE_NUMBER, "123 EX 456/2023") in r.linkKeys)
    }

    @Test fun `dodatok k zmluve sa viaze na cislo zmluvy`() {
        val r = engine.classify(amendment)
        assertEquals("contracts_general", r.rule?.id)
        assertEquals(listOf("2023/045"), r.entities.contractNumbers)
        assertTrue(LinkKey(LinkKeyType.CONTRACT_NUMBER, "2023/045") in r.linkKeys)
    }

    @Test fun `prazdny alebo nekvalitny sken ide na kontrolu`() {
        val r = engine.classify("  . / ~  ")
        assertNull(r.rule)
        assertEquals(config.defaultFolder, r.targetFolderTemplate)
        assertEquals(ClassificationStatus.NEEDS_REVIEW, r.status)
    }

    @Test fun `nezhodny dokument padne do default_folder s ruchnym potvrdenim`() {
        val r = engine.classify("Pozvánka na rodičovské združenie, ktoré sa uskutoční v utorok o piatej hodine popoludní.")
        assertNull(r.rule)
        assertEquals(config.defaultFolder, r.targetFolderTemplate)
        assertEquals(ClassificationStatus.NEEDS_REVIEW, r.status)
    }

    @Test fun `normalizacia odstrani diakritiku`() {
        assertEquals("danova faktura c. 1", TextNormalizer.normalize("  DAŇOVÁ   Faktúra Č. 1 "))
        assertEquals("zlty konik ocu", TextNormalizer.normalize("Žltý koník ôčú"))
    }

    @Test fun `neplatny iban sa zahodi`() {
        assertTrue(!EntityExtractor.isValidIban("SK3112000000198742637542"))
        assertTrue(EntityExtractor.isValidIban("SK3112000000198742637541"))
    }

    @Test fun `redos regex je odmietnuty`() {
        assertNotNull(SafeRegex.validate("(a+)+$"))
        assertNotNull(SafeRegex.validate("(.*)*x"))
        assertNull(SafeRegex.validate("\\d{8}"))
    }

    @Test fun `validator odmietne nebezpecnu cestu a neznamu schemu`() {
        val raw = rulesFile.readText()
        assertThrows { RulesValidator.parse(raw.replace("\"schema_version\": \"1.1\"", "\"schema_version\": \"9.0\"")) }
        assertThrows { RulesValidator.parse(raw.replace("Dokumenty/Zmluvy ostatne/{year}", "../../etc")) }
        assertThrows { RulesValidator.parse(raw.replace("\"iban_sk\": \"", "\"iban_sk\": \"(a+)+")) }
    }

    @Test fun `nazov suboru a priecinok sa vygeneruju zo sablon pravidla`() {
        val r = engine.classify(amendment)
        val ctx = FilenameRenderer.context(r.entities, "scan.pdf", LocalDate.of(2024, 3, 5))
        assertEquals("Dokumenty/Zmluvy ostatne/2024", FilenameRenderer.renderFolder(r.targetFolderTemplate, ctx))
        val name = FilenameRenderer.renderFileName(r.filenameTemplate!!, ctx, "pdf")
        assertEquals("2024-03-05_Zmluva_12345678_2023-045.pdf", name)
        val taken = setOf(name, name.removeSuffix(".pdf") + "_1.pdf")
        assertEquals(name.removeSuffix(".pdf") + "_2.pdf", FilenameRenderer.resolveCollision(name) { it in taken })
    }

    @Test fun `priecinky nemaju cislovanie ani podciarkovniky`() {
        val ctx = mapOf("year" to "2024", "doc_subtype" to "danove_priznanie")
        // aj keď pravidlá na GitHube ešte číslovanie majú
        assertEquals("Dokumenty/Financie/Faktury/2024", FilenameRenderer.renderFolder("Dokumenty/01_Financie/Faktury/{year}", ctx))
        assertEquals("Dokumenty/Dane a odvody/Danovy urad", FilenameRenderer.renderFolder("Dokumenty/02_Dane_a_odvody/Danovy_urad", ctx))
        assertEquals("Dokumenty/Nezaradene", FilenameRenderer.renderFolder("Dokumenty/00_Nezaradene", ctx))
        assertEquals("Dane/danove priznanie", FilenameRenderer.renderFolder("Dane/{doc_subtype}", ctx))
        assertEquals("2024", FilenameRenderer.renderFolder("{year}", ctx)) // rok sa nesmie orezať
    }

    @Test fun `nazov priecinka na zobrazenie a porovnanie`() {
        assertEquals("Zmluvy ostatne", FolderNames.clean("11_Zmluvy_ostatne"))
        assertEquals("Zaruky a reklamacie", FolderNames.clean("12 Zaruky a reklamacie"))
        assertEquals("2024", FolderNames.clean("2024"))
        assertEquals(FolderNames.key("11_Zmluvy_ostatne"), FolderNames.key("zmluvy ostatné"))
    }

    @Test fun `vydania sa porovnavaju ciselne`() {
        assertTrue(isNewerVersion("1.0.12", "1.0.9"))
        assertTrue(isNewerVersion("v1.1.0", "1.0.99"))
        assertTrue(!isNewerVersion("1.0.5", "1.0.5"))
        assertTrue(!isNewerVersion("1.0.4", "1.0.5"))
        assertTrue(isNewerVersion("1.0.1", "1.0.0"))
    }

    private val household = listOf(Person("Ján", "Novák"), Person("Jana", "Nováková"))

    private fun personIn(text: String) = PersonMatcher.find(TextNormalizer.normalize(text), household)?.display

    @Test fun `osoba sa najde aj v skloňovaných tvaroch`() {
        assertEquals("Jana Nováková", personIn("Odberateľ: Jana Nováková, Bratislava"))
        assertEquals("Ján Novák", personIn("Zmluva s Janom Novákom"))
        assertEquals("Ján Novák", personIn("Pre Jána Nováka"))
        assertEquals("Ján Novák", personIn("Novák Ján, nar. 1980"))
        assertNull(personIn("Peter Horváth"))
        assertNull(personIn("Ján " + "x".repeat(80) + " Novák")) // meno a priezvisko sú príliš ďaleko
    }

    @Test fun `faktura sa priradi osobe a priecinok ju obsahuje`() {
        val r = engine.classify(taxInvoice + "\nOdberateľ: Ján Novák", household)
        assertEquals("Ján Novák", r.person?.display)
        val ctx = FilenameRenderer.context(r.entities, "scan.pdf", LocalDate.of(2024, 3, 5), person = r.person?.display)
        val base = FilenameRenderer.renderFolder(r.targetFolderTemplate, ctx)
        assertEquals(base + "/Ján Novák", FilenameRenderer.withPerson(base, "Ján Novák", PersonPlacement.END))
        val top = FilenameRenderer.withPerson(base, "Ján Novák", PersonPlacement.TOP)
        assertEquals("Dokumenty/Ján Novák/" + base.substringAfter("Dokumenty/"), top)
        assertEquals(base, FilenameRenderer.withPerson(base, "Ján Novák", PersonPlacement.OFF))
        assertEquals(base, FilenameRenderer.withPerson(base, null, PersonPlacement.END))
    }

    @Test fun `cesta neopakuje nazov rodica - ziadny Inbox v Inboxe`() {
        assertEquals(listOf("Financie"), FolderNames.relativeSegments("Dokumenty", listOf("Dokumenty", "Financie")))
        assertEquals(listOf("Faktury"), FolderNames.relativeSegments("Inbox", listOf("Inbox", "Inbox", "Faktury")))
        assertEquals(listOf("Faktury"), FolderNames.relativeSegments("Dokumenty", listOf("01_Dokumenty", "Faktury", "faktury")))
        assertEquals(listOf("Dokumenty", "Financie"), FolderNames.relativeSegments("Archív", listOf("Dokumenty", "Financie")))
    }

    private fun assertThrows(block: () -> Unit) {
        val failed = try { block(); false } catch (e: RulesValidationException) { true }
        assertTrue(failed, "Očakávala sa RulesValidationException")
    }
}
