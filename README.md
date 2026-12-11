# Smart Focus Mode

Smart Focus Mode is planned as a two-application system. Android retains its existing screen-protection behavior and independently evaluates task-based exemptions. Windows will provide task management and remain the only writer of task data.

## Current repository contents

The current development baseline contains the Android app under `SmartLock-phase3/`. The Windows application, task database, sync implementation and exemption policy are future milestones, not implemented features.

Android stack: Kotlin, XML Views, ViewBinding, Material Components, CameraX, ML Kit and ONNX Runtime. Application ID: `com.smartlock.app`. Min SDK 26, Compile/Target SDK 35, Java 17.

## CI

GitHub Actions is the approved build/test/package environment.

- `.github/workflows/android-debug.yml`: Debug APK and unit tests on main/dev/** pushes touching Android paths, plus manual dispatch.
- `.github/workflows/build.yml`: legacy main/manual Android Debug + unit-test workflow and conditional signed Release build.
- Android Release and Windows workflows remain to be implemented.

Use GitHub Actions runs and artifacts as build evidence. Do not commit signing material, passwords, private keys or pairing codes.

## References

- [Canonical project map](PROJECT_MAP.md)
- [Milestone gates](docs/TASKS.md)
- [Design system](docs/DESIGN_SYSTEM.md)
- [Logical local sync protocol](docs/SYNC_PROTOCOL.md)
- [Contributor rules](AGENTS.md)

## Compatibility

Do not change application ID, namespace, signing lineage, version code, face-template storage, settings keys, Device Admin policy or protection behavior during visual work. A successful APK build alone does not prove in-place update compatibility; verify the signing certificate against the installed app and confirm user data is retained.
