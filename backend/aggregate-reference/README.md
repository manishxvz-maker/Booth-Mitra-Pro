# Booth Mitra Pro v1.6 — configurable aggregate-only server reference

This is a separate, loopback-only reference backend. It is **not deployed, connected to the Android app, approved for live election processing or an authenticated production service**. It does not access the user's legacy app, Android SQLite DB, cloud accounts, private photos or people records. No outside API is called. The SQLite schema is additive and only creates `pro_*` tables/triggers/views. Existing v1.5 event, audit, principal, grant, session and unrelated queue records are preserved. Never point this server at a device database.

## Reproduce tests (Python 3.12, standard library)

```bash
PYTHONDONTWRITEBYTECODE=1 python3 -m unittest discover -s tests -v
```

The 21 tests launch real loopback HTTP servers and fictional SQLite fixtures. They cover all 13 v1.5 checks plus 8 dynamic policy checks: custom role assignment, deny by default, exact grant, revocation on existing token/replay, global feature toggle, restart non-restoration, unknown capability denial, actual v1.5 audit/queue migration. The existing v1.5 fixture now explicitly provisions its roles after creating new principals (the 13 original assertions remain). A passing test is **not** an Android worker or deployment test.

### API contract (local reference only)

- POST `/v1/sync` with one **Bearer** header and JSON content. Opaque random tokens are issued *only* through the trusted offline setup function `issue_session(db_path, principal_id)` after a provisioned, enabled principal exists; token hashes only are persisted. There is no HTTP login, provisioning, token issuance or self-grant route. Production still needs an identity provider, secure session provisioning, HTTPS, throttling, monitoring, scoped grants management and a reviewed runtime.
- Each enabled principal needs a current server-stored role assignment, enabled role registry entry, allowed capability and enabled feature. The legacy role label is not authorization. Each permitted centre must be an explicit grant to an existing server centre; **even Master Admin has no implicit wildcard**. Multiple sessions can exist for the same principal; nicknames are account-level in this reference, not device-level. Tokens expire and can be revoked; role/enablement/feature/capability/grants are rechecked on every request including replay. A missing assignment, unknown or disabled role/feature or unlisted capability denies.
- The one-time migration seeds exactly the existing v1.5 policy (Master/Admin all four capabilities, Operator facility/document QA write and public aggregate read, Candidate public aggregate read), and copies legacy role assignments for existing principals only. New principal assignments need explicit offline provisioning. Startup is marked with a schema-version row and does not re-enable deleted or disabled grants. These built-ins are initial configuration, not privileged names. New custom synthetic roles may use only the four explicit aggregate capability types and may start with no grants; unknown or personal operations cannot be registered. No personal voter events, free-text payloads, GPS, phone numbers, caste, survey targeting, individual turnout, identity matching or contact lists.
- Each batch contains 1–20 events, each with lowercase canonical UUIDv4 identifier, exact centre identifier (e.g. the fictional composite `DEMO-ST/DEMO-ELECTION/DEMO-LS/DEMO-VS-A/DEMO-SEC/1`), known kind, and exact typed payload. All extra fields and unknown kinds rejected, including client-supplied role or nickname. JSON byte limit 32 KiB. Counts are integer 0–100,000 and secondary count cannot exceed total.
- Exact duplicate event from the same authenticated actor returns the original receipt. Changed payload under the same actor/event ID returns 409, never overwrites. An ID is scoped to that actor, not globally. Duplicate event IDs within a batch fail. Any invalid/denied/conflicting event rolls back the whole batch; acknowledge only after transaction commit. Accepted event and audit row are inserted atomically. The v1.6 audit stores server principal, nickname, effective configurable role key, allowed capability, centre, event kind and UTC timestamp. Events and audit records reject normal UPDATE/DELETE via SQLite triggers. Existing v1.5 audit rows are unchanged; compatible built-in writes also maintain that earlier audit projection. The `pro_audit_effective_v16` view returns one effective row per event across old/new logs. Not a cryptographically tamper-proof or independently immutable store against DB owner access.
- GET `/v1/capabilities` returns the authenticated subject’s current `role_key`, enabled authorized `capabilities` and explicit `booth_ids`. Use it only to show/hide client controls; every request is independently re-authorized. There is no policy-write HTTP endpoint.
- GET `/v1/public-aggregate` requires `public_turnout.read` and returns latest accepted `public_turnout` per granted centre only, with count fields and receipt time, never actor identity. Public aggregate is a snapshot, not an additive count or person list. The `official_public_aggregate` label is a contract restriction, **not independent verification of an election publication**. Live use would require a separately verified public source and revision/timestamp reconciliation.
- GET `/healthz` local reference status. Other routes unsupported.

