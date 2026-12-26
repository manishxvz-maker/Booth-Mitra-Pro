# Candidate War Room Addon — safe additive merge into v1.7.4
Input: Booth-Mitra-Pro-Candidate-WarRoom-Addon.zip, 7 entries, valid ZIP CRC.
SHA-256 55d5c6d0c7d70b0ffac12785af6a2408f285b72f5062c736e5c25240a59f54ab.
Base: exact v1.7.4 archive
3bd77364bdf9e754b748f60a646f43864b1afe934af33f71c91094a78557d198.
Do not replace the existing database helper, original queue, or user data.
No real personal data, live polling, campaign targeting, signing key, or deployment.

| Supplied entry | Safe adaptation |
|---|---|
| TeamMember.java | Typed immutable fictional role and sector, consistent parent admin, no unrestricted contact or range CSV. Only consented active non-dialable fixture mobile masked. Backend existing exact scoped directory preserved. |
| BoothTurnoutStatus.java | Nullable aggregate denominator/numerator; validate counts and derive pending; recent synthetic vs stale/offline, no false LIVE. |
| BoothIssueAlert.java | Typed generic public equipment/aggregate conflict/document QA; severity including CRITICAL; OPEN → ACKNOWLEDGED → optional ASSIGNED → RESOLVED. No individual vote allegation, identity, or arbitrary sensitive free-text notes. |
| WarRoomCommandStore.java | Dedicated fictional SQLite journal; atomic revision/updated_at/sector-checked update, append audit and append-only conflict/denial logs; seed only absent demo IDs. No REPLACE, no DROP, no external network, no old DB handle, no sync_queue change. Local synced=0. |
| backend/sql/warroom_addon_schema.sql | w19 assignment and critical-priority overlays only. Preserve old w18 CHECK constraints and rows; old ACK→RESOLVED remains supported. Server reports actual projected status/priority and four-step audit, validates role/tenant/scope/revision. Existing audit and rollback retained. |
| web/warroom_helpers.js | Snapshot freshness (60s existing threshold); stale/unknown reporting attention, **not** ranking or targeting booths based on turnout. Weighted percentages and reporting coverage; masked fixture contacts. Web uses actual scoped server responses. |
| README.txt | Requirements incorporated here; original attached ZIP retained separately. |

## Android/UI
Existing Reports / Sync War Room view now uses adapted typed models. Candidate
and Master remain read-only fixture viewers; Admin demo scope can advance only
its own fixture issue lifecycle, with local append-only audit. The phone
screen explicitly says not synced. Does not use server credentials or expose
real contact/voter information. Web reference provides the authenticated
scope/feature checks and management; existing static TV aggregate-only page
and share/export unchanged. No real-EVM operations or per-person voting marks.

## Verification
- sh docs/warroom-addon-test/run.sh: pure Java model checks, exact literal
  SQLite DDL mirror with injected audit failure rolls back update, legacy queue
  unchanged, 16 JS checks (weighted report denominator, stale, masking, ordering).
- Loopback workspace HTTP suite: 26 tests (21 prior + 5 add-on tests). Critical
  severity replay, optional ASSIGNED workflow, stale revision/updated_at and scope denial with committed conflict/denial rows,
  injected audit failure rolls back assignment + revision, legacy v1.7.4 DB
  fixture copy retained rows and original file hash, repeat DDL, integrity/FK PASS.
- VoterDatabaseHelper.java, neutral SyncQueueHelper and existing workspace
  base schema unchanged. Java parse, existing UI/static release tests pass.
- Android runtime/database instrumentation, phone UX, actual synced service,
  permanent signing/release and physical device testing pending. No APK build
  started; manual Debug workflow prepared only.

Additional user-requested evidence: same-revision wrong updated_at rejected with HTTP 409; wrong booth scope rejected with HTTP 403 and separate opaque denial log, no inaccessible data revealed. Local mirror verifies same. Missing/zero/future timestamp or denominator/count never becomes LIVE; explicit OFFLINE/STALE. The current status-change request requires expected_revision and expected_updated_at.
