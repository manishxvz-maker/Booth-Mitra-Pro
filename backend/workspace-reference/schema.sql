-- Independent additive, local synthetic workspace reference. No legacy table reads/writes.
PRAGMA foreign_keys=ON;
CREATE TABLE IF NOT EXISTS w17_baselines(
 revision INTEGER PRIMARY KEY CHECK(revision>0),
 defaults_json TEXT NOT NULL,
 published_at TEXT NOT NULL
);
CREATE TABLE IF NOT EXISTS w17_catalogue(
 revision INTEGER NOT NULL REFERENCES w17_baselines(revision),
 centre_id TEXT NOT NULL,
 sector_id TEXT NOT NULL,
 label TEXT NOT NULL,
 PRIMARY KEY(revision,centre_id)
);
CREATE TABLE IF NOT EXISTS w17_tenants(
 tenant_id TEXT PRIMARY KEY,
 revision INTEGER NOT NULL REFERENCES w17_baselines(revision),
 scope_json TEXT NOT NULL,
 design_revision INTEGER NOT NULL DEFAULT 0,
 overrides_json TEXT NOT NULL DEFAULT '{}'
);
CREATE TABLE IF NOT EXISTS w17_principals(
 principal_id TEXT PRIMARY KEY,
 tenant_id TEXT REFERENCES w17_tenants(tenant_id),
 parent_id TEXT REFERENCES w17_principals(principal_id),
 role TEXT NOT NULL CHECK(role IN ('MASTER','CANDIDATE','SECTOR_ADMIN','MAIN_OPERATOR','TASK_OPERATOR')),
 nickname TEXT NOT NULL,
 scope_json TEXT NOT NULL,
 caps_json TEXT NOT NULL,
 enabled INTEGER NOT NULL DEFAULT 1 CHECK(enabled IN (0,1)),
 CHECK((role='MASTER' AND tenant_id IS NULL AND parent_id IS NULL)
    OR (role<>'MASTER' AND tenant_id IS NOT NULL AND parent_id IS NOT NULL))
);
CREATE TABLE IF NOT EXISTS w17_sessions(
 token_hash TEXT PRIMARY KEY,
 principal_id TEXT NOT NULL REFERENCES w17_principals(principal_id),
 expires_at INTEGER NOT NULL,
 revoked INTEGER NOT NULL DEFAULT 0 CHECK(revoked IN (0,1))
);
CREATE TABLE IF NOT EXISTS w17_invites(
 token_hash TEXT PRIMARY KEY,
 issuer_id TEXT NOT NULL REFERENCES w17_principals(principal_id),
 tenant_id TEXT NOT NULL REFERENCES w17_tenants(tenant_id),
 role TEXT NOT NULL CHECK(role IN ('CANDIDATE','SECTOR_ADMIN','MAIN_OPERATOR','TASK_OPERATOR')),
 nickname TEXT NOT NULL,
 scope_json TEXT NOT NULL,
 caps_json TEXT NOT NULL,
 expires_at INTEGER NOT NULL,
 redeemed_by TEXT REFERENCES w17_principals(principal_id),
 cancelled INTEGER NOT NULL DEFAULT 0 CHECK(cancelled IN (0,1))
);
CREATE TABLE IF NOT EXISTS w17_events(
 seq INTEGER PRIMARY KEY AUTOINCREMENT,
 tenant_id TEXT NOT NULL REFERENCES w17_tenants(tenant_id),
 principal_id TEXT NOT NULL REFERENCES w17_principals(principal_id),
 event_id TEXT NOT NULL,
 centre_id TEXT NOT NULL,
 kind TEXT NOT NULL CHECK(kind IN ('facility_issue','document_qa')),
 payload_json TEXT NOT NULL,
 request_sha TEXT NOT NULL,
 received_at TEXT NOT NULL,
 UNIQUE(tenant_id,principal_id,event_id)
);
CREATE TABLE IF NOT EXISTS w17_audit(
 audit_seq INTEGER PRIMARY KEY AUTOINCREMENT,
 tenant_id TEXT REFERENCES w17_tenants(tenant_id),
 actor_id TEXT NOT NULL REFERENCES w17_principals(principal_id),
 role TEXT NOT NULL,
 action TEXT NOT NULL,
 subject_id TEXT NOT NULL,
 at_utc TEXT NOT NULL
);
CREATE TRIGGER IF NOT EXISTS w17_baseline_no_update BEFORE UPDATE ON w17_baselines
BEGIN SELECT RAISE(ABORT,'immutable baseline'); END;
CREATE TRIGGER IF NOT EXISTS w17_baseline_no_delete BEFORE DELETE ON w17_baselines
BEGIN SELECT RAISE(ABORT,'immutable baseline'); END;
CREATE TRIGGER IF NOT EXISTS w17_catalogue_no_update BEFORE UPDATE ON w17_catalogue
BEGIN SELECT RAISE(ABORT,'immutable catalogue revision'); END;
CREATE TRIGGER IF NOT EXISTS w17_catalogue_no_delete BEFORE DELETE ON w17_catalogue
BEGIN SELECT RAISE(ABORT,'immutable catalogue revision'); END;
CREATE TRIGGER IF NOT EXISTS w17_event_no_update BEFORE UPDATE ON w17_events
BEGIN SELECT RAISE(ABORT,'append-only events'); END;
CREATE TRIGGER IF NOT EXISTS w17_event_no_delete BEFORE DELETE ON w17_events
BEGIN SELECT RAISE(ABORT,'append-only events'); END;
CREATE TRIGGER IF NOT EXISTS w17_audit_no_update BEFORE UPDATE ON w17_audit
BEGIN SELECT RAISE(ABORT,'append-only audit'); END;
CREATE TRIGGER IF NOT EXISTS w17_audit_no_delete BEFORE DELETE ON w17_audit
BEGIN SELECT RAISE(ABORT,'append-only audit'); END;

