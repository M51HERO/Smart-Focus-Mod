# PROJECT_MAP — Smart Focus Mode

Re-read at the start of every milestone. Updated live: an item enters [ORPHANS & PENDING] when it is planned or half-done and leaves when verified.

## [TECH_STACK]

Android (folder `SmartLock-phase3/`): Kotlin 2.3.0, AGP 8.13.2, Gradle 8.13, JDK 17, minSdk 26, compileSdk/targetSdk 35,
ViewBinding + Fragments, Material 3, CameraX 1.4.1, ML Kit face-detection 16.1.7, ONNX Runtime 1.26.0
(YuNet + SFace models downloaded at build time with pinned SHA-256, not committed).
Storage: SharedPreferences + Keystore-encrypted blob. There is NO Room/SQLite on Android.

Windows (planned, folder `windows/`): .NET 10 LTS (`net10.0` / `net10.0-windows`), WPF, Microsoft.Data.Sqlite 10.x,
xUnit. Crypto from the BCL only. Exact package versions are pinned when the project is created (M5).

CI: GitHub Actions. Application ID `com.smartlock.app` is FROZEN.

## [SYSTEM_FLOW]

Windows (SQLite, single writer of tasks) <-- TCP on the local network, AES-GCM frames -- Android pulls a status statement about once a minute.
Android checks, in this order: decrypts -> counter greater than the last accepted -> localDate equals Android's local date
-> clock skew within limit -> required tasks not empty and all done. Only then it stores an exemption for that local date;
ProtectionEngine / monitoringState treat it as WAIT_EXEMPT (camera off). Android answers with its own state
(protection on, inside window, exempt) for the Windows dashboard.
Any failure, lost connection, time or time-zone change, or a stored date that is not today => no exemption.

## [ARCHITECTURE]

```
.github/workflows/  android-debug.yml  android-release.yml  (windows-build.yml, windows-release.yml planned)
SmartLock-phase3/   Android app (existing logic packages are frozen: admin protection recognition settings storage face util)
  planned: exemption/ (pure Kotlin)  sync/ (network + crypto + pairing)
windows/            planned: SmartFocus.Core (Tasks Storage Sync Time) | SmartFocus.App (Views ViewModels Shell Theme Localization) | tests
docs/               PROJECT_MAP.md  (planned: DESIGN_SYSTEM.md  sync-protocol.md  sync-vectors.json  reports/)
```

FROZEN (change only with explicit approval): applicationId/namespace `com.smartlock.app`; component `.admin.SmartLockDeviceAdminReceiver`
(renaming it deactivates device admin after an update); Keystore alias `smartlock_owner_template_key` (renaming loses the registered face);
release key alias `smartlock`; unlock grace 20000 ms; lock cooldown 30000 ms; match threshold default 0.600.

Restore point for this work: commit `6ed53d6960677e23b2026f9e514a168557a56a8a` (main baseline, identical to the archive except the two files listed below).

## [ORPHANS & PENDING]

- M1 CI: android-debug.yml + android-release.yml pushed? waiting for a green run (see docs/reports when written); old build.yml removal pending that run
- Gradle wrapper not committed (CI generates it each run; commit the `gradle-wrapper-files` artifact once)
- `.github/workflows/create-keystore.yml` is in the archive but not in main (key already exists; left out on purpose, guard refuses a second key)
- `AGENTS.md` and `docs/TASKS.md` are not in main; the folder fact in AGENTS.md says `Smart-Focus-Mod/` but the real folder is `SmartLock-phase3/`
- M2 rename (display name, theme, rootProject.name, artifact names); versionCode 6 -> 7
- Folder rename SmartLock-phase3 -> android/ NOT done: the GitHub connector cannot move files; do `git mv` locally if wanted and update the two workflows
- M3 Design System + Android redesign + Light/Dark/System + AR/EN (needs manifest `localeConfig` exception; theme/language prefs go in `ui/`)
- M4 Android regression gate (unit tests never run by me; 140 @Test annotations counted in text only)
- M5-M6 Windows app; M7 sync + exemption (docs/sync-protocol.md first, user approval gate); M8 release workflows + final report
- Open question: Windows edition (`winver`) of the user's laptop; Windows 10 Home/Pro 22H2 is not in the official .NET 10 support table
- Open: Android local-network permission on newer Android; INTERNET permission must be added for sync
