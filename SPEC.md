# Specyfikacja i Plan Budowy: PocketAgent — natywna aplikacja Android do budowy aplikacji mobilnych z LLM

**Wersja:** 1.2
**Data:** 2026-11-27
**Status:** Draft do review — zintegrowano wyniki brainstormu explorer/challenger (`.planning/brainstorms/2026-11-27T10-19-pocketcode/SUMMARY.md`)

---

## 1. Wizja produktu

PocketAgent to lekka, natywna aplikacja na Androida, która zamienia telefon w pełnoprawne środowisko pracy z agentem kodującym LLM. Użytkownik opisuje projekt, agent generuje kod, a aplikacja zarządza projektem, pamięcią, integracją z GitHubem, terminalem i eksportem — wszystko lokalnie na urządzeniu, bez wymuszania konkretnego dostawcy LLM.

**Model działania: offline-first.** Edytor, terminal i lokalne projekty działają bez sieci; integracje GitHub/LLM pokazują stan „offline”. **Zero telemetrii** — żadnych SDK analitycznych, ruch tylko do GitHub, wybranego providera LLM i mirrorów aktualizacji. Dystrybucja: GitHub Releases + F-Droid (reproducible builds), nie Google Play.

**Inspiracje:** Mobile Harness (droidrun), Kai9000, Claude Code, Replit Agent, OpenCode (sst).

---

## 2. Wymagania funkcjonalne

### 2.1 Rdzeń: Agent LLM

| ID | Wymaganie | Priorytet |
|----|-----------|-----------|
| F-01 | Chat z agentem LLM ze streamingiem odpowiedzi (SSE/WebSocket) | Must |
| F-02 | Wybór dostawcy LLM: Anthropic, OpenAI, Google, Mistral, Groq, Ollama (lokalny), OpenRouter + custom OpenAI-compatible endpoint | Must |
| F-03 | Wybór modelu per dostawca, konfigurowalne parametry (temperature, max tokens, system prompt) | Must |
| F-04 | Klucze API przechowywane lokalnie (EncryptedSharedPreferences / Android Keystore), nigdy nie wysyłane na serwer pośredni | Must |
| F-05 | Agent loop: LLM → tool calls → wynik → LLM (max N iteracji, konfigurowalne) | Must |
| F-06 | Narzędzia agenta (wbudowane): read_file, write_file, edit_file, list_dir, glob, grep, bash (lokalnie w sandboxie app), web_search, github_* | Must |
| F-07 | Podgląd diff zmian przed akceptacją (jak w Claude Code / OpenCode) | Must |
| F-08 | Anulowanie generowania (stop) w dowolnym momencie | Must |

### 2.2 Integracja z GitHub

| ID | Wymaganie | Priorytet |
|----|-----------|-----------|
| F-10 | Logowanie przez GitHub OAuth (PKCE, Custom Tab) | Must |
| F-11 | Przeglądanie repozytoriów użytkownika (lista, search, paginacja) | Must |
| F-12 | Klonowanie repo (shallow clone, progress) do lokalnego sandboxu projektu | Must |
| F-13 | Commit + push zmian wygenerowanych przez agenta | Must |
| F-14 | Tworzenie nowego repo na GitHubie z wygenerowanego projektu | Must |
| F-15 | Tworzenie PR (tytuł, opis, base/head) + lista PR i status checks | Should |
| F-16 | Git operations przez JGit (czysta Java, działa na Androidzie bez roota) | Must |
| F-17 | **Publiczny clone bez tokena** (protokół git, bez API rate limitów) + deep link `github.com` jako opcja share-sheet | Should |
| F-18 | Alternatywa dla OAuth: wklejenie PAT; logowanie przez OAuth Device Flow jako opcja | Could |

### 2.3 Pamięć agenta między sesjami

| ID | Wymaganie | Priorytet |
|----|-----------|-----------|
| F-20 | Plik `AGENT.md` (analog `CLAUDE.md`) w projekcie — agent czyta go na starcie sesji | Must |
| F-21 | Pamięć sesji w Room DB: historia wiadomości, tool calls, kontekst per projekt | Must |
| F-22 | `local/memory/` — katalog na notatki agenta (jak w Mobile Harness), git-ignored | Must |
| F-23 | Sumaryzacja (compaction) długich sesji — automatyczne skracanie historii przy limicie kontekstu | Should |
| F-24 | Wznawianie sesji po zamknięciu aplikacji | Must |

