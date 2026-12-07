# Quick Wins — raport konsolidujący: PocketCode v1.0 na F-Droid

Data: 2026-11-27
Źródła: SPEC.md (PocketAgent), _docs/SPEC-Kai-Opencode-MiMo-2.6.md (PocketCode), _docs/Agora - Free.md
Szczegóły propozycji: `quickwins-ideas.md` (ten katalog)

## Teza

v1.0 PocketCode ma mocny rdzeń (rootfs/PRot, PTY, GitHub, OpenCode), ale samo to nie przyciągnie
użytkowników z F-Droid. Publiczność F-Droid kupuje **natychmiastową, widoczną wartość bez
konfiguracji** oraz **zaufanie** (zero telemetrii, reproducible build, open source). Quick winy
powinny więc uderzać w trzy miejsca: (1) pierwsze 60 sekund po instalacji, (2) bramkę wejścia
(brak wymogu konta/kluczy), (3) bramkę dystrybucji (F-Droid metadata + reproducible build).

## Rekomendowane quick winy (wszystkie S/M, żadnego L)

1. **Demo Workspace „Pierwsze 60 sekund"** (S) — lokalny projekt demo z edytorem, terminalem PTY
   i `git init` bez sieci, konta i kluczy. Pokazuje trzy filary v1.0 od razu i daje materiał
   na screenshoty F-Droid.
2. **Publiczne przeglądanie GitHub + deep linki github.com** (M) — przeglądanie i clone
   publicznych repo bez tokena (FR-5.6 + Contents API) oraz otwieranie linków GitHub
   z przeglądarki/chatów. Viral loop i najniższy próg wejścia.
3. **Podgląd Markdown/README** (S) — renderowany README repo i plików .md; repo „żyje”
   od pierwszego ekranu.
4. **F-Droid Ready Pack** (S) — metadata fastlane, reproducible build w CI, PRIVACY.md
   „zero telemetrii". To nie ficzer — to warunek publikacji na F-Droid; im wcześniej, tym lepiej.
5. **„Otwórz w PocketCode" (share-in / open-with)** (S) — otwieranie plików kodu z innych
   aplikacji i share sheet; działa offline, idealnie pod story F-Droid.
6. **Wyszukiwanie w projekcie** (M) — promocja FR-3.5; devowie oczekują „find in project”
   jako rzeczy oczywistej.
7. **Terminal quick-keys + „Co nowego"** (S) — klawisze Esc/Tab/Ctrl/strzałki (bez nich PTY
   jest nieużywalny na telefonie) oraz changelog w aplikacji budujący zaufanie.

## Co odpuścić na rzecz quick winów

- Nie przyspieszać v1.1 (build APK) — rootfs + agent to v1.0, build on-device może poczekać.
- Nie dokładać kolejnych agentów CLI (FR-6.10) — jeden dobrze działający OpenCode > trzy słabe.
- Nie inwestować w issues/Gists (FR-5.11, Could) — nice-to-have, niski wpływ na pierwszych userów.

## Ryzyka zbiorcze i mitigacje

- **Rate limit GitHub API bez tokena** (60 req/h) → cache w Room + sugestia logowania.
- **XSS w renderowanym Markdown** z niezaufanych repo → sanitizacja, bez skryptów.
- **F-Droid review może wymagać poprawek** → wczesny PR do fdroiddata + lokalny `fdroid build`.
- **Wydajność wyszukiwania na dużych projektach** → debounce, limity, tylko pliki tekstowe.
- **Intent-filters „open with" mogą irytować** → tylko rozszerzenia kodu, nie cały text/*.

## Sugerowana kolejność realizacji

1. F-Droid Ready Pack (równolegle z dev work — odblokowuje publikację)
2. Demo Workspace + terminal quick-keys (pierwsze 60 s)
3. Public GitHub browse + deep linki + podgląd README
4. Share-in / open-with
5. Project-wide search + changelog

## Top 3 (skrót)

1. **Demo Workspace** — wartość widoczna w < 60 s, bez konta i bez sieci.
2. **Publiczny GitHub bez logowania + linki github.com** — najniższy próg wejścia i viral loop.
3. **F-Droid Ready Pack** — reproducible build + metadata + privacy policy; bramka do pierwszych
   użytkowników na F-Droid.
