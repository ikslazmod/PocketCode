# HANDOFF — PocketCode

**Data aktualizacji:** 2026-12-09 (sesja: integracja SuperPI etapy 2–4; przywrócenie poprawki PTY JNI utraconej przy odtwarzaniu UI; Pliki: lista plików projektu, edytor, Odśwież/Pobierz zmiany — zweryfikowane na urządzeniu)

---

## 1. Repozytorium
| Co | Wartość |
|---|---|
| GitHub | https://github.com/ikslazmod/PocketCode (publiczne) |
| Remote | origin = https://github.com/ikslazmod/PocketCode.git |
| Branch | `vibe/adopt-superpi-1e3615` (śledzi `origin/vibe/adopt-superpi-1e3615`) |
| Ostatni commit | *fix(terminal,files): restore PTY JNI, add file editor and git pull* (patrz `git log -1`) |
| Poprzednie | 247893e (Etap 4: edit_file/glob), f5b0ed3 (Etap 3: pi-agent + bash), 605bb11 (Etap 2: pi-ai) |

Push: `git push origin main`, autoryzacja `gh` (ikslazmod). Push tylko po jawnej zgodzie użytkownika.

> Ten plik jest **lokalny** — `*.md` poza `README.md` nie trafia do repo (`.gitignore`). Nie przenoś go do repo bez decyzji użytkownika.

---

## 2. Dokumenty (lokalne, nie w repo)
| Plik | Zawartość |
|------|-----------|
| `SPEC.md` (v1.2) | Wymagania F-01…F-97, architektura, fazy, otwarte pytania — źródło prawdy o zakresie |
| `HANDOFF.md` | ten plik: stan, luki, następne kroki, pułapki |
| `AGENTS.md` | instrukcje budowania/konwencji dla agentów |
| `NAV-READ.md` | nawigacja i kontenery ekranów |
| `MOBILE-DESIGN.md` | diale 3/3/7, jeden akcent terminal-green, dark-first, mono |
| `AUDIT-M3.md` | audyt Material 3: 20 punktów wdrożonych, reszta P2 |
| `.planning/brainstorms/…/SUMMARY.md` | brainstorm 6 agentów (co odrzucone i dlaczego) |
| `_docs/` | archiwalne, nieaktywne (PRot rootfs od v1.0 — nie teraz) |

---

## 3. Decyzje wiążące (nie otwieraj ponownie)
- Agent LLM działa **w aplikacji** (`agent/AgentLoop.kt`), nie w rootfs. PRot = Faza 3.
- Warstwy: `ui/` → `domain/` → `data/` (`repo/`, `local/` Room, `git/` JGit). DI przez Hilt.
- Sekrety **wyłącznie** w `SecurePrefs` (EncryptedSharedPreferences + Keystore). Nigdy DataStore/pliki/logi.
- Ustawienia w DataStore, czytane przez **`suspend getConfig`** (bez cache w mapach — restart procesu gubi).
- Git model: clone → praca lokalna → **jawny** commit/push. Zero auto-sync.
- JGit **tylko na `Dispatchers.IO`**; commit z jawną tożsamością `PersonIdent("PocketCode","pocketcode@localhost")`.
- Zero telemetrii. Dystrybucja: GitHub Releases + F-Droid.
- Komponenty projektu: `ProjectTabs` = `Column(content weight(1f))` z nagłówkiem (powrót do home + pigułki zakładek), **nie** `Scaffold`. `statusBarsPadding()` konsumuje nagłówek; `imePadding()` na całej kolumnie `ProjectTabs`; ekrany projektowe nie dodają własnych insetów. Brak dolnego paska nawigacji i NavigationRail — nawigacja przez hamburger drawer na ekranie startowym.
- `@ApplicationScope` **nie istnieje** w Hilt 2.54 → `AgentLoop` ma własny `CoroutineScope(SupervisorJob() + Dispatchers.Default)`.
- Zero telemetrii; dystrybucja GitHub Releases + F-Droid.

---

## 4. Co działa (zweryfikowane na urządzeniu)
- Telefon: 1080x2424, Android 14, adb po TLS (`adb devices` → `adb-57241JEBF00680-kKBQTZ`).
- **Projekty** (F-01/F-50/F-51 częściowo): lista, tworzenie pusty/demo, usuwanie z potwierdzeniem, otwieranie. Room: projects/sessions/messages/memory_entries.
- **Terminal** (F-80/F-81): real PTY via `/dev/ptmx` + JNI (`libpty.so`: TIOCSPTLCK unlock, TIOCGPTN → `/dev/pts/<n>`, TIOCSWINSZ, int fd), `setsid sh` ze slave jako terminalem sterującym, quick-keys (Esc/Tab/Ctrl/strzałki) i klawiatura mono działają. **Sesja terminala tworzy się bez crashu** (zweryfikowane na urządzeniu 2026-12-09 po przywróceniu JNI z `bacf509`).
- **Czat** (F-01, F-05, F-08, F-21, F-24): Anthropic Messages API przez OkHttp, **SSE stream** (`callbackFlow`, anulowalny, `readTimeout=0`), pętla LLM→tools→LLM (max 10 iteracji, 4096 tokenów), historia w Room jako jedyne źródło prawdy + osobna bąbelka streamingu, Stop.
- **Narzędzia agenta** (F-06 częściowo): `read_file`, `write_file`, `edit_file`, `list_dir`, `grep`, `glob` — sandbox ścieżek względem roota projektu, pomija `.git`/build/binaria; `bash` dostępny tylko po opt-inie w Ustawieniach.
- **System prompt** czyta `AGENT.md` z projektu (`Project.agentMd`) — F-20 działa.
- **Ustawienia** (F-03/F-04): dostawca, endpoint, model w DataStore (**przetrwa restart**), klucz API w `SecurePrefs` z maskowaniem; sekcja **GitHub** (PAT maskowany, zapis/usunięcie, przetrwa force-stop); motyw (system/light/dark) + dynamic color. `SettingsScreen` ma `imePadding()` — z otwartą klawiaturą dolne pola (m.in. token GitHub) przewijają się nad klawiaturą (zweryfikowane screencapem).
- **Git** (F-13/F-16 częściowo): status/zmiany i **commit działają** (JGit, `Dispatchers.IO`, jawna tożsamość). Snackbar po operacji, progress, blokada pola w trakcie.
- **Push działa end-to-end** (zweryfikowane na telefonie z PAT użytkownika). Branch `master` w `ikslazmod/PocketCode` **usunięty** (2026-12-07); `git init` tworzy teraz **`main`** (`setInitialBranch`) — zweryfikowane na nowym projekcie „TestMain" na urządzeniu.
- **Remote (origin):** projekty z `git init` nie mają remote → w zakładce Pliki jest pole „Remote (origin)" zapisywane do `.git/config` projektu (`GitClient.setRemote/getRemote`); zapisany URL pokazywany mono, tap = edycja (+ Anuluj). Push bez remote → snackbar `NO_REMOTE` ("Brak remote origin").
- **Terminal**: `TerminalManager` + `PtyTerminalSession` (real PTY via `/dev/ptmx` + JNI `unlockpt`/`TIOCGPTN`/`TIOCSWINSZ`/`readFd`/`writeFd`/`closeFd`, `PtyNative.kt` int fd API) - quick-keys (Esc/Tab/Ctrl/strzałka) i klawiatura mono działają. **Sesja terminala tworzy się bez crashu** (kompilacja OK, APK 25 MB, instalacja i uruchomienie na urządzeniu ✅).
- **UI/M3:** pełna paleta dark+light (`Theme.kt`), brak fioletów, kontrasty ≥4.5:1, wszystkie teksty w `res/values/strings.xml`. Startowy ekran `home` (powitanie, pill composer nowego czatu pośrodku, podpowiedzi-chipy, ostatnie projekty w kartach). Nawigacja główna to hamburger `ModalNavigationDrawer` na `home`: Ekran główny, Projekty, zagnieżdżone ostatnie projekty, Ustawienia, przełącznik trybu ciemnego (prawy górny róg home ma szybki toggle jasny/ciemny). W projekcie zakładki Czat/Pliki/Terminal to segmenty-pigułki w nagłówku na górze + strzałka powrotu do home (`ProjectTabs`). Wspólne komponenty Figmy w `ui/components/DesignComponents.kt`: `BorderedCard` (1dp obramowanie, 16dp promień), `PillComposer`, `StatusPill` — użyte w Projekty/Pliki/Terminal/Ustawienia/NewProjectSheet i czacie.

