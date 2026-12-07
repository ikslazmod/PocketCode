# HANDOFF — PocketAgent / PocketCode

**Data ostatniej aktualizacji:** 2026-12-02 — DZIAŁA NA TELEFONIE: nazwa **PocketCode**, nawigacja wg `NAV-READ.md` (projekt → bottom-nav Czat/Pliki/Terminal), tworzenie projektu puste/demo, Git przez JGit w Plikach (status/commit/push), ustawienia LLM z EncryptedSharedPreferences (F-04), design wg `MOBILE-DESIGN.md`. **Następne:** prawdziwy AgentLoop (Anthropic SSE, F-05), GitHub OAuth Device Flow (F-18), prawdziwy PTY (spike §10 pkt 4).
**Ten plik = stan sesji + wskaźniki. Nie powtarza treści SPEC.md ani raportów brainstormu.**

---

## Gdzie co jest (czytaj to najpierw)

| Plik | Co zawiera |
|------|-----------|
| `SPEC.md` (v1.2) | Pełna specyfikacja: wymagania F-01…F-97, architektura, fazy, metryki, otwarte pytania |
| `.planning/brainstorms/2026-11-27T10-19-pocketcode/SUMMARY.md` | Wyniki brainstormu 6 agentów (przetrwało/odrzucone/ryzyka) |
| `_docs/SPEC-Kai-Opencode-MiMo-2.6.md` | Alternatywna architektura (PRot rootfs od v1.0) — **nieaktywna**, patrz decyzja niżej |
| `_docs/Agora - Free.md` | Pierwotny szkic rozmowy — archiwalny |

## Rozstrzygnięte decyzje (nie dyskutuj ponownie)

- **Architektura:** lekki natywny klient. Agent LLM in-app, terminal PTY lokalny, JGit. **PRot/rootfs dopiero Faza 3** (SPEC §10 pkt 5).
- **Faza 1 zakres:** tylko filary (projekty+Room, czat+agent stub, terminal, 1 dostawca LLM) + quick-keys + demo workspace + publiczny clone + F-Droid Pack równolegle.
- **Dystrybucja v1:** GitHub Releases + F-Droid, zero telemetrii (bez Crashlytics). Play = osobny flavor później.

## Stan kodu (co już jest)

Szkielet Fazy 1 w `app/src/main/java/com/pocketagent/`: Room (4 entities/DAO), `ProjectRepository`+Hilt, ekrany projects/chat/terminal (Compose), `AgentLoop` stub, `TerminalManager`+stub PTY. **Zbudowane i uruchomione na telefonie** (2026-12-02): działa ekran projektów + FAB. Poprawione: AGP 8.13.2 + Gradle wrapper 9.5.0, `material:1.12.0`, res (ikony/strings/theme).

## TODO (następne kroki w kolejności)

1. **Prawdziwy AgentLoop** (F-05): kontekst → Anthropic SSE → tool calls → Room. Zacznij od 4 narzędzi: read_file, write_file, list_dir, grep.
2. **EncryptedSharedPreferences na klucze API** (F-04) — przed prawdziwym LLM.
3. **Persystencja czatu** — wiadomości z `ChatViewModel` do Room (`messages` table).
4. **Spike 1 dzień:** `android-pty` vs `termux-terminal-emulator` → decyzja, podmień `StubTerminalSession` (SPEC §10 pkt 4).
5. **F-Droid Ready Pack** równolegle: metadata, reproducible CI, PR do fdroiddata.

## Zainstalowane skille (dostępne w ~/.agents/skills/)

design-mobile-apps, testing-setup, jetpack-compose-performance, migrate-xml-views-to-jetpack-compose, android-intent-security, android-permissions-security, android-jni-security, brainstorming-with-explorer-challenger-teams, brainstorm-ideas-existing, product-requirements, ux-specification, no-ai-design-slop

## Uwagi techniczne

- minSdk 26, targetSdk 35, Kotlin 2.1, Compose BOM 2024.12, Hilt 2.54, Room 2.6.1 — patrz `gradle/libs.versions.toml`
- Paczka `com.pocketagent`, appId `com.pocketagent`
- Klucze API tylko w EncryptedSharedPreferences (F-04) — jeszcze nie zaimplementowane