-- Master design defaults per Candidate workspace; separate from Candidate edits.
CREATE TABLE IF NOT EXISTS w17_tenant_master_design(
 tenant_id TEXT PRIMARY KEY REFERENCES w17_tenants(tenant_id),
 revision INTEGER NOT NULL DEFAULT 0,
 patch_json TEXT NOT NULL DEFAULT '{}'
);
-- Explicit direct-child quotas. Missing configuration denies new invitations.
CREATE TABLE IF NOT EXISTS w17_delegation_limits(
 principal_id TEXT PRIMARY KEY REFERENCES w17_principals(principal_id),
 max_children INTEGER NOT NULL CHECK(max_children BETWEEN 0 AND 500)
);
CREATE TABLE IF NOT EXISTS w17_invite_limits(
 token_hash TEXT PRIMARY KEY REFERENCES w17_invites(token_hash),
 max_children INTEGER NOT NULL CHECK(max_children BETWEEN 0 AND 500)
);

-- v1.7.4 isolated fictional aggregate status and general issue register.
-- No old queue, personal electoral record, or real contact read/write.
CREATE TABLE IF NOT EXISTS w18_disabled_features(
 principal_id TEXT NOT NULL REFERENCES w17_principals(principal_id),
 capability TEXT NOT NULL, PRIMARY KEY(principal_id,capability)
);
CREATE TABLE IF NOT EXISTS w18_demo_team_contact(
 principal_id TEXT PRIMARY KEY REFERENCES w17_principals(principal_id),
 demo_mobile TEXT NOT NULL, consent INTEGER NOT NULL CHECK(consent IN (0,1)),
 updated_at TEXT NOT NULL
);
CREATE TABLE IF NOT EXISTS w18_turnout(
 tenant_id TEXT NOT NULL REFERENCES w17_tenants(tenant_id),
 booth_id TEXT NOT NULL, revision INTEGER NOT NULL CHECK(revision>0),
 total INTEGER NOT NULL CHECK(total BETWEEN 0 AND 100000),
 counted INTEGER NOT NULL CHECK(counted BETWEEN 0 AND total),
 polling_status TEXT NOT NULL CHECK(polling_status IN ('NOT_STARTED','IN_PROGRESS','CLOSED','UNKNOWN')),
 updated_at TEXT NOT NULL, PRIMARY KEY(tenant_id,booth_id)
);
CREATE TABLE IF NOT EXISTS w18_issues(
 tenant_id TEXT NOT NULL REFERENCES w17_tenants(tenant_id),
 issue_id TEXT NOT NULL, booth_id TEXT NOT NULL,
 reporter_id TEXT NOT NULL REFERENCES w17_principals(principal_id),
 operator_nickname TEXT NOT NULL, parent_admin TEXT NOT NULL,
 issue_type TEXT NOT NULL CHECK(issue_type IN ('MACHINE_FAULT','AGGREGATE_CONFLICT','DUPLICATE_DOCUMENT')),
 equipment TEXT NOT NULL CHECK(equipment IN ('PUBLIC_EQUIPMENT','EVM_PUBLIC_FAULT_NOTICE','PRINTER','NONE')),
 severity TEXT NOT NULL CHECK(severity IN ('LOW','MEDIUM','HIGH')),
 status TEXT NOT NULL CHECK(status IN ('OPEN','ACKNOWLEDGED','RESOLVED')),
 revision INTEGER NOT NULL CHECK(revision>0), updated_at TEXT NOT NULL,
 synced INTEGER NOT NULL CHECK(synced=1),
 PRIMARY KEY(tenant_id,issue_id)
);
CREATE TABLE IF NOT EXISTS w18_issue_audit(
 audit_id INTEGER PRIMARY KEY AUTOINCREMENT, tenant_id TEXT NOT NULL, issue_id TEXT NOT NULL,
 actor_id TEXT NOT NULL REFERENCES w17_principals(principal_id), actor_nickname TEXT NOT NULL,
 old_status TEXT, new_status TEXT NOT NULL, revision INTEGER NOT NULL, updated_at TEXT NOT NULL,
 FOREIGN KEY(tenant_id,issue_id) REFERENCES w18_issues(tenant_id,issue_id)
);
CREATE TRIGGER IF NOT EXISTS w18_audit_no_update BEFORE UPDATE ON w18_issue_audit
BEGIN SELECT RAISE(ABORT,'append-only issue audit'); END;
CREATE TRIGGER IF NOT EXISTS w18_audit_no_delete BEFORE DELETE ON w18_issue_audit
BEGIN SELECT RAISE(ABORT,'append-only issue audit'); END;
