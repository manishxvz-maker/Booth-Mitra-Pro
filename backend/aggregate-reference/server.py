#!/usr/bin/env python3
"""Loopback-only, SQLite reference HTTP API for public-centre aggregate QA.

No external calls, no Android database reads, no real identities, no live auth or deployment.
Configuration/provisioning is explicitly separated from this example's public API.
"""
import argparse
import contextlib
import datetime as dt
import hashlib
import hmac
import json
import re
import secrets
import sqlite3
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from uuid import UUID

MAX_BODY = 32768
MAX_EVENTS = 20
MAX_COUNT = 100_000
TOKEN_RE = re.compile(r"[A-Za-z0-9_-]{43,128}", re.ASCII)
CENTRE_RE = re.compile(r"[A-Za-z0-9._/-]{1,128}", re.ASCII)
ROLE_KEY_RE = re.compile(r"[A-Z][A-Z0-9_]{0,39}", re.ASCII)
CAPABILITIES = frozenset({"facility.write", "document_qa.write", "public_turnout.write", "public_turnout.read"})
EVENT_CAPABILITY = {"facility_check": "facility.write", "document_qa": "document_qa.write",
                    "public_turnout": "public_turnout.write"}
# This explicit first-migration seed matches v1.5; it is not a fallback policy.
# Root usernames or role names are not special after the seed has been written.
BUILTIN_POLICIES = {
    "MASTER_ADMIN": CAPABILITIES,
    "ADMIN": CAPABILITIES,
    "OPERATOR": frozenset({"facility.write", "document_qa.write", "public_turnout.read"}),
    "CANDIDATE": frozenset({"public_turnout.read"}),
}
LEGACY_AUDIT_ROLES = {"MASTER_ADMIN", "ADMIN", "OPERATOR"}
CONFIG_VERSION = "v16_capabilities"
SCHEMA = Path(__file__).with_name("schema.sql")


class Fault(Exception):
    def __init__(self, status, error):
        self.status, self.error = status, error


def connect(db_path):
    conn = sqlite3.connect(str(db_path), timeout=3, isolation_level=None)
    conn.row_factory = sqlite3.Row
    conn.execute("PRAGMA foreign_keys=ON")
    return conn


def initialize(db_path):
    with contextlib.closing(connect(db_path)) as con:
        con.executescript(SCHEMA.read_text(encoding="utf-8"))
        # One-time additive migration of legacy role grants. Subsequent startup
        # never restores a revoked capability, role assignment or feature.
        with transaction(con):
            if con.execute("SELECT 1 FROM pro_config_versions WHERE version_key=?", (CONFIG_VERSION,)).fetchone():
                return
            for capability in sorted(CAPABILITIES):
                con.execute("INSERT OR IGNORE INTO pro_features_v16 VALUES(?,1)", (capability,))
            for role_key, caps in BUILTIN_POLICIES.items():
                con.execute("INSERT OR IGNORE INTO pro_role_registry_v16 VALUES(?,1)", (role_key,))
                for cap in sorted(caps):
                    con.execute("INSERT OR IGNORE INTO pro_role_capabilities_v16 VALUES(?,?)", (role_key,cap))
            con.execute("""INSERT OR IGNORE INTO pro_principal_roles_v16(principal_id,role_key)
                SELECT principal_id,role FROM pro_principals""")
            con.execute("INSERT INTO pro_config_versions VALUES(?,?)", (CONFIG_VERSION,utc_now()))


@contextlib.contextmanager
def transaction(con):
    con.execute("BEGIN IMMEDIATE")
    try:
        yield
        con.execute("COMMIT")
    except BaseException:
        con.execute("ROLLBACK")
        raise


def configure_role(db_path, role_key, capabilities=(), enabled=False):
    """Trusted offline transaction: replace a role's allow-list. No HTTP exposure.
    An empty or disabled role is denied; capability names are an explicit schema,
    not arbitrary user-supplied operations.
    """
    if not isinstance(role_key, str) or not ROLE_KEY_RE.fullmatch(role_key):
        raise ValueError("invalid role_key")
    if type(enabled) is not bool or isinstance(capabilities, (str, bytes)):
        raise ValueError("invalid role policy")
    caps = frozenset(capabilities)
    if not caps.issubset(CAPABILITIES):
        raise ValueError("unknown capability")
    with contextlib.closing(connect(db_path)) as con, transaction(con):
        con.execute("""INSERT INTO pro_role_registry_v16 VALUES(?,?)
            ON CONFLICT(role_key) DO UPDATE SET enabled=excluded.enabled""", (role_key,int(enabled)))
        # Current authorization configuration is mutable; events, audit, and
        # unrelated queues are not. Reconcile grants without rebuilding tables.
        for row in con.execute("SELECT capability_key FROM pro_role_capabilities_v16 WHERE role_key=?",
                               (role_key,)).fetchall():
            if row["capability_key"] not in caps:
                con.execute("DELETE FROM pro_role_capabilities_v16 WHERE role_key=? AND capability_key=?",
                            (role_key,row["capability_key"]))
        for cap in sorted(caps):
            con.execute("INSERT OR IGNORE INTO pro_role_capabilities_v16 VALUES(?,?)", (role_key,cap))


