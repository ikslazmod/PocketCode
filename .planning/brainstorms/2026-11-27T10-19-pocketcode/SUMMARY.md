# Brainstorm PocketCode — 2026-11-27T10-19

**Sesja:** 3 pary explorer/challenger (quickwins / highvalue / radical)
**Projekt:** PocketCode — natywna aplikacja Android jako mobilne środowisko deweloperskie (PRot rootfs + OpenCode + GitHub + on-device build)
**Ograniczenia:** solo dev, GPL-3.0, F-Droid, zero telemetrii, minSdk 28 arm64

---

## ✅ Przetrwały (po debacie z challengerami)

### Quick wins (v1.0)
| # | Pomysł | werdykt challengera | zakres |
|---|--------|--------------------|--------|
| Q1 | **Demo Workspace** po bootstrapie (nie "60s offline") | viable — rootfs musi się najpierw pobrać | S |
| Q2 | **Publiczny clone bez tokena** + deep link jako share-sheet | viable — Contents API bez auth demoted do v1.1 | S |
| Q3 | **F-Droid Ready Pack** równolegle, nie po kolei | gate, nie feature — zacząć od razu | S |
| Q4 | **Terminal quick-keys** (Esc/Tab/Ctrl) | awansowane do **Must** (FR-4.4) | S |
| Q5 | **Open-with / share-in** dla plików kodu | viable — tylko rozszerzenia kodu, nie `text/*` | S |
| Q6 | **Markdown preview Compose-native** (nie WebView) | viable — unika XSS z niezaufanych repo | S |

### High value (v1.1–v1.2)
| # | Pomysł | werdykt | zakres |
|---|--------|----------|--------|
| H1 | **ShipIt Loop** — agent buduje, naprawia błędy, instaluje APK (max 3 próby, limity tokenów/czasu, opt-in) | viable-if-scoped — flagship v1.1 | M |
| H2 | **PR Copilot** — LLM generuje commit msg/tytuł/opis PR z diffa, zawsze edytowalne | viable | S |
| H3 | **Remote Runner** (GitHub Actions `workflow_dispatch`, polling logów, pobieranie artefaktu) | viable — już FR-7.7 | M |
| H4 | **Widgety / QS tile / share target** | viable — v1.1 | S |
| H5 | **Smart Editor** — diagnostyka z LSP OpenCode (nie własny klient LSP) | viable-if-scoped | M |

### Radical (v1.2+ / eksperymenty)
| # | Pomysł | werdykt | zakres |
|---|--------|----------|--------|
| R2 | **Lokalny LLM** — najpierw guide Ollama w rootfs, dopiero potem pack `llm-local` | viable-if-scoped — po v1.1 | L |
| R3 | **Voice-to-prompt + obraz jako załącznik** (bez magii "kartka → PR") | viable-if-scoped | M |
| R5 | **LAN Review** — read-only diff, ewentualnie "review bundle" ZIP zamiast serwera | viable-if-scoped | M |
| R6 | **Night Shift** — kolejka zadań nocą, twarde limity $, diff-only, nigdy auto-push | viable z ostrzeżeniem o Doze | M |
| R7 | **APK Inspector** (podpis, uprawnienia, dex) jako pierwszy krok | viable — 80% wartości za 20% wysiłku | S |

---

## ❌ Odrzucone przez challengerów

| Pomysł | Dlaczego |
|--------|----------|
| Airplane Agent (Ollama 4–5 GB w PRot) | łamie non-goal §8, OOM na większości urządzeń, 10–30 tok/s nieużywalne — prawdziwy local LLM dopiero v2 przez NPU |
| PocketMesh (telefon jako węzeł CI) | PRot nie jest granicą bezpieczeństwa (FR-1.7) — self-hosted runner na osobistym telefonie to realny wektor ataku; FR-7.7 pokrywa 90% wartości |
| Swarm agentów | największy koszt inżynierski dla solo dev; na 8 GB telefonie degraduje się do kolejki |
| "60 sekund bez sieci" jako narracja | fizycznie niemożliwe — rootfs 180 MB musi się pobrać |
| WebView do markdown | XSS z niezaufanych repo — tylko Compose-native |
| Unauthenticated Contents API browsing | 60 req/h per IP, brutalne na mobile NAT |
| Napkin sketch → PR | lokalny multimodal nierealistyczny, cloud wymaga zgody per obraz |

---

## 🔴 Główne ryzyko (zgodnie wszystkich challengerów)

**Akumulacja zakresu, nie pojedyncze pomysły.** Solo-dev v1.0 = rootfs/PRot + edytor + PTY + quick-keys + GitHub + OpenCode z modalem + packi, plus 4–5 quick winów. Każdy "survivor" musi być małym, zamkniętym przyrostem (S–M) z jasnym done-criterion.

**Zalecana kolejność:** R7-inspector → R3 voice → Q1 demo → Q4 quick-keys → H2 PR Copilot → H1 ShipIt (capped) → R6 Night Shift → R5 LAN Review → R2 local LLM.

---

## 🧹 Housekeeping

Challenger highvalue zauważył, że root `SPEC.md` (PocketAgent, MIT, minSdk 26) **koliduje** z `_docs/SPEC-Kai-Opencode-MiMo-2.6.md` (PocketCode, GPL-3.0, minSdk 28) — zaleca archiwizację starego draftu, żeby nikt nie planował przeciwko niemu.

---

## 📁 Pełne raporty

- [quickwins-ideas.md](quickwins-ideas.md) / [quickwins-report.md](quickwins-report.md) / [quickwins-challenge.md](quickwins-challenge.md) / [quickwins-challenge-report.md](quickwins-challenge-report.md)
- [highvalue-ideas.md](highvalue-ideas.md) / [highvalue-report.md](highvalue-report.md) / [highvalue-challenge.md](highvalue-challenge.md) / [highvalue-challenge-report.md](highvalue-challenge-report.md)
- [radical-ideas.md](radical-ideas.md) / [radical-report.md](radical-report.md) / [radical-challenge.md](radical-challenge.md) / [radical-challenge-report.md](radical-challenge-report.md)
