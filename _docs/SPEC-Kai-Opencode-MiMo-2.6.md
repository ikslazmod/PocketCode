# PocketCode — Specyfikacja produktu

Wersja dokumentu: 0.1 (draft do akceptacji)
Status: **PROPOZYCJA**

---

## 1. Wizja

**PocketCode** to natywna aplikacja na Androida (Kotlin + Jetpack Compose), która zamienia telefon
w pełnoprawne środowisko deweloperskie:

- pobiera i uruchamia własny system Linux (rootfs w PRoot) — bez roota, bez ADB, bez komputera,
- clone'uje, edytuje i eksportuje kod **lokalnie i zdalnie**, z najlepszą na rynku integracją z GitHub,
- steruje **otwartymi agentami kodowania** (OpenCode jako główny silnik, plus dowolny agent CLI),
- buduje APK-i na urządzeniu i instaluje je jednym dotknięciem (v1.1),
- działa w modelu offline-first: edytor i lokalne projekty działają bez sieci.

**Pozycjonowanie względem Mobile-Harness:** nie kopiujemy go — poprawiamy jego najsłabsze ogniwa:
prawdziwa emulacja terminala (PTY zamiast process bridge), pełna integracja GitHub (OAuth Device Flow,
PR-y, Actions, eksport jako release), standaryzowany protokół agenta (HTTP/SSE OpenCode zamiast
zamkniętych driverów), czystsza architektura modułowa i redystrybucja przez F-Droid.

---

## 2. Decyzje produktowe (rozstrzygnięte)

| # | Temat | Decyzja |
|---|-------|---------|
| D1 | Nazwa | **PocketCode** |
| D2 | Identyfikator pakietu | `app.pocketcode` |
| D3 | Licencja | **GPL-3.0** (cały kod repo; zależności: patrz `ARCHITECTURE.md`) |
| D4 | Dystrybucja v1 | GitHub Releases (sideload APK) + **F-Droid**; Google Play od v2 (osobny flavor) |
| D5 | Priorytet v1 | **GitHub + agenci AI + edytor**; on-device build APK w v1.1 |
| D6 | Języki UI | `en` + `pl` (baza), dalsze przez pliki translations |

---

## 3. Słownik

| Termin | Znaczenie |
|--------|-----------|
| **Workspace (projekt)** | Jednostka pracy: katalog roboczy + kontekst gita + sesje agenta + konfiguracja builda |
| **Rootfs** | Obraz systemu Linux (Ubuntu aarch64) rozpakowywany do prywatnego katalogu aplikacji |
| **Pack (toolchain)** | Dobrowolnie pobierany pakiet narzędzi: `core`, `android`, `node`, `python`, `clang` |
| **Agent driver** | Wtyczka adaptująca konkretnego agenta (OpenCode HTTP, CLI `stream-json`, …) do wspólnego interfejsu |
| **Target remote** | Zdalny serwer SSH/SFTP, z którym aplikacja edytuje pliki i/lub uruchamia shella |
| **Build runner** | Miejsce wykonania `gradlew assembleDebug`: lokalnie w rootfs albo zdalnie (GitHub Actions) |

---

## 4. Zakres wersji

### v1.0 — „GitHub + agenci" (cel: pierwszy publiczny release)
1. Kreator bootstrapu: kontrola urządzenia → pobranie i weryfikacja rootfs → pierwszy workspace.
2. Edytor plików (lokalny workspace + import/eksport SAF), wyszukiwanie w projekcie.
3. Terminal z prawdziwym PTY (praca w rootfs, ncurses działa).
4. GitHub: logowanie (Device Flow), lista repo, clone/fork, przegląd plików, edycja, commit/push,
   tworzenie PR, podgląd statusu Actions, eksport projektu.
5. Agent: OpenCode uruchamiany w rootfs, czat w aplikacji, strumieniowanie tool-call'i,
   akceptacja/odrzucenie uprawnień agenta, podgląd różnic przed zastosowaniem.
6. Instalacja packów `core` + `node` (dla OpenCode).

