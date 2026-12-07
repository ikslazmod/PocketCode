# Quick Wins — CHALLENGE (devil's advocate review)

Data: 2026-11-27
Autor: challenger
Źródła: `quickwins-ideas.md`, `quickwins-report.md`, `SPEC.md` (stary PocketAgent — zastąpiony),
`_docs/SPEC-Kai-Opencode-MiMo-2.6.md` (PocketCode — ground truth)

## Uwagi ogólne (zanim przejdę do idei)

1. **v1.0 jest już przeładowane.** Sam rdzeń to rootfs/PRot + edytor + PTY + GitHub OAuth +
   OpenCode + packi — to miesiące pracy solo. Dorzucenie 5×S + 2×M „quick winów" na dokładkę
   to klasyczna droga do tego, że v1.0 nigdy nie wyjdzie. Quick winy mają sens tylko wtedy,
   gdy **odejmują** pracę gdzie indziej, a nie gdy się sumują.
2. **„Pierwsze 60 sekund bez sieci" to mit w tym projekcie.** Zanim cokolwiek zadziała,
   użytkownik musi pobrać rootfs (~180 MB, FR-1.2) i rozpakować go (FR-1.3). Terminal PTY
   i git działają w rootfs — nie ma „60 sekund offline" przed bootstraem. Każda idea
   zakładająca natychmiastowy efekt od pierwszego uruchomienia musi to uwzględnić.
3. **SPEC.md (PocketAgent) nie jest ground truthem.** PocketCode to GPL-3.0, minSdk 28,
   tylko arm64, git przez rootfs — nie JGit/MIT/minSdk 26. Cytowanie Markwon „z SPEC
   PocketAgent" jest OK, ale nie należy mieszać wymagań z obu dokumentów.

---

## 1. Demo Workspace „Pierwsze 60 sekund"

**VERDICT: viable-if-scoped**

- **Feasibility:** S, ale treść jest inna niż „bez sieci w 60 s". Demo musi być oferowane
  **po zakończeniu bootstrapu** (rootfs jest wymagany dla PTY i git). Sam asset (5 plików)
  + ekran + lokalny `git init` to naprawdę mało pracy.
- **Value:** wysoka — pusty ekran startowy to największa strata konwersji na F-Droid.
- **Risks:** (a) fabularny konflikt z rzeczywistością: „60 sekund" nie zadziała przed
  pobraniem rootfs — jeśli marketing tak to opisze, user będzie rozczarowany;
  (b) demo jako „śmieciowy projekt" — mitigacja przez wyraźny ekran startowy z „Pomiń”
  jest OK, ale pamiętaj, że workspace demo zajmuje miejsce w Room i w backupach.
- **Alternatives:** zamiast osobnego workspace'u — pierwszy ekran kreatora pokazuje
  „Zobacz jak działa” jako tymczasowy podgląd bez trwałego projektu. Tańsze, zero śmieci.

## 2. Publiczne przeglądanie GitHub bez logowania + deep linki

**VERDICT: viable-if-scoped (podzielić na dwie części — połowa jest ryzykowna)**

- **Feasibility:** tu scope „M" jest niedoszacowane. Osobne UI przeglądania repo +
  cache w Room + obsługa rate limitów to więcej niż M.
- **Value:** clone publicznego repo bez tokena — bardzo wysoka (git protocol nie dotyka
  API rate limitów). Deep linki — realny viral loop.
- **Risks:** (a) **FR-5.6 nie oznacza przeglądania bez logowania** — to Must dla
  zalogowanego użytkownika bez lokalnego clone'a. Przeglądanie Contents API bez tokena
  (60 req/h per IP) na mobile NAT (wielu userów za jednym IP) wyczerpie limit błyskawicznie;
  cache w Room to dodatkowa baza i migracje. (b) Intent-filter na `github.com` to
  land-grab kłócący się z przeglądarką — userzy tego nienawidzą, a agresywny
  „open with” zaszkodzi reputacji na F-Droid. (c) App Links verification na sideload
  flavorze z targetSdk 28 bywa kapryśna.
- **Alternatives:** rozdzielić: (1) **clone publiczny bez tokena + deep link jako opcja
  w share sheet** (nie domyślna apka) — tanie i odporne; (2) przeglądanie API bez
  logowania — zrobić jako best-effort z cache i komunikatem „zaloguj się”, albo w v1.0
  w ogóle odpuścić na rzecz zalogowanego FR-5.6.

## 3. Podgląd Markdown / README

**VERDICT: viable**

- **Feasibility:** S. Markwon działa.
- **Value:** wysoka — README to pierwsza rzecz oceniana po clone; dobry materiał na
  screenshoty.
- **Risks:** **XSS w WebView z niezaufanych repo to realne zagrożenie**, zwłaszcza w aplikacji
  privacy-first. Markwon domyślnie nie sanityzuje surowego HTML.
