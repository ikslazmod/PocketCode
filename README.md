# PocketCode

Natywna aplikacja Android (Kotlin + Jetpack Compose) zamieniająca telefon w mobilne środowisko programisty: agent LLM działający w aplikacji, narzędzia plikowe z sandboxem, terminal, Git przez JGit i projekty w Room.

## Status

Faza 1 działa na urządzeniu: projekty, czat z agentem (Anthropic Messages API + streaming SSE), narzędzia `read_file`/`write_file`/`list_dir`/`grep`, historia sesji w Room, ustawienia dostawcy LLM z kluczem w Keystore, status/commit/push Git.
W planach: GitHub OAuth Device Flow, prawdziwy PTY, podgląd diff, paczka F-Droid.

## Ekran startowy i nawigacja (2026-12-08)

- Aplikacja startuje na ekranie głównym: powitanie, pole nowego czatu pośrodku (pill composer), podpowiedzi i ostatnie projekty. Wysłanie tekstu tworzy nowy projekt i otwiera jego czat z tym promptem wysłanym automatycznie.
- Nie ma dolnego paska nawigacji. Nawigacja jest w hamburger menu (lewy górny róg): Projekty, ostatnie projekty, Ustawienia i przełącznik trybu ciemnego. Górny prawy róg ekranu głównego ma szybki przełącznik jasny/ciemny (motyw systemowy/jasny/ciemny zapisuje się w ustawieniach).
- W projekcie zakładki Czat/Pliki/Terminal przełączysz segmentami u góry ekranu, a strzałka wraca na ekran główny.
- Projekty, Pliki, Terminal i Ustawienia mają spójny wygląd kart z obramowaniem (komponenty z Figmy), a czat i pole nowego czatu używają tego samego pill composera.

## Wymagania

- Android 8.0+ (minSdk 26)
- JDK 17 (np. JBR z Android Studio), Android SDK 35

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
| `agent/` | pętla agenta, klient Anthropic SSE, narzędzia plikowe |
| `data/` | Room, repozytoria, JGit, szyfrowane preferencje |
| `domain/` | modele i interfejsy repozytoriów |
| `ui/` | ekrany Compose, nawigacja, motyw |

## Zasady

- Zero telemetrii, ruch tylko do dostawcy LLM i GitHuba.
- Klucze API i tokeny wyłącznie w EncryptedSharedPreferences (Keystore).
- Dystrybucja: GitHub Releases i F-Droid.
