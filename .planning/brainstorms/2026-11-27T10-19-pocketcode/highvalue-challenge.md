# CHALLENGER Critique — High-Value Ideas v1.1–v1.2
**Date:** 2026-11-27 | **Role:** CHALLENGER (skeptic pass)
**Ground truth used:** `_docs/SPEC-Kai-Opencode-MiMo-2.6.md` (PocketCode, GPL-3.0, minSdk 28 arm64, F-Droid, zero telemetry).

⚠️ **Doc hygiene flag first:** `/SPEC.md` at repo root is a stale earlier draft (project "PocketAgent", MIT license, minSdk 26, PRot as "Future" phase 3, Firebase Crashlytics, Play Store in phase 3). It directly contradicts the Kai spec on license, minSdk, telemetry, and distribution. If anyone on the team reads it as current, ideas get evaluated against the wrong constraints. Recommend archiving/renaming it (e.g. `SPEC-archive-PocketAgent.md`) before it causes a wrong decision.

---

## Idea 1 — ShipIt Loop (agent build-fix-install)
**VERDICT: viable-if-scoped**

- **Feasibility:** Builds on two already-committed v1.1 pieces (build runner FR-7.3/7.4, agent loop FR-6.x), so the marginal work is the loop binding + error surfacing, not new infra. BUT three real problems the proposal underweights:
  1. **Permission-model conflict.** FR-6.4 requires a modal for every agent command. An autonomous fix-rebuild loop either spams modals (useless) or needs a dedicated "ShipIt mode" that pre-authorizes `gradlew` — which quietly punches a hole in the permission model the spec treats as Must. Needs an explicit product decision, not an implementation detail.
  2. **RAM/thermal reality.** Gradle daemon + Android + PRot on an 8 GB device is tight; on the 4–6 GB devices that minSdk 28 arm64 admits, OOM-killing Gradle mid-loop is the *expected* outcome, not the edge case. FR-9.4's battery-optimization flow helps battery, not memory.
  3. **Cost guard.** A loop that retries compile errors can burn thousands of tokens on an unfixable error (e.g. aapt2 emulation failure from FR-7.2). Hard caps (attempts, wall-clock, tokens) are mandatory, not optional polish.
- **Value:** Genuinely unique — no mobile competitor can do agent-driven local builds. This is the flagship.
- **Alternatives (simpler):** (a) "assisted fix": user triggers build manually, on failure the app parses errors into structured diagnostics and offers "ask agent to fix" — no autonomous loop, no permission-model change; (b) capped ShipIt with max 3 attempts and one confirmation per attempt.
- **Scope correction:** L is optimistic; the capped version is M–L. Ship the capped version in v1.1, autonomy later.

## Idea 2 — PR Copilot (AI commit/PR/release notes)
**VERDICT: viable**

- **Feasibility:** Thin layer over FR-5.7 (PR creation, already S-priority) + the user's configured LLM provider. Diff summarization (file stats + truncated hunks) is the only real engineering. Rate limits and privacy are handled by existing patterns (FR-9.1 allows traffic to the user-chosen LLM provider; FR-5.2 key handling).
- **Value:** Real for the OSS-maintainer-on-mobile persona, but this is *polish*, not structural differentiation — every AI coding tool generates PR text now. Don't oversell it in marketing as a wedge.
- **Risks:** Hallucinated PR bodies — mitigated by mandatory inline edit before send (proposal already says this; make it non-optional in UI). Never auto-merge.
- **Alternative (simpler):** Conventional-commits heuristic from diff stats, no LLM call — ship as the offline fallback when no provider is reachable (fits offline-first ethos).

