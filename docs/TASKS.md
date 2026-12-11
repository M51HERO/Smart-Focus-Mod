# Smart Focus Mode — Tasks and Milestone Gates

This file tracks implementation against the approved architecture. Status describes evidence on GitHub, not intent.

## M0 — Baseline audit

**Status: Complete (audit and checkpoint evidence available).**

- [x] Inspect the Android baseline source and test inventory.
- [x] Inspect the existing `build.yml` workflow.
- [x] Confirm a successful baseline GitHub Actions run for commit `6ed53d6960677e23b2026f9e514a168557a56a8a` (run `48731229266`).
- [x] Confirm Debug APK artifact and generated Gradle wrapper artifact exist.
- [x] Create baseline checkpoint branch `baseline/smart-focus-mode`.
- [x] Record that no Windows project, README, AGENTS, TASKS or PROJECT_MAP existed in the inspected baseline.

**Observed limits:** Release build was skipped because signing secrets were not available to the workflow. No installed-device update/signing compatibility test was performed. The successful baseline run proves CI Debug build and unit-test step success only.

## M1 — Documentation and visual system

**Acceptance criteria**

- [x] Create a factual project map distinguishing current code from planned components.
- [x] Record the approved system flow and protection invariants.
- [x] Define shared semantic design tokens, theme, language, direction, typography, spacing and accessibility rules.
- [x] Document the logical sync envelope, trust roles, transport security, replay/sequence rules and exemption contract.
- [x] Add repository README and contributor/agent rules.
- [x] Record future milestone gates and avoid claiming unimplemented features are complete.

**Checkpoint:** `checkpoint/m1-design-system`.

## M2 — Android identity and UI

Before implementation, verify the existing installed-package certificate and the availability of the matching signing key. Keep application ID, namespace, version code and storage compatibility intact.

Acceptance:
- Existing package can be updated in place; face registration, Device Admin and protection settings survive.
- No change to protection constants, recognition behavior, schedule or lock mechanism.
- Arabic/RTL and English/LTR work.
- Light, Dark and System modes work.
- Android Debug and unit tests pass; required manual device checks are recorded.

## M3 — Windows task manager

Create `SmartFocusMode.sln` with exactly three projects: Windows WPF UI, Core and MSTest. Implement SQLite-backed tasks, categories, priorities, required/optional state, subtasks, search/filter, event history, dashboard, tray, floating window and Quick Add.

Acceptance: CRUD and task rules are tested; required subtasks gate parent completion; soft delete preserves history; Windows Build workflow and runnable ZIP artifact pass.

## M4 — Pairing and secure synchronization

Implement local-LAN TCP/TLS, manual IP entry, single-use expiring pairing code, DPAPI/CNG and Android Keystore identities, ECDSA P-256/SHA-256 signatures, nonce, message ID, sequence and full-snapshot reconnect.

Acceptance: C#/Kotlin golden vectors pass; altered, stale, duplicate and replayed messages are rejected; private keys never leave their device; public-network exposure is prevented.

## M5 — Android eligibility and exemption

Implement SQLite task snapshots, eligibility policy and local exemption persistence. Inspect the actual `ProtectionRuntime` / `ProtectionEngine` call path before adding a narrow final decision gate.

Acceptance: required/optional/subtask cases, local-day/DST expiry, time-zone change, reboot, clock rollback, offline preservation, newer incomplete snapshot revocation and signature/replay tests pass. Existing protection behavior and constants remain unchanged.

## M6 — GitHub Actions separation

Add independent Android Debug, Android Release, Windows Build and Windows Release Package workflows. Explain any existing workflow changes before making them. Keep `build.yml` until the new paths pass.

Acceptance: all four paths green; artifacts have the approved names; signing is verified; no secrets are present in Git; release packaging and test reports are available.

## M7 — Integration and final acceptance

Test real pairing and synchronization between both apps, reconnect/offline behavior, exemption lifecycle, Android update compatibility, Windows ZIP execution and all protected invariants.

Acceptance: all workflows green, APK update compatibility verified against the installed signing identity, Windows ZIP runs, manual test checklist completed and final report links to GitHub runs/artifacts.

## Global rules

- Do not start a later milestone until the previous milestone's GitHub evidence is available.
- No force push, no deletion of user data, no signing-key replacement, no unreviewed workflow replacement.
- No secret values in Git, documentation or logs.
- Update this file and `PROJECT_MAP.md` as implementation status changes.
