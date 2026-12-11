# Smart Focus Mode

Smart Focus Mode is planned as a two-application system:

- **Android** keeps the existing screen-protection application and evaluates task-based exemptions locally.
- **Windows** will provide the task manager and be the only writer of task data.

The current repository baseline contains the Android application in `SmartLock-phase3/`. The Windows application and secure synchronization implementation are planned milestones and are not yet present.

## Current Android project

- Package / application ID: `com.smartlock.app`
- Kotlin + XML Views + Material Components
- CameraX, ML Kit, ONNX Runtime
- Min SDK 26; Compile SDK 35; Java 17
- Unit tests: JUnit 4

## Build and verification

The approved development environment is GitHub Actions. The existing workflow is `.github/workflows/build.yml`; it builds a Debug APK and runs `testDebugUnitTest`, and builds a signed Release APK only when the required signing secrets are available.

The workflow currently runs on pushes to `main` and on manual dispatch. It does not yet run automatically on `dev/smart-focus-mode`. It generates Gradle wrapper files when a complete wrapper is absent and uploads those files as an artifact.

Use the GitHub Actions run and its artifacts as the source of truth for build evidence. Do not commit secrets, keystores, passwords, private keys or generated signing material.

## Repository references

- [Project map](PROJECT_MAP.md)
- [Task and milestone gates](docs/TASKS.md)
- [Design system](docs/DESIGN_SYSTEM.md)
- [Local sync protocol](docs/SYNC_PROTOCOL.md)
- [Contributor rules](AGENTS.md)

## Compatibility warning

Do not change the Android application ID, signing identity, version code, face-template storage, settings keys, Device Admin policy or protection behavior as part of visual work. A successful APK build alone does not prove that an update can be installed over an existing installation. Release/update compatibility requires verification against the installed app's signing certificate and retained user data.
