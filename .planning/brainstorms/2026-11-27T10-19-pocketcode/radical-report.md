# PocketCode — RADICAL: raport zbiorczy z brainstormu

Data: 2026-11-27
Wejście: SPEC.md (PocketAgent), _docs/SPEC-Kai-Opencode-MiMo-2.6.md (PocketCode), _docs/Agora - Free.md
Ograniczenia ramowe: solo dev, open source (GPL-3.0), zero telemetrii, offline-first, F-Droid, arm64 only, minSdk 28.

## Teza raportu

PocketCode ma dziś unikalny zestaw fundamentów, którego nie ma żaden inny mobilny dev-tool: **własny rootfs Linux (PRot) + prawdziwe PTY + headless agent (OpenCode) + build APK on-device + głęboka integracja GitHub — w jednej aplikacji**. Radykalne kierunki nie powinny doklejać nowych ficzerów do tej listy, tylko **zmienić rolę telefonu**: z klienta (który korzysta z chmury) w infrastrukturę (która sama buduje, weryfikuje i współpracuje lokalnie).

## 7 propozycji — przegląd

| # | Nazwa | Jednozdaniowe „co” | Scope | Fundament, na którym stoi |
|---|-------|--------------------|-------|------------------------------|
| R1 | PocketMesh | Telefon = węzeł CI / farma buildów z starych urządzeń | L | v1.2 remote runner + v1.1 build |
| R2 | Lokalny LLM pack | W pełni offline'owy agent (Ollama + GGUF w rootfs) | L | rootfs + packi + OpenCode endpoint |
| R3 | Sketch/Voice-to-PR | Zdjęcie kartki lub voice memo → PR | M | agent + GitHub PR + multimedia telefonu |
| R4 | Swarm agentów | Równolegli wyspecjalizowani agenci (planner/coder/reviewer/tester) | L | sesje OpenCode + diff review + PTY |
| R5 | LAN Review | Recenzja kodu przez przeglądarkę w lokalnej sieci, zero chmury | M | HTTP localhost + workspace |
| R6 | Night Shift | Kolejka zadań agenta na noc podczas ładowania | M | v1.1 build w tle + FR-9.4 |
| R7 | Verify-Any-APK | Weryfikacja odtwarzalności dowolnego APK on-device | M | v1.1 build + rootfs + apksigner |

## Synergia między propozycjami

- **R2 × R6** = w pełni darmowy, w pełni prywatny agent nocny (zero tokenów, zero wycieku kodu).
- **R1 × R7** = telefon jako węzeł weryfikujący buildy (CI + audyt odtwarzalności w jednym).
- **R4 × R3** = multimodalny input + swarm = „pokaż szkic, rano masz PR od zespołu agentów”.
- **R5 × R1** = lokalny mesh bez GitHuba: review i buildy w zamkniętej sieci (air-gapped dev).

## Rekomendacja kolejności (dla solo dev)

1. **R3 (M)** — najmniejszy scope, największy efekt „wow”, buduje się na istniejącym pipeline.
2. **R6 (M)** — rozszerza już zaplanowany v1.1 build w tle; niski koszt marginalny.
3. **R5 (M)** — wyróżnik prywatnościowy, pasuje do etyki F-Droid/zero-telemetrii.
4. **R7 (M→L)** — silny magnes dla społeczności open source, ale technicznie najtrudniejszy (reprodukowalność).
5. **R2, R4, R1 (L)** — paradygmatyczne, ale wymagają dojrzałego v1.1+ i dużo RAM; R2 jako pierwszy z „dużych” (największa przewaga konkurencyjna).

## Wspólne ryzyka i zasady bezpieczeństwa

Wszystkie propozycje dziedziczą ostrzeżenie FR-1.7: **PRot nie jest granicą bezpieczeństwa**. Każda funkcja wystawiająca telefon na sieć (R1, R5) lub wykonująca kod w nocy bez nadzoru (R6) musi mieć: wyraźne ostrzeżenie, zgodę użytkownika, brak auto-push (zawsze diff do akceptacji) i limity (czas/liczba wywołań/koszt tokenów). Żadna propozycja nie łamie „zero telemetrii” — R3 wymaga co najwyżej opcjonalnego, jawnego wysłania obrazu do chmurowego modelu multimodalnego (do decyzji użytkownika; alternatywa: lokalny STT/OCR w packu).