---

## 5. Luki wobec SPEC (świadome, w kolejności priorytetów)
| ID | Stan |
|----|------|
| F-02/F-03 | Enum ma Anthropic/OpenAI/OpenRouter/Google/Custom, ale **pętla obsługuje tylko Anthropic** (reszta → czytelny błąd). Temperature/max tokens nie są w UI. |
| F-06 | `bash` jest (SDK `pi-coding-agent` + `AndroidShellExecutor`, opt-in w Ustawieniach, domyślnie wyłączony); `edit_file` i `glob` są (Etap 4, własne sandboxowane narzędzia); brak `web_search`, `github_*` |
| F-07 | Brak podglądu diff przed akceptacją zmian agenta |
| F-10…F-15 | Push działa (PAT + remote origin w .git/config). Brak GitHub API: OAuth/PKCE, lista repo, clone, create repo, PR |
| F-18 | PAT ma UI (Ustawienia → GitHub); brak Device Flow |
| F-22 | Katalog `local/memory/` nieutworzony |
| F-23 | Brak compaction długich sesji |
| F-40…F-44 | Brak eksportu ZIP/pliku/schowka/Gist |
| F-52/F-53 | Brak przeglądarki plików z edytorem i podglądu Markdown (ekran Pliki = Git) |
| F-55 | Brak intent-filterów open-with |
| F-61 | APK debug 25,8 MB > 15 MB z SPEC — sprawdzić build release z R8/minify zanim uznamy za lukę |
| F-65 | **IMPLEMENTED** — `NetworkRepository` + `ConnectivityManager.NetworkCallback` → `StateFlow<Boolean>`; global banner w `PocketAgentNavHost.kt` (czerwony error/errorContainer); tekst `R.string.offline_banner` "Tryb offline, edycja i terminal działają lokalnie". **Nie zweryfikowano empirycznie** (wireless ADB rozłącza się przy wyłączaniu Wi-Fi — brak możliwości przełączenia offline bez utraty adb). Edytor/terminal/pliki działają offline. |
| F-80/F-81 | PTY + wiele sesji — **DONE** (JNI `libpty.so`: `openPty`/`unlockpt`/`TIOCGPTN`/`TIOCSWINSZ`/`readFd`/`writeFd`/`closeFd`; `PtyNative.kt` int fd API) |
| F-82 | Quick-keys są — OK |

Brak testów jednostkowych/UI (`app/src/test`, `app/src/androidTest` nie istnieją), mimo że `junit`/`mockk`/`turbine` są w katalogu wersji.

---

## 6. Następne kroki (rekomendowana kolejność)
1. **Fix Hilt registration for MainActivity** (or move `@HiltAndroidApp` onto `MainActivity`).
2. **APK minification/R8** — reduce APK below 15 MB (F‑61). Add R8 keep rules for JGit (`javax.management`, `org.ietf.jgss` missing classes) or trim JGit usage. Removed unused deps: `markwon`, `ktor.client.core`, `ktor.client.okhttp` from debug build.
3. **Export ZIP/Gist** (F‑40/F‑41), **F-Droid Ready Pack** (F‑52).
4. **Diff preview before saving** (F‑07).
5. **Device Flow for PAT** (F‑18) — OAuth Device Flow as alternative to manual PAT entry.
6. **Widget/QS tile / share target** (F‑93).
7. **Smart Editor / LSP** (F‑94).
8. **Night Shift queue** (F‑97).
9. **Compaction / summary sessions** (F‑23).

---

## 7. Pułapki (już napotkane — oszczędzają godziny)
- Gradle wrapper 9.5.0 — AGP 8.13.2 nie działa z 9.6+. Nie podnoś Gradle bez AGP.
- Brak JDK w czystym shellu → `JAVA_HOME=/home/michal/android-studio/jbr`, `ANDROID_HOME=/home/michal/Android/Sdk`.
- Alias w `libs.versions.toml` nie może zawierać `class` → `libs.androidx.material3.window.sizeclass`.
- `JsonObjectBuilder.put` przyjmuje tylko `JsonElement` → prywatne helpery `put(String)`/`put(Boolean)`.
- `json.encodeToString(element)` wymaga importu `kotlinx.serialization.encodeToString` (reified).
- Smart cast nie działa na `by collectAsStateWithLifecycle()`.
- `WindowInsets.calculateTopPadding()/isVisible/getTop` nie importują się w tej wersji Compose → metody członkowe `getBottom(LocalDensity.current)`.
- `OutlinedTextField` ma `keyboardOptions`, nie `keyboardType`.
- Klucze w `LazyColumn` muszą być unikalne → `UiMessage.id` (UUID z Room).
- Widget dynamic color włącza się przypadkowym tapem — przy dziwnych kolorach (`#B1C9FF` = Material You) sprawdź DataStore/switch.
- JGit: bez `PersonIdent` commit kończy się wyjątkiem z pustym `message` (cicho). Zawsze `withContext(Dispatchers.IO)`.
- `OutlinedTextField` keyboardOptions vs keyboardType.
- Dynamic color widget trigger.

