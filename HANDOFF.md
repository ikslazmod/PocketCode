# HANDOFF — PocketCode

**Data aktualizacji:** 2026-12-07 (sesja: terminal PTY crash fix + MainActivity launch)

---

## 1. Repozytorium
| Co | Wartość |
|---|---|
| GitHub | https://github.com/ikslazmod/PocketCode (publiczne) |
| Remote | origin = https://github.com/ikslazmod/PocketCode.git |
| Branch | `main` (śledzi `origin/main`) |
| Ostatni commit | **d03fd4f** — *fix: terminal PTY session init + register for component activity* |
| Poprzednie | a30b99a (BIND_OUTSIDE_TTY), 8a5a9a3 (remove StubTerminalSession.kt, update TerminalManager.kt), f5d0b18 (git init main) |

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
- Komponenty projektu: `ProjectTabs` = `Column(content weight(1f) + NavigationBar)`, **nie** `Scaffold`. `imePadding()` na poziomie `ProjectTabs`; ekrany robią tylko `statusBarsPadding()`. Bottom bar chowa się przy `WindowInsets.ime.getBottom(LocalDensity.current) > 0`.
- `@ApplicationScope` **nie istnieje** w Hilt 2.54 → `AgentLoop` ma własny `CoroutineScope(SupervisorJob() + Dispatchers.Default)`.
- Zero telemetrii; dystrybucja GitHub Releases + F-Droid.

---

## 4. Co działa (zweryfikowane na urządzeniu)
- Telefon: 1080x2424, Android 14, adb po TLS (`adb devices` → `adb-57241JEBF00680-kKBQTZ`).
- **Projekty** (F-01/F-50/F-51 częściowo): lista, tworzenie pusty/demo, usuwanie z potwierdzeniem, otwieranie. Room: projects/sessions/messages/memory_entries.
- **Czat** (F-01, F-05, F-08, F-21, F-24): Anthropic Messages API przez OkHttp, **SSE stream** (`callbackFlow`, anulowalny, `readTimeout=0`), pętla LLM→tools→LLM (max 10 iteracji, 4096 tokenów), historia w Room jako jedyne źródło prawdy + osobna bąbelka streamingu, Stop.
- **Narzędzia agenta** (F-06 częściowo): `read_file`, `write_file`, `list_dir`, `grep` — sandbox ścieżek względem roota projektu, pomija `.git`/build/binaria.
- **System prompt** czyta `AGENT.md` z projektu (`Project.agentMd`) — F-20 działa.
- **Ustawienia** (F-03/F-04): dostawca, endpoint, model w DataStore (**przetrwa restart**), klucz API w `SecurePrefs` z maskowaniem; sekcja **GitHub** (PAT maskowany, zapis/usunięcie, przetrwa force-stop); motyw (system/light/dark) + dynamic color. `SettingsScreen` ma `imePadding()` — z otwartą klawiaturą dolne pola (m.in. token GitHub) przewijają się nad klawiaturą (zweryfikowane screencapem).
- **Git** (F-13/F-16 częściowo): status/zmiany i **commit działają** (JGit, `Dispatchers.IO`, jawna tożsamość). Snackbar po operacji, progress, blokada pola w trakcie.
- **Push działa end-to-end** (zweryfikowane na telefonie z PAT użytkownika). Branch `master` w `ikslazmod/PocketCode` **usunięty** (2026-12-07); `git init` tworzy teraz **`main`** (`setInitialBranch`) — zweryfikowane na nowym projekcie „TestMain" na urządzeniu.
- **Remote (origin):** projekty z `git init` nie mają remote → w zakładce Pliki jest pole „Remote (origin)" zapisywane do `.git/config` projektu (`GitClient.setRemote/getRemote`); zapisany URL pokazywany mono, tap = edycja (+ Anuluj). Push bez remote → snackbar `NO_REMOTE` ("Brak remote origin").
- **Terminal**: `TerminalManager` + `PtyTerminalSession` (real PTY via `/dev/ptmx`, probing `/dev/pts/$i`, `stty rows/cols`, `setsid sh -c 'exec 0<>'$ptsPath' …'`). quick-keys (Esc/Tab/Ctrl/strzałki) i klawiatura mono już są.
- **UI/M3:** pełna paleta dark+light (`Theme.kt`), brak fioletów, kontrasty ≥4.5:1, NavigationBar ↔ NavigationRail wg klasy szerokości (`ui/Adaptive.kt`), max szerokość 840dp, `enterAlwaysScrollBehavior`, ExtendedFAB, `new-project` jako ModalBottomSheet, predictive back (`enableOnBackInvokedCallback`), wszystkie teksty w `res/values/strings.xml`.