def set_feature(db_path, capability, enabled):
    """Trusted offline toggle. Unknown capabilities cannot be enabled."""
    if capability not in CAPABILITIES or type(enabled) is not bool:
        raise ValueError("invalid feature")
    with contextlib.closing(connect(db_path)) as con, transaction(con):
        con.execute("""INSERT INTO pro_features_v16 VALUES(?,?)
            ON CONFLICT(capability_key) DO UPDATE SET enabled=excluded.enabled""", (capability,int(enabled)))


def assign_role(db_path, principal_id, role_key):
    """Trusted offline assignment, not self-service and not a centre grant."""
    if not isinstance(role_key, str) or not ROLE_KEY_RE.fullmatch(role_key):
        raise ValueError("invalid role_key")
    with contextlib.closing(connect(db_path)) as con, transaction(con):
        con.execute("""INSERT INTO pro_principal_roles_v16 VALUES(?,?)
            ON CONFLICT(principal_id) DO UPDATE SET role_key=excluded.role_key""", (principal_id,role_key))


def authorize_capability(con, actor, capability):
    if capability not in CAPABILITIES:
        raise Fault(403, "capability_denied")
    enabled = con.execute("""SELECT 1 FROM pro_role_capabilities_v16 c
        JOIN pro_features_v16 f USING(capability_key)
        JOIN pro_role_registry_v16 r USING(role_key)
        WHERE c.role_key=? AND c.capability_key=? AND r.enabled=1 AND f.enabled=1""",
        (actor["role_key"],capability)).fetchone()
    if not enabled:
        raise Fault(403, "write_denied" if capability.endswith(".write") else "read_denied")


def issue_session(db_path, principal_id, ttl_seconds=3600):
    """Trusted offline setup only; not exposed through HTTP. Returns opaque bearer."""
    if type(ttl_seconds) is not int or not 1 <= ttl_seconds <= 86400:
        raise ValueError("ttl_seconds must be in 1..86400")
    token = secrets.token_urlsafe(32)
    digest = hashlib.sha256(token.encode("ascii")).hexdigest()
    with contextlib.closing(connect(db_path)) as con, transaction(con):
        principal = con.execute("SELECT enabled FROM pro_principals WHERE principal_id=?",
                                (principal_id,)).fetchone()
        if not principal or not principal["enabled"]:
            raise Fault(403, "account_disabled")
        con.execute("INSERT INTO pro_sessions(token_sha256,principal_id,expires_at) VALUES(?,?,?)",
                    (digest, principal_id, int(time.time()) + ttl_seconds))
    return token


def authenticate(con, header):
    if not isinstance(header, str) or not header.startswith("Bearer "):
        raise Fault(401, "session_required")
    token = header[7:]
    if not TOKEN_RE.fullmatch(token):
        raise Fault(401, "invalid_session")
    digest = hashlib.sha256(token.encode("ascii")).hexdigest()
    principal = con.execute(
        """SELECT p.principal_id,p.role AS legacy_role,p.nickname,p.enabled,s.revoked,s.expires_at,
                  s.token_sha256,ar.role_key,r.enabled AS role_enabled
           FROM pro_sessions s JOIN pro_principals p USING(principal_id)
           LEFT JOIN pro_principal_roles_v16 ar USING(principal_id)
           LEFT JOIN pro_role_registry_v16 r USING(role_key)
           WHERE s.token_sha256=?""", (digest,)).fetchone()
    if not principal or not hmac.compare_digest(principal["token_sha256"], digest):
        raise Fault(401, "invalid_session")
    if principal["revoked"] or principal["expires_at"] <= int(time.time()):
        raise Fault(401, "invalid_session")
    if not principal["enabled"]:
        raise Fault(403, "account_disabled")
    if not principal["role_key"] or not principal["role_enabled"]:
        raise Fault(403, "role_denied")
    return principal


def exact(obj, keys):
    if type(obj) is not dict or set(obj) != set(keys):
        raise Fault(400, "invalid_schema")


def count(value):
    if type(value) is not int or not 0 <= value <= MAX_COUNT:
        raise Fault(400, "invalid_count")