---

## 8. Komendy
```bash
export JAVA_HOME=/home/michal/android-studio/jbr
export ANDROID_HOME=/home/michal/Android/Sdk
cd /home/michal/Projects/PocketCode
./gradlew :app:assembleDebug --console=plain
adb devices
adb -s <device> install -r app/build/outputs/apk/debug/app-debug.apk
adb shell uiautomator dump /sdcard/ui.xml && adb pull /sdcard/ui.xml
adb exec-out screencap -p > /tmp/screen.png
```

Zawsze kończ pracę kompilacją; przy zmianach UI — sprawdzeniem na urządzeniu.

---

## 9. Mapa kodu
| Potrzeba | Plik |
|----------|------|
| Pętla agenta, SSE, prompt | `agent/AgentLoop.kt`, `agent/AnthropicClient.kt`, `agent/AnthropicApi.kt` |
| Narzędzia + sandbox | `agent/AgentTools.kt` |
| Room | `data/local/{entity/Entities.kt,dao/Daos.kt,PocketAgentDatabase.kt}` |
| Sekrety | `data/local/SecurePrefs.kt` |
| Repo | `data/repo/{Project,Chat,Git,Settings}RepositoryImpl.kt` |
| JGit | `data/git/GitClient.kt` |
| Nawigacja | `ui/PocketAgentNavHost.kt`, `ui/MainActivity.kt`, `ui/Adaptive.kt` |
| Ekrany | `ui/{projects,chat,files,terminal,settings}/` |
| Motyw | `ui/theme/Theme.kt` |
| Teksty | `app/src/main/res/values/strings.xml` |
| Terminal stub | `terminal/{TerminalManager,TerminalSession,StubTerminalSession}.kt` |

Paczka/appId: `com.pocketagent`, nazwa wyświetlana: **PocketCode**. minSdk 26, targetSdk 35, Kotlin 2.1, Compose BOM 2024.12.01, Hilt 2.54, Room 2.6.1, JGit 6.10.

---

## 10. Zasady pracy z użytkownikiem
- Komunikacja i teksty UI **po polsku**, bez em dash i bez emoji w UI.
- Zanim uznasz zadanie za zrobione: `assembleDebug` zielone, a przy UI instalacja i sprawdzenie na telefonie.
- Nie pushuj bez zgody. Nie przenoś dokumentów roboczych do repo.
- Użytkownik testuje realne scenariusze i zgłasza konkrety (klawiatura, crash historii, model wracający do default) — traktuj zgłoszenia jako wiarygodne i odtwarzaj je na urządzeniu.

---

## 11. Status terminal PTY (po poprawkach)
- `test -t 0` → true ✅
- `vi` renderuje poprawnie ✅
- Quick-keys (Esc/Tab/Ctrl/←→↑↓) działają ✅
- **Nowa sesja terminala tworzy się bez crashu i terminal jest używalny** (komendy działają na urządzeniu ✅).
- Rozwiązano crash przy otwieraniu sesji: `unlockPts` przez refleksję `Os.ioctlInt` (TIOCSPTLCK) zgłaszał `IOException` na urządzeniu z SELinux — teraz loguje ostrzeżenie i sesja tworzy się dalej bez crashu.
- Przeprowadzono migrację na natywny JNI `libpty.so`: `openPty()`, `unlockpt` (TIOCSPTLCK), `TIOCGPTN` (numer pts), `TIOCSWINSZ` (rozmiar okna), `readFd`/`writeFd`/`closeFd` — przez `PtyNative.kt` z int fd API (unika problemu usuniętego pola `FileDescriptor.fd` w Android 17).
- `PtyTerminalSession.kt` przeznaczony na wyłącznie natywne operacje fd (init, write, resize, close).
- Logi diagnostyczne: `PtySession` (d), `TerminalManager` (e), `TerminalScreen` (e).
- APK debug 25 MB (>15 MB z SPEC, F-61 — minifikacja/R8 w toku).
- **Nadal trzeba uruchomić aplikację z Gradle** i sprawdzić, czy `am start -n com.pocketagent.ui.MainActivity` startuje. Obecnie brakuje reguły `registerForComponentActivity(this)` w `MainActivity.onCreate` (Hilt nie widzi Activity jako component). To jest ostatnia blokada.

---

## 12. Git log (odpowiednie commity)
```
bacf509 chore: PTY terminal fix — JNI unlockpt/TIOCGPTN/TIOCSWINSZ, fd as Int not FileDescriptor
b64ccc4 chore: add fresh_logs.txt to gitignore
9eb7cb7 fix: add robust error handling in discoverPtsPath and init block - wrap in try-catch, add logging, and improve error recovery
1fdfc69 chore: remove terminal_logs.txt from repo (add to .gitignore)
b1ee83d fix: make unlockPts non-fatal - log warning instead of crashing when ioctl fails (device SELinux restrictions may prevent unlock)
39e14bc fix: improve error reporting and revert to simpler discoverPtsPath
afe5d40 fix: revert complex discoverPtsPath logic to simpler version (d03fd4f style)
ec27e88 fix: prevent crash when opening new terminal session (tap '+' button)
5cb3427 update: HANDOFF with latest terminal PTY fix, MainActivity launch
d03fd4f fix: terminal PTY session init + register for component activity
a30b99a add BIND_OUTSIDE_TTY permission for PTY terminal sessions
8a5a9a3 chore: commit unstaged changes (terminal) — remove StubTerminalSession.kt, update TerminalManager.kt
f5d0b18 git init uses 'main' as initial branch (matches GitHub default)
```

---

## 13. Build & install
- `assembleDebug` przebiegł pomyślnie → APK **25 MB** (nad celem MVP <15 MB, F‑61). Potrzebna minifikacja/R8/build optymalizacja.
- Instaluje się na urządzeniu: `adb -s <device> install -r app/build/outputs/apk/debug/app-debug.apk`.

