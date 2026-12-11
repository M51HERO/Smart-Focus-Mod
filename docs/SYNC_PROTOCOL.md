# Smart Focus Mode — Local Sync Protocol

Version: 1.0 | Logical contract approved; byte-level wire encoding and golden vectors are M4 gates.

## Roles and trust boundary

- Windows is the sole task writer and TCP/TLS server.
- Android is the client and the sole authority that evaluates and stores exemptions.
- Devices communicate on the same private Wi-Fi LAN. No cloud, Internet relay, account system or mDNS discovery in v1.
- The user enters the Windows IP address manually.
- Windows cannot send an unlock/lock command or a ready-made exemption decision.

## Pairing

1. Windows creates a device identity and protects its private key with DPAPI or CNG.
2. Android creates its identity and stores its private key in Android Keystore.
3. Windows displays a random single-use pairing code with a short expiry.
4. Android connects using TLS; the user verifies the displayed server identity fingerprint.
5. The devices register each other's public key.
6. The code is consumed and cannot be reused.

Private keys never cross the network. Subsequent sessions use the registered identities.

## Transport

Use TLS 1.3, or TLS 1.2 where platform compatibility requires it, with a locally managed certificate and public-key pinning after pairing. Never fall back to plaintext. Restrict listener/firewall exposure to private network profiles. This protects against ordinary network interception, tampering and replay, not a compromised endpoint or administrator-controlled device.

## Logical envelope

Fields: `ProtocolVersion`, `DeviceId`, `GenerationId`, `SnapshotSequence`, `MessageId`, `RequestNonce`, `Payload`, `Signature`.

Payload contains `CreatedAtUtc`, `Tasks[]` (only `TaskId`, `IsRequired`, `IsCompleted`) and `SnapshotMetadata`. Do not send task titles, descriptions, categories, notes or other private task content.

Signature: ECDSA P-256 with SHA-256 over the original payload bytes, not a re-serialized object. M4 must freeze the byte-level encoding, field normalization/order, bounds and error behavior, then publish C#/Kotlin golden vectors. Do not invent a wire encoding before that gate.

## Replay and ordering

- `MessageId`: reject duplicate messages.
- `SnapshotSequence`: reject snapshots older than the last accepted sequence for the current generation.
- `RequestNonce`: bind a response to a fresh request and reject replay.
- Digital signature: reject modified payload bytes.
- On a sequence gap or reconnect, request a complete snapshot. Incremental sync is out of scope for v1.

## Eligibility

`Eligible = (RequiredCount > 0) AND (all required tasks are completed)`

Optional tasks do not block eligibility and cannot grant it by themselves. A required parent is complete only if all required subtasks are complete. Windows and Android must agree for identical task facts.

## Exemption lifecycle

Expiry is the start of the next local day in the granting time zone, converted to an Instant (not 24 hours after completion). A time-zone change ends the exemption. An unexplained clock rollback revokes it. Android uses a monotonic clock while running and validates boot count, trusted time, date and zone after reboot.

A newer trusted snapshot with an incomplete required task revokes the grant. Network loss preserves an existing grant only until its original expiry; no new grant without a fresh verified snapshot. Invalid, unsigned, duplicate or stale snapshots cannot change the stored exemption.

Android stores grant time, granting zone, UTC expiry, snapshot sequence/digest and trusted Windows identity locally.

## Protection boundary

The exemption gate suppresses only the automatic lock decision while valid. It does not stop the protection schedule, camera, foreground service, face enrollment, recognition or monitoring. After expiry/revocation, the existing protection engine resumes its original decision behavior. Before M5, inspect the real `ProtectionRuntime` / `ProtectionEngine` call path; do not assume an integration point.

## M4/M5 test gates

Valid/invalid signatures; altered payload; protocol version; duplicate IDs; stale sequences; sequence gaps; replayed nonce; expired/reused pairing code; shared golden vectors; required/optional/subtask cases; local-day/DST expiry; reboot; time-zone change; clock rollback; offline retention; newer incomplete snapshot revocation; unchanged protection constants.
