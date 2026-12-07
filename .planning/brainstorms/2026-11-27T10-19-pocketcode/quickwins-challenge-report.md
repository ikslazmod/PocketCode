# Quick Wins — rekomendacje po challenge'u: PocketCode v1.0 (F-Droid)

Data: 2026-11-27
Wynik challenge'u: `quickwins-challenge.md` (ten katalog)

## Zasada przewodnia po challenge'u

v1.0 solo dev to już rootfs + edytor + PTY + GitHub + OpenCode + packi. Quick winy mają
dostać się do v1.0 tylko jeśli są **tanie AND domykają istniejący filar** — nie mogą być
„doklejane” do zakresu. Z siedmiu propozycji wszystkie przetrwały, ale trzy zostały
przeskalowane w dół i jedna rozbita na pół.

## ✅ Przetrwały do v1.0 (ostateczna lista, kolejność realizacji)

### 0. F-Droid Ready Pack — równolegle, od razu (nie feature)
Metadata fastlane, reproducible build w CI (pre-fetch zależności Gradle — build nie może
ciągnąć sieci), PRIVACY.md „zero telemetrii”, wczesny PR do fdroiddata + lokalny
`fdroid build`. To bramka dystrybucji; rób równolegle z kodem, nie w kolejce feature'ów.

### 1. Terminal quick-keys (FR-4.4 → przeklasyfikować na Must)
Bez Esc/Tab/Ctrl/strzałek PTY nie działa na telefonie — to nie polish, to warunek życia
jednego z trzech filarów v1.0. Zwijany pasek, ustawienie „zawsze widoczny”.

### 2. Demo Workspace — ale PO bootstrappie
Jeden tap po zakończeniu kreatora: lokalny projekt z kilkoma plikami + `git init` +
commit. Pokazuje edytor + terminal + git bez konta i bez GitHuba. **Nie obiecuj
„60 sekund offline”** — przed bootstrappem rootfs nic nie zadziała; „pierwsze 60 sekund"
mierz dopiero po rozpakowaniu rootfs. Wyraźny „Pomiń demo”, demo łatwo usuwalne.

### 3. Clone publicznego repo bez tokena + deep link jako opcja share sheet
Najtańszy viral loop: link github.com z czatu → „Sklonuj” w PocketCode (git protocol,
bez API rate limitów). Deep link tylko jako opcja w share sheet — nigdy jako domyślna
aplikacja dla github.com (irytuje userów, psuje reputację na F-Droid).

### 4. Podgląd Markdown/README — natywnie, nie WebView
Render .md (i README repo) przez Markwon do Compose/TextView z wyłączonym surowym HTML
— zabija XSS z niezaufanych repo i działa offline. WebView tylko jako fallback.
Przełącznik podgląd/źródło, limit rozmiaru pliku.

### 5. „Otwórz w PocketCode” (open-with dla rozszerzeń kodu)
Intent-filters tylko dla rozszerzeń kodu (.kt, .java, .py, .js, .json, .xml, .md, .yml)
— nie cały `text/*`. Działa offline, idealny fit pod F-Droid. ACTION_SEND „tekst → plik”
może poczekać na v1.1 jeśli zakres rośnie.

## ⚠️ Zeszły do „best-effort / v1.1” po challenge'u

- **Przeglądanie publicznych repo przez Contents API bez logowania** — połowa idei #2.
  60 req/h per IP na mobile NAT to za mało; cache w Room to dodatkowa baza. Zostaje jako
  best-effort z komunikatem „zaloguj się” albo ląduje po FR-5.6 (zalogowane) w v1.1.
- **Project-wide search (FR-3.5)** — FR-2.2 (Must) już wymaga wyszukiwania po treści
  w przeglądarce plików, więc realny delta to tylko lista trafień + skok do linii (S+).
  Implementować w czystym Kotlinie (offline, bez rootfs), nie przez `rg` w PTY.
- **Ekran „Co nowego”** — tani, ale opcjonalny; odpuść bez bólu, jeśli v1.0 puchnie.

## ❌ Umiera

- Obietnica „pierwsze 60 sekund bez sieci” jako narracja marketingowa — fizycznie
  niemożliwa przed pobraniem rootfs (~180 MB).
- Agresywny intent-filter na wszystkie linki github.com jako domyślna apka.
- Renderowanie markdown przez WebView z surowym HTML.
- „Quick win” traktowany jako gratisowy dodatek — każdy z nich albo domyka istniejący
  filar (quick-keys, demo), albo obniża próg wejścia (clone publiczny, open-with),
  inaczej nie ma sensu w v1.0.

## Top 3 na F-Droid

1. **Quick-keys + Demo Workspace po bootstrappie** — pierwsze uruchomienie musi
   „zadziałać” (PTY + projekt demo), inaczej user odpada przed GitHubem.
2. **Clone publiczny bez tokena + linki z share sheet** — najniższy próg wejścia
   i viral loop.
3. **F-Droid Ready Pack równolegle** — bez reproducible build i metadata nie ma
   publikacji, więc nie ma żadnych użytkowników.

## Główna obawa (top concern)

**Scope v1.0 jako całości.** Nawet po odchudzeniu lista to: bootstrap rootfs/PRot,
pełny edytor, prawdziwy PTY + quick-keys, GitHub Device Flow + clone/commit/push/PR,
OpenCode w rootfs z modalem uprawnień i diffem, packi core+node — plus 4–5 quick winów.
Dla solo dev to realistycznie wiele kwartałów, a każdy „mały” S (demo, open-with,
markdown, metadata) to osobny ekran, testy, edge case'y. Ryzyko nie leży w pojedynczej
idei, tylko w sumie: rekomendacja — zafiksować v1.0 na filarach + quick-keys + demo +
clone-publiczny, a resztę (search UI, changelog, API-bez-tokena) jawnie przesunąć
do v1.0.x/v1.1 i zakomunikować to w release notes.