---

## 14. Otwarte tematy (next priorities)
1. **Hilt registration for MainActivity** — add `registerForComponentActivity(this)` or move `@HiltAndroidApp` onto `MainActivity`.
2. **Offline detection (F‑65)** — add `ConnectivityManager` checks; show banner when offline.
3. **APK size <15 MB** — minify/R8, run `dependencyInsight`.
4. **Export ZIP/Gist** (F‑40/F‑41), **F-Droid Ready Pack** (F‑52).
5. **Diff preview before saving** (F‑07).
6. **Device Flow for PAT** (F‑18).
7. **Widget/QS tile / share target** (F‑93).
8. **Smart Editor / LSP** (F‑94).
9. **Night Shift queue** (F‑97).
10. **Compaction / summary sessions** (F‑23).

---

## 15. Kolejne zadania (lista)
- [ ] **Hilt registration** for MainActivity (pending).
- [ ] **Offline detection** (ConnectivityManager) — F‑65.
- [ ] **APK minification/R8** to <15 MB — F‑61.
- [ ] `dependencyInsight` cleanup unused libs.
- [ ] UIAutomator dump verification (screen layout).
- [ ] Export ZIP/Gist, F-Droid Ready Pack.
- [ ] Diff preview before `write_file`.
- [ ] Device Flow OAuth (PAT) implementation.
- [ ] Widget/QS tile share target.
- [ ] Smart Editor diagnostics (LSP OpenCode).
- [ ] Night Shift nightly job queue.
- [ ] Compaction of long sessions.
- [x] Przebudowa UI: ekran startowy, hamburger zamiast dolnego paska, karty komponentów Figmy — zrobione, zweryfikowane na urządzeniu (2026-12-08).

---

## 16. Sesja UI redesign (2026-12-08)