def normalize_event(raw):
    exact(raw, {"event_id", "booth_id", "kind", "payload"})
    event_id, booth, kind, payload = (raw[k] for k in ("event_id", "booth_id", "kind", "payload"))
    if type(event_id) is not str or len(event_id) != 36:
        raise Fault(400, "invalid_event_id")
    try:
        uid = UUID(event_id)
        if uid.version != 4 or str(uid) != event_id:
            raise ValueError
    except ValueError:
        raise Fault(400, "invalid_event_id")
    if type(booth) is not str or not CENTRE_RE.fullmatch(booth):
        raise Fault(400, "invalid_booth_id")
    if kind == "facility_check":
        exact(payload, {"ramp", "drinking_water", "signage"})
        if any(type(x) is not bool for x in payload.values()):
            raise Fault(400, "invalid_facility_check")
    elif kind == "document_qa":
        exact(payload, {"checked", "review_needed"})
        count(payload["checked"]); count(payload["review_needed"])
        if payload["review_needed"] > payload["checked"]:
            raise Fault(400, "invalid_count")
    elif kind == "public_turnout":
        # Aggregate snapshots from a published official tally ONLY, not per-person
        # tracking. Operators have no permission to submit turnout snapshots.
        exact(payload, {"registered", "voted", "source"})
        count(payload["registered"]); count(payload["voted"])
        if payload["voted"] > payload["registered"] or payload["source"] != "official_public_aggregate":
            raise Fault(400, "invalid_public_aggregate")
    else:
        raise Fault(400, "unknown_event_kind")
    return raw


def canonical(obj):
    return json.dumps(obj, sort_keys=True, separators=(",", ":"), ensure_ascii=True, allow_nan=False)


def utc_now():
    return dt.datetime.now(dt.timezone.utc).isoformat(timespec="milliseconds")


def sync(db_path, header, body):
    exact(body, {"events"})
    events = body["events"]
    if type(events) is not list or not 1 <= len(events) <= MAX_EVENTS:
        raise Fault(400, "invalid_batch_size")
    normalized = [normalize_event(e) for e in events]
    if len({e["event_id"] for e in normalized}) != len(normalized):
        raise Fault(400, "duplicate_batch_event_id")
    with contextlib.closing(connect(db_path)) as con, transaction(con):
        actor = authenticate(con, header)
        receipts = []
        for event in normalized:
            booth, kind, event_id = (event[k] for k in ("booth_id", "kind", "event_id"))
            if not con.execute("SELECT 1 FROM pro_grants WHERE principal_id=? AND booth_id=?",
                               (actor["principal_id"], booth)).fetchone():
                raise Fault(403, "scope_denied")
            capability = EVENT_CAPABILITY[kind]
            authorize_capability(con, actor, capability)
            sha = hashlib.sha256(canonical(event).encode("ascii")).hexdigest()
            previous = con.execute(
                "SELECT seq,request_sha256,received_at FROM pro_aggregate_events WHERE principal_id=? AND event_id=?",
                (actor["principal_id"], event_id)).fetchone()
            if previous:
                if not hmac.compare_digest(previous["request_sha256"], sha):
                    raise Fault(409, "event_id_conflict")
                receipts.append({"event_id": event_id, "status": "acknowledged", "received_at": previous["received_at"]})
                continue
            timestamp = utc_now()
            cursor = con.execute("""INSERT INTO pro_aggregate_events
                (principal_id,event_id,booth_id,kind,payload_json,request_sha256,received_at)
                VALUES(?,?,?,?,?,?,?)""",
                (actor["principal_id"], event_id, booth, kind, canonical(event["payload"]), sha, timestamp))
            con.execute("""INSERT INTO pro_audit_trail_v16
                (event_seq,principal_id,operator_nickname,role_key,booth_id,capability_key,event_kind,updated_at)
                VALUES(?,?,?,?,?,?,?,?)""",
                (cursor.lastrowid, actor["principal_id"], actor["nickname"], actor["role_key"], booth, capability, kind, timestamp))
            # Legacy audit's CHECK only represents these three role names. Preserve
            # source compatibility without falsely relabelling configurable roles.
            if actor["role_key"] in LEGACY_AUDIT_ROLES:
                con.execute("""INSERT INTO pro_audit_trail
                    (event_seq,principal_id,operator_nickname,role,booth_id,event_kind,updated_at)
                    VALUES(?,?,?,?,?,?,?)""",
                    (cursor.lastrowid, actor["principal_id"], actor["nickname"], actor["role_key"], booth, kind, timestamp))
            receipts.append({"event_id": event_id, "status": "acknowledged", "received_at": timestamp})
        return {"receipts": receipts}


