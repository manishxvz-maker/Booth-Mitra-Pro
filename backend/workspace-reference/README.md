# Booth Mitra Pro v1.7 — synthetic public-centre workspace reference

**Separate loopback-only backend source**, not deployed or wired to the Android app. Python standard library + local SQLite; no real accounts, external login, live feed, candidate promotional content, political targeting, voter records, party support, caste profiles, contacts, private locations or individual turnout. IDs and catalogue labels must begin with `DEMO-`; design options are neutral color/layout/template enums. All other request fields rejected. No credentials in source. Never use the real Android database. No destructive schema change: creates independent `w17_*` tables/triggers only, old records and unknown/legacy `sync_queue` remain unread/unchanged. No old queue replay.

## Test

```bash
PYTHONDONTWRITEBYTECODE=1 python3 -m unittest discover -s tests -v
```

12 real loopback HTTP/SQLite synthetic tests exercise 3 separate fresh workspaces A/B/C, **400 public sample centres in four sectors** (server cap 500 centre IDs/rows, 256 KiB body), two sector administrators across two sectors each, descendant scope, multi-task operators, quota reservation/revocation, invitations consumed once under concurrency, stale/expired/cancelled invites, cross-tenant isolation, fail-closed replay, additive schema/queue preservation, baseline revision, per-tenant design defaults/reset, forbidden private fields and bounded read-only export. No actual physical phone/printer/WhatsApp/production identity/cloud backup or restore tested.

## Authority model

- The trusted offline setup function `provision_master(path, "DEMO-MASTER")` initializes SQLite and returns one short-lived opaque loopback bearer. No HTTP master creation. This is a source/test reference, not real authentication. Tenant roles obtain a one-time random invite token from their authorized parent and redeem privately. Token hashes and expiry are stored, bearer credentials and invitation contents are never logged. A real service needs authenticated identities, secure delivery, HTTPS, trusted operator provisioning, per-device controls, rate limits, secrets manager and security review before use.
- Master publishes immutable versioned catalogue and defaults; creates a separately scoped Candidate workspace (tenant) pinned to the chosen baseline; fresh tenant has zero events and no candidate override. Master may explicitly advance revision without widening scope; assigned centre removal or sector reassignment fails closed. Master cannot use normal tenant record endpoints. Dedicated master export is explicitly one named tenant at a time.
- Hierarchy: Master → separate Candidate tenant manager → sector Admin (one or more exact assigned sectors/centres) → Main Operator → Task Operators. Multiple sector Admins or Task Operators can be created subject to **explicit max_children grant**. Every descendant's capabilities and centre IDs are intersected with all current ancestors and tenant scope at every request. No implicit wildcard. Each sector's selected centres are exact grants, not an automatic sector wildcard. No lateral promotion or cross-tenant role switch. The Master controls root Candidate onboarding; one active Candidate manager per tenant.
- Roles have capability ceilings; parent delegations are bounded by the parent's exact scope and granted capabilities. Candidate may use design.write. Delegates may create only the immediate next role and only if granted delegate permission. Public-info print and share are **separate neutral UI capability flags**, not actual print/share/device endpoints. Allowed work capabilities: catalogue.read, issue.read, issue.write, qa.read, qa.write, public_info.print, public_info.share. Delegate and design.write are restricted role capabilities. Unknown voter/contact/targeting operations cannot be configured.
- Every invite supplies a direct-child `max_children` quota 0–500, bounded by the non-Master issuer's own granted quota; task/non-delegating roles must have 0. Active direct children plus uncancelled/unexpired pending invites occupy slots. Redeeming consumes its own reservation once; cancellation, expiry or revoking a direct child releases its slot. Master Candidate onboarding remains one active root per tenant. No unbounded child invitations. This reference limits **concurrent active direct children + reserved slots**, not lifetime invitation count or a global descendant quota. No public quota-edit endpoint; trusted grant is set at onboarding.
- Parent revocation recursively denies descendants, their sessions and pending redemption on next action. Explicit revoked account remains stored, no cascade deletion. Sibling or different tenant revoke is denied. Master can revoke a descendant of its own hierarchy for an explicitly specified tenant.
- Each reference bearer binds to one principal and one tenant (Master is administrative); changing path or request tenant never switches identity. No tenant switch/restore endpoint, no cross-account queue draining. A separately authenticated session is required for a separate tenant.