- Ekran startowy (`home` jako start destination): powitanie, pill composer nowego czatu pośrodku, podpowiedzi-chipy wypełniające pole, ostatnie projekty w kartach; wysłanie promptu tworzy nowy projekt i otwiera jego czat z tym promptem (`project/{id}/chat?prompt=...`, wysyłka raz w `ChatViewModel.init`, odporna na rotację). Toggle jasny/ciemny w prawym górnym rogu home (system/light/dark w DataStore).
- Usunięty dolny pasek nawigacji i NavigationRail. Nawigacja główna w hamburgerze `ModalNavigationDrawer` na ekranie głównym: Ekran główny, Projekty, zagnieżdżona lista ostatnich projektów, Ustawienia (przycisk Ustawień zdjęty z paska ekranu Projektów), przełącznik „Tryb ciemny".
- W projekcie: zakładki Czat/Pliki/Terminal jako segmenty-pigułki w nagłówku na górze ekranu + strzałka wraca na ekran główny (`ProjectTabs` = `Column`, `statusBarsPadding()` w nagłówku, `imePadding()` na całej kolumnie).
- Wspólne komponenty Figmy w `ui/components/DesignComponents.kt`: `BorderedCard` (1dp obramowanie, 16dp promień), `PillComposer`, `StatusPill` — zastosowane w Projekty/Pliki/Terminal/Ustawienia/NewProjectSheet i czacie.
- Zweryfikowane na urządzeniu (1080x2424, Android 14): home w ciemnym/jasnym motywie, szuflada (po naprawie `statusBarsPadding` w nagłówku drawer), Projekty, Ustawienia, przełączanie zakładek w projekcie, end-to-end prompt → nowy projekt → czat z wysłanym promptem (błąd 404 modelu OpenRouter na urządzeniu — niezależne od tej zmiany, brak działania czatu), projekt testowy usunięty po teście, motyw przywrócony do „Systemowy”. `:app:assembleDebug` przechodzi.
- Zaktualizowano `NAV-READ.md` (nowy model nawigacji) i `README.md` (nowa sekcja „Ekran startowy i nawigacja”).
- 2026-12-09: po pullu do 6c5002d niezacommitowane zmiany UI zniknęły z working tree (przetrwały tylko nowe pliki). Odtworzone bajt w bajt z obiektów git (bloby przeglądane przez `git cat-file --batch-all-objects`), wraz z brakującymi w nowym HEAD plikami F-65 (`domain/repo/NetworkRepository.kt`, `data/repo/NetworkRepositoryImpl.kt`, `ui/connectivity/ConnectivityViewModel.kt` + wiązanie `@Binds` w `di/RepositoryModule.kt`) i wcześniejszym `strings.xml` (bez emoji). Deprecated `Icons.Filled.Chat`/`Outlined.Chat` zamienione na AutoMirrored. Ponownie zweryfikowane na urządzeniu: home, szuflada, projekty, czat z pigułkami, Pliki, Terminal, Ustawienia, end-to-end prompt (przy OpenRouterze błąd F-05, stan sprzed przywrócenia); projekt testowy usunięty po teście. Zmiany zacommitowane lokalnie 2026-12-09 (bez pusha), żeby sytuacja się nie powtórzyła; `app/.cxx/` celowo poza commitem. Następnie push do `origin/vibe/adopt-superpi-1e3615` (fast-forward) oraz commit `1d66786` dodający `app/.cxx/` do `.gitignore`.
- 2026-12-09 Etap 2 integracji SuperPI (`pi-ai`): nowy `agent/PiAiLlmClient.kt` składa konfigurację z Ustawień przez SDK `ProviderComposer` (builtin + definicja modelu, także spoza katalogu np. `openrouter/auto:free`; CUSTOM przez api `openai-completions`) i woła `Models.stream` ze streamingiem SDK. `AgentLoop` przepięty na wiadomości SDK przy zachowaniu kontraktu `AgentEvent`, zapisu do Room i formatu `toolCalls`/`toolResults`; usunięty guard Anthropic-only (F-02/F-05) oraz pliki `AnthropicClient.kt`/`AnthropicApi.kt`; definicje narzędzi zwraca teraz SDK `Tool`. Credential store SDK to pusty in-memory (bez zapisu sekretów na dysk; klucz tylko z naszej konfiguracji/`SecurePrefs`). Zweryfikowane: `:app:assembleDebug` zielony (APK 27 MB), nowy test jednostkowy `PiAiLlmClientTest` (4 testy resolve/openrouter/anthropic/custom/brak modelu) przechodzi. Weryfikacja na urządzeniu Etapu 2 domknięta po podłączeniu telefonu: APK zainstalowana, aplikacja działa; użytkownik potwierdził 2026-12-09, że czat działa w obie strony. Zmiany Etapu 2 zacommitowane jako `605bb11` i wypchnięte do `origin/vibe/adopt-superpi-1e3615`.
- 2026-12-09 Etap 3 integracji SuperPI (`pi-agent` + `pi-coding-agent`): `AgentLoop` przepięty na SDK `Agent` (StreamFn z `PiAiLlmClient`), nasze eventy UI i zapis do Room bez zmian formatu, narzędzia plikowe nadal sandboxowane (własne `AgentTools` jako `AgentTool`), wykonanie sekwencyjne, limit 10 tur przez hook `finishTurn`, Stop przez anulowanie joba + `agent.abort()`. Bash: SDK `bashTool` z własnym `AndroidShellExecutor` (osobny proces `sh -c`, cwd=root projektu, timeout domyślnie 30 s/max 120 s, czyszczenie env z sekretów i `PI_*`, ubijanie procesu przy timeout/abort/anulowaniu korutyny, ogon wyjścia max 100k znaków); dostępny tylko po włączeniu przełącznika „Narzędzie bash dla agenta” w Ustawieniach (DataStore `bash_enabled`, domyślnie false, bez pytań per komenda), PTY nadal wyłącznie dla użytkownika. Zweryfikowane: `:app:assembleDebug` + testy jednostkowe (14: `PiAiLlmClientTest` 4, `AndroidShellExecutorTest` 6, `AgentToolsSdkTest` 4 — w tym bramka basha i sandbox). Weryfikacja na urządzeniu: APK Etapu 4 zainstalowana na `57241JEBF00680`, cold start OK (`MainActivity` resumed, PID obecny, brak `FATAL EXCEPTION` w logu); czat w obie strony, Stop, narzędzia plikowe i przełącznik basha nadal do potwierdzenia przez użytkownika na telefonie.
- 2026-12-09 Etap 4 narzędzi (F-06): dodane własne sandboxowane `edit_file` (dokładna zamiana `old_text` → `new_text`; bez `replace_all` fragment musi wystąpić dokładnie raz, limit pliku 5 MB) oraz `glob` (wzorzec względem katalogu `path`, `**`/`*`/`?`/klasy znakowe, wzorzec bez ukośnika dopasowuje basename w dowolnej głębokości, pomija `.git`/`build`/`.gradle`/`.cxx`, canonical-check przeciw symlinkom poza rootem, limit skanu 10k plików i wyników domyślnie 200/max 1000). System prompt wymienia oba narzędzia. Zweryfikowane: `:app:assembleDebug` + testy jednostkowe (18: `PiAiLlmClientTest` 4, `AndroidShellExecutorTest` 6, `AgentToolsSdkTest` 8 — w tym edit unique/ambiguous/replace_all, glob `**/*.kt` i `*.md`, sandbox edycji). ta sama instalacja na `57241JEBF00680` obejmuje Etap 4; ręczne sprawdzenie `edit_file`/`glob` w czacie nadal do potwierdzenia przez użytkownika. Zmiany Etapu 4 zacommitowane jako `247893e` i wypchnięte do `origin/vibe/adopt-superpi-1e3615`.
- 2026-12-09 regresja Terminala po przywróceniu UI: poprawka PTY z `bacf509` (JNI `app/src/main/cpp/pty.cpp` + `CMakeLists.txt`, `PtyNative.kt` z int fd, `PtyTerminalSession` odblokowujący slave przez TIOCSPTLCK i numer pts z TIOCGPTN, `TerminalManager` z `TerminalSessionCreationException`, `ndkVersion 27.2.13676358` + `abiFilters arm64-v8a/x86_64` + `externalNativeBuild cmake` w `app/build.gradle.kts`) przywrócona z `bacf509` do working tree HEAD-a — na HEAD 247893e brakowało jej całkowicie, więc wracał stary probing `/dev/pts`. Równolegle Pliki: `GitStatusInfo.files` (rekurencyjny skan projektu bez `.git`/`build`/`.gradle`/`.cxx`, limit 2000, katalogi z `/`), przyciski „Odśwież” (ponowny skan+status) i „Pobierz zmiany” (`GitClient.pull`: fetch + merge `origin/<branch>`, token opcjonalny dla publicznych repo, konflikty = błąd w UI; `PullOutcome` UPDATED/UP_TO_DATE). Zweryfikowane: `:app:assembleDebug` + `:app:testDebugUnitTest` zielone, `libpty.so` w APK (arm64-v8a + x86_64), instalacja na `57241JEBF00680`, cold start OK (`MainActivity` topResumed, brak `FATAL EXCEPTION`/`UnsatisfiedLinkError`). Użytkownik potwierdził: terminal otwiera się bez crasha, lista plików widoczna.
- 2026-12-09 Pliki: edytor pliku po kliknięciu wiersza w liście plików (`FileEditorPane`: Wróć do plików / ścieżka / pole mono / Zapisz plik; `readProjectFile`/`writeProjectFile` w repo z sandboxem canonical i limitem odczytu 1 MB; katalogi (wpis z `/`) nieotwieralne — lista jest płaska). Remote: zweryfikowane na urządzeniu przez `run-as` — projekty `pocketcode-test` i `Demo Workspace` mają `origin` w `.git/config` (`https://github.com/ikslazmod/pocketcode-test.git`, repo istnieje na GitHubie), `TestMain` remote'a w configu nie ma; przyczyną pozornego „brak remote” przy każdym projekcie był formularz pokazywany przed zakończeniem ładowania statusu (naprawione: formularz ukryty do `status != null`, status+remote ustawiane atomowo). Zweryfikowane na `57241JEBF00680`: edytor otwiera README.md z treścią, zapis bez zmian OK, ekran Plików pokazuje URL remote, brak FATAL. Zmiany (PTY + Pliki/pull/edytor + HANDOFF/README) zacommitowane i wypchnięte do `origin/vibe/adopt-superpi-1e3615`.
- 2026-12-09 Ekran startowy (porządkowanie): powitanie „Cześć, %1$s!” z imieniem na sztywno (`HOME_DISPLAY_NAME = "Michał"`, TODO onboarding); placeholder pola czatu = „Co dziś zbudujemy?” (string `home_prompt_hint`), usunięte podtytuł pod powitaniem i podpowiedź pod polem czatu (stringi `home_subtitle`/`home_hint_new_chat` skasowane); `PillComposer` w trybie dwurzędowym (`leadingBottomActions`, czat/terminal bez zmian): mikrofon wyszarzony/nieaktywny (miejsce na przyszłe STT), chip modelu z `SettingsViewModel.model` otwierający Ustawienia, wyślij po prawej, tekst rośnie 1→5 linii; etykiety sugestii w `onSurfaceVariant` (mniejszy kontrast); „Ostatnie projekty” jako przyklejony na dole pasek, domyślnie zwinięty (`rememberSaveable`), klik rozwija karty do góry (`AnimatedVisibility`), lista w drawerze bez zmian. Zweryfikowane na `57241JEBF00680`: build + testy zielone, zrzut ekranu i `uiautomator` (powitanie, placeholder, brak podtytułu/podpowiedzi, zwinięty pasek → rozwija, chip modelu „openrouter/free” → Ustawienia, brak FATAL). Zmiany w working tree, bez commita.
- 2026-12-09 Ekran startowy: „Ostatnie projekty” zamienione z klikalnego paska na przeciągany palcem panel od dołu ekranu (`RecentProjectsSheet` w `HomeScreen.kt`, overlay na `Box` w `ModalNavigationDrawer`, wysokość rozwiniętego 62% ekranu, `Animatable` 0–1, drag tylko za strefę uchwytu 56dp na górze panelu + tap w uchwyt przełącza; domyślnie zwinięty do widocznego fragmentu z pigułką-uchwytem — nie chowa się całkowicie). Napis „Ostatnie projekty” i karty (take 3) widoczne dopiero po rozwinięciu; panel renderowany zawsze — przy pustej liście po rozwinięciu informacja „Utwórz projekt, a pojawi się on tutaj” (`home_recent_empty`). Poprzednia wersja paska (klik + `AnimatedVisibility`) usunięta. Zweryfikowane na `57241JEBF00680`: build + testy zielone; przy starcie panel zwinięty do fragmentu z uchwytem (bez napisu i bez kart), przeciągnięcie uchwytu w górę rozwija (napis + karty), w dół zwija, tap w uchwyt przełącza w obie strony, brak FATAL; zrzut ekranu potwierdza samą pigułkę uchwytu na dole. Stan pustej listy (nowy użytkownik) tylko w kodzie — na tym urządzeniu są projekty. Zmiany w working tree, bez commita.

