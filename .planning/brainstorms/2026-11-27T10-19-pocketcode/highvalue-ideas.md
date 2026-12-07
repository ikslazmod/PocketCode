# High-Value Feature Ideas — PocketCode v1.1–v1.2
**Date:** 2026-11-27
**Role:** EXPLORER (brainstorm — optimist pass)
**Goal:** Features that most differentiate PocketCode from Termux, Acode, and Replit mobile.

## Competitive baseline (why these matter)

| Competitor | What they do well | What they CANNOT do |
|---|---|---|
| **Termux** | PRot terminal, apt packages, real shell | No native editor UX, no agent, no GitHub workflow, no APK build pipeline |
| **Acode** | Mobile code editor, plugins, GitHub basics | No terminal/rootfs, no build, no AI agent, no CI |
| **Replit mobile** | Cloud IDE + agent in browser | Requires account + network, no local execution, no PRot, subscription wall |

PocketCode's unique wedge: **PRot rootfs + real PTY + OpenCode agent + deep GitHub + on-device build**, all offline-first, GPL, F-Droid. The ideas below lean into that wedge where competitors structurally cannot follow.

---

## Idea 1 — Autonomous Build-Fix-Install Loop ("just ship it")

- **Name:** `ShipIt Loop` — agent → `./gradlew assembleDebug` → parse errors → auto-fix → rebuild → install APK, iterating up to N times, all from one prompt.
- **What:** A dedicated agent mode where the loop's terminal tool is bound to the v1.1 build runner. The agent sees Gradle's `--console=plain` output, maps errors to files, edits, rebuilds. On success the APK is installed via system installer and can be launched. UI shows a live "attempt timeline" (try 1: 3 errors → fix → try 2: success).
- **Why:** This is the single feature no mobile competitor can replicate: Termux can build but has no agent to fix errors; Replit's agent runs in the cloud without your local Android SDK; Acode can't build at all. "Napisz feature, zbuduj, napraw błędy, zainstaluj" on a phone is a genuinely new workflow.
- **Scope:** L (build screen + agent loop integration + error parsing + retry policy). Core loop in v1.1, polish in v1.2.
- **Risks:** Build times on phone are long (5–20 min) — battery/thermal/Doze must be handled (already planned: Foreground Service + battery-optimization prompt). Agent can loop forever on unfixable errors — hard cap on attempts + cost/token guard. aapt2 emulation fragility could stall the loop; needs good diagnostics fallback to terminal.

## Idea 2 — AI-Native GitHub PR & Release Flow

- **Name:** `PR Copilot` — one tap from local diff/agent session → LLM-generated commit message, PR title + body (from diff + issue reference), branch naming, and changelog entry; then PR created via API with checks status streamed back into the app.
- **What:** Extends FR-5.7/5.9/5.10. On "Create PR" the app sends the diff (truncated/summarized if huge) to the configured LLM with a prompt template, user edits inline, then creates branch → commit → PR. After creation, poll Actions checks and show green/red in-app. Optionally: draft a GitHub Release with auto-generated release notes from merged PRs, and upload the built APK as a release asset (FR-5.10, v1.2).
- **Why:** Acode has GitHub commit/push but zero AI assistance; Termux users do this manually in the shell. Replit has AI but its GitHub flow is cloud-project-centric. "Professional PR in one tap from a phone" is a real differentiator for OSS maintainers working from mobile.
- **Scope:** M (v1.1 core: commit msg + PR body; v1.2: release notes + APK asset upload).
- **Risks:** LLM hallucination in PR descriptions — always editable before send, never auto-merge. Diff size vs context limits — needs diff summarization (file-level stats + hunks). Rate limits on GitHub API — cache + backoff. Privacy: diff goes to user-chosen LLM provider only.

## Idea 3 — GitHub Actions as a Remote Build/Emulator Machine with Live Logs

- **Name:** `Remote Runner` — trigger `workflow_dispatch`, stream Actions logs into the app in real time (SSE/polling), download the artifact APK and auto-install; optionally run `connectedAndroidTest` on a GH-hosted emulator and show test results.
- **What:** The v1.2 remote-runner item, productized: a "Run in cloud" button next to local build. Log view is not a raw dump — step grouping, failure highlighting, search. Artifact download with SHA verification → system installer. Emulator-based UI tests as a v1.2 stretch.
- **Why:** Turns the phone into a thin client for heavy CI — something neither Termux nor Acode can do, and Replit charges for it in the cloud. For a solo dev: "my phone is slow, build on free GH runners, get the APK back."
- **Scope:** M (v1.2; emulator tests = L stretch).
- **Risks:** Requires a repo with a suitable workflow — provide a **PocketCode starter workflow** (`.github/workflows/build.yml`) that users can one-tap into their repo. GH API rate limits for logs. Artifact retention/expiry. Workflow YAML correctness when auto-added.

## Idea 4 — Fully Offline Agent via Local LLM in Rootfs (Ollama/Qwen-coder)

