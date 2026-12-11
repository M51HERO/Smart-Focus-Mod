# Smart Focus Mode — Tasks and Milestone Gates

Status is based on GitHub evidence, not intent.

## M0 — Baseline audit

**Complete.**

- [x] Inspected the Android source inventory and unit-test packages.
- [x] Inspected both existing workflows and branch history.
- [x] Legacy workflow run `48731229266` on main: completed successfully; Debug build and unit-test steps passed.
- [x] Development workflow run `48731823426`: completed successfully; Debug build and unit-test steps passed.
- [x] Confirmed Debug APK artifacts were uploaded.
- [x] Created `baseline/smart-focus-mode` from the original Android baseline.
- [x] Recorded absent Android Release and Windows workflows and absent Windows application.

**Limits:** Release build was skipped because signing secrets were unavailable. No installed-device update/signing compatibility test was performed. Successful CI proves build/test step success only.

## M1 — Documentation and visual contract

**Acceptance criteria**

- [x] Canonical root `PROJECT_MAP.md` separates current Android code from planned Windows/sync components.
- [x] Corrected the stale `docs/PROJECT_MAP.md` so it no longer competes with the approved architecture.
- [x] Documented approved system flow and frozen protection invariants.
- [x] Defined theme, semantic colors, language/direction, typography, spacing, components and accessibility.
- [x] Documented the logical sync envelope, trust roles, transport, replay/sequence and exemption contract.
- [x] Added README, AGENTS.md and milestone gates.

**Checkpoint:** `checkpoint/m1-design-system-current`.

## M2 — Android identity and UI

Before implementation, verify the signing certificate of the installed package and availability of the matching key. Keep application ID, namespace, version code and storage compatibility intact.

Acceptance: update over existing installation retains face registration, Device Admin and protection settings; protection constants/recognition/schedule/lock behavior unchanged; Arabic RTL and English LTR work; Light/Dark/System work; Android Debug and unit tests pass; manual device checks recorded.

## M3 — Windows task manager

Create `SmartFocusMode.sln` with exactly three projects: WPF UI, Core and MSTest. Implement SQLite-backed tasks, categories, priorities, required/optional state, subtasks, search/filter, event history, dashboard, tray, floating window and Quick Add.

Acceptance: CRUD and task rules tested; required subtasks gate parent completion; soft delete preserves history; Windows Build and runnable ZIP artifact pass.

## M4 — Pairing and secure synchronization

Implement private-LAN TCP/TLS, manual IP entry, single-use expiring pairing code, DPAPI/CNG and Android Keystore identities, ECDSA P-256/SHA-256 signatures, nonce, message ID, sequence and full-snapshot reconnect.

Acceptance: C#/Kotlin golden vectors pass; altered/stale/duplicate/replayed messages rejected; private keys never leave device; public-network exposure prevented.

## M5 — Android eligibility and exemption

Implement SQLite task snapshots, eligibility and local exemption persistence. Inspect actual `ProtectionRuntime` / `ProtectionEngine` call path before adding a narrow final decision gate.

Acceptance: required/optional/subtask cases, local-day/DST expiry, time-zone change, reboot, clock rollback, offline preservation, newer incomplete snapshot revocation and signature/replay tests pass. Existing protection behavior/constants unchanged.

## M6 — GitHub Actions separation

Add independent Android Debug, Android Release, Windows Build and Windows Release Package workflows. Explain existing workflow changes before making them. Keep `build.yml` until new paths pass.

Acceptance: all four paths green; artifacts correctly named; signing verified; no secrets in Git; release package and reports available.

## M7 — Integration and final acceptance

Test real pairing/sync, reconnect/offline, exemption lifecycle, Android update compatibility, Windows ZIP execution and all protected invariants.

Acceptance: all workflows green; APK update compatibility verified against installed signing identity; Windows ZIP runs; manual checklist complete; final report links to GitHub runs/artifacts.

## Global rules

Do not start a later milestone before previous milestone GitHub evidence exists. No force-push, user-data deletion, signing-key replacement, unreviewed workflow replacement or secret values in Git/docs/logs. Update this file and root `PROJECT_MAP.md` as implementation status changes.
