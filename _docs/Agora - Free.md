# Android Native App Builder Specification

## User

chciałbym zbudować aplikację natywną na Androida do budowy aplikacji na Androida coś w rodzaju mobile harness z githuba ale żeby zapewniała lepszą integrację z githubem i możliwość eksportu kodu edycji plików lokalnie i zdalnie. powinno umożliwiać pobranie środowiska Linux do budowy apk, zapewniać integrację z modelami językowymi i otwartymi Coding agenta, na przykład OpenCode. zadawaj mi pytania jeżeli czegoś nie wiesz w kwestiach technicznych nie pytaj tylko zdecyduj za mnie. zacznijmy od planu i specyfikacji projektu.

## Assistant

# Plan i specyfikacja projektu: Mobile Harness (Android)

Świetny pomysł. Z Twojego opisu i instrukcji („nie pytaj, tylko decyduj za mnie") przejmuję kontrolę i brakuje mi decyzji, więc zakładam najsensowne opcje techniczne. Powtórz, jeśli chcesz je zmienić.

## 1. Wizja produktu

Natywna aplikacja Android (Compose, nie WebView) – „mobile harness" działający jak most między:
- **GitHub** (repozytoria, pliki, commity),
- **Agentem kodującym** (OpenCode i podobne),
- **Srodowiskiem Linux** (budowanie APK).

Fiszki: aplikacja nie pisze kodu sama z palca na klawiaturze – podtrzymuje agenta, który pracuje w środowisku Linux, a wynik wraca jako diff → commit.

## 2. Decyzje projektowe (podjęte za Ciebie)

| Obszar | Decyzja |
|---|---|
| Język aplikacji | **Kotlin + Jetpack Compose** |
| Architektura | **MVVM + Hilt**, baza **Room** |
| Minimalny SDK | **26** (Android 8) |
| GitHub | **REST API v4**, token przez **Android Keychain** (EncryptedSharedPreferences) |
| Agentzy open-source | **OpenCode CLI** (`opencode run`) jako podproces |
| Provider LLM | endpoint **OpenAI-compatible** (base URL + key + model, konfigurowalne przez użytkownika) |
| Środowisko Linux | **Termux + proot-distro** (obraz Ubuntu), montowanie katalogu projektu |
| Budowanie APK | Gradle wrapper w kontenerze → `./gradlew assembleDebug` → APK przenosimy na device |

## 3. Architektura docelowa

```
[ UI: Compose ]  →  [ ViewModels ]  →  [ Domain ]
                                      │
                                      ├── [ Data: GitHub REST ] ──► GitHub
                                      ├── [ Data: Room ]        ──► cache lokalny
                                      └── [ Editor / Diff ]

[ AgentOrchestrator ]  →  [ OpenCode subprocess ]  →  [ proot Ubuntu ]
                                                            │
                                                            └──► [ BuildRunner ] → APK
```

## 4. Specyfikacja funkcjonalna (funkcje F1–F11)

1. **F1** – Autoryzacja GitHub przez PAT (Keychain).
2. **F2** – Lista repozytoriów + branchy.
3. **F3** – Drzewo plików i podgląd treści.
4. **F4** – Edycja pliku lokalna (Room + editor).
5. **F5** – Edycja zdalna → commit przez GitHub API (z diff przed commitem).
6. **F6** – Eksport kodu: ZIP / diff / udostępnianie pliku.
7. **F7** – Agent: prompt + kontekst repozytorium → OpenCode → odbiór diff.
8. **F8** – LLM: provider OpenAI-compatible, łatwa konfiguracja modelu.
9. **F9** – Pobranie środowiska Linux (Ubuntu przez proot-distro).
10. **F10** – Build APK w środowisku Linux.
11. **F11** – Pobieranie/wymiana APK między maszynami.

## 5. Plan w fazach (roadmap)

- **Faza 0 (2–4 tygodnie):** szkielet aplikacji, logowanie PAT, lista repo, pobranie pliku, commit/push.
- **Faza 1 (3–6 tygodni):** edycja lokalna + zdalna, widok diff, eksport ZIP.
- **Faza 2 (4–8 tygodni):** integracja z OpenCode (prompt → run → diff → commit).
- **Faza 3 (4–8 tygodni):** środowisko Linux + build APK.
- **Faza 4:** testy, UX, release.

## 6. Kryteria przyjęcia MVP

- [ ] Da się połączyć PAT i zobaczyć repozytorium.
- [ ] Edytor działa lokalnie i daje poprawny commit/push.
- [ ] Agent (OpenCode) wykonuje task i zwraca spójną zmianę.
- [ ] APK buduje się z poziomu telefonu (w środowisku Linux).

## 7. Główne ryzyka

- **proot/termux** na Android – kernel seccomp, duży obraz (~hundreds MB), sensowne testy.
- **OpenCode subprocess** – sygnały stdio, timeouty, sandbox.
- **GitHub API rate limits** – cache, retry.
- **Budowanie APK** – wymaga Android SDK w kontenerze (duża ciężkość).

---

**Kolejny krok:** zakładam, że chcesz od razu zacząć od Fazy 0 – utworzenia repozytorium z projektem Gradle Kotlin DSL + Compose + Hilt, i od tego odliczania sprint.

Czy chcesz, żebym od razu napisał **konkretny projekt Gradle** (katalogi, pluginy), czy najpierw doprecyzowałeś któryś z punktów (np. provider LLM czy sposób budowania)? Jeśli nie – idziemy z planem wyżej.