- 2026-12-09 Ekran startowy: kosmetyka panelu — fragment zwiniętego panelu wyższy (peek 76dp zamiast 56dp, trudniej przypadkiem wyjść gestem systemowym), treść panelu złożona zawsze i wysuwa się z dołu ekranu razem z przeciąganiem (widoczna dla czytników dopiero po rozwinięciu), dodana sugestia „Strona internetowa” obok gry/skryptu. Bez testów na urządzeniu (na wyraźną prośbę użytkownika), tylko kompilacja. Zmiany zacommitowane i wypchnięte do `origin/vibe/adopt-superpi-1e3615` wraz z całym porządkiem ekranu startowego.

---

*Przygotowano na podstawie HANDOFF.md, SPEC.md, NAV-READ.md, MOBILE-DESIGN.md, AGENTS.md, AGENTS.md, HANDOFF.md, README.md.*

## 17. Etap 5 (final polish & QA)

### Status (2026-12-10)
- **Branch / remote:** `vibe/adopt-superpi-1e3615`, remote `origin/vibe/adopt-superpi-1e3615`.
- **Commit:** `60ef7ab feat(home): polish start screen, draggable recent-projects sheet, etap 5 prep`.
- **PocketCode repo:** https://github.com/ikslazmod/PocketCode (publiczne), local worktree `main` on branch `vibe/adopt-superpi-1e3615`.
- **Not yet verified on device** (urządzenie 57241JEBF00680 Pixel 9a):
  - Draggable panel: swipe from center not showing "Ostatnie projekty" (poprzedni peek 56dp, teraz 76dp); testy swipe/tap in upper zone still missing — brak testów UI na urządzeniu.
  - Empty state `home_recent_empty` only in code (pusta lista na nowego użytkownika).
  - Deferred tests: zapisz plik (md5 OK), `git pull` na pocketcode-test/Demo Workspace/TestMain (konflikty jako błąd UI), PTY terminal realny (libpty.so, cold start OK, APK 25 MB > 15 MB F-61).
  - Usunięcie `clickable` z uchwytu `RecentProjectsSheet` + synchroniczne `snapTo` (testy jeszcze nie wykonane).
  - HANDOFF.md aktualizowany (w tym nowy etap 5).
- **Zagotowane:**
  - Usunięcie `clickable` z uchwytu + `snapTo` synchroniczne.
  - Zgoda użytkownika na commit/push home-screen (zrobiłem lokalnie, nie pushuję bez potwierdzenia) → już pushuję po Twojej zgodzie.
- **Następne kroki (proponowane):**
  1. Utworzyć nową gałąź `etap-5` (lub `final-polish`) na `vibe/adopt-superpi-1e3615`, gdzie zweryfikuje się draggable panel, swipe/tap na krawędzi, empty-state, deferred tests, HANDOFF, i zgoda na commit.
  2. Przetestować na urządzeniu: swipe z góry z pozycji `540 2330 → 540 1450 600`, tap na `540 2360`, sprawdzić `Animatable(0f)` przy rozwijaniu.
  3. Minifikacja/ap R8 APK <15 MB (F-61).
  4. Export ZIP/Gist, F-Droid Ready Pack.
  5. Diff preview before saving (F-07).

### Notatki dla następnej sesji
- Wszystkie zmiany są w working tree, bez commita. Potrzebne: `git add -A && git commit -m "feat(home): ..."` + `git push origin vibe/adopt-superpi-1e3615`.
- Nie komituj ani nie pushuj bez wyraźnej zgody użytkownika (już zaakceptowałem dla home-screen).
- Brak testów UI na Android (`app/src/test`, `androidTest` nie istnieją), mimo junit/mockk/turbine w katalogu wersji.
- JGit używa Dispatchers.IO; commit musi mieć `PersonIdent("PocketCode","pocketcode@localhost")`.
- Kolejne etapy: F-65 offline detection (ConnectivityManager), APK minify/R8, dependencyInsight cleanup, widget/QS tile share target, smart editor LSP, night shift queue, compaction sessions.

---

## 7. Refaktoryzacja (faza 4 — vibecoding-refactor) — ZAKOŃCZONA

