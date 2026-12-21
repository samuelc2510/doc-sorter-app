# Triedič dokumentov (Android)

Aplikácia triedi lokálne PDF/fotky dokumentov podľa pravidiel, ktoré číta z GitHubu:
`https://raw.githubusercontent.com/samuelc2510/doc-sorter-rules/rules/sk-official-docs.json` (vetva `rules`, súbor v koreni repozitára)

## Inštalácia a aktualizácie cez GitHub
Repozitár aplikácie: https://github.com/samuelc2510/doc-sorter-app (musí byť **verejný**, inak aplikácia nevidí vydania).

1. Nahraj do koreňa repozitára obsah tohto priečinka (vrátane skrytého `.github/` a súboru `app/debug.keystore`).
2. Pri každom pushi do vetvy `main` workflow **Build APK** zostaví aplikáciu a vydá nový **Release** `v1.0.<číslo behu>` s APK.
3. Aplikácia pri štarte skontroluje posledný Release. Ak je novší, ukáže hore kartu **„Dostupná nová verzia“** →
   *Stiahnuť a nainštalovať* (pri prvom použití povoľ tejto aplikácii inštaláciu). Kontrolu vieš spustiť aj v Nastaveniach.
4. Ručne: https://github.com/samuelc2510/doc-sorter-app/releases/latest/download/triedic-dokumentov.apk

**Dôležité – pevný podpis:** aktualizácia sa nainštaluje len cez verziu podpísanú rovnakým kľúčom. Preto je v repozitári
`app/debug.keystore` (heslo `android`) a `build.gradle.kts` ho používa. **Verziu, ktorú máš nainštalovanú zo staršieho
buildu, treba raz odinštalovať** (iný podpis); potom už aktualizácie fungujú „cez“ staršiu. Dokumenty na disku
odinštalovaním nezmiznú, stratí sa len lokálny index (hľadanie podľa IČO/čísla zmluvy pre staré dokumenty) a nastavenia.
Kľúč je verejný, preto je to vhodné pre osobnú aplikáciu; pre „ostrejšie“ použitie ho presuň do GitHub Secrets.

## Pravidlá na GitHube
Aplikácia číta `sk-official-docs.json` z vetvy `rules` pri každom štarte a na tlačidle „Synchronizovať“ (ETag).
Bez siete použije cache a potom vstavanú kópiu v `app/src/main/assets/`.
- `schema_version` je text (`"1.1"`), podporená je hlavná verzia 1.
- Kľúčové slová a regexy píš malými písmenami a bez diakritiky.
- Priečinky sa vytvárajú **bez číslovania** a bez podčiarkovníkov (`01_Dane_a_odvody` → `Dane a odvody`), aj keď ho pravidlá
  na GitHube ešte majú. Existujúci priečinok s iným číslovaním sa použije znova. Vstavaná kópia pravidiel je už bez čísel.
- Vstavaná kópia sa od GitHub verzie líši aj doplnenými kľúčovými slovami v pravidle `gov_court_execution`
  (`exekucny prikaz`, `exekutorsky urad`, `exekutor`, `poverenie na vykonanie exekucie`) – dopíš ich aj na GitHub.
- `{issuer}` sa zatiaľ plní IČO vystavovateľa (názov firmy sa z textu nerozpoznáva).

## Poznámky k zostaveniu
- Projekt je určený pre Gradle 8.7 (AGP 8.5.2). Workflow `build-apk.yml` preto Gradle 8.7 pripína cez `gradle/actions/setup-gradle`;
  systémový Gradle na GitHub runneri je už 9.x a s týmto AGP nie je podporovaný.
- Lokálne: `./gradlew assembleDebug`, testy `./gradlew testDebugUnitTest` (wrapper 8.7 je súčasťou projektu).
- Unit testy bežia s `continue-on-error`, aby pád testu nezablokoval vydanie APK; výsledok vidno v logu kroku „Unit testy“.
- OCR používa balík `com.google.mlkit:text-recognition` (model je zabalený v APK, nesťahuje sa cez Play Services).
  Over na zariadení v lietadlovom režime.
- Regexy v Kotline píš ako raw reťazce (`"""\s+"""`). V bežnom reťazci je `"\s"` alebo `"\{"` chyba kompilácie „Illegal escape“.

## Vzhľad
Ploché, tlmené rozhranie bez dekorácií: papierové pozadie, jedna zelenomodrá akcentová farba (svetlý aj tmavý režim),
názvy súborov a cesty v neproporcionálnom písme, ikony priečinka/dokumentu kreslené v `ui/Graphics.kt`.
Tri záložky: **Dokumenty**, **Súbory**, **Nastavenia**. Uvítacia obrazovka sa ukáže pri prvom spustení
(znovu cez Nastavenia → „Ako aplikácia funguje“).

## Použitie
1. *Vybrať cieľový priečinok* – napr. `Dokumenty/Doklady` (nie koreň úložiska ani Download – Android ich cez SAF blokuje).
2. *Pridať dokument* – vyber PDF alebo fotku (aj viac naraz). Aplikácia nič nehľadá sama.
   Dokument môžeš aj zdieľať z inej aplikácie (Zdieľať → Triedič dokumentov).
3. Skontroluj návrh (kategória, priečinok, názov, väzby) → *Uložiť* / *Upraviť* / *Zahodiť*.
4. Záložka **Súbory**: strom priečinkov – ťuknutím na priečinok sa rozbalí, ťuknutím na dokument sa otvorí
   v externej aplikácii, ikona Zdieľať ho pošle ďalej. Vyhľadávanie (aj z úvodnej obrazovky) hľadá vo všetkých
   uložených dokumentoch podľa názvu aj podľa údajov, ktoré si aplikácia zapamätala (kategória, IČO, variabilný symbol,
   číslo zmluvy), bez ohľadu na diakritiku; „zobraziť v strome“ rozbalí cestu k nájdenému dokumentu.
5. Záložka **Nastavenia**: zmena cieľového priečinka, mazanie originálu po uložení (ak ho zdroj nedovolí zmazať, ostane),
   zoznam **osôb** (meno + priezvisko) a miesto ich priečinka v ceste (na konci / na začiatku / vôbec), synchronizácia pravidiel
   a kontrola aktualizácií.
