# Repository Agent Instructions

## Source of truth

Follow the approved Smart Focus Mode architecture plan, root `PROJECT_MAP.md`, `docs/DESIGN_SYSTEM.md`, `docs/SYNC_PROTOCOL.md` and `docs/TASKS.md`. The root project map is canonical; `docs/PROJECT_MAP.md` is a compatibility pointer only. Distinguish current implementation from planned components.

## Workflow

1. Before each feature, state measurable acceptance criteria and identify the existing call path.
2. Inspect implementation and tests before editing.
3. Make the smallest change that satisfies the current milestone.
4. Add/update tests for logic and security behavior.
5. Run the relevant GitHub Actions workflow and inspect actual status/artifacts.
6. Update the canonical project map and task gates when status changes.
7. Create a checkpoint for each major milestone. Do not claim completion without GitHub evidence.

## Protected Android invariants

Do not change without a separately approved compatibility plan: applicationId/namespace `com.smartlock.app`; Device Admin receiver component; face-template Keystore alias and file format; settings keys; signing lineage; version code; Device Admin policy; ProtectionService; schedule and screen-lock mechanism; 20-second grace period; 30-second cooldown; 0.600 threshold; recognition algorithm. Do not rewrite the Protection Engine. M5 adds only a narrow final decision gate after inspecting the real integration point.

## Security and privacy

Never commit secrets, passwords, keystores, private keys, pairing codes or private certificates. Treat legacy signing secrets as untrusted; new secret values belong only in GitHub Secrets. Never log face images/embeddings, keys, pairing codes, signed payload contents, passwords or private task data. Do not send task titles/descriptions/notes/categories to Android. Windows alone writes task data; Android verifies signed snapshots and computes eligibility. Reject invalid signatures, duplicates, stale sequences and replayed nonces. Never weaken TLS/pinning/private-network restrictions.

## Git and CI

Work on `dev/smart-focus-mode` or milestone checkpoint branches. Keep `main` stable and never merge automatically. No force-push, destructive history rewrite or user-data deletion. Explain any existing workflow change, reason, impact and rollback before editing. Keep legacy `build.yml` until new paths pass and its disposition is explicitly approved. Do not claim unverified builds, tests, signing or device checks. GitHub Actions is the approved build/test/package environment.
