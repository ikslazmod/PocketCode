# PocketCode — RADICAL: nowe kierunki i zmiany paradygmatu

Data: 2026-11-27
Rola: EXPLORER (brainstorm) — propozycje nieoczywiste, których żaden inny mobilny dev-tool nie robi.
Kontekst: PocketCode = PRot Ubuntu rootfs + OpenCode headless + GitHub + build APK on-device (v1.1). Solo dev, open source, zero telemetrii, offline-first, F-Droid, arm64 only, minSdk 28.

---

## R1. PocketMesh — telefon jako węzeł CI (stara szuflada telefonów = farma buildów)

**What:** PocketCode zamienia dowolną liczbę starych telefonów podłączonych do prądu i Wi-Fi w prywatne, self-hosted runery GitHub Actions (lub lokalny mesh buildów). Telefon rejestruje się jako runner (`actions/runner` w rootfs), przyjmuje `workflow_dispatch` i buduje APK — użytkownik dostaje powiadomienie z artefaktem. Opcjonalnie: mesh lokalny, gdzie kilka telefonów dzieli zadania (sharding Gradle) bez żadnej chmury.

**Why:** Każdy dev ma starego Androida w szufladzie. Żaden mobilny dev-tool nie oferuje „phone-as-CI”. To zmiana paradygmatu: telefon przestaje być tylko klientem — staje się infrastrukturą. Idealnie pasuje do v1.2 (remote runner) i ducha offline-first (mesh działa w LAN bez GitHuba).

**Scope:** L (MVP meshu: pojedynczy telefon jako runner lokalny; pełny mesh = L+)

**Risks:**
- Bateria i termals — ładowanie 24/7 degraduje ogniwo; mitigacja (np. limit ładowania do 80%) wykracza poza zakres aplikacji — dokumentować ryzyko.
- PRot nie jest granicą bezpieczeństwa (FR-1.7) — złośliwy workflow może „wyciec” poza rootfs na poziomie kernela; runner musi mieć osobny profil zagrożenia i wyraźne ostrzeżenie.
- GitHub Actions wymaga stałego połączenia i rejestracji runnera — rate limity, unieważnianie tokenów.
- Solo dev: utrzymanie `actions/runner` w rootfs to osobny pakiet i aktualizacje.

---

## R2. Pack „lokalny LLM” — w pełni offline'owy agent (Ollama + GGUF w rootfs)

**What:** Nowy pack `llm-local`: Ollama (lub llama.cpp) w rootfs + mały model GGUF (np. Qwen3-Coder 4B/8B, ~3–5 GB). Agent OpenCode działa wtedy całkowicie offline — zero wysyłania kodu do chmury. Klucze API przestają być wymagane; model dobierany per-projekt. To bezpośrednie złamanie non-goala „wbudowane modele LLM” — ale jako dobrowolny pack, nie bundel w APK.

**Why:** Paradygmat: „twój kod nigdy nie opuszcza telefonu” jako pierwsza klasa produktu, nie lukratywna opcja. Dla kodu firmowego/tajnego to killer feature, którego nie ma żaden inny mobilny agent (wszystkie wymagają chmury). Offline-first przestaje dotyczyć tylko edytora, a zaczyna dotyczyć całego agenta.

**Scope:** L (pack + integracja OpenCode z endpointem lokalnym; UI wyboru modelu = M)

**Risks:**
- RAM: 8 GB urządzenia minus rootfs minus model — 4B model działa, 8B marginalnie; trzeba wymagać min. 8 GB RAM i ostrzegać.
- Prędkość tokenów na ARM (kilka tokenów/s) — akceptowalne do refaktoryzacji, bolesne przy długich sesjach; battery drain.
- Rozmiar packa 3–8 GB vs. limit „offline-first” — do pobrania przez Wi-Fi, cache'owane.
- Jakość modelu vs. cloud — honest marketing: „działa offline, płacisz jakością”.
- Licencje modeli (Apache/MIT) OK dla F-Droid, ale redystrybucja GGUF przez repo/PocketCode — lepiej link do oficjalnych źródeł (HuggingFace), nie hostować samemu.

---

## R3. Sketch/Voice-to-PR — multimodalny input: zdjęcie kartki → pull request

