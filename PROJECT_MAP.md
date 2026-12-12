# Smart Focus Mode — Project Map

Version: 1.1 | Architecture baseline: approved 2026-12-11  
Last verified: 2026-12-12  
Current development branch: `dev/smart-focus-mode`  
M1 checkpoint: `checkpoint/m1-design-system-current`  
M2 code checkpoint candidate: `bb1c8869c63b254391d36f1e6b08123b838e3fb6`

## Current repository state

- Android application: `SmartLock-phase3/`.
- Current Android CI workflows: `.github/workflows/build.yml` (legacy) and `.github/workflows/android-debug.yml`.
- Android Debug run `48929328013` on `bb1c8869c63b254391d36f1e6b08123b838e3fb6`: completed successfully; Debug APK built, verified/renamed, uploaded, and unit tests passed.
- Android language/resource CI run `48928752349`: completed successfully for the in-app language selector implementation.
- Windows application, Windows workflows, task database, Android sync implementation and exemption implementation are not yet present in the inspected branch.
- `docs/PROJECT_MAP.md` is a compatibility pointer; this root file is canonical.

## Technology

| Area | Current / approved technology |
|---|---|
| Android | Kotlin 2.3.0, AGP 8.13.2, Gradle 8.13, XML Views, ViewBinding, Fragments, Material Components |
| Android camera/recognition | CameraX 1.4.1, ML Kit face detection 16.1.7, ONNX Runtime 1.26.0 (YuNet + SFace) |
| Android storage now | SharedPreferences for protection and appearance; Keystore-encrypted private face-template blob |
| Android storage planned | SQLiteOpenHelper for task snapshots only; do not add Room solely for this |
| Android platform | Min SDK 26, Compile/Target SDK 35, Java 17 |
| Windows planned | C# 14, .NET 10 LTS, WPF, MVVM, Microsoft.Data.Sqlite, MSTest |
| Security planned | Android Keystore; Windows DPAPI/CNG; ECDSA P-256 + SHA-256; TLS on private Wi-Fi |
| CI | GitHub Actions only |

## Android source map — current

Root: `SmartLock-phase3/`

- `app/src/main/AndroidManifest.xml` — application, permissions, activity, foreground service, device-admin receiver, RTL and app-locale configuration.
- `admin/` — Device Admin policy and screen-lock adapter.
- `face/` — frame analysis and face-quality checks.
- `protection/` — ProtectionEngine, ProtectionRuntime, ProtectionService, blocker and failure-streak logic.
- `recognition/` — embeddings, enrollment, alignment, templates, matching, geometry and YuNet decoding.
- `recognition/onnx/` — model loading, YuNet detection, SFace embeddings, cropping and recognition pipeline.
- `settings/` — protection schedule/settings, AppearanceSettings and LanguageSettings.
- `storage/` — encrypted template store and Android Keystore-backed cryptography.
- `ui/` — MainActivity and Home, Face Check, Recognition and Settings fragments.
- `app/src/main/res/values/` — default English strings, appearance colors/theme and language-menu strings.
- `app/src/main/res/values-en/` — explicit English resources.
- `app/src/main/res/values-ar/` — complete Arabic strings and language-menu resources; Arabic app label is "سمارت فوكس".
- `app/src/main/res/values-night/` — dark semantic colors and theme.
- `app/src/main/res/xml/locales_config.xml` — declares Arabic and English app locales.
- `app/src/main/res/drawable/ic_launcher_foreground.xml` — Smart Focus focus-target foreground icon used by the adaptive launcher icon.
- `app/src/test/` — JUnit unit tests for admin, face, protection, recognition, settings, storage and utilities.

## M2 Android visual/language implementation

Implemented on `dev/smart-focus-mode`:

- Semantic Light and Dark color resources and Material 3 themes.
- Persistent System / Light / Dark selection in separate `appearance_settings` SharedPreferences; protection preferences remain in `protection_settings`.
- English default strings and explicit `values-en`; complete Arabic `values-ar`; both contain 157 matching string keys with matching format placeholders.
- In-app System / Arabic / English language selector using AppCompat application locales; Android locale configuration declares `ar` and `en`.
- RTL support remains enabled; the app name and launcher foreground are visually rebranded to Smart Focus.
- Final CI evidence: run `48929328013` is green and uploaded `SmartFocusMode-android-debug` (about 73 MB).

**M2 is not closed yet.** Physical-device acceptance checks are still pending: select each theme, restart and confirm persistence, change app language, inspect RTL/LTR layout, confirm app label/icon on launcher, and perform a clean-install smoke test. No installed copy was available; the owner explicitly accepted the clean-install path. Existing-install update compatibility and retention of old app data are therefore not claimed or tested.

## Frozen Android invariants

Do not change without a separately approved compatibility plan:

- `applicationId` and namespace: `com.smartlock.app`.
- Device-admin receiver component: `.admin.SmartLockDeviceAdminReceiver`.
- Keystore alias for the face-template key: `smartlock_owner_template_key`.
- Existing face-template filename/format, protection settings keys, Device Admin configuration and protection-service behavior.
- Version code remains unchanged until a release plan is approved.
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

- `build.yml`: legacy main/manual Android Debug + unit-test workflow and conditional signed Release build.
- `android-debug.yml`: push to main/dev branches when Android files/workflow change, plus manual dispatch; builds Debug, runs unit tests, and uploads the Debug artifact.
- Final M2 Debug run: `48929328013`, conclusion `success`, commit `bb1c8869c63b254391d36f1e6b08123b838e3fb6`.
- Earlier Release run `48882421099` completed after a retry from transient Maven Central HTTP 429; Release packaging/signature check succeeded in that run. No installed-device update compatibility was tested.
- Android Release workflow and both Windows workflows are not present as independent workflows yet.

**Target independent workflows**

1. Android Debug — preserve the existing workflow and its tested behavior.
2. Android Release — manual/tag; validate secrets, run tests, build and verify signed APK.
3. Windows Build — restore, build, MSTest and CI publish.
4. Windows Release Package — self-contained win-x64 publish, ZIP and SHA-256.

Do not replace `build.yml` until all new paths pass and its disposition is explicitly approved.

## Milestones

- M0 — branch/workflow audit, baseline CI evidence and baseline checkpoint: complete.
- M1 — project map, design system, sync contract, README and contributor rules: complete.
- M2 — Android visual identity, preferences, language resources and UI: code/CI implemented; physical-device acceptance pending.
- M3 — Windows task manager and tests.
- M4 — pairing and secure synchronization.
- M5 — Android eligibility, persistence and narrow protection-gate integration.
- M6 — four independent GitHub Actions paths; retain legacy workflow during migration.
- M7 — cross-device acceptance and final evidence.

A milestone is complete only when its acceptance evidence exists in GitHub and its outstanding manual checks have been recorded. See `docs/TASKS.md`.
