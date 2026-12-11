# Smart Focus Mode — Local Sync Protocol

Version: 1.0  
Status: Approved logical contract; wire encoding and golden vectors are implementation gates for M4.

## Trust boundaries and roles

- Windows is the sole writer of task data and the TCP/TLS server.
- Android is the client and the sole authority that evaluates and stores an exemption.
- Both devices operate on the same private Wi-Fi LAN. No cloud service, Internet relay, account system, or automatic mDNS discovery is part of v1.
- The user enters the Windows device IP address manually.
- Windows never sends an instruction to unlock, lock, grant an exemption or alter Android protection state.

## Pairing

1. Windows creates a device identity and protects its private key with Windows DPAPI or CNG.
2. Android creates its device identity and keeps its private key in Android Keystore.
3. Windows displays a random, single-use pairing code with a short expiry.
4. Android connects over TLS and the user verifies the displayed server identity fingerprint.
5. The devices register each other's public key.
6. The pairing code is consumed and cannot be reused.

Private keys are never transmitted. Subsequent sessions use the registered identities and do not require pairing again.

## Transport security

- Use TLS 1.3, or TLS 1.2 where platform compatibility requires it, with a locally managed certificate.
- Pin the trusted server public-key fingerprint after pairing.
- Never fall back to plaintext HTTP/TCP application messages.
- Restrict listener/firewall exposure to private network profiles; do not expose the service on public networks.
- This design protects against ordinary network interception, tampering and replay. It does not claim to protect a compromised or administrator-controlled endpoint.

## Logical envelope

A synchronization message contains:

- `ProtocolVersion`
- `DeviceId`
- `GenerationId`
- `SnapshotSequence`
- `MessageId`
- `RequestNonce`
- `Payload`
  - `CreatedAtUtc`
  - `Tasks[]`: `TaskId`, `IsRequired`, `IsCompleted`
  - `SnapshotMetadata`
- `Signature`

Only the minimum task facts needed for eligibility are sent. Task titles, descriptions, categories, notes and other private task content are not sent to Android.

The signature uses ECDSA P-256 with SHA-256. It covers the original payload bytes, not a separately re-serialized object. M4 must define and freeze the exact byte-level encoding, field ordering/normalization, bounds and error behavior, then publish shared golden test vectors before cross-platform integration.

## Replay, duplication and ordering

- `MessageId` rejects duplicate messages (idempotent handling).
- `SnapshotSequence` rejects snapshots older than the last accepted sequence for the current generation.
- `RequestNonce` binds a response to a fresh request and rejects replayed responses.
- Signature verification rejects altered payload bytes.
- A valid new nonce and a newer sequence may be accepted.
- On a sequence gap or reconnection, request a complete snapshot; incremental synchronization is out of scope for v1.

## Eligibility contract

`Eligible = (RequiredCount > 0) AND (all required tasks completed)`

Optional tasks do not block eligibility and cannot grant it by themselves. A required parent is complete only when its required subtasks are complete. Windows and Android implementations must produce identical results for the same task facts.

## Exemption lifecycle

- Expiry is the start of the next local day in the granting zone, converted to an absolute instant. It is not a fixed 24-hour period.
- A time-zone change ends the exemption.
- An unexplained wall-clock rollback revokes it. While running, Android uses a monotonic clock; after reboot it validates boot count, trusted time and stored zone/date.
- A newer trusted snapshot with an incomplete required task revokes an existing exemption.
- Network loss preserves an already granted exemption only until its existing expiry. It never grants a new exemption without a fresh verified snapshot.
- An invalid, unsigned, duplicate or stale snapshot cannot change the stored exemption.

Android stores the grant timestamp, granting time zone, UTC expiry, snapshot sequence and digest, and trusted Windows identity locally.

## Protection integration boundary

The exemption gate is a narrow check at the final protection decision boundary. While a valid exemption exists, it suppresses only the automatic lock decision. It does not stop the protection schedule, camera, foreground service, face enrollment, recognition, or monitoring. When the exemption expires or is revoked, the existing protection engine resumes its original decision behavior.

Before M5, inspect the real call path through `ProtectionRuntime` and `ProtectionEngine`; do not implement against an assumed integration point.

## M4/M5 test requirements

- Valid signature and altered-payload rejection.
- Unknown protocol version handling.
- Duplicate MessageId, stale sequence, sequence gap and replayed nonce.
- Pairing-code expiry and single-use behavior.
- Golden vectors shared between C# and Kotlin; changing one payload byte must fail verification.
- Required/optional task combinations and required-subtask rules.
- Local-day expiry including daylight-saving transitions.
- Reboot, time-zone change, clock rollback and offline behavior.
- A valid exemption must not change the existing protection constants or recognition behavior.