Example synthetic request:

```json
{
  "events": [
    {
      "event_id": "11111111-1111-4111-8111-111111111111",
      "booth_id": "DEMO-ST/DEMO-ELECTION/DEMO-LS/DEMO-VS-A/DEMO-SEC/1",
      "kind": "facility_check",
      "payload": {"ramp":true,"drinking_water":false,"signage":true}
    }
  ]
}
```

Other accepted payload schemas:

```json
{"kind":"document_qa","payload":{"checked":200,"review_needed":3}}
{"kind":"public_turnout","payload":{"registered":1000,"voted":730,"source":"official_public_aggregate"}}
```

Expected receipt shape (timestamp generated by server):

```json
{"receipts":[{"event_id":"11111111-1111-4111-8111-111111111111","status":"acknowledged","received_at":"2026-12-26T02:30:00.000+00:00"}]}
```

Client integration gate: build a separate aggregate-only queue schema/outbox or identify only explicitly typed v4 aggregate events; do not read, transform, delete, upload or drain any existing personal-data/unknown-format `sync_queue`. Retain row and stable event ID. Associate each row with the same authenticated account. Retry network failure/503 using same event ID, with bounded backoff. Do not mark 400/401/403/409 or absent/unknown acknowledgement as synced; preserve for human diagnosis. On 200, transactionally mark only exact IDs with an acknowledged receipt for the currently authorized account; never clear the queue, send on a different account, generate a replacement UUID on retry, or rely on header-auth shared secret for the device. Device remains offline until legitimate authentication and server URL are configured and reviewed.

## Provisioning, n8n, Gemini, Google Drive and OneDrive

See [provider-preparation.md](provider-preparation.md). The preserved n8n JSON is inactive, unchanged from v1.4; it is not an authenticated, scope-checked production importer. No production hosting or API credential is included. 


## Trusted offline policy configuration (synthetic only)

The role and feature configuration is SQLite server-side, not supplied by APK or browser. The callable functions below are for trusted offline administrators; they are not public HTTP endpoints. Provision a synthetic principal and explicit centre grant in this database first. Example:

```python
from server import initialize, configure_role, assign_role, set_feature, issue_session

initialize("synthetic-reference.sqlite")
# Existing fictional principal "demo-reviewer" must be explicitly enabled/provisioned with centre grants.
configure_role("synthetic-reference.sqlite", "FACILITY_REVIEWER", ["facility.write"], enabled=True)
assign_role("synthetic-reference.sqlite", "demo-reviewer", "FACILITY_REVIEWER")
token = issue_session("synthetic-reference.sqlite", "demo-reviewer")
# Both assignment and feature/capability checks apply to that token on each request.
# Revocation is immediate at the next request (even an exact replay).
configure_role("synthetic-reference.sqlite", "FACILITY_REVIEWER", [], enabled=True)
# Global feature off; restart will not undo it:
set_feature("synthetic-reference.sqlite", "facility.write", False)
```

Effective capability allowlist: `facility.write`, `document_qa.write`, `public_turnout.write`, `public_turnout.read`. Newly configured roles default to disabled and no capabilities, even if assigned. Global and role policies can be independently disabled. Policy records are configuration only; accepted application and audit events are append-only. Actual production policy manager, operator-account setup UI, secure external identity and per-device grants remain unimplemented.

Example capabilities response for a restricted synthetic reviewer (not a bearer credential):

```json
{"role_key":"FACILITY_REVIEWER","capabilities":["facility.write"],"booth_ids":["DEMO-ST/DEMO-ELECTION/DEMO-LS/DEMO-VS-A/DEMO-SEC/1"]}
```

There is no change to the v1.5 POST event kinds, payloads or receipts. The Android centre queue is a separate local store; Android worker/auth/network wiring still requires legitimate configuration. Neither the role snapshot nor a client-side role selection is proof of authorization.