**What:** Użytkownik robi zdjęcie szkicu UI na kartce, nagrywa 30-sekundowy voice memo albo wrzuca screenshot błędu. Multimodalny model (z API lub lokalny) zamienia to w specyfikację, agent OpenCode w rootfs implementuje feature end-to-end, a aplikacja otwiera PR z opisem, diffem i załączonym oryginalnym obrazem/dźwiękiem. „Zamień to zdjęcie w działający ekran logowania”.

**Why:** Telefon ma aparat i mikrofon — żaden dev-tool na telefonie tego nie używa jako interfejsu. To zmiana paradygmatu inputu: nie piszesz promptu, pokazujesz. Idealne „z ulicy” (scenariusz S3) — szkic na serwetce w kawiarni staje się PR.

**Scope:** M (kamera/voice → załącznik do sesji agenta; generowanie specyfikacji; reszta to istniejący pipeline agenta)

**Risks:**
- Modele multimodalne lokalnie na telefonie — praktycznie nierealne; wymaga chmury (konflikt z R2 i „zero wysyłania kodu”, ale użytkownik wysyła tylko obraz, nie kod — do przemyślenia w security modelu).
- Jakość ekstrakcji specyfikacji z obrazu — halucynacje; wymaga confirm flow (diff review już istnieje).
- Voice: STT on-device (Whisper small przez pack) możliwe offline — drogi scope.
- Prawa do obrazów/dźwięków — lokalne przetwarzanie, brak uploadu poza opcjonalnym modelem.

---

## R4. Swarm — rój wyspecjalizowanych agentów na jednym telefonie

**What:** Zamiast jednego agenta: 4 wyspecjalizowane instancje OpenCode działające równolegle w osobnych sesjach/rootfs-owych katalogach workspace'u: **Planner** (rozkłada task), **Coder** (pisze kod), **Reviewer** (robi code review diffu), **Tester** (pisze i odpala testy przez PTY). Orkiestrator w aplikacji (lekki, lokalny) przekazuje artefakty między nimi: Planner → ticket → Coder → diff → Reviewer → werdykt → poprawki → Tester → wynik → podsumowanie do użytkownika. „Jednoosobowa ekipa dev w kieszeni”.

**Why:** Single-agent loop to paradygmat 2024. Multi-agent orchestration to 2026 — ale na telefonie nikt tego nie robi. PocketCode ma już wszystko, czego trzeba: wiele sesji PTY, uprawnienia per-sesja, diff review. To naturalna ewolucja v1.0, nie osobny produkt.

**Scope:** L (MVP: sekwencyjny planner→coder→reviewer w UI = M; równoległy swarm z orkiestratorem = L)

**Risks:**
- Koszt tokenów ×4 (każdy agent osobna sesja LLM) — drogie; można miksować modele (planner drogi, tester tani/lokalny).
- Race conditions na plikach — Coder i Tester edytują ten sam workspace; potrzebny lock / osobne worktree per agent (git worktree w rootfs — wykonalne).
- RAM/CPU: 4 agenty + rootfs na telefonie — realnie 2 równoległe max na 8 GB; swarm musi być kolejkowany.
- Debugowanie „kto zawinił” gdy swarm się kłóci — logi per-agent, UI musi to ogarnąć.
- Solo dev: orkiestrator to nowy, nietrywialny komponent.

---

## R5. LAN Review — recenzja kodu w lokalnej sieci, zero chmury

**What:** PocketCode wystawia workspace przez lokalny serwer HTTP (tylko w Wi-Fi, opcjonalnie z hasłem / mTLS-like tokenem) — kolega z laptopem w tej samej sieci otwiera w przeglądarce `http://<telefon>:port`, widzi diff, pliki i komentuje inline (komentarze wracają jako plik `REVIEW.md` w workspace lub propozycje zmian). Bez GitHuba, bez chmury, bez konta — „air-gapped code review”.

**Why:** Paradygmat: współpraca nie wymaga SaaS. Żaden mobilny dev-tool nie oferuje hostowania sesji review lokalnie. Idealne dla zespołów, klientów on-site, tajnych projektów i F-Droidowej etyki. Telefon staje się serwerem deweloperskim.

**Scope:** M (read-only diff viewer + komentarze; edycja przez kolegę = L)

