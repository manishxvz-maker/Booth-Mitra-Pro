# v1.7.2 database/queue release audit (synthetic only)

## Verified scope
- Public-centre `VoterDatabaseHelper.java`: byte-for-byte equal to v1.7.1. Opens only `booth_mitra_pro_public_centres.db`, DB v4; additive columns and separate typed centre queue, not legacy voter DB. Existing rollback, QA ID/conflict and append-only audit constraints exercised by the two SQLite prototype scripts.
- NeutralSurveyStore opens independent `booth_pro_neutral_survey_v1.db`, v4; onConfigure FK enabled, onCreate/onUpgrade calls SyncQueueHelper inside SQLiteOpenHelper transaction. The helper creates/extends three neutral aggregate tables and preserves old records. Existing row values are not interpreted. Unknown/ambiguous queue schemas fail closed; no uploader configured.
- Earlier file-copy fixture verification (separate v1.7.1 report) used actual literal DDL and mirrored migration for 3 wholly fictional v3 queue shapes: 18→18 old rows each, old projected values and original file SHA256 unchanged, integrity OK and zero FK violations; repeat migration unchanged and injected partial DDL/index failure fully rolled back to v3. The new audit ran an additional temporary-file hash/integrity/repeat check for all three layouts.

## Fixes
1. QueueLayout rejects ambiguous legacy/entity/record discriminator or payload columns, including orphan alternate IDs and status/retry fields. No attempt to fabricate missing old mandatory columns.
2. SyncQueueHelper checks that each reserved ownership index actually belongs to the intended table, is unique/non-partial and contains exactly neutral_event_id. SQLite CREATE INDEX IF NOT EXISTS alone silently accepted colliding index names. Fail closed in the migration transaction and before append/fixture acknowledgement.
3. Fixture acknowledgement also checks exactly one corresponding synthetic survey/audit pair with matching booth, role, nickname and timestamp and correct action; a queue UUID marker alone is insufficient. No live acknowledgement caller, network, marking of real voters or political profiles. Local database owner/root is outside this integrity trust boundary.
4. SQLite mirror explicitly begins migration transaction (Python connection context alone does not guarantee starting DDL transaction). Regression verifies wrong/nonunique/colliding indexes roll back whole schema and old rows/version; tests run exact extracted acknowledgement guard against orphan/mismatched and complete fictional triplets.

## Tests
- `sh docs/queue-test/run.sh`: **22 Java mapping assertions + 7 SQLite unittest groups passed** (old shape repeat and row retention, file copies and hashes, unknown mandatory schema fail-closed, transaction insert failures, duplicate event, index collision rollback, triplet guard).
- `python3 docs/sqlite-prototype/test_v4_preservation.py`: PASS.
- `python3 docs/sqlite-prototype/test_v16_failsafe.py`: PASS.
- `cmp` with v1.7.1 public-centre helper: exact.

The SQLite tests execute extracted DDL and SQL with mirrored Java column/control rules; they are not Android instrumentation, a real user upgrade, signing proof, Android compile or cloud synchronization. No authorized anonymized real copy was provided; testing against one and a stable same-signer Android upgrade remains pending. No real voter database/personal records accessed.
