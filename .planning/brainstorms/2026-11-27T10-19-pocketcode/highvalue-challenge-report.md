# Refined Recommendations After Challenger Review
**Date:** 2026-11-27 | **Role:** CHALLENGER → final refined recs
**Basis:** explorer's 7 ideas, challenged against `SPEC-Kai-Opencode-MiMo-2.6.md` (ground truth). Full reasoning in `highvalue-challenge.md`.

## Verdict summary

| # | Idea | Verdict | Decision |
|---|------|---------|----------|
| 1 | ShipIt Loop | **viable-if-scoped** | v1.1, capped (max 3 attempts, hard token/wall-clock caps, dedicated opt-in "ShipIt mode" for build permission) |
| 2 | PR Copilot | **viable** | v1.1 core (commit msg + PR body, mandatory inline edit); heuristic offline fallback; release-notes/asset upload in v1.2 |
| 3 | Remote Runner | **viable** | v1.2 as spec'd (FR-7.7); starter workflow opt-in + idempotent; logs via polling, not SSE |
| 4 | Airplane Agent (Ollama in PRot) | **drop** | Conflicts with §8 non-goal (no on-device models); PRot+Ollama = OOM/thermal risk on most minSdk-28 devices; true offline inference revisit in v2 via NPU. Use existing "local compatible endpoint" provider (FR-6.6) for LAN Ollama |
| 5 | Smart Editor (LSP) | **viable-if-scoped** | Diagnostics + go-to-def via OpenCode's own LSPs in v1.2/v1.3; no custom LSP client / autocomplete yet |
| 6 | SSH thin client | **viable-if-scoped** | v1.2: SFTP + remote shell (already spec'd FR-8.x); remote agent = stretch only |
| 7 | Widgets / QS tile / share target | **viable** | v1.1, scope S, low risk |

## Recommended commitments

**v1.1 (pick max 3):**
1. **ShipIt Loop — capped version.** Not the fully autonomous loop: max 3 attempts, one user confirmation per attempt (or explicit opt-in mode that pre-authorizes `gradlew` only), hard caps on tokens and wall-clock, structured error parsing from `--console=plain`. Even capped, it's the demo-able flagship.
2. **PR Copilot core** — AI commit message + PR title/body in the existing FR-5.7 flow, editable before send, plus a no-LLM conventional-commits fallback for offline use.
3. **Widgets / QS tile / share target** — cheap system-level presence.

**v1.2:**
4. **Remote Runner** as spec'd, with opt-in starter workflow; artifact download with SHA check before install; polling-based logs (GitHub has no log SSE).
5. **SSH/SFTP + remote shell** (FR-8.1–8.3 elevation). Remote agent only as stretch.
6. **LSP diagnostics via OpenCode** if capacity remains — otherwise stays v1.3 per spec.

**Dropped:** Airplane Agent in its proposed form (spec non-goal + hardware reality). Revisit on-device inference properly in v2 (NPU), and document the LAN-endpoint path meanwhile.

## Top concern
**ShipIt's interaction with the permission model and device limits.** An autonomous agent running 5–20 min Gradle builds in PRot on a phone will hit OOM on non-flagship devices, thermal throttle, and — if caps are missing — runaway API spend on unfixable errors (especially aapt2 emulation failures). It also needs a deliberate exception to FR-6.4's per-command permission modal. Ship only the capped, opt-in variant; build the shared loop-guardrail component (attempts/tokens/wall-clock) before any second autonomous feature.

## Housekeeping
- Archive/rename root `SPEC.md` (stale PocketAgent draft: MIT, minSdk 26, Firebase telemetry, Play in phase 3) so no one plans against it. The Kai spec is the only ground truth.