**Risks:**
- Bezpieczeństwo: wystawienie serwera na LAN to wektor ataku — token, bind do konkretnego interfejsu, ostrzeżenie FR-1.7 (PRot nie izoluje kernela), opcja wyłączenia.
- Brak TLS w LAN — token bearer + krótki TTL; dokumentować ograniczenia.
- NAT/odkrywanie — mDNS (`_pocketcode._tcp`) żeby laptop znalazł telefon bez wpisywania IP.
- Solo dev: utrzymanie webowego UI review (osadzony serwer + HTML) to osobny front.

---

## R6. Night Shift — agent pracujący w nocy, gdy telefon ładuje

**What:** Kolejka zaplanowanych zadań („night shift”): użytkownik zostawia telefon na nocnej ładowarce, a PocketCode (foreground service świadomy Doze, z wyłączonymi ograniczeniami baterii — FR-9.4 już to przewiduje) wykonuje zadania z kolejki: aktualizacje zależności + PR, refaktoryzacja, wygenerowanie dokumentacji, migracje. Rano użytkownik dostaje jedno powiadomienie z podsumowaniem: N zadań, M PRów, diffy do akceptacji.

**Why:** Telefon ładuje się 8h w nocy — ta moc obliczeniowa stoi bezczynnie. Żaden mobilny dev-tool nie ma „batch agenta na noc”. To paradygmat „async dev”: nie kodujesz w nocy, telefon koduje za ciebie, ty tylko akceptujesz rano. Wymaga v1.1 (build w tle) + R2 (opcjonalnie lokalny model = zero kosztu tokenów w nocy).

**Scope:** M (kolejka zadań + Doze-aware foreground service + podsumowanie; scheduler cron-like)

**Risks:**
- Doze/Adaptive Battery brutalnie ubija procesy — wymaga wyłączenia optymalizacji baterii i „exact alarm” (zgoda użytkownika).
- Termals i bateria: 8h ładowania + 8h obliczeń = degradacja ogniwa; mitygacja: limit ładowania (na Samsungach/Battery Guard) poza zakresem — dokumentować, throttling CPU.
- Koszt tokenów w nocy bez nadzoru — limity wydatków per noc (max N wywołań / max $ ) — kluczowe.
- Błędy bez nadzoru — każda akcja agenta musi kończyć się diffem do akceptacji, nigdy auto-push.
- Play policy (v2) może to utrudnić — F-Droid sideload OK.

---

## R7. Verify-Any-APK — weryfikacja odtwarzalności: „czy ten APK naprawdę jest z tego kodu?”

**What:** Użytkownik podaje dowolny APK (pobrany z GitHub Releases, F-Droid, czy od klienta). PocketCode klonuje wskazane źródła, buduje APK on-device (v1.1) w czystym rootfs i porównuje: hash reprodukcyjny (apksigner + reproducible build Gradle), podpis, manifest uprawnień vs. deklarowane. Wynik: werdykt „zgodny / niezgodny / nie da się odtworzyć” + raport różnic (uprawnienia, dex, assety). To „SLSA verify” dla aplikacji mobilnych — z telefonu.

**Why:** Paradygmat zaufania: supply-chain security dla Androida jest dziś desktopowym tematem (reproducible-builds.org), ale nikt nie robi tego on-device. PocketCode jako jedyny ma jednocześnie rootfs, build i agenta — może być pierwszym „mobile reproducible-build verifier”. Silny magnes PR-owy dla świata F-Droid/open source.

**Scope:** M (MVP: build + porównanie podpisu i kluczowych plików; pełny reproducible hash = L)

**Risks:**
- Reprodukowalność buildów Android jest trudna (aapt2, zip ordering, timestampy) — częste „nie da się odtworzyć” mimo uczciwego kodu; UX musi to rozróżniać (fałszywe alarmy niszczą zaufanie).
- Czas: pełny build na telefonie = 20–60 min; akceptowalne tylko jako świadome „verify”.
- Fałszywe poczucie bezpieczeństwa: zgodny hash ≠ bezpieczny kod (złośliwy kod w źródłach też się zbuduje) — raport musi to komunikować.
- Zależności z sieci (Gradle deps) — cache i pinning sum kontrolnych.

---

## Notatka końcowa

Wszystkie propozycje zakładają reużycie istniejących fundamentów v1.0–v1.2 (rootfs, PTY, OpenCode, build APK, GitHub). Żadna nie wymaga nowego paradygmatu technicznego poza R2 (lokalny LLM) i R7 (reprodukowalność), które rozszerzają — nie burzą — obecne non-goale.