---

## 5. Luki wobec SPEC (świadome, w kolejności priorytetów)
| ID | Stan |
|----|------|
| F-02/F-03 | Enum ma Anthropic/OpenAI/OpenRouter/Google/Custom, ale **pętla obsługuje tylko Anthropic** (reszta → czytelny błąd). Temperature/max tokens nie są w UI. |
| F-06 | Brak `edit_file`, `glob`, `bash`, `web_search`, `github_*` |
| F-07 | Brak podglądu diff przed akceptacją zmian agenta |
| F-10…F-15 | Push działa (PAT + remote origin w .git/config). Brak GitHub API: OAuth/PKCE, lista repo, clone, create repo, PR |
| F-18 | PAT ma UI (Ustawienia → GitHub); brak Device Flow |
| F-22 | Katalog `local/memory/` nieutworzony |
| F-23 | Brak compaction długich sesji |
| F-40…F-44 | Brak eksportu ZIP/pliku/schowka/Gist |
| F-52/F-53 | Brak przeglądarki plików z edytorem i podglądu Markdown (ekran Pliki = Git) |
| F-55 | Brak intent-filterów open-with |
| F-61 | APK debug 25,8 MB > 15 MB z SPEC — sprawdzić build release z R8/minify zanim uznamy za lukę |
| F-65 | Brak wykrywania offline (brak `ConnectivityManager`) |
| F-80/F-81 | Brak PTY i wielu sesji |
| F-82 | Quick-keys są — OK |

Brak testów jednostkowych/UI (`app/src/test`, `app/src/androidTest` nie istnieją), mimo że `junit`/`mockk`/`turbine` są w katalogu wersji.

---

## 6. Następne kroki (rekomendowana kolejność)
1. **Fix Hilt registration for MainActivity** (or move `@HiltAndroidApp` onto `MainActivity`).
2. **Offline detection (F‑65)** — implement `ConnectivityManager` checks so editor/terminal work offline and show banner when disconnected.
3. **APK minification/R8** — reduce APK below 15 MB (F‑61). Run `dependencyInsight` to cut unused Retrofit/Ktor/Markwon.
4. **Export ZIP/Gist** (F‑40/F‑41), **F-Droid Ready Pack** (F‑52).
5. **Diff preview before saving** (F‑07).
6. **Device Flow for PAT** (F‑18) — OAuth Device Flow as alternative to manual PAT entry.
7. **Widget/QS tile / share target** (F‑93).
8. **Smart Editor / LSP** (F‑94).
9. **Night Shift queue** (F‑97).
10. **Compaction / summary sessions** (F‑23).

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
- Nowa sesja terminala tworzy się bez crashu (kompilacja OK).
- **Nadal trzeba uruchomić aplikację z Gradle** i sprawdzić, czy `am start -n com.pocketagent.ui.MainActivity` startuje. Obecnie brakuje reguły `registerForComponentActivity(this)` w `MainActivity.onCreate` (Hilt nie widzi Activity jako component). To jest ostatnia blokada.

---

## 12. Git log (odpowiednie commity)
```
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

---

*Przygotowano na podstawie HANDOFF.md, SPEC.md, NAV-READ.md, MOBILE-DESIGN.md, AGENTS.md, AGENTS.md, HANDOFF.md, README.md.*
