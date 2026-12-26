"""Black-box HTTP against loopback server + direct store assertions. Synthetic only."""
import contextlib
import copy
import json
import sqlite3
import tempfile
import threading
import time
import unittest
import urllib.error
import urllib.request
import uuid
from pathlib import Path

import server

BOOTH_A = "DEMO-ST/DEMO-ELECTION/DEMO-LS/DEMO-VS-A/DEMO-SEC/1"
BOOTH_B = "DEMO-ST/DEMO-ELECTION/DEMO-LS/DEMO-VS-B/DEMO-SEC/1"


def facility(booth=BOOTH_A):
    return {"event_id": str(uuid.uuid4()), "booth_id": booth, "kind": "facility_check",
            "payload": {"ramp": True, "drinking_water": False, "signage": True}}


def public(booth=BOOTH_A):
    return {"event_id": str(uuid.uuid4()), "booth_id": booth, "kind": "public_turnout",
            "payload": {"registered": 1000, "voted": 730, "source": "official_public_aggregate"}}


class ReferenceTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.temp = tempfile.TemporaryDirectory()
        cls.db = Path(cls.temp.name) / "synthetic-reference.sqlite"
        with sqlite3.connect(cls.db) as con:
            con.executescript("""CREATE TABLE sync_queue(id INTEGER PRIMARY KEY,payload TEXT NOT NULL);
                INSERT INTO sync_queue VALUES(1,'legacy-sentinel-not-read-or-rewritten');""")
        cls.http = server.create_server(cls.db, 0)
        cls.base = f"http://127.0.0.1:{cls.http.server_address[1]}"
        cls.thread = threading.Thread(target=cls.http.serve_forever, daemon=True)
        cls.thread.start()
        with contextlib.closing(server.connect(cls.db)) as con, server.transaction(con):
            con.executemany("INSERT INTO pro_centres(booth_id) VALUES(?)", [(BOOTH_A,), (BOOTH_B,)])
            for principal, role, nickname in [
                ("m","MASTER_ADMIN","Demo Master"),
                ("c","CANDIDATE","Demo Candidate"),
                ("a","ADMIN","Demo Admin"),
                ("o","OPERATOR","Demo Operator"),
                ("b","OPERATOR","Demo Other Operator")]:
                con.execute("INSERT INTO pro_principals VALUES(?,?,?,1)", (principal,role,nickname))
            con.executemany("INSERT INTO pro_grants VALUES(?,?)",
                [("m",BOOTH_A),("m",BOOTH_B),("c",BOOTH_A),("a",BOOTH_A),("o",BOOTH_A),("b",BOOTH_B)])
        for principal, role in [("m","MASTER_ADMIN"),("c","CANDIDATE"),("a","ADMIN"),
                                ("o","OPERATOR"),("b","OPERATOR")]:
            server.assign_role(cls.db,principal,role)
        cls.tokens = {p: server.issue_session(cls.db,p) for p in ["m","c","a","o","b"]}

    @classmethod
    def tearDownClass(cls):
        cls.http.shutdown(); cls.http.server_close(); cls.thread.join()
        cls.temp.cleanup()

    def call(self, path, token=None, body=None, raw=None, more_headers=None):
        headers = {}
        if token is not None:
            headers["Authorization"] = "Bearer " + token
        if body is not None or raw is not None:
            headers["Content-Type"] = "application/json"
        headers.update(more_headers or {})
        data = raw if raw is not None else json.dumps(body).encode() if body is not None else None
        request = urllib.request.Request(self.base+path, data=data, headers=headers)
        try:
            with urllib.request.urlopen(request, timeout=5) as res:
                return res.status, json.load(res)
        except urllib.error.HTTPError as err:
            return err.code, json.load(err)

    def submit(self, token, *events):
        return self.call("/v1/sync", token, {"events":list(events)})

    def counts(self):
        with contextlib.closing(server.connect(self.db)) as con:
            return tuple(con.execute("SELECT COUNT(*) FROM "+table).fetchone()[0]
                         for table in ("pro_aggregate_events","pro_audit_trail"))

    def test_authenticated_replay_and_audit(self):
        before = self.counts()
        event = facility()
        status, receipt = self.submit(self.tokens["o"], event)
        self.assertEqual(200,status)
        self.assertEqual(event["event_id"],receipt["receipts"][0]["event_id"])
        self.assertEqual("acknowledged",receipt["receipts"][0]["status"])
        self.assertEqual((200,receipt),self.submit(self.tokens["o"], event))
        self.assertEqual(tuple(x+1 for x in before),self.counts())
        with contextlib.closing(server.connect(self.db)) as con:
            audit = dict(con.execute("""SELECT a.* FROM pro_audit_trail a JOIN pro_aggregate_events e
                ON e.seq=a.event_seq WHERE e.event_id=?""",(event["event_id"],)).fetchone())
        self.assertEqual(("Demo Operator","OPERATOR",BOOTH_A),tuple(audit[k] for k in ("operator_nickname","role","booth_id")))

    def test_unauthorized_missing_or_fake(self):
        event = facility(); before = self.counts()
        self.assertEqual(401,self.submit(None,event)[0])
        self.assertEqual(401,self.submit("x"*43,event)[0])
        self.assertEqual(401,self.call("/v1/sync",body={"events":[event]},more_headers={"X-Booth-Secret":"fake"})[0])
        self.assertEqual(before,self.counts())

    def test_exact_scope_and_candidate_read_only(self):
        before = self.counts()
        self.assertEqual((403,{"error":"scope_denied"}), self.submit(self.tokens["o"],facility(BOOTH_B)))
        self.assertEqual((403,{"error":"write_denied"}), self.submit(self.tokens["c"],facility()))
        self.assertEqual(before,self.counts())
        self.assertEqual(200,self.submit(self.tokens["b"],facility(BOOTH_B))[0])

    def test_master_also_needs_explicit_scope(self):
        event=facility("DEMO-ST/DEMO-ELECTION/DEMO-LS/UNKNOWN/SEC/1")
        self.assertEqual(403,self.submit(self.tokens["m"],event)[0])

    def test_batch_rollback_on_denied(self):
        before = self.counts()
        self.assertEqual(403,self.submit(self.tokens["o"],facility(),facility(BOOTH_B))[0])
        self.assertEqual(before,self.counts())

    def test_payload_rejection(self):
        before=self.counts()
        for field,value in [("phone","0000000000"),("name","Synthetic"),("voter_id","DEMO"),("operator_nickname","fake"),("support","neutral"),("caste","other")]:
            e=facility(); e["payload"][field]=value
            self.assertEqual(400,self.submit(self.tokens["o"],e)[0])
        e=facility(); e["role"]="MASTER_ADMIN"
        self.assertEqual(400,self.submit(self.tokens["o"],e)[0])
        e=facility(); e["kind"]="unknown"
        self.assertEqual(400,self.submit(self.tokens["o"],e)[0])
        e=facility(); e["payload"]["ramp"]=1
        self.assertEqual(400,self.submit(self.tokens["o"],e)[0])
        e=public(); e["payload"]["voted"]=1001
        self.assertEqual(400,self.submit(self.tokens["m"],e)[0])
        self.assertEqual(before,self.counts())

    def test_event_conflict_and_duplicate_batch(self):
        e=facility(); self.assertEqual(200,self.submit(self.tokens["o"],e)[0])
        before=self.counts(); changed=copy.deepcopy(e); changed["payload"]["ramp"]=False
        self.assertEqual(409,self.submit(self.tokens["o"],changed)[0])
        self.assertEqual(400,self.submit(self.tokens["o"],e,e)[0])
        self.assertEqual(before,self.counts())

    def test_disabled_and_revoked_and_multiple_sessions(self):
        second=server.issue_session(self.db,"o")
        self.assertEqual(200,self.submit(second,facility())[0])
        with contextlib.closing(server.connect(self.db)) as con, server.transaction(con):
            con.execute("UPDATE pro_sessions SET revoked=1 WHERE token_sha256=?",
                        (server.hashlib.sha256(second.encode()).hexdigest(),))
        self.assertEqual(401,self.submit(second,facility())[0])
        with contextlib.closing(server.connect(self.db)) as con, server.transaction(con):
            con.execute("UPDATE pro_principals SET enabled=0 WHERE principal_id='o'")
        try:
            self.assertEqual(403,self.submit(self.tokens["o"],facility())[0])
        finally:
            with contextlib.closing(server.connect(self.db)) as con, server.transaction(con):
                con.execute("UPDATE pro_principals SET enabled=1 WHERE principal_id='o'")
        expired=server.issue_session(self.db,"o")
        with contextlib.closing(server.connect(self.db)) as con, server.transaction(con):
            con.execute("UPDATE pro_sessions SET expires_at=? WHERE token_sha256=?",
                        (int(time.time())-1,server.hashlib.sha256(expired.encode()).hexdigest()))
        self.assertEqual(401,self.submit(expired,facility())[0])

    def test_revoked_scope_denies_replay(self):
        e=facility(); self.assertEqual(200,self.submit(self.tokens["a"],e)[0])
        with contextlib.closing(server.connect(self.db)) as con, server.transaction(con):
            con.execute("DELETE FROM pro_grants WHERE principal_id='a' AND booth_id=?",(BOOTH_A,))
        try:
            self.assertEqual(403,self.submit(self.tokens["a"],e)[0])
        finally:
            with contextlib.closing(server.connect(self.db)) as con, server.transaction(con):
                con.execute("INSERT INTO pro_grants VALUES('a',?)",(BOOTH_A,))

    def test_public_aggregate_is_scoped_and_not_personal(self):
        self.assertEqual(403,self.submit(self.tokens["o"],public())[0])
        self.assertEqual(200,self.submit(self.tokens["a"],public())[0])
        self.assertEqual(200,self.submit(self.tokens["m"],public(BOOTH_B))[0])
        status,body=self.call("/v1/public-aggregate",self.tokens["c"])
        self.assertEqual(200,status)
        self.assertEqual([BOOTH_A],[v["booth_id"] for v in body["public_turnout"]])
        self.assertEqual({"booth_id","received_at","registered","voted","source"},set(body["public_turnout"][0]))
        self.assertEqual(730,body["public_turnout"][0]["voted"])
        self.assertEqual(401,self.call("/v1/public-aggregate")[0])
        self.assertEqual(2,len(self.call("/v1/public-aggregate",self.tokens["m"])[1]["public_turnout"]))

    def test_non_destructive_schema_and_immutable_logs(self):
        self.assertEqual(200,self.submit(self.tokens["o"],facility())[0])
        before=self.counts()
        server.initialize(self.db)  # safe to repeat
        with contextlib.closing(server.connect(self.db)) as con:
            self.assertEqual("legacy-sentinel-not-read-or-rewritten",con.execute("SELECT payload FROM sync_queue WHERE id=1").fetchone()[0])
            for stmt in ("DELETE FROM pro_audit_trail","UPDATE pro_audit_trail SET role='ADMIN'",
                         "DELETE FROM pro_aggregate_events","UPDATE pro_aggregate_events SET kind='document_qa'"):
                with self.assertRaises(sqlite3.IntegrityError):
                    con.execute(stmt)
        self.assertEqual(before,self.counts())

    def test_concurrent_replay_single_event_and_audit(self):
        from concurrent.futures import ThreadPoolExecutor
        event = facility()
        before = self.counts()
        with ThreadPoolExecutor(max_workers=4) as workers:
            outcomes = list(workers.map(lambda _: self.submit(self.tokens["o"],event),range(4)))
        self.assertTrue(all(o == outcomes[0] and o[0] == 200 for o in outcomes))
        self.assertEqual(tuple(x+1 for x in before),self.counts())

    def test_boundaries_and_malformed_json(self):
        before=self.counts()
        self.assertEqual(400,self.call("/v1/sync",self.tokens["o"],raw=b'{"events":[],"events":[]}')[0])
        self.assertEqual(400,self.call("/v1/sync",self.tokens["o"],raw=b'{"events":NaN}')[0])
        self.assertEqual(413,self.call("/v1/sync",self.tokens["o"],raw=b" "*32769)[0])
        self.assertEqual(400,self.submit(self.tokens["o"],*([facility() for _ in range(21)]))[0])
        self.assertEqual(before,self.counts())


if __name__ == "__main__":
    unittest.main(verbosity=2)
