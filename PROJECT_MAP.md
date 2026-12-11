# Smart Focus Mode — Project Map

Version: 1.1  
Status: Baseline documented; target architecture approved  
Branch: `dev/smart-focus-mode`  
Baseline commit: `1904bddb9125fad3dc8d11d9c160861d520fb00d`

## Repository state

The repository currently contains the Android application under `SmartLock-phase3/` and a single GitHub Actions workflow at `.github/workflows/build.yml`. The Windows application, sync protocol implementation, task database, exemption policy, and the four-workflow CI layout are planned but are not present in the inspected baseline.

Do not describe planned components as implemented.

## Technology

| Area | Current / approved technology |
|---|---|
| Android | Kotlin, XML Views, Material Components, CameraX, ML Kit, ONNX Runtime |
| Android storage | SharedPreferences for settings; encrypted private file for face template; SQLiteOpenHelper for future task snapshots |
| Android security | Android Keystore; Min SDK 26; Compile SDK 35; Java 17 |
| Windows (planned) | C# 14, .NET 10 LTS, WPF, MVVM, Microsoft.Data.Sqlite |
| Windows security (planned) | DPAPI/CNG; ECDSA P-256 with SHA-256 |
| Tests | JUnit 4 on Android; MSTest on Windows |
| CI/CD | GitHub Actions only |

## Android source map — current

Root: `SmartLock-phase3/`

- `app/src/main/AndroidManifest.xml` — application, camera/foreground-service permissions, activity, service, and device-admin receiver.
- `app/src/main/java/com/smartlock/app/SmartLockApp.kt` — application class.
- `admin/` — device-admin policy and screen-lock adapter.
- `face/` — camera frame analysis and face quality checks.
- `protection/` — protection decision engine, runtime state, service, blocking and failure-streak logic.
- `recognition/` — face templates, embeddings, enrollment, alignment, matching, geometry and YuNet decoding.
- `recognition/onnx/` — ONNX model loading, YuNet detection, SFace embeddings, cropping and recognition pipeline.
- `settings/` — protection schedule/settings and SharedPreferences repository.
- `storage/` — encrypted template storage and Android Keystore-backed blob cryptography.
- `ui/` — MainActivity and Home, Face Check, Recognition and Settings fragments.
- `util/` — time formatting.
- `src/main/res/` — XML layouts, themes, colors, strings, launcher/status icons and device-admin metadata.
- `src/test/` — unit tests for admin, face, protection, recognition, settings, storage and utilities.

Build configuration: `app/build.gradle.kts`, root `build.gradle.kts`, `settings.gradle.kts`, `gradle/libs.versions.toml`, and `gradle/wrapper/gradle-wrapper.properties`. A complete Gradle wrapper JAR/script set is not committed in the baseline; the existing workflow generates it when needed.

## Android protection invariants

The following baseline behavior is protected and must not be changed by feature work:

- Application ID and namespace: `com.smartlock.app`.
- Version code remains unchanged unless a separately approved release plan says otherwise.
- Existing face-template filename and format, settings keys, Device Admin configuration and `ProtectionService` behavior remain compatible.
- Unlock grace period: 20 seconds.
- Automatic-lock cooldown: 30 seconds.
- Face-match threshold: 0.600.
- Recognition algorithm, scheduled protection window and screen-lock mechanism are not rewritten.
- No face photos, embeddings, secrets, pairing codes, signed payload contents, passwords or private task contents in logs.

## Target system flow

```text
Windows Task UI
  -> Task Core
  -> Windows SQLite (sole task writer)
  -> Snapshot Generator
  -> ECDSA P-256 / SHA-256 signer
  -> TLS over the same private Wi-Fi LAN
  -> Android Sync Client
  -> Signature Verification
  -> Replay / Message / Sequence validation
  -> Accepted Task Snapshot
  -> Android Eligibility Policy
  -> Local Exemption Store
  -> Protection Decision Gate
  -> Existing Protection Engine
```

Windows sends task completion facts only; it cannot grant or revoke an Android exemption. Android independently evaluates eligibility. Windows has no direct path to the protection decision gate.

## Planned Android logical components

These are logical responsibilities, not a requirement to create one file per class:

- `sync`: PairingManager, SyncClient, SignatureVerifier, SyncSnapshot.
- `exemption`: EligibilityPolicy, ExemptionRepository.
- A minimal SQLite task-snapshot store, separate from settings and face-template storage.

Before M5, inspect the precise decision point in `ProtectionRuntime` and `ProtectionEngine`. Integrate a narrow exemption gate without rewriting the engine or changing its invariants.

## Planned Windows solution

```text
SmartFocusMode.sln
├── SmartFocusMode.Windows/  # WPF views, view models, tray, floating window, startup
├── SmartFocusMode.Core/     # task domain, SQLite, snapshots, signing, sync
└── SmartFocusMode.Tests/    # MSTest logic and security tests
```

Windows is the only task writer. Android is a read-only consumer of signed snapshots.

## Exemption policy

`Exemption = (RequiredCount > 0) AND (every required task is completed)`

- Optional tasks do not block an exemption and cannot grant one by themselves.
- A required parent is complete only when its required subtasks are complete.
- Expiry is the start of the next local day in the granting time zone, converted to an Instant; it is not a fixed 24-hour duration.
- A time-zone change ends the exemption. An unexplained clock rollback revokes it.
- A newer trusted snapshot containing an incomplete required task revokes it.
- Network loss preserves an already granted exemption only until its local-day expiry; no new exemption is granted without a fresh verified snapshot.
- Android persists the grant time, granting zone, UTC expiry, snapshot sequence and digest, and trusted Windows identity.

## CI baseline and target

Current: `.github/workflows/build.yml` builds Android Debug, runs unit tests, and conditionally builds/uploads a signed Release APK when all signing secrets are available. It currently triggers on pushes to `main` and on manual dispatch. The wrapper is generated if absent. Do not replace this workflow during migration.

Target independent workflows:

1. Android Debug — push to development branch/manual; assemble Debug and run unit tests; upload `SmartFocusMode-android-debug.apk`.
2. Android Release — manual/tag; validate signing secrets, test, assemble and verify signed APK; upload `SmartFocusMode-android-release.apk`.
3. Windows Build — Windows runner; restore, build, run MSTest, publish CI output.
4. Windows Release Package — manual/tag; test, self-contained win-x64 publish, ZIP and SHA-256 artifact.

Keep the existing workflow until the new paths pass and its disposition is explicitly approved.

## Milestones

- M0 — audit both branches, workflows, baseline build/tests, document findings and create baseline checkpoint.
- M1 — this project map, design system, protocol documentation and repository guidance.
- M2 — Android visual identity and UI/language/theme changes only; preserve upgrade/signing compatibility.
- M3 — Windows task manager and its tests.
- M4 — pairing and secure synchronization.
- M5 — Android eligibility, persistence and narrow protection-gate integration.
- M6 — four independent GitHub Actions workflows; retain existing workflow during migration.
- M7 — cross-device acceptance and final evidence.

A milestone is complete only when its stated acceptance evidence exists in GitHub. See `docs/TASKS.md` and the approved architecture plan for full gates.
