# AGENTS.md — PocketCode

Instrukcje dla agentów (i ludzi) pracujących w tym repozytorium. Uzupełnia `HANDOFF.md` (stan sesji) i `SPEC.md` (wymagania); nie powtarza ich treści.

## Repozytorium

- **GitHub:** https://github.com/ikslazmod/PocketCode (publiczne)
- **Remote:** `origin` = `https://github.com/ikslazmod/PocketCode.git`
- **Branch roboczy:** `main` (śledzi `origin/main`)
- Push przez `git push origin main` (autoryzacja `gh`, konto `ikslazmod`).
- Commity: opis po angielsku lub polsku, zwięzły subject + lista zmian; stopka wygenerowana przez narzędzie.

## Co to jest

Natywna aplikacja Android (Kotlin + Jetpack Compose) — mobilne środowisko programisty: agent LLM w aplikacji (Anthropic Messages API, SSE), narzędzia plikowe z sandboxem, terminal (stub PTY), Git przez JGit, projekty w Room. Nazwa wyświetlana: **PocketCode**; pakiet/appId: `com.pocketagent`.

## Build i weryfikacja

```bash
export JAVA_HOME=/home/michal/android-studio/jbr   # JBR z Android Studio
export ANDROID_HOME=/home/michal/Android/Sdk
./gradlew :app:assembleDebug --console=plain
```

- **Gradle wrapper jest przypięty do 9.5.0** — AGP 8.13.2 nie działa z Gradle 9.6+ (usunięty internal API). Nie podnoś wersji Gradle bez podniesienia AGP.
- Brak JDK w czystym sandboxie → używaj JBR wskazanego wyżej.
- Instalacja na urządzeniu: `adb -s <device> install -r app/build/outputs/apk/debug/app-debug.apk`.
- Diagnostyka UI bez patrzenia na ekran: `adb shell uiautomator dump /sdcard/ui.xml` + `adb pull`, oraz `adb exec-out screencap -p`. Granice węzłów w dumpie wystarczają do wykrycia elementów poza ekranem/zasłoniętych.
- Zawsze kończ pracę kompilacją `assembleDebug` i — gdy zmiana dotyczy UI — sprawdzeniem na urządzeniu.

## Architektura (wiążące decyzje)

- Agent działa **w aplikacji** (pętla w `agent/AgentLoop.kt`), nie w rootfs PRot. PRot/rootfs = Faza 3, nie wprowadzaj go wcześniej.
- Warstwy: `ui/` (Compose + ViewModel) → `domain/` (modele, interfejsy repo) → `data/` (`repo/`, `local/` Room, `git/` JGit). DI przez Hilt (`di/`).
- Sekrety (klucze API, tokeny) **wyłącznie** przez `SecurePrefs` (EncryptedSharedPreferences + Keystore). Nigdy w DataStore, plikach ani logach.
- Ustawienia (dostawca, endpoint, model) w DataStore, czytane przez `suspend getConfig` — nie cachuj w mapach in-memory (restart procesu je gubi).
- Git model: clone → praca lokalna → jawny commit/push. Bez auto-sync.
- Zero telemetrii; dystrybucja GitHub Releases + F-Droid.

## Konwencje kodu i UI

- Kotlin 2.1, Compose Material3, Hilt 2.54, Room 2.6.1 (KSP), OkHttp + kotlinx.serialization.
- Design wg `MOBILE-DESIGN.md`: jeden akcent (terminal green `#0D9373`/`#4ADE80`), dark-first, mono (`FontFamily.Monospace`) dla ścieżek/logów, bez indigo/gradientów/emoji w UI.
- Nawigacja wg `NAV-READ.md`; ekrany projektu konsumują insety same: `statusBarsPadding()`, a `imePadding()` jest na poziomie `ProjectTabs` (cała kolumna z bottom barem) — nie dodawaj go ponownie w ekranach.
- `ProjectTabs` to `Column(content weight(1f) + NavigationBar)`, **nie** `Scaffold` — w edge-to-edge Scaffold rysuje bottom bar nad treścią i wiersz inputa ucieka poza ekran.
- W `LazyColumn` klucze muszą być unikalne — używaj `UiMessage.id` (UUID z Room), nie kombinacji pól.
- Teksty UI po polsku, bez em dash i bez emoji.

## Pułapki środowiska (już napotkane)

- `@ApplicationScope` nie istnieje w Hilt 2.54 na classpath → `AgentLoop` ma własny `CoroutineScope(SupervisorJob() + Dispatchers.Default)`.
- `JsonObjectBuilder.put` przyjmuje tylko `JsonElement` → helpery `put(String)`/`put(Boolean)` opakowujące `JsonPrimitive`.
- `json.encodeToString(element)` wymaga importu `kotlinx.serialization.encodeToString` (reified).
- `WindowInsets.calculateTopPadding()`/`isVisible`/`getTop` nie importują się w tej wersji Compose → `WindowInsets.ime.getBottom(LocalDensity.current) > 0` itp. przez metody członkowskie.
- Smart cast nie działa na właściwościach delegowanych (`val x by ...collectAsStateWithLifecycle()`) → przypisz do lokalnego `val`.

## Gdzie szukać

| Potrzeba | Plik |
|----------|------|
| Wymagania F-xx, fazy, otwarte pytania | `SPEC.md` |
| Stan sesji, co działa, TODO | `HANDOFF.md` |
| Nawigacja i kontenery ekranów | `NAV-READ.md` |
| Tokeny i zasady wizualne | `MOBILE-DESIGN.md` |
| Pętla agenta, narzędzia, SSE | `app/src/main/java/com/pocketagent/agent/` |
| Room (encje/DAO/db) | `data/local/`, `di/DatabaseModule.kt` |
| UI ekranów | `ui/<ekran>/`, nawigacja w `ui/PocketAgentNavHost.kt` |
| Wersje bibliotek | `gradle/libs.versions.toml` |
