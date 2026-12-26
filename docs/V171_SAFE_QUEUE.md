# Pro v1.7.1 source patch — additive neutral survey queue
Older public-centre VoterDatabaseHelper.java is byte-for-byte unchanged.
The supplied legacy voter DB (booth_mitra_pro.db) is never opened by this
patch; existing data and queue are not read, deleted, uploaded, rewritten
or migrated in place. The new adapter is wired only into the separate
neutral anonymous survey database (booth_pro_neutral_survey_v1.db),
version 4. Earlier local neutral versions 1–3 upgrade additively. No
old form or answer tables are removed. Version 3 SQLite test fixtures
exercise explicit old sync_queue shapes; actual on-device upgrade not run.

Only the three additive adapter tables survey_responses, sync_queue,
vote_audit_log are created/extended with new neutral columns. The
historical table name vote_audit_log does not imply storing or marking
a person's vote. In the neutral Form Builder history, a fixture
configurator can queue a revision's **aggregate response count**. Each
append has an opaque new UUID, synthetic workspace/public centre, form
revision, response count and fixture operator nickname/role/time.
There is no individual response ID or answer, personal demographics,
contact, EPIC, party support, household, or personal location.
No new profiling fields. No external API or worker configured.

SyncQueueHelper checks PRAGMA table_info(sync_queue), selects legacy
event_type/payload_json/created_at/synced or entity_type/entity_id/
payload_json/status/retry_count/created_at or record_type/record_id/
payload/status/retry_count/created_at. Missing/ambiguous layout fails
closed; mandatory legacy fields that cannot be validly populated cause
transaction rollback, not fabricated values. The neutral_event_id is
an additive ownership marker, uniquely indexed; existing rows remain
NULL. Every db.insert return is explicitly checked; any -1 or exception
rolls back survey/queue/audit together. A *fixture-only* confirmation
adapter updates only exactly one owned pending neutral event, never
old rows, and is not connected to any network caller.

Tests: run sh docs/queue-test/run.sh; 19 Java queue mapping assertions
and four actual SQLite fixture tests (three old queue shapes, repeat
migration, old opaque row preservation, all 3 insert failure injections,
unknown layouts/required legacy personal column fail closed, duplicate
event). SQLite fixture mirrors Android DDL and transaction contract;
not an Android instrumentation run. No permanent signing key or live sync/backup. The v1.7.1 manual Debug CI passed; that build does not establish actual device migration or live readiness. This document describes the original source patch.
