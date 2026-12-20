# Triedič dokumentov (Android)

Aplikácia triedi lokálne PDF/fotky dokumentov podľa pravidiel, ktoré číta z GitHubu:
`https://raw.githubusercontent.com/samuelc2510/doc-sorter-rules/rules/sk-official-docs.json` (vetva `rules`, súbor v koreni repozitára)

## Ako získať APK (bez Android Studia)
1. Vytvor na GitHube repozitár (napr. `doc-sorter-app`) a nahraj do jeho koreňa OBSAH tohto priečinka
   (vrátane skrytého `.github/`).
2. Na záložke **Actions** sa spustí workflow **Build APK** (alebo ho spusti ručne cez *Run workflow*).
3. Po dobehnutí otvor beh a stiahni artefakt `triedic-dokumentov-debug-apk` → rozbaľ ZIP → `app-debug.apk`.
4. V telefóne povoľ inštaláciu z neznámych zdrojov a APK nainštaluj.

## Pravidlá na GitHube
Aplikácia číta `sk-official-docs.json` z vetvy `rules` pri každom štarte a na tlačidle „Synchronizovať“ (ETag).
Bez siete použije cache a potom vstavanú kópiu v `app/src/main/assets/`.
- `schema_version` je text (`"1.1"`), podporená je hlavná verzia 1.
- Kľúčové slová a regexy píš malými písmenami a bez diakritiky.
- Vstavaná kópia sa od GitHub verzie líši len doplnenými kľúčovými slovami v pravidle `gov_court_execution`
  (`exekucny prikaz`, `exekutorsky urad`, `exekutor`, `poverenie na vykonanie exekucie`) – dopíš ich aj na GitHub.
- `{issuer}` sa zatiaľ plní IČO vystavovateľa (názov firmy sa z textu nerozpoznáva).

## Poznámky k zostaveniu
- Gradle Wrapper (8.7) je súčasťou projektu: `./gradlew assembleDebug`, testy `./gradlew testDebugUnitTest`.
- CI spúšťa testy naplno; ak padnú, workflow zlyhá a nahrá report (`test-reports`).
- OCR používa balík `com.google.mlkit:text-recognition` (model je zabalený v APK, nesťahuje sa cez Play Services).
  Over na zariadení v lietadlovom režime.

## Použitie
1. *Vybrať priečinok* – napr. `Dokumenty/Doklady` (nie koreň úložiska ani Download – Android ich cez SAF blokuje).
2. Dokumenty vlož do podpriečinka `Inbox`.
3. *Skenovať Inbox* → skontroluj návrhy → *Potvrdiť* / *Upraviť* / *Preskočiť*.
