# MOBILE-DESIGN — PocketCode

## App Read
**APP READ:** pro dev-tool (coding agent + editor + terminal) for solo developers, dense/pro
language, leaning Material 3 native chrome with a terminal-green accent.
platforms: Android first-class (only). posture: per-platform-native (Material You).

## Diale (the three dials)
- **DESIGN_EXPRESSION: 3** — platform-native: system font (Roboto), native nav chrome (top/bottom bar), Material 3 components. No custom chrome.
- **MOTION_INTENSITY: 3** — native transitions + press feedback; no decorative animation.
- **VISUAL_DENSITY: 7** — pro tool: dense rows, mono for paths/metrics, minimal whitespace.

## Paleta (jeden akcent, jeden ramp szarości)
- Akcent: **terminal green** `#34D399` (light) / `#4ADE80` (dark) — 10% użycia (CTA, aktywna zakładka, status "online").
- Baza: neutralny ramp M3 (surface/background), tekst 100/70/50% opacity.
- Dark-first: domyślnie ciemny motyw (dev tool nocny), jasny jako opcja.
- Zakazane: indigo `#6366F1/#7C3AED/#8B5CF6`, gradienty, emoji jako ikony.

## Typografia
- System font (Roboto), max 4 rozmiary: display/title/body/caption.
- Mono (JetBrains Mono / Roboto Mono) dla: ścieżek plików, nazw repo, logów terminala, tokenów.

## Spacing
- Siatka 4/8: 4, 8, 12, 16, 24, 32. Padding ekranu: 16 (dense).
- Touch targety ≥ 44dp. Wysokość wiersza listy: spójna (72dp z supporting text).

## Stany ekranów (każdy ekran danych)
- loading: skeleton; empty: composed z CTA (np. projects: "Utwórz pierwszy projekt"); error: inline + retry; offline: banner (F-65).

## Ekrany (kolejność wdrożenia)
1. `projects` — lista + empty state + FAB + ⚙
2. `project/{id}` bottom-nav: chat / files / terminal
3. `settings` — formularz LLM (label nad polem, błąd pod polem)

## Kopiowanie (copy rules)
- Bez em-dash, bez wykrzykników, bez "Welcome back". Nazwy realne.
