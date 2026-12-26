-- Safe adaptation of supplied operational add-on. Additive overlays only.
-- w18 constraints and data are unchanged. No personal voter/real contact fields.
CREATE TABLE IF NOT EXISTS w19_issue_assignment(
 tenant_id TEXT NOT NULL, issue_id TEXT NOT NULL,
 assigned_by TEXT NOT NULL REFERENCES w17_principals(principal_id),
 assigned_at TEXT NOT NULL,
 PRIMARY KEY(tenant_id,issue_id),
 FOREIGN KEY(tenant_id,issue_id) REFERENCES w18_issues(tenant_id,issue_id)
);
CREATE TABLE IF NOT EXISTS w19_issue_critical(
 tenant_id TEXT NOT NULL, issue_id TEXT NOT NULL,
 PRIMARY KEY(tenant_id,issue_id),
 FOREIGN KEY(tenant_id,issue_id) REFERENCES w18_issues(tenant_id,issue_id)
);
CREATE TRIGGER IF NOT EXISTS w19_assignment_no_update BEFORE UPDATE ON w19_issue_assignment
BEGIN SELECT RAISE(ABORT,'immutable assignment'); END;
CREATE TRIGGER IF NOT EXISTS w19_assignment_no_delete BEFORE DELETE ON w19_issue_assignment
BEGIN SELECT RAISE(ABORT,'immutable assignment'); END;
CREATE TRIGGER IF NOT EXISTS w19_critical_no_update BEFORE UPDATE ON w19_issue_critical
BEGIN SELECT RAISE(ABORT,'immutable issue priority'); END;
CREATE TRIGGER IF NOT EXISTS w19_critical_no_delete BEFORE DELETE ON w19_issue_critical
BEGIN SELECT RAISE(ABORT,'immutable issue priority'); END;
CREATE TABLE IF NOT EXISTS w19_issue_conflicts(
 conflict_id INTEGER PRIMARY KEY AUTOINCREMENT,
 tenant_id TEXT NOT NULL, issue_id TEXT NOT NULL,
 actor_id TEXT NOT NULL REFERENCES w17_principals(principal_id),
 reason TEXT NOT NULL CHECK(reason IN ('STALE_EDIT','INVALID_TRANSITION','REPORT_REPLAY_MISMATCH')),
 expected_revision INTEGER, observed_revision INTEGER NOT NULL,
 expected_updated_at TEXT, observed_updated_at TEXT NOT NULL,
 logged_at TEXT NOT NULL,
 FOREIGN KEY(tenant_id,issue_id) REFERENCES w18_issues(tenant_id,issue_id)
);
CREATE TRIGGER IF NOT EXISTS w19_conflict_no_update BEFORE UPDATE ON w19_issue_conflicts
BEGIN SELECT RAISE(ABORT,'append-only conflict log'); END;
CREATE TRIGGER IF NOT EXISTS w19_conflict_no_delete BEFORE DELETE ON w19_issue_conflicts
BEGIN SELECT RAISE(ABORT,'append-only conflict log'); END;
-- Scope denials must not reveal or reference an inaccessible issue row.
CREATE TABLE IF NOT EXISTS w19_issue_scope_denials(
 denial_id INTEGER PRIMARY KEY AUTOINCREMENT,
 tenant_id TEXT NOT NULL REFERENCES w17_tenants(tenant_id),
 actor_id TEXT NOT NULL REFERENCES w17_principals(principal_id),
 request_sha TEXT NOT NULL, reason TEXT NOT NULL CHECK(reason='SCOPE_DENIED'),
 logged_at TEXT NOT NULL
);
CREATE TRIGGER IF NOT EXISTS w19_denial_no_update BEFORE UPDATE ON w19_issue_scope_denials
BEGIN SELECT RAISE(ABORT,'append-only scope denial'); END;
CREATE TRIGGER IF NOT EXISTS w19_denial_no_delete BEFORE DELETE ON w19_issue_scope_denials
BEGIN SELECT RAISE(ABORT,'append-only scope denial'); END;