### 2.4 Skille (wbudowane + custom)

| ID | Wymaganie | Priorytet |
|----|-----------|-----------|
| F-30 | Wbudowane skille kluczowe (patrz §5) pakowane jako assety APK | Must |
| F-31 | Własne skille użytkownika: katalog `~/.pocketagent/skills/<nazwa>/SKILL.md` | Should |
| F-32 | Agent widzi listę dostępnych skillów i może je wywołać (jak w OpenCode / Claude Code) | Must |
| F-33 | Instalacja skillów z `npx skills add` (kompatybilność z ekosystemem skills.sh) | Could |

### 2.5 Eksport kodu

| ID | Wymaganie | Priorytet |
|----|-----------|-----------|
| F-40 | Eksport projektu jako ZIP (share sheet) | Must |
| F-41 | Eksport pojedynczego pliku (share / save to Downloads) | Must |
| F-42 | Push do GitHub (nowe repo lub istniejące) | Must |
| F-43 | Kopiowanie do schowka | Must |
| F-44 | Eksport jako GitHub Gist | Could |

### 2.6 Projekty i workspace

| ID | Wymaganie | Priorytet |
|----|-----------|-----------|
| F-50 | Wiele projektów, każdy w osobnym sandboxie (`/data/data/<pkg>/files/projects/<id>/`) | Must |
| F-51 | Nowy projekt: pusty / z szablonu / z GitHuba | Must |
| F-52 | Przeglądarka plików projektu z edytorem (highlighting składni); wyszukiwanie po nazwie i treści w **czystym Kotlinie** (działa offline, przed rootfs) | Must |
| F-53 | Podgląd Markdown **Compose-native** (nie WebView — unika XSS z niezaufanych repo) | Should |
| F-54 | **Demo Workspace** — jednym tapem lokalny projekt demo (README, Main.kt, build.gradle.kts) z `git init`; pokazuje edytor+terminal+git bez GitHuba/klucza LLM/sieci (po bootstrapie, nigdy jako „instant") | Should |
| F-55 | **Share-in / open-with**: intent-filter tylko dla rozszerzeń kodu (nie `text/*`) — „Otwórz w PocketAgent" | Should |

### 2.7 Lekkość, responsywność, offline

| ID | Wymaganie | Priorytet |
|----|-----------|-----------|
| F-60 | UI w Jetpack Compose + Material 3, minSdk 26 (Android 8.0) | Must |
| F-61 | Rozmiar APK < 15 MB (bez bundlowania modeli) | Must |
| F-62 | Lazy loading, `derivedStateOf`, `LazyColumn` z key — zero janków przy streamingu | Must |
| F-63 | Wszystkie operacje I/O na Dispatchers.IO, UI nigdy nie blokuje | Must |
| F-64 | Tryb ciemny/jasny, dynamic color (Material You) | Should |
| F-65 | **Offline-first**: wykrywanie braku sieci; edytor/lokalne projekty/terminal działają offline; GitHub/LLM pokazują stan „offline” | Must |
| F-66 | **Zero telemetrii** — żaden ruch poza GitHub, providerem LLM i mirrorem aktualizacji (weryfikowane testem z proxy) | Must |

### 2.8 Terminal w aplikacji (in-app terminal)

Terminal to pełnoprawny filar aplikacji — nie tylko podgląd logów, ale interaktywna konsola.

| ID | Wymaganie | Priorytet |
|----|-----------|-----------|
| F-80 | Terminal oparty na **prawdziwym PTY** (multiplexowane STDOUT/STDERR, rozmiar terminala, Ctrl-C, Ctrl-Z, sygnały) | Must |
| F-81 | Wiele sesji terminala: lista, przełączanie, zamykanie; sesje przeżywają rotację ekranu i krótkie tło aplikacji | Must |
| F-82 | **Klawiatura ekranowa z klawiszami sterującymi** (Esc, Tab, Ctrl, strzałki ←/→/↑/↓) — bez nich PTY jest bezużyteczny na telefonie | Must |
| F-83 | Terminal działa w katalogu aktywnego workspace z poprawnym `PATH`/`HOME`/`LANG` ustawionym przez aplikację | Must |
| F-84 | Kopiowanie zaznaczenia do schowka i wklejanie ze schowka systemowego | Should |
| F-85 | Kolorystyka terminala (16/256 kolorów), konfigurowalna czcionka monospace | Should |
| F-86 | Test akceptacyjny: `test -t 0` zwraca true, `tput cols` raportuje rozmiar, `vi` renderuje poprawnie | Must |

### 2.9 Wyniki brainstormu — feature'y do kolejnych faz

Przetestowane przez pary explorer/challenger (patrz `.planning/brainstorms/2026-11-27T10-19-pocketcode/SUMMARY.md`). Każdy feature jako mały, zamknięty increment (S–M) z jasnym done-criterion — **bez akumulacji zakresu**.

| ID | Feature | Faza | Priorytet | Zakres |
|----|---------|------|-----------|--------|
| F-90 | **ShipIt Loop** — agent sam buduje (`gradlew assembleDebug`), parsuje błędy, naprawia, instaluje APK. **Tylko w wariancie capped**: max 3 próby, twarde limity tokenów/czasu, opt-in „ShipIt mode" pre-autoryzujący `gradlew` | Faza 3 | Should | M |
| F-91 | **PR Copilot** — LLM generuje commit message, tytuł i opis PR z diffa; zawsze edytowalne przed wysłaniem; fallback conventional-commits offline | Faza 2 | Should | S |
| F-92 | **Remote Runner** — `workflow_dispatch` na GitHub Actions, **polling** logów (GitHub nie ma SSE dla Actions), pobranie artefaktu z weryfikacją SHA; starter workflow opt-in i idempotentny | Faza 3 | Could | M |
| F-93 | **Widgety / QS tile / share target** — widget z przyciskiem Build, kafelek Quick Settings „Agent prompt" | Faza 3 | Could | S |
| F-94 | **Smart Editor** — diagnostyka + go-to-def z LSP OpenCode (nie własny klient LSP); autocomplete w późniejszej fazie | Faza 3 | Could | M |
| F-95 | **APK Inspector** — podpis, uprawnienia, dex (bez pełnego reproducible build na start) | Faza 3 | Could | S |
| F-96 | **Voice-to-prompt + obraz jako załącznik** (bez magii „kartka → PR"; zgoda per obraz przy cloud) | Faza 3 | Could | M |
| F-97 | **Night Shift** — kolejka zadań nocą: max N wywołań / max $ na noc, tylko diff do akceptacji, nigdy auto-push, opt-in z ostrzeżeniem o Doze | Faza 3 | Could | M |

**Odrzucone w brainstormie (nie wracać):** PocketMesh (telefon jako węzeł CI — PRot nie jest granicą bezpieczeństwa), Airplane Agent (Ollama 4–5 GB w PRot → OOM), swarm agentów, „60 sekund offline" jako narracja, WebView do markdown, nieautoryzowany Contents API (60 req/h), napkin-sketch→PR.

### 2.10 Przyszłość: lokalne buildy (faza 3)

| ID | Wymaganie | Priorytet |
|----|-----------|-----------|
| F-70 | Pobieranie obrazu Linux (Debian/Alpine) przez PRoot (jak Termux proot-distro) do app-private storage | Future |
| F-71 | Uruchamianie komend build (gradle, npm, cargo) w PRot przez agenta (logi budowy widoczne w terminalu §2.8) | Future |

---

## 3. Architektura techniczna

### 3.1 Stos technologiczny

```
UI:          Jetpack Compose + Material 3 + Navigation Compose
Architektura: MVVM + MVI (hybrydowy), Clean Architecture (3 warstwy)
DI:          Hilt
Async:       Kotlin Coroutines + Flow (StateFlow/SharedFlow)
Baza:        Room (SQLite) — sesje, wiadomości, projekty, pamięć
Sieć:        OkHttp + Retrofit (LLM APIs, GitHub API) + Ktor Client (SSE streaming)
Git:         JGit (clone/commit/push) + GitHub REST API v3 (Retrofit)
Auth:        Custom Tabs + PKCE OAuth 2.0 (GitHub), EncryptedSharedPreferences (API keys)
Sandbox:     App-private filesDir, opcjonalnie PRot (faza 3)
Terminal:    android-pty / termux-terminal-emulator (PTY + emulator VT, bez WebView)
Markdown:    Markwon (renderowanie odpowiedzi agenta; podgląd MD Compose-native, nie WebView)
Syntax:      ligger (lub improv) do kolorowania kodu w edytorze
Serialization: Kotlinx Serialization
Testy:       JUnit5 + MockK + Compose UI Test + Turbine (Flow testing)
CI:          GitHub Actions (lint, unit test, screenshot test, release APK/AAB)
```

### 3.2 Struktura pakietów

```
com.pocketagent/
├── di/                    # Hilt modules
├── data/
│   ├── local/             # Room DAOs, DataStore, EncryptedPrefs
│   ├── remote/            # Retrofit services (LLM, GitHub), SSE client
│   ├── repo/              # Repository implementations
│   └── git/               # JGit wrapper
├── domain/
│   ├── model/             # Domain models (Project, Session, Message, LLMProvider...)
│   ├── repo/              # Repository interfaces
│   └── agent/             # Agent loop, tool executor, skill loader
├── llm/
│   ├── provider/          # AnthropicProvider, OpenAIProvider, OllamaProvider, OpenRouterProvider...
│   ├── ApiClient.kt       # Interfejs wspólny dla wszystkich providerów
│   └── SseParser.kt
├── agent/
│   ├── AgentLoop.kt       # Główna pętla agenta
│   ├── tools/             # Implementacje narzędzi (ReadFile, WriteFile, Bash, GitHub...)
│   └── skills/            # Skill loader, registry
├── terminal/              # Moduł terminala: PTY bridge, emulator VT, zarządzanie sesjami
├── ui/
│   ├── theme/             # Material 3 theme
│   ├── chat/              # Ekran czatu (Composable)
│   ├── projects/          # Lista projektów, szczegóły
│   ├── files/             # Przeglądarka plików + edytor
│   ├── terminal/          # Ekran terminala + klawiatura sterująca (quick-keys)
│   ├── settings/          # Ustawienia, dostawcy LLM, GitHub, terminal
│   └── components/        # Współdzielone komponenty
└── util/
```

### 3.3 Przepływ danych (Agent Loop)

```
User Input → ChatViewModel → AgentLoop
                                    │
                    ┌───────────────┘
                    ▼
         ┌─────────────────┐     ┌──────────────┐
         │  Build context   │────▶│  LLM API     │──SSE──▶ Stream token
         │  (messages +     │◀────│  (wybrany    │        do UI
         │   AGENT.md +     │     │   provider)  │
         │   skills)        │     └──────────────┘
         └─────────────────┘              │
                    ▲                     ▼
         ┌─────────────────┐     ┌──────────────┐
         │  Apply tool     │◀────│  Tool calls  │
         │  results         │     │  (parse JSON)│
         └─────────────────┘     └──────────────┘
                    │
                    ▼
         ┌─────────────────┐
         │  Save to Room    │  (sesja, wiadomości, tool calls)
         │  + update memory │
         └─────────────────┘
```

### 3.4 Baza danych (Room)

```kotlin
@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,           // UUID
    val name: String,
    val localPath: String,                 // ścieżka sandboxu
    val githubRepo: String? = null,        // "owner/repo"
    val agentMd: String? = null,           // treść AGENT.md
    val createdAt: Long,
    val lastActiveAt: Long
)

@Entity(tableName = "sessions", foreignKeys = [ForeignKey(ProjectEntity::class)])
data class SessionEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val title: String,                     // auto-generowany z pierwszego promptu
    val createdAt: Long
)

@Entity(tableName = "messages", foreignKeys = [ForeignKey(SessionEntity::class)])
data class MessageEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val role: String,                      // "user" | "assistant" | "tool"
    val content: String,                   // markdown
    val toolCalls: String? = null,         // JSON
    val toolResults: String? = null,       // JSON
    val tokensUsed: Int? = null,
    val createdAt: Long
)

@Entity(tableName = "memory_entries")      // local/memory/
data class MemoryEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val key: String,                       // nazwa pliku
    val content: String,
    val updatedAt: Long
)
```

---

## 4. Ekrany (UI/UX)

```
┌─────────────────┐     ┌─────────────────┐     ┌─────────────────┐
│  Lista projektów │────▶│  Chat z agentem  │────▶│  Przeglądarka    │
│  + FAB "nowy"    │     │  (streaming,     │     │  plików projektu │
│  + "z GitHuba"   │     │   tool calls,    │     │  + edytor kodu   │
└─────────────────┘     │   diff, akceptacja)│    └─────────────────┘
         │              └─────────────────┘              │
         │                       │                       ▼
         │                       ▼               ┌─────────────────┐
         │               ┌─────────────────┐     │  Podgląd pliku   │
         │               │  Historia sesji  │     │  (Markdown Compose│
         │               │  (drawer)        │     │   native)        │
         │               └─────────────────┘     └─────────────────┘
         │
         └──────────────▶┌─────────────────┐
                         │  TERMINAL (PTY)  │◀─────┐
                         │  + quick-keys    │      │ logi build
                         │  (Esc/Tab/Ctrl/  │      │ z Fazy 3
                         │   strzałki)      │──────┘
                         │  sesje: lista/   │
                         │  przełączanie    │
                         └─────────────────┘

┌─────────────────┐
│  Ustawienia      │
│  ├── Dostawcy LLM│  (lista, klucze API, modele, test połączenia)
│  ├── GitHub      │  (login/logout, repozytoria)
│  ├── Terminal    │  (czcionka, kolory, rozmiar, klawiatura)
│  ├── Skille      │  (wbudowane + własne)
│  ├── Wygląd      │  (motyw, rozmiar czcionki)
│  └── O aplikacji  │
└─────────────────┘
```

---

## 5. Wbudowane skille (kluczowe)

| Skill | Opis | Inspiracja |
|-------|------|------------|
| `design-mobile-apps` | Design aplikacji mobilnych (Sleek) | designed-by-ai |
| `jetpack-compose-m3` | Material 3 + Compose | android/skills |
| `android-architecture` | Clean Architecture na Androidzie | android/skills |
| `testing-setup` | Setup testów (JUnit, Compose UI Test) | android/skills |
| `migrate-xml-to-compose` | Migracja XML → Compose | android/skills |
| `android-security` | Bezpieczeństwo (uprawnienia, intenty, JNI) | android/skills |
| `git-workflow` | Commit, branch, PR — konwencje | OpenCode |
| `code-review` | Review kodu przed commitem | Claude Code |

Skille pakowane jako assety w `assets/skills/` i kopiowane do `~/.pocketagent/skills/` przy pierwszym uruchomieniu.

---

## 6. Bezpieczeństwo

- Klucze API LLM: `EncryptedSharedPreferences` + `MasterKey` z Android Keystore
- Token GitHub OAuth: przechowywany w EncryptedSharedPreferences, refresh token rotation
- Sandbox plików: wszystkie operacje agenta ograniczone do `filesDir/projects/<id>/` (path traversal protection)
- Bash tool: whitelist komend, timeout, bez roota, w osobnym procesie z limitami
- Żadne dane nie wychodzą poza urządzenie oprócz: wywołania API LLM (z kluczem użytkownika) i GitHub API (z tokenem użytkownika)
- Brak analityki / telemetrii bez zgody użytkownika

---

## 7. Plan budowy (fazy)

### Faza 1 — MVP (4-6 tygodni)
> **Zasada z brainstormu:** tylko filary + quick-keys + demo + publiczny clone. Reszta quick-winów idzie do v1.0.x — jawnie w release notes.

- [ ] Projekt Android Studio, Compose + Material 3, Hilt, Navigation
- [ ] Room: projects, sessions, messages
- [ ] **Terminal PTY** (F-80, F-81, F-82): android-pty + emulator VT, quick-keys, wiele sesji — test `test -t 0` / `tput cols` / `vi`
- [ ] **F-Droid Ready Pack równolegle** (nie po kolei): metadata fastlane, reproducible build w CI, wczesny PR do `fdroiddata`, PRIVACY.md „zero telemetrii"
- [ ] **Demo Workspace** (F-54) po bootstrapie
- [ ] **Publiczny clone bez tokena** (F-17)
- [ ] Jeden dostawca LLM (Anthropic) + streaming SSE
- [ ] Agent loop z 4 narzędziami: read_file, write_file, list_dir, grep
- [ ] Ekran czatu ze streamingiem markdown
- [ ] Przeglądarka plików + edytor + wyszukiwanie offline (F-52, czysty Kotlin)
- [ ] Eksport ZIP + kopiowanie
- [ ] 3 wbudowane skille

### Faza 2 — Multi-LLM + GitHub (3-4 tygodnie)
- [ ] 5+ dostawców LLM + custom endpoint + Ollama
- [ ] GitHub OAuth (PKCE) + JGit clone/commit/push + tworzenie PR (F-15)
- [ ] **PR Copilot** (F-91)
- [ ] Tworzenie repo na GitHubie
- [ ] Pamięć `AGENT.md` + `local/memory/`
- [ ] Więcej narzędzi: bash (sandbox), web_search, edit_file (diff)
- [ ] Podgląd diff przed akceptacją
- [ ] Własne skille użytkownika
- [ ] Share-in / open-with (F-55), podgląd Markdown Compose-native (F-53)

### Faza 3 — Lokalne buildy + feature'y z brainstormu (6-8 tygodni)
- [ ] PRot + pobrany obraz Alpine/Debian
- [ ] Budowanie projektu w PRot (gradle/npm) — logi w terminalu z Fazy 1
- [ ] **ShipIt Loop capped** (F-90) — dopiero po stabilnym buildzie; najpierw wspólny komponent loop-guardrail
- [ ] Remote Runner (F-92), Widgety (F-93), APK Inspector (F-95)
- [ ] Compaction / sumaryzacja sesji
- [ ] Pluginy / MCP (Model Context Protocol)
- [ ] Publikacja: GitHub Releases + F-Droid (Google Play osobny flavor później)

---

## 8. Metryki sukcesu

| Metryka | Cel MVP | Cel v1.0 |
|---------|---------|----------|
| Rozmiar APK | < 15 MB | < 20 MB |
| Czas zimnego startu | < 1.5 s | < 1.0 s |
| FPS podczas streamingu czatu | 60 | 60 |
| Czas pierwszego tokena agenta | < 3 s | < 2 s |
| Ruch sieciowy poza dozwolonymi hostami | **0** (test z proxy, F-66) | **0** |
| Reproducible build (F-Droid) | tak | tak |

> Bez Crashlytics/telemetrii — crash rate mierzone lokalnie przez `uncaughtExceptionHandler` zapisujący do Room (opt-in wysyłka przez issue na GitHub).

---

## 9. Open source, licencja i dystrybucja

- Licencja: **MIT** (zgodnie z duchem OpenCode, Mobile Harness)
- Repo: GitHub, publiczne od dnia 1
- Dystrybucja v1: **GitHub Releases (sideload APK) + F-Droid** (reproducible builds, podpis kluczem z repo); Google Play dopiero jako osobny flavor później
- Kontrybucje: CONTRIBUTING.md, Code of Conduct, issue templates
- Sekrety (klucze testowe) tylko przez GitHub Actions secrets
- Języki UI: `en` + `pl` od startu

---

## 10. Otwarte pytania

1. Czy wspierać lokalne modele on-device (MediaPipe GenAI) już w fazie 1, czy dopiero w fazie 3? (Brainstorm: prawdziwy local LLM dopiero v2 przez NPU — na razie tylko endpoint LAN Ollama)
2. Czy bash tool w MVP może działać w PRot, czy tylko jako `Runtime.exec` z whitelistą?
3. Czy UI ma być multi-panel (chat + pliki + terminal obok siebie) na tabletach już w MVP?
4. Terminal: własny fork `termux-terminal-emulator` czy `android-pty` + lekki emulator VT — decyzja po spike (1 dzień).
5. ~~Czy rootfs PRot wchodzi do Fazy 1 czy Faza 3?~~ **ROZSTRZYGNIĘTE 2026-11-27:** PRot/rootfs zostaje w Fazie 3. Faza 1–2 to lekki natywny klient (agent in-app, terminal PTY lokalny, JGit) — bez rootfs.