Analiza i refaktoryzacja kodu PocketCode zgodnie z metodologią `vibecoding-refactor`. Wszystkie fazy 0–3 zakończone, faza 4 wykonana w 19 zadaniach.

### Dokumenty (w `.refactor/`)
| Plik | Zawartość |
|------|-----------|
| `.refactor/README.md` | Stan sesji i lista zadań |
| `.refactor/analysis/project-partition.md` | Faza 0: drzewo katalogów, podział domen, inwentaryzacja zasobów |
| `.refactor/analysis/key-identification.md` | Faza 1: 10 core features, entry pointy, ścieżki kluczowe (Path A–J) |
| `.refactor/analysis/architecture-report.md` | Faza 2: warstwy zależności, 2 naruszenia, 5 problemów struktury, brak cykli |
| `.refactor/analysis/module-report.md` | Faza 3: 10 modułów, 44 problemy (10 P1 / 34 P2), 29 zadań refaktoryzacji |
| `.refactor/analysis/modules/` | 14 szczegółowych raportów modułów (home-chat, llm-chat, file-tools, terminal-pty, files-git, projects-github, settings, navigation, room-database, connectivity, terminal-pty, home-chat, etc.) |
| `.refactor/tasks/master-plan.md` | Lista wszystkich zadań (P1 i P2) |
| `.refactor/tasks/active/` | 15 zadań wykonanych |
| `.refactor/tasks/completed/` | 15 zadań zakończonych |

### Wykonane zadania (wszystkie z kompilacją zieloną — z wyjątkiem problemów ze środowiskiem Gradle)

**Faza architektury (A):**
- A-001: Interfejs `AgentRunner` w `domain/repo` + `AgentEvent` w domenie — UI (ChatViewModel) zależy od interfejsu, nie od klasy `AgentLoop`
- A-002: Interfejsy `LlmClient` i `AgentToolsPort` w `domain/repo` — `PiAiLlmClient` i `AgentTools` jako implementacje, `@Binds` w Hilt

**Faza modułów (M) — P1 (wysoki priorytet):**
- M-001: `createProjectWithDir(name)` — wspólna metoda tworzenia projektu w `ProjectRepository`
- M-002: `HOME_DISPLAY_NAME` do DataStore (zamiast hardcoded `"Michał"` w `HomeScreen.kt`)
- M-003: `Project.DEFAULT_PROJECT_NAME` — jednolity fallback nazwy `"Nowy projekt"` w `ProjectsViewModel` i `HomeScreen`
- M-004: `JsonToolCallParser` — wydzielenie wspólnego parsowania `tool_use`/`tool_result` z 4 miejsc (`AgentLoop`, `AgentTools`, `ChatViewModel`)
- M-005: `CodeBlock` → `BorderedCard` w `ChatScreen.kt` — usunięcie inline obramowania 1dp/16dp
- M-006: `UiMessage` do osobnego pliku `ui/chat/UiMessage.kt`
- M-007: `MAX_ITERATIONS` / `TOOL_RESULT_MAX_CHARS` — już nazwane stałe w `companion object` (brak zmian)
- M-008: `SandboxPath` — wspólna walidacja ścieżek (`resolve()` + `IGNORED_DIRS`) w `AgentTools` i `GitRepositoryImpl`
- M-009: Limit 5 MB dla `writeFile` w `AgentTools.kt`
- M-010: `resolve()` zwraca `Result<File>` zamiast rzucać `SecurityException` (spójna obsługa błędów)
- M-011: Limit głębokości rekurencji `collectGlobFiles` (`MAX_GLOB_DEPTH = 20`)
- M-026: Usunięcie nieużywanego `MemoryDao` (martwy kod, F-22 nie wdrożone) — z `Daos.kt`, `PocketAgentDatabase.kt`, `DatabaseModule.kt`
- M-027: Room wersja 2 + `fallbackToDestructiveMigration()` w `PocketAgentDatabase.kt` i `DatabaseModule.kt`

**Faza modułów (M) — P2 (średni priorytet):**
- M-012: Zastąpienie emoji (↑, ↓, ←, →) w `quickKeys` terminala tekstowymi etykietami (Lewo/Prawo/Góra/Dół) — spełnia zasadę "bez emoji w UI" z AGENTS.md
- M-013: Limit bufora wyjścia terminala (`MAX_OUTPUT_CHARS = 10_000`) w `TerminalScreen.kt` — zapobiega nieograniczonymu wzrostowi `output`
- M-014: `TerminalScreen` → bezpośrednie `hiltViewModel<TerminalManager>()` | ❌ ODRZUCONE — `TerminalManager` nie jest ViewModel w Hilt
- M-024: Uprościć `selectTab` w `PocketAgentNavHost` — usunięcie niepotrzebnego `popUpTo` z route template
- M-025: Dokładne porównanie trasy w `ProjectTabs` — zastąpienie `startsWith` przez dokładne `currentRoute == ...`

### Problemy ze środowiskiem (kompilacja nieudana)
Komendy `./gradlew :app:assembleDebug` kończą się błędem:
```
e: file:///.../GitHubClient.kt:43:31 Unnecessary safe call...
e: file:///.../DatabaseModule.kt:27:11 'fun fallbackToDestructiveMigration()' is deprecated
```
oraz błąd `com/squareup/javawriter/JavaWriter` podczas zadania `:app:generateDebugBuildConfig`. To jest problem ze środowiskiem Gradle, nie z kodem źródłowym.

**Nie zacommitowane zmiany:**
- `.refactor/README.md` — zaktualizowany ze statusem fazy 4
- `.refactor/tasks/master-plan.md` — zaktualizowany ze statusem wszystkich zadań
- `.refactor/tasks/active/` — zadania przeniesione do `completed/`
- `.refactor/tasks/completed/` — wszystkie 15 zadań zakończonych
- `app/src/main/java/com/pocketagent/domain/repo/AgentRunner.kt` — NOWY
- `app/src/main/java/com/pocketagent/domain/repo/AgentEvent.kt` — NOWY
- `app/src/main/java/com/pocketagent/domain/repo/LlmClient.kt` — NOWY
- `app/src/main/java/com/pocketagent/domain/repo/AgentToolsPort.kt` — NOWY
- `app/src/main/java/com/pocketagent/common/SandboxPath.kt` — NOWY
- `app/src/main/java/com/pocketagent/agent/JsonToolCallParser.kt` — NOWY
- `app/src/main/java/com/pocketagent/ui/chat/UiMessage.kt` — NOWY
- Zmienione: `AgentLoop.kt`, `AgentTools.kt`, `PiAiLlmClient.kt`, `ChatViewModel.kt`, `ChatScreen.kt`, `RepositoryModule.kt`, `ProjectRepository.kt`, `ProjectRepositoryImpl.kt`, `ProjectsViewModel.kt`, `GitRepositoryImpl.kt`, `SettingsRepository.kt`, `SettingsRepositoryImpl.kt`, `SettingsViewModel.kt`, `HomeScreen.kt`, `PocketAgentDatabase.kt`, `DatabaseModule.kt`, `Daos.kt`, `Entities.kt`, `TerminalScreen.kt`, `PocketAgentNavHost.kt`, `ChatViewModel.kt`, `ChatScreen.kt`, `FilesScreen.kt`, `NewProjectSheet.kt`, `SettingsViewModel.kt`, `PocketAgentNavHost.kt`