### v1.1 — „Buduj APK w kieszeni"
1. Pack `android` (JDK 17, cmdline-tools, platformy, build-tools) z automatycznym rozwiązaniem
   problemu `aapt2` (emulacja x86_64).
2. Szablony projektów (Compose Activity, pusty moduł, import istniejącego).
3. Ekran builda: postęp zadań Gradle, logi, anulowanie, diagnostyka błędów.
4. Instalacja i uruchomienie APK (FileProvider → systemowy instalator pakietów).
5. Keystore debug/ release (import PKCS12, `apksigner`).

### v1.2 — „Zdalnie i dalej"
1. Edycja zdalna przez SFTP/SSH (klucze ed25519, zarządzanie targetami).
2. Eksport: ZIP, `git bundle`, upload APK jako asset release'a GitHub.
3. Runner zdalny: trigger `workflow_dispatch` na GitHub Actions + pobranie artefaktu.
4. Dodatkowe agenci CLI (`claude`, `codex`, `crush`) przez driver strumieniowy.

### v1.3+ (backlog, poza zobowiązaniem)
- Podgląd LSP w edytorze (diagnostyka z OpenCode), tree-sitter dla realnego highlightingu.
- Issues/Code review w aplikacji, powiadomienia o PR/Actions.
- Forkowanie i tworzenie repo z szablonu, GitHub Gists.
- Współdzielone workspace'y, logowanie kontem Google/Microsoft do providerów LLM.
- Flavor „Play" z zgodnością polityk Google.

---

## 5. Wymagania funkcjonalne

Legenda priorytetów: **M** = must (v1.0), **S** = should (v1.0/v1.1), **C** = could (v1.2+).

### 5.1 Bootstrap i środowisko Linux

| ID | Priorytet | Wymaganie |
|----|-----------|-----------|
| FR-1.1 | M | Aplikacja sprawdza przed pobraniem: architekturę `arm64-v8a`, poziom API ≥ 28, wolne miejsce (rootfs × 3), zasięg sieci. |
| FR-1.2 | M | Rootfs jest pobierany strumieniowo z weryfikacją **SHA-256** i wznowieniem pobierania po przerwaniu. |
| FR-1.3 | M | Rozpakowanie i pierwsze uruchomienie trwa ≤ 5 min na urządzeniu z 8 GB RAM (cel; mierzony w testach). |
| FR-1.4 | M | Instalacja packów jest dobrowolna i odnawialna; aplikacja pokazuje rozmiar i zużycie każdego packa. |
| FR-1.5 | M | Uszkodzony/zmodyfikowany rootfs jest wykrywany przy starcie (manifest checksumów) i można go odtworzyć bez utraty workspace'ów. |
| FR-1.6 | S | Kreator prowadzi krok po kroku: gotowość → rootfs → packi → klucz LLM → pierwszy projekt. |
| FR-1.7 | M | Aplikacja ostrzega użytkownika, że PRoot nie jest granicą bezpieczeństwa dla kodu z niezaufanych źródeł. |

### 5.2 Projekty i pliki

| ID | Priorytet | Wymaganie |
|----|-----------|-----------|
| FR-2.1 | M | Użytkownik tworzy workspace: „z pustego", „z GitHub (clone)", „z plików urządzenia (SAF)", „szablon". |
| FR-2.2 | M | Przeglądarka plików: drzewo, status gita (zmodyfikowany/dodany/usunięty), szybkie wyszukiwanie po nazwie i po treści. |
| FR-2.3 | M | Eksport workspace'a: ZIP do SAF (dowolny dostawca plików), `share` przez systemowy panel udostępniania. |
| FR-2.4 | S | Synchronizacja z SAF: dwukierunkowy import/eksport wskazanego drzewa katalogów. |
| FR-2.5 | S | Ostatnio otwarte pliki i workspace'y przywracane po restarcie aplikacji. |

### 5.3 Edytor

