# v1.7.4 Candidate / Admin War Room reference
This is a fictional, local-only capability and interface extension on top of
the v1.7.3 UI source. No real electorate or political profiling, individual
turnout, accusations about individual votes, phone numbers or polling-day
operations ingested. No hosted backend, online polling feed or signing key.

## Android
Reports / Sync has a War Room button for the Candidate, Admin and Master Admin
fixture roles with TV_VIEW enabled. Candidate/Master fixture sees all 6
fictional centres; Admin 1/2/3 scope simulator shows only the selected two.
Read-only snapshot totals, team nickname/status and non-dialable demo contact,
equipment/QA alerts. The simulator is **not secure real login**: the real
permission checks and issue writes are in the local reference server. The
phone preview says no live sync. No old SQLite or queue opened or changed.

## Local reference server + responsive view
Use only a disposable synthetic database on 127.0.0.1. The existing
workspace-reference trusted provisioning and invitation flows continue.
Open http://127.0.0.1:8766/warroom after running the local server and creating
test tenant/session. Enter the temporary test bearer in the password
field; the token stays in memory, not browser storage. No public hosting.
The page reads separate scoped sections with same-origin bearer requests,
refreshes locally every 15 seconds, uses actual per-snapshot timestamps
and missing/stale indicators, shows unknown instead of invented totals.
Team contacts require self-consent (only non-dialable 000000xxxx fixtures)
and are hidden for revoked/disabled accounts or withdrawn consent. Admin sees
only own descendants and scope. Candidate sees all its scoped descendants,
not other candidate tenants. Child feature controls apply only to direct
children and cannot exceed original granted caps or current parent authority.

## API additions (all JSON, loopback-only and default-deny)
- POST /v17/master/turnout: trusted Master publishes fictional public aggregate
  snapshots per exact tenant/booth with expected_revision, total, counted,
  polling_status. No person-level records. Source is explicitly fictional.
- GET /v17/warroom/status/DEMO-TENANT: assigned booths only; unknown where
  no snapshot, weighted known-scope aggregate turnout percent, stale >=60s.
- GET /v17/warroom/team/DEMO-TENANT: authorized descendant nicknames, role,
  parent admin, intersected booth scope, active/disabled status, consented
  fixture contact, and applicable existing direct-child feature toggles.
- POST /v17/warroom/contact: own demo_mobile/consent only; withdrawal supported.
- POST /v17/warroom/flags: tenant_id, principal_id, capability, enabled;
  direct-parent only, within original grant; disables propagate down hierarchy.
- POST /v17/warroom/issues/report: tenant_id, issue_id UUIDv4, booth_id,
  issue_type, equipment, severity. Reporter nickname, parent admin, updated_at
  derived on server; synced=1 means committed to local reference server,
  NOT live cloud sync. Real EVM operations not supported; generic public
  equipment/EVM fault notice or printer category only. Unsafe person-level
  WRONG_VOTE omitted, aggregate data conflict represented AGGREGATE_CONFLICT;
  duplicate document QA represented DUPLICATE_DOCUMENT.
- GET /v17/warroom/issues/DEMO-TENANT: exact scoped issue rows and history.
- POST /v17/warroom/issues/change: tenant, issue ID, expected revision,
  status ACKNOWLEDGED or RESOLVED, allowed transition only, atomic audit.
- New caps are explicit warroom.status.read, warroom.team.read,
  warroom.issue.read/report/manage, warroom.contact.self. Prior grants do not
  silently acquire new rights. Use fresh synthetic scoped invitations.
  No real account/mobile data allowed. All writes and audit updates run in
  the server's BEGIN IMMEDIATE transaction. Replay stable report UUID is
  idempotent; cross-scope or altered payload denied.
- New isolated w18 tables only. Old w17/legacy rows and sync_queue retained.
  Local DB owner/root outside tamper-resistance boundary.
- Static page served only by allowlisted routes; restrictive CSP, no external
  scripts, token not persisted. Real identity, consent, rate limiting, HTTPS,
  server deployment and mobile connection remain separate work.

## Evidence
Loopback HTTP tests for three different admin grants, cross-tenant denial,
missing/stale snapshots, optimistic revisions, consent/revocation, wrong
scope and duplicate event rejection, status audit/rollback, capability
toggle intersection, forbidden private fields and static page/CSP.
Java syntax/source UI checks and pure model tests; no new Android build,
visual phone verification, actual live polling, physical printer or EVM test.

Quick local test setup (new disposable file only):
```sh
cd backend/workspace-reference
python seed_warroom_demo.py --db /tmp/warroom-demo-new.sqlite
python workspace_server.py --db /tmp/warroom-demo-new.sqlite --port 8766
```
Open /warroom in a local browser and paste one of the short-lived Candidate
or Admin 1/2/3 test credentials printed by the seed command. No token
committed. Seed verification: six fictional booth rows, six issues and
six matching audit rows, three consent fixtures, SQLite integrity OK.
21 workspace HTTP/SQLite tests (13 prior + 8 War Room) passed.
The Android fixture model passed standalone Java checks. Existing web
26 model groups and DOM entrypoint checks passed; new War Room JS parsed
and its static assets/CSP were exercised over real loopback HTTP.