- **Alternatives:** renderować markdown **natywnie do Compose** (Markwon → TextView przez
  AndroidView, lub biblioteka Compose-native) zamiast WebView — zabija całą klasę XSS,
  mniejszy APK, działa offline. WebView tylko jako fallback dla HTML. Ograniczyć rozmiar
  renderowanego pliku.

## 4. Pakiet gotowości na F-Droid

**VERDICT: viable (i obowiązkowy, ale nie „ficzer”)**

- **Feasibility:** S, ale to praca release-engineering równoległa do kodu, nie feature.
- **Value:** krytyczna — to bramka dystrybucji, nie wartość sama w sobie.
- **Risks:** (a) **reproducible build z Gradle na F-Droid to najczęstsza przyczyna odrzucenia** —
  zależności muszą być pre-fetchowane, build nie może ciągnąć sieci poza to; rootfs/packi
  pobierane w runtime nie przeszkadzają, ale build-time już tak. (b) F-Droid review trwa
  tygodnie–miesiące — nie czekaj z PR do fdroiddata. (c) „podpis kluczem z repo” — F-Droid
  i tak podpisuje własnym kluczem; reprodukowalność oznacza ten sam APK z tego samego źródła.
  (d) Screenshoty starzeją się przy każdej zmianie UI.
- **Alternatives:** żadnej — rób wcześnie, równolegle, i traktuj jako checklistę,
  nie jako user-facing feature.

## 5. „Otwórz w PocketCode” — share-in / open-with

**VERDICT: viable**

- **Feasibility:** S — intent-filters + SAF + ekran importu. Najtańsza idea z listy.
- **Value:** wysoka i codzienna; działa offline, idealnie pod story F-Droid.
- **Risks:** szerokie `text/*` w intent-filterze to proszenie się o irytację — zgoda na
  rejestrację tylko rozszerzeń kodu. Duże pliki przez SAF — limit zgodny z FR-3.2.
- **Alternatives:** brak lepszej — to klasyczny, tani quick win. Jedyna uwaga: ACTION_SEND
  „tekst → nowy plik w schowku” może poczekać na v1.1, jeśli lista v1.0 rośnie.

## 6. Wyszukiwanie w całym projekcie (promocja FR-3.5)

**VERDICT: viable-if-scoped**

- **Feasibility:** mniejsza niż „M”, bo **FR-2.2 (Must) już wymaga wyszukiwania po nazwie
  i treści w przeglądarce plików**. FR-3.5 to głównie UI listy trafień + skok do linii —
  realny scope to S+, nie M.
- **Value:** devowie oczekują „find in project” — tak, ale patrz wyżej: połowa wartości
  jest już w v1.0 przez FR-2.2.
- **Risks:** **rg przez PTY wymaga działającego rootfs** — wyszukiwanie przestaje działać
  offline/przed bootstraem, a to jedyny moment, gdy F-Droid user może być bez sieci.
  Lepiej: czysty Kotlin (streaming scan plików tekstowych < 1 MB, debounce, limit trafień).
- **Alternatives:** czysta-Kotlin search in-app zamiast PTY — szybsza, offline, bez
  zależności od rootfs. Indeksowanie zostawić na v1.1+.

## 7. Pasek klawiszy terminalowych + „Co nowego”

**VERDICT: viable — ale quick-keys to Must w przebraniu, nie quick win**

- **Feasibility:** S.
- **Value:** (a) **bez Esc/Tab/Ctrl/strzałek PTY jest nieużywalny na telefonie** — FR-4.4
  powinno być przeklasyfikowane na Must; to nie jest „polish”, to warunek, żeby jeden
  z trzech filarów v1.0 w ogóle zadziałał. (b) Changelog w apce — miły, tani, buduje zaufanie.
- **Risks:** (a) pasek klawiszy zjada ekran — zwijany/ustawienie „zawsze widoczny”;
  (b) changelog wymaga dyscypliny release'owej — prosty CHANGELOG.md parsowany do apki.
- **Alternatives:** rozdzielić: quick-keys = część v1.0 (Must), ekran „co nowego” = osobny
  tani ficzer, można odpuścić bez bólu jeśli lista v1.0 puchnie.

---

## Podsumowanie werdiktów

| # | Idea | Verdict |
|---|------|---------|
| 1 | Demo Workspace | viable-if-scoped (po bootstrappie, nie „60 s offline”) |
| 2 | Public GitHub + deep linki | viable-if-scoped (split: clone+link tak, API-bez-tokena best-effort) |
| 3 | Podgląd Markdown | viable (Compose-native zamiast WebView) |
| 4 | F-Droid Ready Pack | viable (obowiązkowy, równoległy, nie feature) |
| 5 | Open-with / share-in | viable |
| 6 | Project-wide search | viable-if-scoped (FR-2.2 już to częściowo pokrywa; czyść Kotlin, nie PTY) |
| 7 | Quick-keys + changelog | viable (quick-keys = Must w przebraniu; changelog opcjonalny) |