## Loopback API contract

Launch with `python3 workspace_server.py --db synthetic.sqlite --port 8766` after offline provisioning. All POSTs JSON, authenticated with one Bearer header except redeem. No public deployment. Requests must use exact keys, no user identity/role claims on operational records.

| Route | Scope and payload |
|---|---|
| POST /v17/master/baselines | Master: expected_previous integer, defaults {primary_color,accent_color,layout,template}, centres [{centre_id,sector_id,label}]; immutable revision increments |
| POST /v17/master/tenants | Master: tenant_id, revision, centre_ids[]; 1–500 exact published IDs; fresh records empty |
| POST /v17/master/advance | Master: tenant_id, expected_revision, new_revision; explicit forward revision only, preserve assigned scope, records and design |
| POST /v17/master/design | Master: tenant_id, expected_baseline_revision, expected_master_design_revision, operation set/reset, values map/list; per-Candidate default override distinct from Candidate changes |
| POST /v17/invites | Authorized issuer: tenant_id, role, nickname (DEMO identifier), centre_ids, capabilities, ttl_seconds (1..900), max_children (0..500); random one-time reference |
| POST /v17/redeem | invite_token; revalidate current issuer, quota, role, caps and exact scope; return opaque one-hour session |
| POST /v17/invites/cancel | original authenticated issuer: tenant_id, invite_token; no pending cross-tenant cancellation |
| POST /v17/revoke | authorized ancestor: tenant_id, principal_id; disable, don't delete |
| GET /v17/workspace/DEMO-TENANT | tenant-bound authenticated role with catalogue.read; scoped catalogue, current effective caps, direct-child max_children, baseline/master/candidate revision and neutral design |
| POST /v17/design | Candidate with design.write: tenant_id, expected_baseline_revision, expected_master_design_revision, expected_design_revision, operation set/reset, values map/list |
| POST /v17/sync | tenant_id, events [{event_id lowercase UUIDv4, centre_id, kind, payload}]; kind facility_issue (category RAMP/WATER/SIGNAGE/ACCESS, status OPEN/REVIEWED/RESOLVED) or document_qa (checked,review_needed nonnegative integers ≤100,000, review_needed≤checked). Receipts only after all-or-none DB commit. No voter data, no old queue processing |
| GET /v17/records/DEMO-TENANT | tenant-bound role with appropriate issue.read or qa.read and exact centre grants; neutral typed record fields only |
| GET /v17/master/export/DEMO-TENANT | Master only; bounded read-only JSON snapshot ≤1000 neutral records and scoped catalogue, baseline/master/candidate design metadata. One tenant; excludes sessions/invites/operator IDs/old queue/legacy records. No restore endpoint, no replay of archive, not full DB backup/encryption/cloud upload |
| GET /healthz | local synthetic status |

Design resolution: global immutable baseline → per-tenant Master default patch → Candidate explicit override. Set/reset each layer independently. Candidate reset returns to current applicable Master default; Master reset inherits pinned baseline. Stale revision is 409, no accidental overwrite. No candidate portrait, name, election symbol, campaign branding, message or custom arbitrary template permitted. Baseline changes do not erase tenant override or events.

Sync records are append-only and idempotent per tenant and authenticated person: stable UUID and exact payload return original acknowledgement, changed payload under same ID fails. Different tenant envelopes denied on current session, even when centre identifiers overlap. Old UUID cannot authorize upload; clients must never rebind a queue to another session/tenant. Revocation precedes replay acknowledgment. No Android network worker enabled by this source. The local append-only audit records issuer/action/role/tenant and timestamps, not raw bearer tokens. Logs/immutable SQLite triggers are not tamperproof against database owner/root. Local export is a neutral snapshot reference, not a tested restore, cloud backup or encrypted full database archive.

Actual secure identity/account setup, recovery, invite delivery and native Android/web wiring remain to be separately designed and authorized. No GitHub build, cloud deployment, key changes or outside network calls were performed.