| ID | Priorytet | Wymaganie |
|----|-----------|-----------|
| FR-3.1 | M | Edycja plików tekstowych z podświetlaniem składni (min.: Kotlin, Java, XML, JSON, YAML, Markdown, shell, Python, JS/TS). |
| FR-3.2 | M | Pliki ≥ 5 MB otwierają się bez blokowania UI (wirtualizacja linii), ≥ 50 MB tylko w trybie tylko-do-odczytu. |
| FR-3.3 | M | Numer linii, cofanie/przywracanie, wyszukiwanie i zastępowanie (regex), skoki do linii. |
| FR-3.4 | M | Autozapis z wersjami (historia zmian pliku w sesji) + ochrona przed utratą treści przy zamykaniu. |
| FR-3.5 | S | Wyszukiwanie w całym projekcie z podglądem trafień i podświetleniem. |
| FR-3.6 | S | Wyszczególnienie zmian w gutterze (diff względem HEAD) pobierane z gita. |

### 5.4 Terminal

| ID | Priorytet | Wymaganie |
|----|-----------|-----------|
| FR-4.1 | M | Terminal oparty na **prawdziwym PTY** (multiplexowane strumienie STDOUT/STDERR + rozmiar terminala, Ctrl-C, Ctrl-Z). |
| FR-4.2 | M | Działa w katalogu workspace'a z poprawnym `PATH`/`HOME`/`LANG` ustawionym przez aplikację. |
| FR-4.3 | M | Wiele sesji z listą, przełączaniem i zamykaniem; sesje przeżywają rotację ekranu. |
| FR-4.4 | S | Osobna klawiatura ekranowa z klawiszami sterującymi (Esc, Tab, Ctrl, ←/→, ↑/↓). |
| FR-4.5 | C | Kolorystyka, czcionka, kopiowanie zaznaczenia, wklejanie z schowka systemowego. |

### 5.5 GitHub

| ID | Priorytet | Wymaganie |
|----|-----------|-----------|
| FR-5.1 | M | Logowanie przez **OAuth Device Flow** (bez client secret) + alternatywnie wklejenie PAT. |
| FR-5.2 | M | Tokeny przechowywane w **Android Keystore** (AES-256-GCM), nigdy w logach ani plain-text prefs. |
| FR-5.3 | M | Lista repozytoriów (własne, gwiazdkowane, organizacje), wyszukiwanie, przełączanie branchy. |
| FR-5.4 | M | Clone z HTTPS z uwierzytelnianiem wstrzykiwanym przez `GIT_ASKPASS` (token nigdy na argumentach procesu ani na dysku). |
| FR-5.5 | M | Commit + push z dialogiem zmian (wybór plików, opis, amend). |
| FR-5.6 | M | Podgląd pliku w repo zdalnym (GitHub Contents API) **bez** lokalnego clone'a — szybkie przeglądanie. |
| FR-5.7 | S | Tworzenie pull request'a: tytuł, opis, base/head, wskazanie plików; lista PR-ów i status checks. |
| FR-5.8 | S | Actions: lista workflow-runów, status, log kroku, ręczny trigger (`workflow_dispatch`). |
| FR-5.9 | S | Eksport kodu na GitHub: utworzenie repo z workspace'a (init → commit → push → opcjonalny README/licencja). |
| FR-5.10 | C | Wgrywanie APK jako asset release'a; tworzenie release'a z tagiem. |
| FR-5.11 | C | Issues: lista, komentarze, zamykanie. |

### 5.6 Agenci AI

| ID | Priorytet | Wymaganie |
|----|-----------|-----------|
| FR-6.1 | M | **OpenCode** działa wewnątrz rootfs jako headless server; aplikacja łączy się po `127.0.0.1` (HTTP + SSE), bez pętli przez internet. |
| FR-6.2 | M | Czat z sesjami: historia, wznowienie, podgląd wiadomości systemowych. |
| FR-6.3 | M | Strumieniowe renderowanie tool-call'i: czytanie pliku, edycja, polecenie shell — z wejściem/wyjściem do zwinięcia. |
| FR-6.4 | M | **Modal uprawnień agenta**: aplikacja prezentuje prośbę o uruchomienie polecenia/edycję pliku i zatwierdza ją lub odrzuca (kalikowalne reguły: zawsze / tylko w tej sesji / nigdy). |
| FR-6.5 | M | Przegląd różnic (diff) proponowanych zmian przed ich zastosowaniem, z opcją odrzucenia. |
| FR-6.6 | M | Wybór modelu i providera (Anthropic, OpenAI, OpenRouter, Google, lokalny kompatybilny endpoint); klucze przekazywane do agenta tylko na czas sesji. |
| FR-6.7 | S | Przerwanie (abort) generowania w dowolnym momencie; ponowienie ostatniej odpowiedzi. |
| FR-6.8 | S | Kontekst projektu: aktywny plik i zaznaczenie trafiają do promptu jako kontekst. |
| FR-6.9 | S | Podgląd sesji OpenCode w terminalu (osobna sesja PTY `opencode`) jako tryb awaryjny. |
| FR-6.10 | C | Drugi driver: agenci CLI ze standardowym `--output-format stream-json` (claude, codex). |

