# Nav Read — PocketCode (Navigation Compose)

**Data:** 2026-12-02
**App kind:** narzędzie deweloperskie (agent kodujący + edytor + terminal) — solo dev, Android only, minSdk 26.
**Platform posture:** natywny Android, gesty systemowe, Android Back = wstecz po stosie.

---

## 1. Jobs-to-be-done (przed kontenerami)

| # | Destynacja / zadanie | Częstotliwość |
|---|---------------------|---------------|
| 1 | Lista projektów (start) | za każdym razem |
| 2 | Czat z agentem w projekcie | bardzo często |
| 3 | Pliki projektu (przeglądarka + edytor) | często |
| 4 | Terminal PTY | często |
| 5 | Ustawienia (LLM, GitHub, wygląd) | rzadko |
| 6 | Tworzenie projektu (pusty / z GitHuba / demo) | przy nowym projekcie |
| 7 | Podgląd pliku / diff zmian agenta | często w sesji |

## 2. Drzewo tras (Compose Navigation)

```
NavHost (startDestination = "projects")
├── projects                    [tab root]   lista projektów + FAB "+" + ⚙ settings
├── project/{projectId}         [bottom-nav root inside project] — 3 zakładki:
│   ├── chat/{projectId}        [tab]         czat z agentem (F-01..F-08)
│   ├── files/{projectId}       [tab]         przeglądarka plików + edytor (F-52)
│   │   └── file/{projectId}/{path}  [push]  edytor pojedynczego pliku
│   └── terminal/{projectId}    [tab]         terminal PTY + quick-keys (F-80..F-86)
│       └── (sesje terminala = stan w TerminalManager, nie osobne trasy)
├── new-project                 [modal/sheet] wybór: pusty / z GitHuba / demo (F-51, F-54)
├── diff/{projectId}/{sessionId} [sheet]       podgląd diff przed akceptacją (F-07)
├── preview/{projectId}/{path}  [push]        podgląd Markdown Compose-native (F-53)
└── settings                    [push]        dostawca LLM, GitHub, terminal, wygląd
```

## 3. Decyzje kontenerów (drzewo decyzyjne, pierwszy pasujący)

| Ekran | Kontener | Uzasadnienie |
|-------|----------|--------------|
| `projects` | **tab root / start** | główny punkt startowy, zawsze pierwszy |
| `project/{id}` (chat/files/terminal) | **bottom navigation 3 zakładki** | 3 równorzędne, częste destynacje w kontekście projektu — klasyczny bottom nav, max 2 tapy do każdego |
| `file/...` edytor | **push** | wejście z listy plików, back wraca do listy |
| `new-project` | **bottom sheet (modal)** | zadanie create, nie destynacja — sheet nad listą projektów |
| `diff/...` | **bottom sheet** | akceptacja/odrzucenie zmian agenta — sheet, nie pełny ekran |
| `preview/...` | **push** | podgląd pliku, back do pliku/listy |
| `settings` | **push** | rzadka destynacja, back wraca do projektu |

## 4. Punkty wejścia (entry points)

- Launcher → `projects`
- FAB "+" na `projects` → sheet `new-project`
- ⚙ na `projects` → push `settings`
- Tap projekt → `project/{id}` (domyślnie zakładka `chat`)
- Agent proponuje zmiany → sheet `diff/{projectId}/{sessionId}`
- Share-in / open-with (F-55) → `file/{projectId}/{path}` (intent-filter)
- Deep link `github.com/...` (F-17) → `new-project` z prefill repo

## 5. Android Back

- Standardowy: back = popBackStack. Wyjątek: na `projects` back wychodzi z apki (domyślne).
- Sheet (new-project, diff): back zamyka sheet.
- Brak niestandardowych wyjątków BackHandler.

## 6. Max-taps

- Dowolny ekran główny (chat/files/terminal): ≤ 2 tapy z `projects`.
- Ustawienia: 2 tapy (⚙ → settings). Akceptowalne dla rzadkiej destynacji.

## 7. Zmiany względem obecnego kodu (DIFF)

| Obecnie | Propozycja | Uwaga |
|---------|-----------|-------|
| `chat/{projectId}` osobna trasa | zakładka w `project/{projectId}` | zmiana struktury NavHost |
| `files`, `terminal` osobne trasy bez projectId | zakładki `files/{projectId}`, `terminal/{projectId}` | terminal potrzebuje projectId (workingDir) |
| `settings` push z projects | bez zmian | OK |
| brak `new-project`, `diff`, `preview` | dodać jako sheet/push | nowe ekrany |

**Status:** ✅ ZAIMPLEMENTOWANE 2026-12-02 — NavHost przebudowany na powyższe drzewo (bottom-nav 3 zakładki w `project/{id}`, FAB → `new-project`, ⚙ → `settings`).