def capabilities(db_path, header):
    """Current server-computed policy snapshot; clients use it for display only."""
    with contextlib.closing(connect(db_path)) as con, transaction(con):
        actor = authenticate(con, header)
        allowed = con.execute("""SELECT c.capability_key FROM pro_role_capabilities_v16 c
            JOIN pro_features_v16 f USING(capability_key)
            JOIN pro_role_registry_v16 r USING(role_key)
            WHERE c.role_key=? AND r.enabled=1 AND f.enabled=1 ORDER BY c.capability_key""",
            (actor["role_key"],)).fetchall()
        grants = con.execute("""SELECT booth_id FROM pro_grants WHERE principal_id=? ORDER BY booth_id""",
                             (actor["principal_id"],)).fetchall()
        return {"role_key":actor["role_key"],"capabilities":[r["capability_key"] for r in allowed],
                "booth_ids":[r["booth_id"] for r in grants]}


def aggregates(db_path, header):
    with contextlib.closing(connect(db_path)) as con, transaction(con):
        actor = authenticate(con, header)
        authorize_capability(con, actor, "public_turnout.read")
        rows = con.execute("""SELECT e.booth_id,e.payload_json,e.received_at FROM pro_aggregate_events e
            JOIN pro_grants g ON g.booth_id=e.booth_id AND g.principal_id=?
            WHERE e.kind='public_turnout' AND NOT EXISTS
            (SELECT 1 FROM pro_aggregate_events e2 WHERE e2.booth_id=e.booth_id AND
              e2.kind='public_turnout' AND e2.seq > e.seq)
            ORDER BY e.booth_id""", (actor["principal_id"],)).fetchall()
        return {"public_turnout": [
            dict(booth_id=r["booth_id"], received_at=r["received_at"], **json.loads(r["payload_json"]))
            for r in rows]}


def unique_pairs(pairs):
    out = {}
    for k, v in pairs:
        if k in out:
            raise ValueError("duplicate key")
        out[k] = v
    return out


def no_constant(_):
    raise ValueError("non-JSON constant")


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.0"

    def log_message(self, fmt, *args):
        # Don't log incoming request bodies, tokens, user-agent, or query strings.
        pass

    def respond(self, status, obj):
        data = canonical(obj).encode("ascii")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Cache-Control", "no-store")
        self.send_header("X-Content-Type-Options", "nosniff")
        self.send_header("Content-Length", str(len(data)))
        if status == 401:
            self.send_header("WWW-Authenticate", "Bearer")
        self.end_headers()
        self.wfile.write(data)

    def body(self):
        if self.headers.get_all("Transfer-Encoding"):
            raise Fault(400, "unsupported_transfer_encoding")
        if self.headers.get("Content-Type", "").split(";")[0].strip().lower() != "application/json":
            raise Fault(415, "json_required")
        lengths = self.headers.get_all("Content-Length")
        if not lengths or len(lengths) != 1 or not re.fullmatch(r"[0-9]{1,6}", lengths[0]):
            raise Fault(400, "invalid_body_length")
        length = int(lengths[0])
        if not 1 <= length <= MAX_BODY:
            raise Fault(413, "body_too_large")
        try:
            raw = self.rfile.read(length)
            if len(raw) != length:
                raise ValueError
            return json.loads(raw.decode("utf-8"), object_pairs_hook=unique_pairs, parse_constant=no_constant)
        except (ValueError, UnicodeError, RecursionError):
            raise Fault(400, "invalid_json")

    def authorization(self):
        headers = self.headers.get_all("Authorization")
        if len(headers or ()) != 1:
            raise Fault(401, "session_required")
        return headers[0]

    def do_POST(self):
        try:
            if self.path != "/v1/sync":
                raise Fault(404, "not_found")
            self.connection.settimeout(5)
            self.respond(200, sync(self.server.db_path, self.authorization(), self.body()))
        except Fault as fault:
            self.respond(fault.status, {"error": fault.error})
        except (sqlite3.Error, TimeoutError):
            self.respond(503, {"error": "retry_later"})

    def do_GET(self):
        try:
            if self.path == "/healthz":
                self.respond(200, {"status": "local-reference-only"})
            elif self.path == "/v1/public-aggregate":
                self.respond(200, aggregates(self.server.db_path, self.authorization()))
            elif self.path == "/v1/capabilities":
                self.respond(200, capabilities(self.server.db_path, self.authorization()))
            else:
                raise Fault(404, "not_found")
        except Fault as fault:
            self.respond(fault.status, {"error": fault.error})
        except sqlite3.Error:
            self.respond(503, {"error": "retry_later"})


def create_server(db_path, port=0):
    # The built-in server does NOT serve production TLS; restrict to loopback.
    initialize(db_path)
    server = ThreadingHTTPServer(("127.0.0.1", port), Handler)
    server.db_path = db_path
    return server


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--db", required=True, help="Separate server SQLite file (not Android DB)")
    parser.add_argument("--port", type=int, default=8765)
    args = parser.parse_args()
    with create_server(args.db, args.port) as server:
        print(f"Reference server listening on loopback port {server.server_address[1]}; no exposed provisioning endpoint.")
        server.serve_forever()


if __name__ == "__main__":
    main()
