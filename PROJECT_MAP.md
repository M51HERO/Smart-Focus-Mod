# Smart Focus Mode — Project Map

Version: 1.1 | Architecture baseline: approved 2026-12-11  
Current development branch: `dev/smart-focus-mode`  
Current M1 checkpoint: `checkpoint/m1-design-system-current`

## Current repository state (verified)

- Android application: `SmartLock-phase3/`.
- Existing workflows: `.github/workflows/build.yml` (legacy, main/manual) and `.github/workflows/android-debug.yml` (main + dev/**, path-filtered, manual).
- No `.github/workflows/android-release.yml`, Windows project, Windows workflow, task database, Android sync implementation or exemption implementation exists in the inspected development branch.
- `docs/PROJECT_MAP.md` is retained as a compatibility pointer to this canonical root map. The earlier copy contained protocol assumptions that conflict with the approved v1.1 architecture; do not use it as an independent specification.

## Technology

| Area | Current / approved technology |
|---|---|
| Android | Kotlin 2.3.0, AGP 8.13.2, Gradle 8.13, XML Views, ViewBinding, Fragments, Material Components |
| Android camera/recognition | CameraX 1.4.1, ML Kit face detection 16.1.7, ONNX Runtime 1.26.0 (YuNet + SFace) |
| Android storage now | SharedPreferences for settings; Keystore-encrypted private face-template blob |
| Android storage planned | SQLiteOpenHelper for task snapshots only; do not add Room solely for this |
| Android platform | Min SDK 26, Compile/Target SDK 35, Java 17 |
| Windows planned | C# 14, .NET 10 LTS, WPF, MVVM, Microsoft.Data.Sqlite, MSTest |
| Security planned | Android Keystore; Windows DPAPI/CNG; ECDSA P-256 + SHA-256; TLS on private Wi-Fi |
| CI | GitHub Actions |

## Android source map — current

Root: `SmartLock-phase3/`

- `app/src/main/AndroidManifest.xml` — application, permissions, activity, foreground service and device-admin receiver.
- `admin/` — Device Admin policy and screen-lock adapter.
- `face/` — frame analysis and face-quality checks.
- `protection/` — ProtectionEngine, ProtectionRuntime, ProtectionService, blocker and failure-streak logic.
- `recognition/` — embeddings, enrollment, alignment, templates, matching, geometry and YuNet decoding.
- `recognition/onnx/` — model loading, YuNet detection, SFace embeddings, cropping and recognition pipeline.
- `settings/` — protection schedule/settings and SharedPreferences repository.
- `storage/` — encrypted template store and Android Keystore-backed cryptography.
- `ui/` — MainActivity and Home, Face Check, Recognition and Settings fragments.
- `util/` — time formatting.
- `app/src/main/res/` — XML layouts, themes, colors, strings, icons and device-admin metadata.
- `app/src/test/` — JUnit tests for admin, face, protection, recognition, settings, storage and utilities.

## Frozen Android invariants

Do not change without a separately approved compatibility plan:

- `applicationId` and namespace: `com.smartlock.app`.
- Device-admin receiver component: `.admin.SmartLockDeviceAdminReceiver`.
- Keystore alias for the face-template key: `smartlock_owner_template_key`.
- Existing face-template filename/format, settings keys, Device Admin configuration and protection-service behavior.
- Version code remains unchanged until a release plan and signing compatibility are verified.
- Unlock grace period: 20,000 ms; lock cooldown: 30,000 ms; match threshold: 0.600.
- Recognition algorithm, scheduled protection window and screen-lock mechanism.
- Never log face images, embeddings, secrets, pairing codes, signed payload contents, passwords or private task data.

## Target system flow

```text
Windows Task UI
  -> Task Core
  -> Windows SQLite (sole task writer)
  -> Snapshot Generator
  -> ECDSA P-256 / SHA-256 signer
  -> TLS over same private Wi-Fi LAN
  -> Android Sync Client
  -> Signature Verification
  -> Replay / Message / Sequence validation
  -> Accepted Task Snapshot
  -> Android Eligibility Policy
  -> Local Exemption Store
  -> narrow Protection Decision Gate
  -> Existing Protection Engine
```

Windows sends only minimum task facts and cannot grant or revoke an Android exemption. Android independently evaluates eligibility. Windows has no direct path to the protection decision gate.

## Planned Windows solution

```text
SmartFocusMode.sln
├── SmartFocusMode.Windows/  # WPF views, view models, tray, floating window, startup
├── SmartFocusMode.Core/     # task domain, SQLite, snapshots, signing, sync
└── SmartFocusMode.Tests/    # MSTest logic and security tests
```

Windows is the only task writer; Android is a read-only consumer of signed snapshots.

## Exemption policy (approved)

`Exemption = (RequiredCount > 0) AND (all required tasks are completed)`

- Optional tasks do not block an exemption and cannot grant one by themselves.
- A required parent is complete only when all its required subtasks are complete.
- Expiry is the start of the next local day in the granting time zone, converted to an Instant; not a fixed 24 hours.
- A time-zone change ends the exemption; an unexplained clock rollback revokes it.
- A newer trusted snapshot with an incomplete required task revokes it.
- Network loss preserves an already granted exemption only until its existing local-day expiry; no new exemption without a fresh verified snapshot.
- Android stores grant time, granting zone, UTC expiry, snapshot sequence/digest and trusted Windows identity.

## Current CI and target CI

**Current workflows**

- `build.yml`: pushes to `main` and manual dispatch; builds Debug, runs unit tests and conditionally builds signed Release if signing secrets exist.
- `android-debug.yml`: pushes to `main` and `dev/**` when Android files/workflow change, plus manual dispatch; builds Debug, runs unit tests and uploads the Debug artifact.
- Baseline evidence: run `48731229266` (legacy main workflow) and run `48731823426` (development Android Debug workflow) both completed successfully; build and unit-test steps passed.
- Android Release workflow and both Windows workflows are not present yet. Release signing was skipped in the baseline because secrets were unavailable.

**Target independent workflows**

1. Android Debug — preserve the existing new workflow and its tested behavior.
2. Android Release — manual/tag; validate secrets, run tests, build and verify signed APK.
3. Windows Build — restore, build, MSTest and CI publish.
4. Windows Release Package — self-contained win-x64 publish, ZIP and SHA-256.

Do not replace `build.yml` until all new paths pass and its disposition is explicitly approved.

## Milestones

- M0 — branch/workflow audit, baseline CI evidence and baseline checkpoint.
- M1 — project map, design system, sync contract, README and contributor rules.
- M2 — Android visible identity/UI only; retain upgrade/signing compatibility.
- M3 — Windows task manager and tests.
- M4 — pairing and secure synchronization.
- M5 — Android eligibility, persistence and narrow protection-gate integration.
- M6 — four independent GitHub Actions paths; retain legacy workflow during migration.
- M7 — cross-device acceptance and final evidence.

A milestone is complete only when its acceptance evidence exists in GitHub. See `docs/TASKS.md`.
