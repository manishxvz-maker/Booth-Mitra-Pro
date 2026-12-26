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

-- v1.6 runtime authorization (additive). The legacy role CHECK and audit table
-- remain intact; they are not authority for new configurable roles.
CREATE TABLE IF NOT EXISTS pro_config_versions(
  version_key TEXT PRIMARY KEY,
  initialized_at TEXT NOT NULL
);
CREATE TABLE IF NOT EXISTS pro_role_registry_v16(
  role_key TEXT PRIMARY KEY CHECK(length(role_key) BETWEEN 1 AND 40
    AND role_key GLOB '[A-Z]*' AND role_key NOT GLOB '*[^A-Z0-9_]*'),
  enabled INTEGER NOT NULL DEFAULT 0 CHECK(enabled IN (0,1))
);
CREATE TABLE IF NOT EXISTS pro_features_v16(
  capability_key TEXT PRIMARY KEY CHECK(capability_key IN (
    'facility.write','document_qa.write','public_turnout.write','public_turnout.read')),
  enabled INTEGER NOT NULL DEFAULT 0 CHECK(enabled IN (0,1))
);
CREATE TABLE IF NOT EXISTS pro_role_capabilities_v16(
  role_key TEXT NOT NULL REFERENCES pro_role_registry_v16(role_key),
  capability_key TEXT NOT NULL REFERENCES pro_features_v16(capability_key),
  PRIMARY KEY(role_key,capability_key)
);
CREATE TABLE IF NOT EXISTS pro_principal_roles_v16(
  principal_id TEXT PRIMARY KEY REFERENCES pro_principals(principal_id),
  role_key TEXT NOT NULL REFERENCES pro_role_registry_v16(role_key)
);
CREATE TABLE IF NOT EXISTS pro_audit_trail_v16(
  audit_seq INTEGER PRIMARY KEY AUTOINCREMENT,
  event_seq INTEGER NOT NULL UNIQUE REFERENCES pro_aggregate_events(seq),
  principal_id TEXT NOT NULL REFERENCES pro_principals(principal_id),
  operator_nickname TEXT NOT NULL,
  role_key TEXT NOT NULL CHECK(length(role_key) BETWEEN 1 AND 40
    AND role_key GLOB '[A-Z]*' AND role_key NOT GLOB '*[^A-Z0-9_]*'),
  booth_id TEXT NOT NULL REFERENCES pro_centres(booth_id),
  capability_key TEXT NOT NULL CHECK(capability_key IN (
    'facility.write','document_qa.write','public_turnout.write')),
  event_kind TEXT NOT NULL,
  updated_at TEXT NOT NULL
);
CREATE TRIGGER IF NOT EXISTS pro_audit_v16_no_update BEFORE UPDATE ON pro_audit_trail_v16
BEGIN SELECT RAISE(ABORT,'append-only audit'); END;
CREATE TRIGGER IF NOT EXISTS pro_audit_v16_no_delete BEFORE DELETE ON pro_audit_trail_v16
BEGIN SELECT RAISE(ABORT,'append-only audit'); END;
-- One effective audit row per event, including unmodified legacy history.
CREATE VIEW IF NOT EXISTS pro_audit_effective_v16 AS
 SELECT event_seq,principal_id,operator_nickname,role_key,booth_id,capability_key,event_kind,updated_at
 FROM pro_audit_trail_v16
 UNION ALL
 SELECT old.event_seq,old.principal_id,old.operator_nickname,old.role,old.booth_id,
   CASE old.event_kind WHEN 'facility_check' THEN 'facility.write'
     WHEN 'document_qa' THEN 'document_qa.write'
     WHEN 'public_turnout' THEN 'public_turnout.write' ELSE NULL END,
   old.event_kind,old.updated_at
 FROM pro_audit_trail old
 WHERE NOT EXISTS (SELECT 1 FROM pro_audit_trail_v16 new WHERE new.event_seq=old.event_seq);
