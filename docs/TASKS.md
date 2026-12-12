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

**Limits:** No installed-device update/signing compatibility test was performed. Successful CI proves build/test step success only.

## M1 — Documentation and visual contract

**Complete.**

- [x] Canonical root `PROJECT_MAP.md` separates current Android code from planned Windows/sync components.
- [x] Corrected the stale `docs/PROJECT_MAP.md` so it no longer competes with the approved architecture.
- [x] Documented approved system flow and frozen protection invariants.
- [x] Defined theme, semantic colors, language/direction, typography, spacing, components and accessibility.
- [x] Documented the logical sync envelope, trust roles, transport, replay/sequence and exemption contract.
- [x] Added README, AGENTS.md and milestone gates.

**Checkpoint:** `checkpoint/m1-design-system-current`.

## M2 — Android identity, preferences, language and UI

**Implementation and CI: complete. Physical-device acceptance: pending.**

### Implemented

- [x] Added semantic Light/Dark palette and Material 3 resource themes; System follows the platform's night mode.
- [x] Added persisted System / Light / Dark selection in its own `appearance_settings` preferences file. The existing `protection_settings` file and keys are untouched.
- [x] Added an English default resource set and complete Arabic / English translations. Both sets contain 157 matching string keys and identical format placeholders.
- [x] Added in-app System / Arabic / English locale selection using AppCompat application locales.
- [x] Declared Arabic and English locales and retained `android:supportsRtl=true`.
- [x] Rebranded the app label and adaptive launcher foreground to Smart Focus while retaining application ID and namespace.
- [x] Kept face enrollment, encrypted template storage, Device Admin, ProtectionService, protection schedule and recognition code untouched by M2 changes.
- [x] Android Debug run `48929328013` on commit `bb1c8869c63b254391d36f1e6b08123b838e3fb6`: build, APK verification/rename, upload and unit tests all succeeded. Artifact: `SmartFocusMode-android-debug`.

### Physical-device acceptance still required

- [ ] Clean-install the Debug APK on an Android device and confirm first launch.
- [ ] Select System, Light and Dark; confirm immediate change and persistence after app restart.
- [ ] Switch app language among System, Arabic and English; confirm persistence and correct RTL/LTR layout.
- [ ] Confirm launcher label and adaptive icon.
- [ ] Verify protection enable/disable, notification/camera service and Device Admin test-lock flow on a clean installation.

**Install path:** No previous app installation was available. The owner explicitly accepted clean installation and the possibility of losing any old local app data. No claim is made that an APK signed with a new key updates a previous installation or preserves its data.

**Checkpoint candidate:** commit `bb1c8869c63b254391d36f1e6b08123b838e3fb6`. M2 does not close until the manual acceptance list is completed and recorded.

## M3 — Windows task manager

Do not start until M2's remaining acceptance checks are recorded.

Create `SmartFocusMode.sln` with exactly three projects: WPF UI, Core and MSTest. Implement SQLite-backed tasks, categories, priorities, required/optional state, subtasks, search/filter, event history, dashboard, tray, floating window and Quick Add.

Acceptance: CRUD and task rules are tested; required subtasks gate parent completion; soft delete preserves history; Windows Build and runnable ZIP artifact pass.

## M4 — Pairing and secure synchronization

Implement private-LAN TCP/TLS, manual IP entry, single-use expiring pairing code, DPAPI/CNG and Android Keystore identities, ECDSA P-256/SHA-256 signatures, nonce, message ID, sequence and full-snapshot reconnect.

Acceptance: C#/Kotlin golden vectors pass; altered/stale/duplicate/replayed messages are rejected; private keys never leave device; public-network exposure is prevented.

## M5 — Android eligibility and exemption

Implement SQLite task snapshots, eligibility and local exemption persistence. Inspect actual `ProtectionRuntime` / `ProtectionEngine` call path before adding a narrow final decision gate.

Acceptance: required/optional/subtask cases, local-day/DST expiry, time-zone change, reboot, clock rollback, offline preservation, newer incomplete snapshot revocation and signature/replay tests pass. Existing protection behavior/constants remain unchanged.

## M6 — GitHub Actions separation

Add independent Android Debug, Android Release, Windows Build and Windows Release Package workflows. Explain existing workflow changes before making them. Keep `build.yml` until the new paths pass.

Acceptance: all four paths green; artifacts correctly named; signing verified; no secrets in Git; release package and reports available.

## M7 — Integration and final acceptance

Test real pairing/sync, reconnect/offline, exemption lifecycle, Android update compatibility, Windows ZIP execution and all protected invariants.

Acceptance: all workflows green; APK update compatibility verified against installed signing identity where applicable; Windows ZIP runs; manual checklist complete; final report links to GitHub runs/artifacts.

## Global rules

Do not start a later milestone before the previous milestone's acceptance evidence exists. No force-push, user-data deletion, signing-key replacement, unreviewed workflow replacement or secret values in Git/docs/logs. Update this file and root `PROJECT_MAP.md` as implementation status changes.
