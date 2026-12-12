# PocketCode

Natywna aplikacja Android (Kotlin + Jetpack Compose) zamieniająca telefon w mobilne środowisko programisty: agent LLM działający w aplikacji, narzędzia plikowe z sandboxem, terminal, Git przez JGit i projekty w Room.

## Status

Działa na urządzeniu: projekty, czat z agentem (transport i pętla agenta przez SDK SuperPI `pi-ai`/`pi-agent` zamiast własnego klienta Anthropic Messages API; dostawca i model wybierane w Ustawieniach, m.in. Anthropic, OpenRouter; streaming, przycisk Stop, historia w Room), narzędzia plikowe `read_file`/`write_file`/`edit_file`/`list_dir`/`grep`/`glob` z sandboxem względem katalogu projektu, opcjonalne narzędzie `bash` agenta (domyślnie wyłączone, opt-in w Ustawieniach), prawdziwy terminal PTY (JNI, `libpty.so`), ekran Plików z listą plików projektu, edytorem i Git (status, commit, push, `pull`, odświeżanie), ustawienia dostawcy LLM z kluczem w Keystore.
W planach: GitHub OAuth Device Flow, podgląd diff, nawigacja po podkatalogach w Plikach, prawdziwe środowisko dla `bash` (rootfs), paczka F-Droid.

## Ekran startowy i nawigacja (2026-12-08)

- Aplikacja startuje na ekranie głównym: powitanie, pole nowego czatu pośrodku (pill composer), podpowiedzi i ostatnie projekty. Wysłanie tekstu tworzy nowy projekt i otwiera jego czat z tym promptem wysłanym automatycznie.
- Nie ma dolnego paska nawigacji. Nawigacja jest w hamburger menu (lewy górny róg): Projekty, ostatnie projekty, Ustawienia i przełącznik trybu ciemnego. Górny prawy róg ekranu głównego ma szybki przełącznik jasny/ciemny (motyw systemowy/jasny/ciemny zapisuje się w ustawieniach).
- W projekcie zakładki Czat/Pliki/Terminal przełączysz segmentami u góry ekranu, a strzałka wraca na ekran główny.
- Projekty, Pliki, Terminal i Ustawienia mają spójny wygląd kart z obramowaniem (komponenty z Figmy), a czat i pole nowego czatu używają tego samego pill composera.

## Wymagania

- Android 8.0+ (minSdk 26)
- JDK 17 (np. JBR z Android Studio), Android SDK 36 (compileSdk 36)
- NDK 27.2.13676358 i CMake 3.22.1 (do `libpty.so`, terminal PTY; ABI arm64-v8a i x86_64)

## Build

```bash
export JAVA_HOME=/ścieżka/do/jbr
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Gradle wrapper jest przypięty do 9.5.0 (AGP 8.13.x nie obsługuje Gradle 9.6+).

## Struktura

| Katalog | Zawartość |
|---|---|
| `agent/` | pętla agenta na SDK SuperPI (`pi-ai`/`pi-agent`), adapter dostawców, sandboxowane narzędzia plikowe, executor `bash` dla Androida |
| `data/` | Room, repozytoria, JGit (status/commit/push/pull), szyfrowane preferencje |
| `domain/` | modele i interfejsy repozytoriów |
| `terminal/` | sesja PTY (`PtyTerminalSession`, `PtyNative`) i zarządzanie sesjami |
| `cpp/` | JNI `libpty.so` (otwieranie/odblokowywanie PTY, rozmiar okna, read/write na fd) |
| `ui/` | ekrany Compose, nawigacja, motyw |

## Zasady

- Zero telemetrii, ruch tylko do dostawcy LLM i GitHuba.
- Klucze API i tokeny wyłącznie w EncryptedSharedPreferences (Keystore).
- Dystrybucja: GitHub Releases i F-Droid.
