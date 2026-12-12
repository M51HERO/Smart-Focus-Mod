# Smart Focus Mode

Smart Focus Mode is planned as a two-application system. Android retains its existing screen-protection behavior and independently evaluates task-based exemptions. Windows will provide task management and remain the only writer of task data.

## Android app — current implementation

- Display name: Smart Focus (English) / سمارت فوكس (Arabic).
- Application ID and namespace: `com.smartlock.app`.
- Kotlin, XML Views, ViewBinding, Material Components, CameraX, ML Kit and ONNX Runtime.
- Appearance choices: System, Light and Dark.
- App language choices: System, Arabic and English; Arabic uses RTL and English uses LTR.
- Min SDK 26, Compile/Target SDK 35, Java 17.

Appearance is stored separately from protection settings. The face template remains in its existing encrypted private store. M2 visual/language work does not change protection timing, recognition threshold or screen-lock behavior.

## Other product components

The Windows application, task database, local-LAN synchronization and Android exemption policy are future milestones, not implemented features. Windows will be the only writer of task data; Android will verify signed snapshots and compute eligibility locally.

## CI

GitHub Actions is the approved build/test/package environment.

- `.github/workflows/android-debug.yml`: Debug APK and unit tests on main/dev branch pushes touching Android paths, plus manual dispatch.
- `.github/workflows/build.yml`: legacy main/manual Android Debug + unit-test workflow and conditional signed Release build.
- Independent Android Release and Windows workflows remain to be implemented.

Latest Android Debug evidence: [run 48929328013](https://github.com/M51HERO/Smart-Focus-Mod-big/actions/runs/48929328013). It completed successfully and uploaded `SmartFocusMode-android-debug`.

## References

- [Canonical project map](PROJECT_MAP.md)
- [Milestone gates](docs/TASKS.md)
- [Design system](docs/DESIGN_SYSTEM.md)
- [Logical local sync protocol](docs/SYNC_PROTOCOL.md)
- [Contributor rules](AGENTS.md)

## Compatibility and install note

M2 retained the application ID, namespace, protection settings keys, encrypted face-template store, Device Admin configuration and protection behavior. No older installation was available for an in-place update test; the owner accepted clean installation. Do not claim upgrade compatibility or retention of old local data from the successful CI build alone.