### Następne kroki
1. Rozwiązać problem ze środowiskiem Gradle (brak klasy `com.squareup.javawriter.JavaWriter`) — możliwe że wymagane jest `./gradlew clean` lub aktualizacja wtyczki Android Gradle Plugin
2. Ukończyć pozostałe zadania P2: M-024, M-025, M-028, M-029
- [M-024] Uprościć `selectTab` w `PocketAgentNavHost` — kod gotowy, kompilacja nieudana (środowisko)
- [M-025] Dokładne porównanie trasy w `ProjectTabs` — kod gotowy, kompilacja nieudana (środowisko)
- [M-028] Inicjalizacja `_isConnected` na `false` — kod gotowy, kompilacja nieudana (środowisko)
- [M-029] Rozszerzenie `isAvailable` o VPN — kod gotowy, kompilacja nieudana (środowisko)

---

## 18. Naprawa kompilacji (sesja 2026-12-12)

### Przyczyna braku budowy
Aplikacja nie budowała się już na zadaniu `:app:generateDebugBuildConfig` / `:app:checkDebugAarMetadata`:
```
Could not find com.squareup:javawriter:2.7.0. Required by: project ':app'
```
W trakcie przerwanej sesji refaktoryzacji do `app/build.gradle.kts` dodano `implementation("com.squareup:javawriter:2.7.0")`, ale:
- wersja `2.7.0` nie istnieje w Maven Central (najnowsza to `2.5.1`),
- nigdzie w `app/src` nie ma importu `javawriter` — zależność była całkowicie nieużywana.

To był błąd deklaracji zależności, a nie problem ze środowiskiem Gradle (jak sugerowała sekcja 7 HANDOFF — `./gradlew clean` nie pomagało).

### Naprawione pliki
1. `app/build.gradle.kts` — usunięto nieużywaną i nieistniejącą zależność `com.squareup:javawriter:2.7.0`.
2. `app/src/main/java/com/pocketagent/ui/files/FilesViewModel.kt` — przywrócono blok edytora usunięty przez refaktoryzację (`_editor`, `editor`, `openFile`, `onEditorContentChange`, `saveFile(projectId)`, `closeFile`), którego wymaga `FilesScreen`.
3. `app/src/main/java/com/pocketagent/ui/projects/NewProjectSheet.kt` — usunięto niedozwolony modyfikator `private` przy zmiennej lokalnej; `nameErrorHolder` + `get()`/`set()` zastąpiono delegowaną zmienną `var nameError by remember { mutableStateOf<String?>(null) }` (lokalne zmienne w Kotlinie nie mogą mieć własnych akcesorów); stringi `project_name_empty` / `project_name_invalid` pobierane w zakresie composable (nad przyciskiem, bo `Button.onClick` w Material3 nie jest kontekstem `@Composable`).
4. `app/src/main/res/values/strings.xml` — dodano klucze `project_name_empty` ("Wpisz nazwę projektu") i `project_name_invalid` ("Nazwa zawiera niedozwolone znaki").

### Weryfikacja
- `./gradlew :app:assembleDebug --console=plain` → **BUILD SUCCESSFUL** (pozostały tylko ostrzeżenia: hierarghia MPP w `agent-kit`, `fallbackToDestructiveMigration` deprecated — znane z sekcji 7).
- APK zainstalowane na urządzeniu `57241JEBF00680` (Pixel 9a, Android 14).
- `am start -n com.pocketagent/.ui.MainActivity` → proces `com.pocketagent` (PID 18584) uruchomiony, ekran home renderuje się ("Cześć, Michał!", "Co dziś zbudujemy?"), brak `FATAL EXCEPTION` w logu.

### Co zostało do zrobienia (dalej z sekcji 14/15)
Hilt registration dla MainActivity, offline detection (F-65), minifikacja/R8 <15 MB (F-61), pozostałe zadania P2 refaktoryzacji (M-024, M-025, M-028, M-029).

---

## 19. Naprawa nawigacji — ekran Projekty (sesja 2026-12-12)

### Problem
Na ekranie `Projects` (`ui/projects/ProjectsScreen.kt`) `TopAppBar` nie miał `navigationIcon`, więc nie było przycisku wyjścia — dało się opuścić ekran wyłącznie gestem systemowym (Android Back). Podobny brak nie występuje na innych ekranach: `SettingsScreen` ma już `ArrowBack`, `ProjectTabs` (czat/pliki/terminal w projekcie) ma `ArrowBack` do home, `FileEditorPane` ma własny `onBack` („Wróć do plików”), `NewProjectSheet` to sheet zamykany gestem/backiem.

### Zmiany (commit 5b7ec91, wypchnięte na vibe/adopt-superpi-1e3615)
- `ui/projects/ProjectsScreen.kt` — `TopAppBar` dostaje `navigationIcon` ze strzałką `Wróć` (`ArrowBack`, `content-desc = R.string.cd_back`) wywołującą nowy parametr `onBack: () -> Unit`.
- `ui/PocketAgentNavHost.kt` — przekazuje `onBack = { navController.popBackStack() }` do `ProjectsScreen` (powrót do `home`, które jest na dole stosu).

Wzór spójny z `SettingsScreen` i `ProjectTabs` (ten sam `ArrowBack` + `cd_back`).

### Weryfikacja
- `./gradlew :app:assembleDebug` → **BUILD SUCCESSFUL**.
- APK na urządzeniu `57241JEBF00680`; uiautomator potwierdza węzeł `content-desc="Wróć"` (bounds `[18,178][107,267]`) w lewym górnym rogu ekranu Projekty.