### 5.7 Build APK (v1.1)

| ID | Priorytet | Wymaganie |
|----|-----------|-----------|
| FR-7.1 | S | Pack `android` instaluje JDK 17, cmdline-tools, platformy i build-tools wskazane przez projekt. |
| FR-7.2 | S | Automatyczna obsługa `aapt2` (binarka x86_64 na aarch64): wrapper + emulacja użytkownika, aplikacja sama diagnozuje i naprawia typowy błąd daemon-startup. |
| FR-7.3 | S | Ekran builda: postęp zadań Gradle parsowany z `--console=plain`, logi z filtrowaniem, anulowanie (sygnał do procesu). |
| FR-7.4 | S | Budowa działa w tle przez Foreground Service i przeżywa przejście aplikacji w tło; jest widoczny powiadomieniem. |
| FR-7.5 | S | Po sukcesie APK jest instalowany przez systemowy instalator (wymagana zgoda użytkownika) i można go uruchomić. |
| FR-7.6 | S | Wsparcie dla keystore: auto-generowany debug, import release (PKCS12 + hasło), `apksigner`. |
| FR-7.7 | C | Runner zdalny: budowa na GitHub Actions i pobranie artefaktu. |

### 5.8 Edycja zdalna (v1.2)

| ID | Priorytet | Wymaganie |
|----|-----------|-----------|
| FR-8.1 | C | Dodanie targetu SSH: host, port, użytkownik, klucz (ed25519 generowany w aplikacji lub importowany). |
| FR-8.2 | C | Przeglądanie i edycja plików przez SFTP z autozapisem po stronie zdalnej. |
| FR-8.3 | C | Otwarcie shella zdalnego (ssh z PTY) jako sesji terminala. |

### 5.9 Ustawienia, bezpieczeństwo, UX

| ID | Priorytet | Wymaganie |
|----|-----------|-----------|
| FR-9.1 | M | Brak telemetrii i analityki; ruch wyłącznie do: hostów GitHub, wybranego providera LLM, mirrorów rootfs/packów (HTTPS). |
| FR-9.2 | M | Ekran „Bezpieczeństwo": co jest szyfrowane, gdzie leżą dane, jak wyczyścić wszystko jednym przyciskiem. |
| FR-9.3 | M | Motyw jasny/ciemny (w tym wymuszony przez system), skalowanie czcionki zgodne z systemowym (TalkBack obsługuje ekrany v1.0). |
| FR-9.4 | M | Ostrzeżenie o optymalizacji baterii + prowadzenie do wyłączenia ograniczeń dla długich buildów. |
| FR-9.5 | S | Wykrywanie offline: edytor i lokalne projekty działają; integracje GitHub/LLM pokazują stan „offline". |
| FR-9.6 | M | Aktualizacje w aplikacji: sprawdzanie release'ów GitHub, pobieranie z weryfikacją SHA-256, instalacja przez systemowy instalator. |

---

## 6. Wymagania niefunkcjonalne