## Idea 3 — Remote Runner (GH Actions live logs + artifact install)
**VERDICT: viable (as spec'd, v1.2)**

- **Feasibility:** Already in the spec (FR-7.7 C-priority, v1.2 runner zdalny). Trigger `workflow_dispatch` + poll run status + fetch logs + download artifact are all plain GitHub REST. Note: GitHub does **not** offer SSE for Actions logs — the proposal's "SSE/polling" must be polling; fine, just don't promise real-time.
- **Value:** High for users with slow phones; structurally impossible for Termux/Acode, and Replit charges cloud fees for equivalent.
- **Risks:** The one-tap starter workflow writes YAML into the user's repo — must be opt-in, reviewed in-app before commit, and idempotent. Artifact download needs SHA verification before handing to the system installer (FR-7.5 pattern). Artifact retention expiry is GitHub-side; surface it.
- **Alternative (simpler):** Trigger + push-notification-style status + "open in browser"; artifact auto-install as the v1.2 stretch. The polished log viewer (step grouping, search) is nice-to-have — cut it if solo-dev time is tight.

## Idea 4 — Airplane Agent (local LLM via Ollama in rootfs)
**VERDICT: drop (as proposed)**

- **Direct spec conflict:** §8 non-goals explicitly exclude "wbudowane modele LLM (zawsze zewnętrzny provider lub endpoint użytkownika)". Shipping an Ollama pack + model manager is exactly the excluded feature. Reversing a written non-goal needs a deliberate product decision, not a brainstorm item.
- **Feasibility:** Worst-case engineering. A 7B Q4 model needs ~4–5 GB RAM inside PRot on top of Android's own footprint — OOM on anything but a flagship; 3B is memory-feasible but too weak for agentic coding loops. 10–30 tok/s on flagship means a multi-minute agent turn; painful. Thermal throttle makes it worse. Storage: rootfs × 3 rule must now also cover multi-GB models. PRot+Ollama stability is unproven on real devices.
- **Value:** The privacy/offline story is genuinely aligned with the ethos — but the *implementation* chosen (PRot + Ollama) is the slowest, most fragile way to get it.
- **Alternative (simpler, already in spec):** FR-6.6 already allows a "lokalny kompatybilny endpoint" provider — a user can point OpenCode at their own Ollama on the LAN with zero new app code. Document that. If true on-device inference is ever wanted, do it properly in v2+ via NPU (MediaPipe/Gemma on-device), not PRot+Ollama. Do not spend v1.2 on this.

## Idea 5 — Smart Editor (LSP in rootfs)
**VERDICT: viable-if-scoped (diagnostics only); drop the full LSP client for now**

- **Key insight the proposal misses:** OpenCode, running in the rootfs, **already spawns language servers internally** for its own context. Exposing OpenCode's diagnostics/go-to-def to the editor UI is far cheaper than writing a Kotlin LSP client + stdio-over-PRot transport + Compose suggestion popups (which is the real XL: editor UX for autocomplete on a phone is hard).
- **Feasibility:** Diagnostics-via-OpenCode = M, belongs in v1.2/v1.3 as the spec's backlog item already says ("Podgląd LSP w edytorze (diagnostyka z OpenCode)"). Own LSP client with autocomplete = defer to v1.3+; multiple concurrent servers in PRot = memory risk on par with Idea 4's.
- **Alternative (simpler):** Ship diagnostics + go-to-definition only, sourced from OpenCode. Autocomplete later.

## Idea 6 — Phone as Thin Client (SSH/SFTP + remote agent)
**VERDICT: viable-if-scoped (SFTP + shell yes; remote agent = stretch only)**

- **Feasibility:** FR-8.1–8.3 already commit SFTP + remote PTY shell as C-priority v1.2 — that part is not new scope, just elevation. The remote *agent* session streamed over SSH is the genuinely new, risky part: mobile-network latency on an SSE-streamed agent session is bad UX, and Apache MINA sshd adds APK size against the ≤60 MB budget (probably fine, but verify).
- **Value:** Real but niche — the target persona is a solo dev on a phone; how often are they SSH'd into a beefier box *and* want the agent there? Lower than it looks.
- **Risks:** Key UX (ed25519 in Keystore is right, but host-key verification UI is fiddly), security surface (keys must never hit plaintext — spec-consistent), streaming complexity.
- **Alternative (simpler):** v1.2 = SFTP edit + remote shell only (spec'd). Remote agent only if v1.2 ships early; otherwise v1.3.

## Idea 7 — Widgets / QS tile / share target
**VERDICT: viable (ship in v1.1)**

- **Feasibility:** Scope S is honest — AppWidget + Quick Settings tile (API 24+, fine on minSdk 28) + share intent are pure Android glue, no rootfs involvement. Widget-triggered build inherits the FR-7.4 foreground service + FR-9.4 battery flow, so no new risk class.
- **Value:** Low differentiation alone (★3) but high *perceived* value and near-zero cost; makes the app feel system-level. Good engagement feature.
- **Risks:** Minimal. Watch widget→foreground-service handoff on Doze; test on one low-end device.

---

## Cross-cutting concerns

1. **Scope discipline:** 7 ideas across two versions is too many for a solo dev. The report's own rule ("3 per version max") should be enforced harder.
2. **PRot fragility is the common root risk** for Ideas 1, 4, 5 — every "run X in rootfs" inherits it. Test on real devices, not emulators.
3. **Stale SPEC.md** (see top) can silently flip constraints (license, telemetry, minSdk) if consulted.
4. **Agent-loop guardrails** (attempts/tokens/wall-clock) must be a shared component, not per-feature — Ideas 1 and any future loop need the same caps.
