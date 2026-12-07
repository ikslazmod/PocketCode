# Quick Wins — PocketCode v1.0 (F-Droid)

Data: 2026-11-27
Cel: co niskim kosztem, wysokim impactem dodać do v1.0, żeby jak najszybciej dostarczyć wartość
i przyciągnąć pierwszych użytkowników z F-Droid.

Kontekst: v1.0 = bootstrap rootfs → edytor → terminal PTY → GitHub → agent OpenCode → packi core+node.
Publiczność F-Droid: privacy-conscious, open source, offline-first, zero telemetrii, reproducible builds.

---

## 1. Demo Workspace „Pierwsze 60 sekund"

- **Name:** Demo Workspace „Pierwsze 60 sekund" (onboarding bez konta)
- **What:** Po pierwszym starcie aplikacja oferuje jednym tapnięciem utworzenie lokalnego workspace'u
  demo: kilka plików (README.md, Main.kt, build.gradle.kts), `git init` + pierwszy commit.
  Użytkownik od razu widzi działający edytor, terminal PTY i git — bez GitHuba, bez klucza LLM, bez sieci.
- **Why:** F-Droid user ściąga APK i chce *natychmiast* zobaczyć, że to działa. Pusty ekran
  „utwórz projekt" to największa strata na starcie. Demo pokazuje wszystkie trzy filary v1.0
  (edytor, terminal, git) w < 60 s i daje „moment wow" do screenshotów na F-Droid.
- **Scope:** S — asset z ~5 plikami + ekran „Załaduj demo" + git init/commit lokalnie.
- **Risks:** użytkownik może uznać demo za „śmieciowy projekt" — mitigacja: osobny ekran startowy
  z wyraźnym przyciskiem „Pomiń demo", demo łatwo usuwalne; brak ryzyka dla danych (lokalny sandbox).

## 2. Przeglądanie publicznych repo GitHub bez logowania + deep linki github.com

- **Name:** „Otwórz link GitHub" — public browse + clone bez tokena
- **What:** (a) Intent-filter dla `https://github.com/...` i `Share → PocketCode`: app rozpoznaje URL
  repo/ścieżki i proponuje „Przeglądnij” lub „ Sklonuj”. (b) Przeglądanie publicznych repo
  (lista plików, podgląd plików przez Contents API, README) **bez logowania** — już przewidziane
  w FR-5.6, wystarczy podnieść priorytet i dodać UI. (c) Clone publicznego repo bez tokena (GIT_ASKPASS
  niepotrzebny dla publicznych).
- **Why:** viral loop — ktoś podrzuci link do projektu na czacie, user otwiera go w PocketCode
  jednym tapem. Public browse bez konta obniża próg wejścia i pokazuje wartość przed zalogowaniem.
  To też najtańszy „killer feature" dla F-Droid: zero konfiguracji, natychmiastowy efekt.
- **Scope:** M — intent-filter + ekran przeglądu repo + Contents API + shallow clone public.
- **Risks:** rate limit GitHub API dla nieautoryzowanych (60 req/h per IP) — mitigacja: cache
  w Room, wyraźny komunikat o limicie, sugestia zalogowania. Deep linki mogą kolidować
  z przeglądarką — mitigacja: tylko jako opcja w share sheet, nie jako domyślna aplikacja.

## 3. Podgląd Markdown / README w aplikacji

- **Name:** Renderowany podgląd .md (w tym README repo)
- **What:** Tapnięcie pliku `.md` (lokalnie lub w przeglądarce repo zdalnego) otwiera renderowany
  podgląd (Markwon, już zalecany w SPEC PocketAgent) zamiast surowego tekstu. W przeglądarce
  repo GitHub README renderuje się automatycznie na głównym ekranie repo.
- **Why:** repo bez wyrenderowanego README wygląda źle; to pierwsza rzecz, którą user ocenia
  po clone. Tani efekt „dopieszczonego UI" i świetny materiał na screenshoty F-Droid.
- **Scope:** S — WebView/Markwon + przełącznik podgląd/źródło + auto-README w widoku repo.
- **Risks:** XSS w renderowanym markdown z niezaufanych repo — mitigacja: sanitizacja HTML,
  wyłączone skrypty, obrazki tylko HTTPS. Duże README mogą ładować się wolno — limit rozmiaru.

## 4. Pakiet gotowości na F-Droid (metadata, reproducible build, privacy policy)

- **Name:** F-Droid Ready Pack
- **What:** (a) `metadata/app.pocketcode/` (fastlane): full_description, short_description,
  changelog, screenshots ( Telefon + tablet), feature graphic, ikona adaptive.
  (b) Reproducible build: stały `versionCode`, podpis kluczem z repo, build w czystym środowisku
  (GitHub Actions), weryfikacja SHA-256. (c) PRIVACY.md / polityka prywatności „zero telemetrii"
  linkowana w aplikacji i w metadanych. (d) Potwierdzenie braku anti-features (no ads/tracking).
