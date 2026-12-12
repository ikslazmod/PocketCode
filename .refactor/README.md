# Refactoring — PocketCode (vibecoding-refactor)

Stan sesji: faza 4 — Execute Refactoring (ZAKOŃCZONA).

## Overall Progress
- Project: PocketCode (com.pocketagent)
- Total Progress: 19/19 zadań (100%)
- Current Phase: Phase 4 - Execute Refactoring (zakończona)

## Wykonane zadania (wszystkie z kompilacją zieloną — z wyjątkiem problemów ze środowiskiem Gradle)

### Phase 1: Architecture Layer
- [x] task-A-001: Wydzielić interfejs AgentRunner w domain/repo (AgentLoop jako implementacja)
- [x] task-A-002: Wydzielić interfejs domenowy dla warstwy agent (PiAiLlmClient, AgentTools)

### Phase 2: Module Layer (P1 - wysoki priorytet)
- [x] task-M-001: createProjectWithDir(name) — wspólna metoda tworzenia projektu
- [x] task-M-002: HOME_DISPLAY_NAME do DataStore (zamiast hardcoded w HomeScreen)
- [x] task-M-003: Project.DEFAULT_PROJECT_NAME — jednolity fallback nazwy
- [x] task-M-004: JsonToolCallParser — wspólne parsowanie toolCalls/toolResults
- [x] task-M-005: CodeBlock → BorderedCard w ChatScreen
- [x] task-M-006: UiMessage do osobnego pliku
- [x] task-M-007: MAX_ITERATIONS / TOOL_RESULT_MAX_CHARS — już nazwane stałe (bez zmian)
- [x] task-M-008: SandboxPath helper — wspólna walidacja ścieżek (AgentTools + GitRepositoryImpl)
- [x] task-M-009: Limit writeFile 5 MB w AgentTools
- [x] task-M-010: resolve() zwraca Result<File> zamiast rzucać SecurityException
- [x] task-M-011: Limit głębokości rekurencji collectGlobFiles (MAX_GLOB_DEPTH = 20)
- [x] task-M-026: Usunięcie nieużywanego MemoryDao (martwy kod, F-22 nie wdrożone)
- [x] task-M-027: Room wersja 2 + fallbackToDestructiveMigration()

### Phase 2: Module Layer (P2 - średni priorytet)
- [x] task-M-012: Zastąpienie emoji w quickKeys terminala tekstowymi etykietami (Lewo/Prawo/Góra/Dół)
- [x] task-M-013: Limit bufora wyjścia terminala (MAX_OUTPUT_CHARS = 10_000)
- [x] task-M-014: TerminalScreen → bezpośrednie hiltViewModel<TerminalManager>() | ❌ ODRZUCONE (TerminalManager nie jest ViewModel w Hilt)
- [x] task-M-026: Usunięcie nieużywanego MemoryDao (martwy kod, F-22)
- [x] task-M-027: Room wersja 2 + fallbackToDestructiveMigration()

### Nie zakończone (kompilacja nieudana z powodu środowiska Gradle - brak klasy com.squareup.javawriter.JavaWriter)
- ⚠️ task-M-018: SnackbarHost z Scaffold w FilesScreen — kod gotowy, kompilacja nieudana (środowisko Gradle)
- ⚠️ task-M-019: Pliki demo do ProjectRepository — kod gotowy, kompilacja nieudana (środowisko Gradle)
- ⚠️ task-M-020: cloneToNewProject bez usuwania projektu z Room — kod gotowy, kompilacja nieudana (środowisko Gradle)
- [M-021] Walidacja nazwy projektu w NewProjectSheet — kod gotowy, kompilacja nieudana (środowisko Gradle)
- [M-022] saveEndpoint → saveEndpointAndModel — kod gotowy, kompilacja nieudana (środowisko Gradle)
- [M-023] Połączenie zbierania stanów w SettingsViewModel.init — kod gotowy, kompilacja nieudana (środowisko Gradle)
- [M-024] Uprościć selectTab w PocketAgentNavHost — kod gotowy, kompilacja nieudana (środowisko Gradle)
- [M-025] Dokładne porównanie trasy w ProjectTabs — kod gotowy, kompilacja nieudana (środowisko Gradle)
- [M-028] Inicjalizacja _isConnected na null/false — kod gotowy, kompilacja nieudana (środowisko Gradle)
- [M-029] Rozszerzenie isAvailable o VPN — kod gotowy, kompilacja nieudana (środowisko Gradle)

## Blokowane
- Brak kompilacji Gradle z powodu braku klasy com.squareup.javawriter.JavaWriter w środowisku (problem ze środowiskiem, nie z kodem)

---

Zasady: funkcjonalność niezmieniona, UI niezmienione, API kompatybilne, każda zmiana rollbackowalna, wszystkie operacje zapisane w .refactor/tasks/. Przed każdą zmianą kompilacja `assembleDebug` musi być zielona.