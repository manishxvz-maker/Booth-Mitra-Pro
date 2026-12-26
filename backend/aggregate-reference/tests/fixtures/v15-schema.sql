-- Standalone reference data store; never point it at the Android database.
-- Additive creation only, no destructive migrations.
PRAGMA foreign_keys = ON;
CREATE TABLE IF NOT EXISTS pro_principals(
  principal_id TEXT PRIMARY KEY,
  role TEXT NOT NULL CHECK(role IN ('MASTER_ADMIN','CANDIDATE','ADMIN','OPERATOR')),
  nickname TEXT NOT NULL CHECK(length(nickname) BETWEEN 1 AND 64),
  enabled INTEGER NOT NULL DEFAULT 0 CHECK(enabled IN (0,1))
);
CREATE TABLE IF NOT EXISTS pro_centres(
  booth_id TEXT PRIMARY KEY CHECK(length(booth_id) BETWEEN 1 AND 128)
);
CREATE TABLE IF NOT EXISTS pro_grants(
  principal_id TEXT NOT NULL REFERENCES pro_principals(principal_id),
  booth_id TEXT NOT NULL REFERENCES pro_centres(booth_id),
  PRIMARY KEY(principal_id,booth_id)
);
CREATE TABLE IF NOT EXISTS pro_sessions(
  token_sha256 TEXT PRIMARY KEY CHECK(length(token_sha256)=64),
  principal_id TEXT NOT NULL REFERENCES pro_principals(principal_id),
  expires_at INTEGER NOT NULL,
  revoked INTEGER NOT NULL DEFAULT 0 CHECK(revoked IN (0,1))
);
CREATE TABLE IF NOT EXISTS pro_aggregate_events(
  seq INTEGER PRIMARY KEY AUTOINCREMENT,
  principal_id TEXT NOT NULL REFERENCES pro_principals(principal_id),
  event_id TEXT NOT NULL,
  booth_id TEXT NOT NULL REFERENCES pro_centres(booth_id),
  kind TEXT NOT NULL CHECK(kind IN ('facility_check','document_qa','public_turnout')),
  payload_json TEXT NOT NULL,
  request_sha256 TEXT NOT NULL CHECK(length(request_sha256)=64),
  received_at TEXT NOT NULL,
  UNIQUE(principal_id,event_id)
);
CREATE TABLE IF NOT EXISTS pro_audit_trail(
  audit_seq INTEGER PRIMARY KEY AUTOINCREMENT,
  event_seq INTEGER NOT NULL UNIQUE REFERENCES pro_aggregate_events(seq),
  principal_id TEXT NOT NULL REFERENCES pro_principals(principal_id),
  operator_nickname TEXT NOT NULL,
  role TEXT NOT NULL CHECK(role IN ('MASTER_ADMIN','ADMIN','OPERATOR')),
  booth_id TEXT NOT NULL REFERENCES pro_centres(booth_id),
  event_kind TEXT NOT NULL,
  updated_at TEXT NOT NULL
);
CREATE TRIGGER IF NOT EXISTS pro_event_no_update BEFORE UPDATE ON pro_aggregate_events
BEGIN SELECT RAISE(ABORT,'immutable event log'); END;
CREATE TRIGGER IF NOT EXISTS pro_event_no_delete BEFORE DELETE ON pro_aggregate_events
BEGIN SELECT RAISE(ABORT,'immutable event log'); END;
CREATE TRIGGER IF NOT EXISTS pro_audit_no_update BEFORE UPDATE ON pro_audit_trail
BEGIN SELECT RAISE(ABORT,'append-only audit'); END;
CREATE TRIGGER IF NOT EXISTS pro_audit_no_delete BEFORE DELETE ON pro_audit_trail
BEGIN SELECT RAISE(ABORT,'append-only audit'); END;