| Kategoria | Wymaganie |
|-----------|-----------|
| Kompatybilność | `minSdk 28` (Android 9), `arm64-v8a` tylko; flavor `sideload` z `targetSdk 28` (patrz ADR-04) |
| Rozmiar | APK online ≤ 60 MB; rootfs `core` ≤ 180 MB pobrania; pack `android` ≤ 1,8 GB |
| Wydajność | Cold start UI < 2 s; pisanie w edytorze bez jaj (input lag < 16 ms przy pliku 5k linii); opóźnienie agenta do pierwszego tokenu < 1,5 s po połączeniu |
| Niezawodność | Pobieranie wznawialne; budowa/praca agenta odporna na rotację ekranu i krótkie tło (usługa pierwszoplanowa); brak utraty niezapisanej edycji przy crashu (WAL + odzyskiwanie) |
| Prywatność | Zero telemetrii, zero SDK reklamowych/analitycznych, zero trzecich domainów poza wymienionymi w FR-9.1 |
| Kod | `ktlint` + `detekt` w CI, pokrycie testami logiki domenowej ≥ 70%, testy instrumentacyjne dla ścieżek krytycznych |
| Dostępność | TalkBack na ekranach v1.0, kontrast WCAG AA, pełna obsługę klawiatury fizycznej na ekranie edytora |
| Dystrybucja | Reproducyjne buildy (F-Droid), podpis release'owy w repo (self-signed F-Droid build), wersjonowanie SemVer + `versionCode` monotonicznie |

---

## 7. Scenariusze użytkowania (przykładowe)

**S1 — Pierwsze uruchomienie**
Użytkownik instaluje APK → kreator sprawdza urządzenie → pobiera rootfs z checksumą → instaluje pack
`core` i `node` → wklejuje klucz Anthropic → tworzy workspace „z GitHub" przez clone repo → widzi pliki.

**S2 — Agent pisze funkcję**
Otwiera plik → w czacie agenta: „dodaj ekran logowania" → agent prosi o uruchomienie `./gradlew` →
aplikacja pyta o zgodę → user zatwierdza → agent edytuje 3 pliki → aplikacja pokazuje diff → akceptacja →
push do gałęzi.

**S3 — Szybka poprawka z ulicy**
Bez sieci: otwarcie lokalnego workspace'a → edycja → autozapis → powrót online → `git push` → utworzenie PR.

**S4 — Budowa i instalacja APK (v1.1)**
„Zbuduj" → postęp zadań Gradle → sukces → instalator Androida → uruchomienie aplikacji.

**S5 — Eksport projektu**
Menu projektu → „Eksportuj" → ZIP zapisywany przez SAF do Dysku → udostępnienie linkiem; albo
„Opublikuj na GitHub" → nowe repo → push → commit na `main`.

---

## 8. Poza zakresem (non-goals) v1–v1.2

- emulacja x86_64 aplikacji, Docker/KVM/systemd, architektury inne niż `arm64-v8a`,
- uruchamianie aplikacji Android jako gościa (tylko instalacja zbudowanego APK),
- sklepy inne niż GitHub Releases/F-Droid do v2 (Play dopiero w flavorze v2),
- edycja w czasie rzeczywistym dla wielu użytkowników, konta chmurowe PocketCode,
- wbudowane modele LLM (zawsze zewnętrzny provider lub endpoint użytkownika),
- pełna zgodność ncurses dla ekstremalnych przypadków (cel: pełne wsparcie PTY, ale bez gwarancji
  dla aplikacji wymagających `/dev/tty` w trybie readline+termios poza rootfs).

---

## 9. Kryteria akceptacji v1.0

1. Świeże urządzenie (ARM64, Android 9–16) przechodzi kreator i kończy z działającym workspace'em < 15 min.
2. Clone dowolnego publicznego repo GitHub → edycja → commit → push → utworzenie PR działa z samej aplikacji.
3. Sesja OpenCode: prompt → strumieniowe tool-calle → modal uprawnień → diff → zastosowanie zmian, bez roota i ADB.
4. Terminal przechodzi test `tty` (`test -t 0`, `tput cols`, `vi` poprawnie renderuje).
5. Eksport ZIP trafia do dowolnego dostawcy SAF i zawiera kompletne źródła.
6. `./gradlew`... — dopiero v1.1 (w v1.0 nie ma wymogu builda).
7. Brak jakichkolwiek połączeń sieciowych poza listą z FR-9.1 (weryfikowane testem integracyjnym z proxy).
