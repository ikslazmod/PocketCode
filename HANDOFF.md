# HANDOFF — PocketCode

**Data ostatniej aktualizacji:** 2026-12-07 15:11 — **F-05 działa na telefonie** (stream Anthropic, czytanie/tworzenie plików przez agenta), historia czatu w Room, model/endpoint trwały w DataStore, poprawiony layout czatu (klawiatura). Następne: GitHub OAuth Device Flow (F-18), PTY spike, F-Droid Pack.
**Ten plik = stan sesji + wskaźniki. Nie powtarza treści SPEC.md ani raportów brainstormu.**

---

## Repozytorium

| Co | Wartość |
|----|---------|
| GitHub | **https://github.com/ikslazmod/PocketCode** (publiczne) |
| Remote `origin` | `https://github.com/ikslazmod/PocketCode.git` |
| Branch | `main` (śledzi `origin/main`) |
| Ostatni commit | `9807d52` — ukrywanie bottom baru przy klawiaturze |

Push: `git push origin main`. Autoryzacja przez `gh` (konto `ikslazmod`, scope `repo`).

## Gdzie co jest (czytaj to najpierw)

| Plik | Co zawiera |
|------|-----------|
| `SPEC.md` (v1.2) | Pełna specyfikacja: wymagania F-01…F-97, architektura, fazy, metryki, otwarte pytania |
| `NAV-READ.md` | Nawigacja: projekty → projekt (bottom-nav Czat/Pliki/Terminal), sheet `new-project`, ustawienia przez ⚙ |
| `MOBILE-DESIGN.md` | Design: diale 3/3/7, jeden akcent terminal-green, dark-first, mono dla ścieżek/logów |
| `AGENTS.md` | Instrukcje dla agentów pracujących w tym repo (build, konwencje, weryfikacja) |
| `.planning/brainstorms/2026-11-27T10-19-pocketcode/SUMMARY.md` | Wyniki brainstormu 6 agentów (przetrwało/odrzucone/ryzyka) |
| `_docs/SPEC-Kai-Opencode-MiMo-2.6.md` | Alternatywna architektura (PRot rootfs od v1.0) — **nieaktywna** |
| `_docs/Agora - Free.md` | Pierwotny szkic rozmowy — archiwalny |

## Rozstrzygnięte decyzje (nie dyskutuj ponownie)

- **Architektura:** lekki natywny klient. Agent LLM in-app (pętla w aplikacji), terminal PTY lokalny, JGit. **PRot/rootfs dopiero Faza 3** (SPEC §10 pkt 5).
- **Git model:** clone → praca lokalna → jawny commit/push (bez auto-sync). Token tylko przez CredentialsProvider/Keystore.
- **Dystrybucja v1:** GitHub Releases + F-Droid, zero telemetrii (bez Crashlytics). Play = osobny flavor później.

## Stan kodu (co już jest i działa)

Wszystko poniżej **zweryfikowane na urządzeniu** (adb, realny telefon 1080x2424, Android 14):

- **Room** (`data/local/`): 4 encje/DAO (projects, sessions, messages, memory_entries), `PocketAgentDatabase` v1.
- **F-01/F-02 projekty:** lista, tworzenie (pusty/demo), usuwanie z potwierdzeniem, kliknięcie otwiera projekt. `ProjectRepository`.
- **F-05 AgentLoop** (`agent/`):
  - `AnthropicClient` — Messages API przez OkHttp, streaming SSE (`callbackFlow`, anulowalny), `readTimeout=0`.
  - `AgentTools` — `read_file` (offset/limit), `write_file`, `list_dir`, `grep` (regex, limity, pomija `.git`/build/binaria), sandbox ścieżek względem roota projektu.
  - `AgentLoop` — pętla LLM→tools→LLM (max 10 iteracji, 4096 tokenów), system prompt z `AGENT.md`, persystencja user/assistant/tool do Room, odbudowa historii API z DB, `runAsync`/`stop` (własny `SupervisorJob` scope — `@ApplicationScope` nie istnieje w Hilt 2.54).
  - `ChatRepository` — deterministyczna sesja `session-<projectId>`, `observeMessages`, `saveMessage`.
- **UI czatu:** historia z Room jako jedyne źródło prawdy + osobna „bąbelka" streamingu; linie tool calls („» read_file(...)", „→ wynik", „✗ błąd"); banner błędu (np. brak klucza API); Stop (F-08).
- **F-03 ustawienia:** dostawca LLM (dropdown), klucz API w EncryptedSharedPreferences (Keystore), endpoint + model w DataStore — **przetrwają restart** (`getConfig` jest `suspend`, czyta DataStore).
- **F-16 Git w Plikach:** JGit — status/zmiany, commit, commit+push (token z SecurePrefs, push wymaga tokena — OAuth jeszcze nie ma).
- **Terminal:** `TerminalManager` + `StubTerminalSession` (nieprawdziwy PTY), quick-keys.

### Ostatnio naprawione (2026-12-07)

- KSP: `@ApplicationScope` → własny scope w `AgentLoop` (adnotacji nie ma na classpath Hilt 2.54).
- Kompilacja: helpery `put(String/Boolean)` → `JsonPrimitive`, import `kotlinx.serialization.encodeToString`.
- Crash przy otwieraniu historii czatu: duplikaty kluczy w `LazyColumn` → `UiMessage.id` z Room.
- Klawiatura: `ProjectTabs` = `Column(content weight(1f) + NavigationBar)` zamiast `Scaffold` (Scaffold w edge-to-edge rysuje bottom bar nad treścią i pozycja inputa uciekała); `imePadding()` na całej kolumnie; bottom bar chowa się przy widocznym IME.

## TODO (następne kroki w kolejności)

1. **GitHub OAuth Device Flow** (F-18) — token do `SecurePrefs.KEY_GITHUB_TOKEN`, push bez ręcznego PAT.
2. **PTY spike** (1 dzień): `android-pty` vs `termux-terminal-emulator` → decyzja, podmień `StubTerminalSession` (SPEC §10 pkt 4).
3. **F-07 diff preview** przed akceptacją zmian agenta; **F-23** compaction długich sesji.
4. **F-Droid Ready Pack:** metadata, reproducible CI, PR do fdroiddata.

## Uwagi techniczne

- **Build:** `JAVA_HOME=/home/michal/android-studio/jbr ./gradlew :app:assembleDebug` (Gradle wrapper 9.5.0 — **AGP 8.x nie działa z Gradle 9.6+**). Android Studio: Distribution = Wrapper.
- **Test na telefonie:** `adb -s <device> install -r app/build/outputs/apk/debug/app-debug.apk`; diagnostyka UI: `uiautomator dump` + `screencap`.
- minSdk 26, targetSdk 35, Kotlin 2.1, Compose BOM 2024.12, Hilt 2.54, Room 2.6.1 — patrz `gradle/libs.versions.toml`.
- Paczka i appId: `com.pocketagent` (nazwa wyświetlana: **PocketCode**).
- Klucze API/tokeny wyłącznie w EncryptedSharedPreferences (`SecurePrefs`).
- Obsługiwany provider LLM w pętli: **tylko Anthropic** (inne dostają czytelny komunikat błędu).
