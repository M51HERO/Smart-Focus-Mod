# Repository Agent Instructions

## Source of truth

- Follow `PROJECT_MAP.md`, `docs/DESIGN_SYSTEM.md`, `docs/SYNC_PROTOCOL.md`, `docs/TASKS.md` and the approved Smart Focus Mode architecture plan.
- Treat the project map as a factual map of the current baseline plus explicitly labelled planned architecture. Never present planned code as implemented.
- Work only on `dev/smart-focus-mode` or its milestone checkpoint branches. Keep `main` stable; never merge automatically.

## Required workflow

1. Before each feature, state its acceptance criteria and identify the relevant existing call path.
2. Inspect the current implementation and tests before editing.
3. Make the smallest change that satisfies the milestone; do not rewrite unrelated modules.
4. Add or update tests for logic and security behavior.
5. Run the relevant GitHub Actions workflow and inspect its actual result and artifacts.
6. Update `PROJECT_MAP.md` and `docs/TASKS.md` when implementation status changes.
7. Create a checkpoint for each major milestone. Do not mark a milestone complete without GitHub evidence.

## Protected Android invariants

Do not change without an explicit approved compatibility plan:

- `applicationId` / namespace `com.smartlock.app`.
- Existing signing key lineage, version code, face-template file/format, settings keys and storage compatibility.
- Device Admin policy, `ProtectionService`, protection schedule and screen-lock mechanism.
- 20-second unlock grace period, 30-second lock cooldown, 0.600 face-match threshold and recognition algorithm.
- No rewrite of the Protection Engine. M5 must add only a narrow exemption decision gate after inspecting the real integration point.

## Security and privacy

- Never commit secrets, passwords, keystores, private keys, pairing codes or certificates intended to be private.
- Treat previously used signing secrets as untrusted. New secrets belong only in GitHub Secrets.
- Never log face images, face embeddings, encryption keys, pairing codes, signed payload contents, passwords or private task data.
- Never transmit task titles, descriptions, notes or categories to Android; sync only the minimum eligibility facts.
- Windows is the only task writer. Android verifies signed snapshots and computes eligibility itself.
- Reject invalid signatures, duplicate messages, stale sequences and replayed nonces.
- Do not weaken TLS, certificate pinning or private-network restrictions.

## Git and CI rules

- No force-push, destructive history rewrite or user-data deletion.
- Do not modify an existing workflow without explaining the exact change, reason, impact and rollback path first.
- Keep the existing `build.yml` while new CI paths are introduced and validated.
- Never claim tests, builds, signing, update compatibility or manual device checks passed without direct evidence.
- GitHub Actions is the approved build/test/package environment.