- **Name:** `Airplane Agent` — run a small coding model (e.g. Qwen2.5-Coder 3B / 7B Q4) via Ollama inside the PRot rootfs, selectable as an agent provider alongside cloud LLMs. Zero network, zero telemetry — the entire agent loop on-device.
- **What:** A new pack `ollama` (or `local-llm`) + provider entry "Local (Ollama)" in the agent config. Model download with SHA-256 + resume (same machinery as rootfs). The OpenCode server in rootfs points at `localhost:11434`. UI shows "OFFLINE" badge. Model management screen: download/delete/size.
- **Why:** This is the privacy + offline-first killer feature that aligns perfectly with the project's zero-telemetry, F-Droid ethos. No competitor offers a local coding agent on a phone. "Code on a plane with AI" is a memorable, defensible niche.
- **Scope:** L (v1.2, experimental flag). Model download is ~2–4 GB; inference speed on flagship phones is usable for small models (10–30 tok/s), painful on mid-range.
- **Risks:** PRot + Ollama stability (memory pressure, OOM killer on Android). Model quality vs cloud — set expectations in UI. Storage (rootfs ×3 rule must account for models). Thermal. Legal: model licenses (Apache 2.0 for Qwen — fine for GPL-3.0 redistribution of the *app*, model is a separate download). Mitigate: ship behind an "experimental" toggle, benchmark on 2–3 reference devices, document minimum RAM (8 GB).

## Idea 5 — LSP-Powered Native Editor (language servers in rootfs)

- **Name:** `Smart Editor` — the Compose editor gets real autocomplete, go-to-definition, and diagnostics by talking to language servers (kotlin-language-server, gopls, rust-analyzer, typescript-language-server) running inside the rootfs over LSP (stdio via PTY or socket).
- **What:** v1.3 backlog mentions LSP preview — pull the core into v1.2. App spawns LSP in rootfs per workspace, speaks JSON-RPC, renders suggestions/diagnostics in the native editor (not WebView). Diagnostics also shown in gutter next to git-diff marks (FR-3.6).
- **Why:** Acode's plugins give some autocomplete but are WebView-era and flaky; no mobile editor has full LSP via a real Linux userland. "VS Code-grade IntelliSense on a phone, offline" is a strong differentiator for the editor half of the product.
- **Scope:** L (protocol client + editor UI for suggestions/diagnostics + pack per language). Start with Kotlin + one more language.
- **Risks:** LSP over PRot stdio can be fragile; memory with multiple servers; editor UI complexity (suggestion popup in Compose). Scope tightly: diagnostics + go-to-def first, autocomplete second.

## Idea 6 — Remote Workspace over SSH/SFTP with Remote Agent

- **Name:** `Phone as Thin Client` — full remote dev: SFTP file editing with auto-save (FR-8.2), remote shell PTY (FR-8.3), **plus** run the OpenCode agent on the remote machine via SSH and stream its session into the app — same UI as local agent.
- **What:** v1.2 SSH target becomes a first-class "remote workspace": browse remote files, edit, and start an agent session that executes on the server (useful when the server is beefier). Key management: ed25519 generated in-app, stored in Android Keystore.
- **Why:** Termux has SSH client but no editor/agent integration; Acode can't SSH. Replit does remote dev but only in their cloud. "Your phone edits your VPS with the same agent UX as local" is unique.
- **Scope:** M (SFTP + remote shell are C-priority in spec — elevate; remote agent = L stretch for v1.2).
- **Risks:** SSH library (Apache MINA sshd) adds APK size; key UX complexity; latency on agent streaming over mobile networks; host key verification UX. Security: keys in Keystore, no plaintext.

## Idea 7 — Home-Screen & Quick-Settings Native Hooks (mobile-first UX)

- **Name:** `PocketCode Widgets` — home-screen widget with last project + "Build" / "Open chat" buttons; Quick Settings tile "Agent prompt" that opens the app with a voice/typed prompt pre-filled; share-sheet target: paste any code/text into PocketCode agent from any app.
- **What:** Pure Android-native surfaces: AppWidget + Tile + Share Intent target. Build button triggers the v1.1 build in background with progress in the notification; tap → app opens to build screen.
- **Why:** Every competitor is an app you open; PocketCode becomes a system-level tool. For a solo dev, "build from the notification shade while commuting" is a delightful, memorable UX. Cheap to build, high perceived value.
- **Scope:** S (v1.1). No new backend, pure Android glue.
- **Risks:** Widget updates + foreground service interplay; battery (build from widget still needs the battery-optimization exemption flow); minor. Low risk overall.

---

## Not proposed (and why)

- **Collaborative real-time editing** — explicitly a non-goal in spec §8; also huge scope.
- **Running Android apps inside PocketCode (emulator)** — spec non-goal; KVM unavailable without root.
- **Cloud accounts / sync** — violates offline-first + zero-telemetry ethos.
- **Play Store flavor** — v2 by decision D4, not v1.1–v1.2.
