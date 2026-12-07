# PocketCode — RADICAL: rekomendacje po krytyce CHALLENGERa

Data: 2026-11-27
Wejście: radical-ideas.md (explorer), radical-report.md (explorer), radical-challenge.md (challenger), SPEC-Kai-Opencode-MiMo-2.6.md.

## Co przeżyło, co umarło

**UMARŁO:**
- **R1 PocketMesh (self-hosted CI runner na telefonie)** — najgroźniejsze ryzyko w całym zestawie: PRot nie izoluje kernela (FR-1.7), więc runner wykonujący arbitralne workflowy z internetu to wektor ataku na osobisty telefon. Wartość márnie przy darmowych GitHub-hosted runners i już zaplanowanym FR-7.7 (v1.2). Nie wracać do tej formy.
- **R4 Swarm z dedykowanym orkiestratorem** — największy koszt inżynierski dla solo deveva, a na telefonie z RAM 8 GB i tak skończy się kolejkowaniem. "Ekipa w kieszeni" to marketing, nie produkt.

**PRZEŻYŁO W ZAWĘŻONEJ FORMIE (viable-if-scoped):**
- **R2 Lokalny LLM** — jako dopracowanie istniejącego FR-6.6 (local endpoint) + przewodnik „Ollama w rootfs”, pełny pack `llm-local` dopiero po stabilnym v1.1. Model 4B max, wymagane 8 GB RAM, uczciwy marketing jakości.
- **R3 Multimodalny input** — voice-to-prompt (tak) + obraz jako załącznik do sesji (tak); wyciąć obietnicę „zdjęcie kartki → PR”. Każdy upload obrazu do chmury za jaw contingiem użytkownika.
- **R5 LAN Review** — tylko read-only diff + komentarze jako plik w workspace; token + TTL + mDNS; najpierw rozważyć tańszy „review bundle” (ZIP z diffem), który nie wystawia żadnego serwera.
- **R6 Night Shift** — kolejka zadań uruchamiana gdy telefon ładuje się, z twardymi limitami (max N wywołań / max $ tokenów per noc), wyłącznie diff-do-akceptacji, nigdy auto-push, opt-in z ostrzeżeniem o degradacji baterii. Komunikować, że część OEM-ów mimo wszystko zabije proces.
- **R7 Verify-Any-APK** — zacząć od „APK inspectora” (podpis apksigner, manifest uprawnień, dex) — zakres S, 80% wartości za 20% wysiłku. Pełny reproducible build jako oznaczony eksperyment, nigdy jako obietnica „SLSA verify”; raport musi rozróżniać „niezgodny” od „nie da się odtworzyć” i komunikować, że zgodny hash ≠ bezpieczny kod.

## Rekomendowana kolejność (solo dev, po v1.0–v1.2)

1. **R7-inspector (S)** — najtańszy, największy efekt wizerunkowy dla F-Droid.
2. **R3 voice-to-prompt (S–M)** — buduje się na istniejącym pipeline agenta, największy „wow” per wysiłek.
3. **R6 Night Shift (M, po v1.1)** — rozszerza już istniejący FR-7.4 build w tle; niskie koszty krańcowe, ale twarde capy kosztu obowiązkowe.
4. **R5 review bundle → LAN Review (M)** — najpierw wersja bez serwera; LAN tylko jeśli bundle okaże się niewygodny.
5. **R2 local endpoint polish → pack `llm-local` (M–L, po v1.1+)** — największa przewaga konkurencyjna (prywatność), ale największy scope; nie przed stabilnym v1.1.

## Zasady bezpieczeństwa obowiązujące wszystkie przeżyte propozycje

- FR-1.7: żadna funkcja wystawiająca telefon na sieć (R5) ani wykonująca kod bez nadzoru (R6) nie może ruszyć bez jawnej zgody i ostrzeżenia.
- Zawsze diff-do-akceptacji; żaden auto-push, nigdy.
- Limity: czas, liczba wywołań, koszt tokenów — szczególnie przy R6.
- Zero telemetrii bez zmian; jedyny nowy ruch sieciowy to opcjonalny upload obrazu/głosu do providera LLM (R3) — wyłącznie za zgodą per przypadek.

## Największa obawa challengera

Nie pojedynczy pomysł — **kumulacja zakresu**. Siedem propozycji M–L na głowę solo deveva, który ma jeszcze v1.0, v1.1 i v1.2 do dowiezienia, to prosta droga do wypalenia i porzucenia połowy funkcjonalności w pół drogi. Każda z ocalałych musi wejść jako mały, domknięty przyrost (S–M) z jasnym kryterium „skończone”, a R1 i R4 w ogóle nie wchodzą. Najgroźniejszy pojedynczy ficzer to R1: PRot + arbitralny kod z CI na osobistym telefonie to realny wektor ataku na kernel, nie teoretyczne ryzyko — dlatego został odrzucony mimo najbardziej paradygmatycznej nazwy.