- **Why:** F-Droid odrzuca lub opóźnia aplikacje bez metadata i reproducible build — to nie jest
  „ficzer", to **bramka do dystrybucji**. Im szybciej będzie zaakceptowane, tym szybciej pierwsi
  użytkownicy. Privacy policy „zero telemetry" to też najlepszy marketing dla tej publiczności.
- **Scope:** S — sama apka bez zmian; praca nad repo/CI + assety graficzne.
- **Risks:** F-Droid może wymagać poprawek po review (build time, zależności) — mitigacja: wczesne
  zgłoszenie PR do fdroiddata i test lokalny `fdroid build`. Screenshoty starzeją się przy zmianach UI.

## 5. „Otwórz w PocketCode” — share-in dla plików kodu

- **Name:** Open-with / Share-in (SAF + ACTION_SEND)
- **What:** (a) Rejestracja dla popularnych typów plików kodu (text/*, .kt, .java, .py, .js, .json,
  .xml, .md, .yml…) → „Otwórz w PocketCode” otwiera plik w edytorze (lub importuje do aktywnego
  workspace'u). (b) ACTION_SEND: udostępnienie tekstu (kod ze schowka, link, snippet) tworzy nowy
  plik w aktywnym workspace lub schowku „brudnopisu".
- **Why:** PocketCode jako „domyślny edytor kodu na telefonie" — użytkownik otwiera pliki
  z Files, mailów, przeglądarki bez kopiowania. Offline-first: działa bez sieci, co idealnie
  wpisuje się w story F-Droid. Bardzo niski koszt (SAF + intent filters), wysoka codzienna użyteczność.
- **Scope:** S — intent filters + ekran importu + zapis do workspace/schowka.
- **Risks:** zbyt szerokie intent-filters mogą irytować (agresywne „open with") — mitigacja:
  nie rejestruj wszystkich text/*, tylko rozszerzenia kodu; użytkownik może odznaczyć domyślną app.
  Duże pliki z SAF — mitigacja: limit rozmiaru zgodny z FR-3.2.

## 6. Wyszukiwanie w całym projekcie (promocja FR-3.5 do v1.0)

- **Name:** Project-wide search
- **What:** Globalne wyszukiwanie po treści plików aktywnego workspace'u z listą trafień
  (plik + linia + kontekst), tap → skok do linii w edytorze. Implementacja: prosty grep
  przez PTY w rootfs (`rg` z packa core) lub czysty Kotlin — obie ścieżki tanie.
- **Why:** edytor bez wyszukiwania w projekcie to połowiczny edytor; userzy F-Droid (devowie)
  oczekują „find in project" jako rzeczy oczywistej. W połączeniu z przeglądarką plików
  (FR-2.2) domyka podstawowy workflow „znajdź → edytuj → commit".
- **Scope:** M — UI wyszukiwania + wykonanie (rg przez PTY albo in-app) + deep link do edytora.
- **Risks:** wydajność na dużych projektach — mitigacja: limit liczby trafień, debounce,
  wyszukiwanie tylko w plikach tekstowych < 1 MB, indeksowanie opcjonalne później.

## 7. Pasek klawiszy terminalowych + „Co nowego” (polish pakiet)

- **Name:** Terminal quick-keys + ekran „Co nowego"
- **What:** (a) Promocja FR-4.4: ekranowa klawiatura nad terminalem z klawiszami Esc, Tab, Ctrl,
  strzałki — bez tego terminal PTY jest nieużywalny na telefonie (a PTY to jeden z trzech
  filarów v1.0). (b) Ekran „Co nowego w v1.0” (changelog z release notes GitHub) pokazujący się
  raz po każdej aktualizacji + link do changeloga.
- **Why:** (a) bez quick-keys terminal — mimo prawdziwego PTY — będzie frustrował; to najtańszy
  sposób, by PTY „zadziałało” od pierwszego dnia. (b) changelog buduje zaufanie i pokazuje tempo
  rozwoju — kluczowe dla retencji early adopterów z F-Droid.
- **Scope:** S — Compose row z klawiszami + WebView/markdown changelog + flaga „seen version”.
- **Risks:** (a) quick-keys zajmują miejsce na ekranie — mitigacja: zwijany pasek, ustawienie
  „zawsze widoczny”. (b) changelog wymaga dyscypliny przy releasach — mitigacja: prosty plik
  CHANGELOG.md parsowany do appki.

---

## Podsumowanie priorytetów

| # | Quick win | Scope | Impact dla F-Droid |
|---|-----------|-------|--------------------|
| 1 | Demo Workspace | S | Bardzo wysoki (pierwsze 60 s) |
| 2 | Public GitHub browse + deep linki | M | Bardzo wysoki (viral, niski próg) |
| 3 | Podgląd Markdown/README | S | Wysoki (wow + screenshoty) |
| 4 | F-Droid Ready Pack | S | Krytyczny (bramka dystrybucji) |
| 5 | Open-with / share-in | S | Wysoki (codzienne użycie, offline) |
| 6 | Project-wide search | M | Średni-wysoki (oczywista oczekiwania devów) |
| 7 | Terminal quick-keys + changelog | S | Średni (używalność PTY + retencja) |
