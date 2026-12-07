# PocketCode — RADICAL: krytyka CHALLENGERa

Data: 2026-11-27
Rola: CHALLENGER (devil's advocate) — każda propozycja z radical-ideas.md poddana próbie: wykonalność (solo dev, Android, PRot), wartość (czy to prawdziwy problem?), ryzyka (co faktycznie może pójść źle), alternatywy (prostsza droga).
Ground truth: SPEC-Kai-Opencode-MiMo-2.6.md (v1.0/v1.1/v1.2, FR-1.7, §8 non-goals), SPEC.md.

---

## R1. PocketMesh — telefon jako węzeł CI

**VERDICT: DROP** (w zaproponowanej formie self-hosted runnera; lokalna farma buildów = osobna, mniejsza propozycja, patrz alternatywa)

**Feasibility:** Technicznie `actions/runner` istnieje na arm64 Linux i może działać w PRot — ale to nie jest "dodać feature", to osobny pakiet w rootfs, jego aktualizacje, rejestracja runnera, rotacja tokenów, lifecycle procesu związany z aplikacją. Solo dev utrzymujący to równolegle z v1.0–v1.2? Nie.

**Value:** Prawdziwy problem istnieje (koszt/własność CI), ale darmowe GitHub-hosted runners + już zaplanowany w v1.2 remote runner (FR-7.7: `workflow_dispatch` + artefakt) pokrywają 90% potrzeby. Self-hosted runner na telefonie to nisza w niszy.

**Risks — najpoważniejsze ze wszystkich siedmiu propozycji:** FR-1.7 mówi wprost: PRot nie jest granicą bezpieczeństwa. Self-hosted runner wykonuje **arbitralny kod z internetu** (workflow), a PRot współdzieli kernel hosta — złośliwy workflow nie "ucieka z rootfs", on w ogóle nie jest w rootfs jako granica; atakuje syscalle kernela Androida na osobistym telefonie użytkownika, który ma na nim bankowość, komunikatory, dane. To nie jest teoretyczne ryzyko — to realny wektor ataku na urządzenie głównego. Dodatkowo: bateria ładowana 24/7 (degradacja ogniwa), termals, rate limity GitHuba.

**Alternatives:** Lokalna kolejka buildów na starym telefonie bez wykonywania niezaufanego kodu (czyli R6 night shift na osobnym urządzeniu). Albo samo FR-7.7 z v1.2 i koniec tematu.

---

## R2. Pack „lokalny LLM” (Ollama + GGUF w rootfs)

**VERDICT: VIABLE-IF-SCOPED** — ale scope zaczyna się od czegoś znacznie mniejszego niż pack: od dopracowania już istniejącego FR-6.6 ("lokalny kompatybilny endpoint"). Ollama w rootfs to po prostu lokalny endpoint — non-goal §8 ("wbudowane modele LLM") dotyczy bundlowania modeli w APK, a nie endpointu użytkownika, więc propozycja nie musi łamać non-goala, jeśli modele pobiera użytkownik z HuggingFace, a nie my hostujemy.

**Feasibility:** llama.cpp/Ollama na arm64 w PRot działa (Termux to dowodzi). Ale: 4B Q4 na urządzeniu z 8 GB RAM minus rootfs minus OpenCode to margines, nie komfort; 8B odpada na większości telefonów. Prędkość kilku tokenów/s — akceptowalne przy refaktoryzacji, bolesne w długich sesjach. Scope "L" jest optymistyczny; realnie M–L (pack + UI wyboru modelu + zarządzanie pobieraniem 3–8 GB + ostrzeżenia RAM).

**Value:** Najsilniejszy diferenciator prywatnościowy w całym zestawie — "kod nigdy nie opuszcza telefonu" jako pierwsza klasa produktu. Dla kodu firmowego/tajnego to killer feature. Ale jakość 4B vs cloud przy zadaniach koderskich to realna przepaść — marketing musi być uczciwy.

**Risks:** RAM (crash-e agenta mid-session), battery drain, rozmiar packa vs F-Droid (rozwiązane przez linki do HF, nie hosting), licencje modeli OK, ale zero hostowania własnego. Solo dev musi utrzymywać kolejny pack.

**Alternatives:** Najpierw: porządne wsparcie "local endpoint" w UI (FR-6.6 już to zakłada) + dokumentacja "Ollama w rootfs krok po kroku". Pack `llm-local` dopiero gdy v1.1+ jest stabilne.

---

## R3. Sketch/Voice-to-PR — zdjęcie kartki → PR

**VERDICT: VIABLE-IF-SCOPED** — zawęź do voice-to-prompt + załącznik obrazu jako kontekst; wytnij obietnicę "szkic → działający ekran".

**Feasibility:** Kamera i mikrofon to trivialna część. Trudna część to model multimodalny — explorer sam przyznaje, że lokalnie na telefonie nierealne, więc wymaga chmury. Wysyłanie obrazu do chmurowego LLM mieści się w FR-9.1 (ruch do providera LLM), ale siedzi w szarej strefie story "zero wysyłania kodu" — użytkownik wysyła obraz, nie kod, ale obraz może zawierać kod na kartce. Wymaga jawnej zgody per obraz.

**Value:** "Wow effect" największy z siedmiu, ale czy to prawdziwy problem? Pipeline (agent implementuje feature z opisu) już istnieje — wąskim gardłem jest jakość agenta, nie input. Voice memo → prompt to realna wygoda (S3 "z ulicy"). Zdjęcie szkicu → specyfikacja to raczej demo niż narzędzie pracy.

**Risks:** Halucynacje modelu przy ekstrakcji specyfikacji z obrazu (częściowo łagodzone przez istniejący diff review FR-6.5), liability za "zautomatyzowany PR z serwetki", STT lokalny (Whisper) to osobny drogi scope.

**Alternatives:** Zacząć od samego voice-to-prompt (STT przez API providera LLM albo mały lokalny model) — M→S. Obraz jako załącznik do sesji agenta (już możliwe przez istniejący kontekst), bez magii "kartka → PR".

---

## R4. Swarm — rój wyspecjalizowanych agentów

**VERDICT: DROP** (w formie dedykowanego orkiestratora; sekwencyjny pipeline jako makro — patrz alternatywa)

**Feasibility:** Orkiestrator przekazujący artefakty między 4 agentami to nowy, nietrywialny komponent — największy koszt inżynierski dla solo deva z całej listy. RAM: 4 instancje OpenCode + rootfs na 8 GB? Fizycznie nie — swarm musiałby być kolejkowany, czyli i tak sekwencyjny, tylko z narzutem.

**Value:** Multi-agent to paradygmat 2026 na desktopie, ale na telefonie z prędkością kilku tokenów/s 4 kolejne sesje LLM to wall-time liczony w dziesiątkach minut dla jednego taska. "Jednoosobowa ekipa w kieszeni" to w praktyce marketing.

**Risks:** Koszt tokenów ×4, race conditions na plikach (worktree per agent pomagają, ale to kolejna warstwa), debugowanie "kto zawinił" gdy agenci się kłócą, lock-i i stan orkiestratora do odtworzenia po crashu.

**Alternatives:** Sekwencyjny planner→coder→reviewer jako **zapisana sekwencja promptów / makro w konfiguracji sesji** — zero nowego kodu, działa na istniejącym OpenCode. Jeśli OpenCode zys migración natywne subagenty — użyć ich zamiast własnego orkiestratora.

---

## R5. LAN Review — recenzja kodu w LAN, zero chmury

**VERDICT: VIABLE-IF-SCOPED** — read-only diff viewer + komentarze jako plik w workspace; bez edycji przez kolegę, bez real-time.

**Feasibility:** M jak podano. Ważna uwaga techniczna: serwer HTTP działa w procesie aplikacji (Kotlin, sandbox Androida), a nie w PRot — więc FR-1.7 dotyczy tu głównie tego, że workspace może zawierać złośliwy kod, który kolega przegląda, nie że serwer sam jest dziurą. Atakuje się kod serwera HTTP — wymaga tokenu bearer z TTL, bindowania do Wi-Fi, mDNS (`_pocketcode._tcp`) do odkrywania. Bez TLS w LAN — dokumentować.

**Value:** Nisza, ale spójna z etosem (F-Droid, zero telemetrii, air-gapped). Realny przypadek: klient on-site, tajny projekt, zespół bez konta GitHub. Nie łamie non-goala "edycja w czasie rzeczywistym dla wielu użytkowników" (§8), bo review jest read-only + komentarze.

**Risks:** Wektor ataku na LAN (ktoś w tym samym Wi-Fi) — mitigacja: token, krótki TTL, jawne wyłączenie, ostrzeżenie w UI. Utrzymanie osobnego web UI (HTML serwowany z aplikacji) to osobny front dla solo deveva.

**Alternatives:** Jeszcze prostsza wersja: eksport "review bundle" (ZIP z diffem + REVIEW.md) który kolega otwiera gdziekolwiek — zero serwera, zero ryzyka sieciowego. LAN Review dopiero gdy bundle okaże się niewygodny.

---

## R6. Night Shift — kolejka zadań agenta na noc

**VERDICT: VIABLE-IF-SCOPED** — z twardymi ograniczeniami: kolejka, limity kosztu tokenów per noc, wyłącznie diff-do-akceptacji (nigdy auto-push), opt-in z ostrzeżeniem o baterii.

**Feasibility:** FR-7.4 już daje build w tle przez Foreground Service; FR-9.4 przewiduje ostrzeżenie o optymalizacji baterii. Nowe jest: scheduler kolejki zadań agenta + Doze-aware execution. Na wielu OEM-ach (Samsung, Xiaomi) proces zostanie zabity mimo foreground service — użytkownik musi ręcznie wyłączyć battery optimization, aplikacja może tylko poprowadzić (jak FR-9.4). Sideload flavor z targetSdk 28 (ADR-04) daje więcej swobody niż Play, ale fizyki nie oszuka.

**Value:** Prawdziwy i lubiany paradygmat "async dev" — telefon ładuje się 8h, moc stoi bezczynnie. Wymaga dojrzałego v1.1 (build w tle) i opcjonalnie R2 (lokalny model = zero kosztu tokenów w nocy).

**Risks:** Doze kill (funkcja będzie działać nierówno między urządzeniami — UX musi to komunikować), degradacja baterii przy 8h ładowania + obliczeniach (throttling CPU, dokumentacja), koszt tokenów bez nadzoru (twardy cap: max N wywołań / max $ per noc — kluczowe), błędy agenta bez nadzoru (zawsze diff, nigdy auto-push).

**Alternatives:** Zacząć od ręcznej kolejki ("uruchom quando podłączony do ładowania") zamiast cron-like schedulera — mniej magii, mniej zawodnych ścieżek Doze.

---

## R7. Verify-Any-APK — weryfikacja odtwarzalności on-device

**VERDICT: VIABLE-IF-SCOPED** — zacząć od tego, co tanie i pewne (podpis, manifest uprawnień, kluczowe pliki), a pełny reproducible hash traktować jako eksperyment, nie obietnicę.

**Feasibility:** Porównanie podpisu (apksigner) i manifestu to S–M i działa zawsze. Pełna odtwarzalność builda Androida (aapt2, zip ordering, timestampy, Gradle cache) to jeden z najtrudniejszych problemów w reproducible-builds — fałszywe negatywy będą częste mimo uczciwego kodu. Build 20–60 min na telefonie. Wiele APK w ogóle nie zbuduje się w PRot (NDK, zależności x86).

**Value:** Najsilniejszy magnes PR-owy dla świata F-Droid/open source — supply-chain security on-device to rzeczywiście biała plama. Ale fraza "SLSA verify" w materiałach byłaby przereklamowaniem.

**Risks:** Fałszywe alarmy niszczą zaufanie do całej funkcji — UX musi rozróżniać "niezgodny" od "nie da się odtworzyć". Fałszywe poczucie bezpieczeństwa: zgodny hash ≠ bezpieczny kod (złośliwe źródła też się zbudują) — raport musi to komunikować wielkimi literami. Pinning sum kontrolnych zależności Gradle.

**Alternatives:** MVP = "APK inspector": podpis, uprawnienia vs deklaracje, rozmiar, dex — sama analiza, bez budowania. To S i daje 80% wartości za 20% wysiłku. Reproducible build jako osobny, oznaczony eksperymentem ficzer.

---

## Podsumowanie werdiktów

| # | Pomysł | Werdikt | Główny powód |
|---|--------|---------|--------------|
| R1 | PocketMesh (CI node) | **DROP** | PRot + arbitralny kod z internetu = atak na kernel osobistego telefonu (FR-1.7); v1.2 FR-7.7 pokrywa 90% wartości |
| R2 | Lokalny LLM pack | **VIABLE-IF-SCOPED** | Zacząć od FR-6.6 local endpoint + guide, pack później; 4B/8GB to margines |
| R3 | Sketch/Voice-to-PR | **VIABLE-IF-SCOPED** | Voice-to-prompt tak, "kartka → PR" nie; multimodalność wymaga chmury |
| R4 | Swarm agentów | **DROP** | Orkiestrator to największy koszt solo deveva; na telefonie i tak sekwencyjny; użyj makr/subagentów |
| R5 | LAN Review | **VIABLE-IF-SCOPED** | Read-only + komentarze; najpierw rozważ "review bundle" ZIP bez serwera |
| R6 | Night Shift | **VIABLE-IF-SCOPED** | Twarde capy kosztu, diff-only, opt-in; Doze zabije to na części OEM |
| R7 | Verify-Any-APK | **VIABLE-IF-SCOPED** | Zacząć od inspektora APK (podpis/uprawnienia), reproducible build = eksperyment |

**Nic nie jest "viable" bezwarunkowo** — solo dev + v1.0–v1.2 przed sobą oznacza, że każda z tych propozycji musi przejść przez sito zakresu.
