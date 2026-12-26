"""v16 dynamic policy tests over actual local HTTP, plus additive migration checks."""
import contextlib
import hashlib
import json
import sqlite3
import tempfile
import threading
import time
import unittest
import urllib.error
import urllib.request
from pathlib import Path
import server
from test_server import BOOTH_A, BOOTH_B, facility, public


class DynamicPolicyTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.db = Path(self.temp.name) / "configurable.sqlite"
        self.http = server.create_server(self.db, 0)
        self.url = f"http://127.0.0.1:{self.http.server_address[1]}"
        self.thread = threading.Thread(target=self.http.serve_forever, daemon=True)
        self.thread.start()
        with contextlib.closing(server.connect(self.db)) as con, server.transaction(con):
            con.executemany("INSERT INTO pro_centres VALUES(?)",[(BOOTH_A,),(BOOTH_B,)])
            # Legacy role cannot give new principals authority or constrain custom role names.
            con.execute("INSERT INTO pro_principals VALUES('new','CANDIDATE','Demo Reviewer',1)")
            con.execute("INSERT INTO pro_grants VALUES('new',?)",(BOOTH_A,))
        self.token = server.issue_session(self.db,"new")

    def tearDown(self):
        self.http.shutdown(); self.http.server_close(); self.thread.join()
        self.temp.cleanup()

    def call(self,path="/v1/capabilities",events=None):
        data = json.dumps({"events":events}).encode() if events is not None else None
        request = urllib.request.Request(self.url+path,data=data,headers={
            "Authorization":"Bearer "+self.token, "Content-Type":"application/json"})
        try:
            with urllib.request.urlopen(request,timeout=5) as response:
                return response.status,json.load(response)
        except urllib.error.HTTPError as error:
            return error.code,json.load(error)

    def assign_custom(self, capabilities=("facility.write",), enabled=True):
        server.configure_role(self.db,"FACILITY_REVIEWER",capabilities,enabled)
        server.assign_role(self.db,"new","FACILITY_REVIEWER")

    def submit(self,*events):
        return self.call("/v1/sync",events)

    def test_default_deny_missing_assignment_and_unknown_role(self):
        self.assertEqual((403,{"error":"role_denied"}),self.call())
        self.assertEqual((403,{"error":"role_denied"}),self.submit(facility()))
        with self.assertRaises(sqlite3.IntegrityError):
            server.assign_role(self.db,"new","UNCONFIGURED")
        server.initialize(self.db)  # restart must not copy the legacy role for a new principal
        self.assertEqual((403,{"error":"role_denied"}),self.call())
        self.assertEqual((403,{"error":"role_denied"}),self.submit(facility()))

    def test_custom_role_capability_and_exact_grant(self):
        self.assign_custom()
        self.assertEqual((200,{"role_key":"FACILITY_REVIEWER","capabilities":["facility.write"],
                              "booth_ids":[BOOTH_A]}),self.call())
        self.assertEqual(200,self.submit(facility())[0])
        self.assertEqual((403,{"error":"scope_denied"}),self.submit(facility(BOOTH_B)))
        self.assertEqual((403,{"error":"write_denied"}),self.submit(public()))
        self.assertEqual((403,{"error":"read_denied"}),self.call("/v1/public-aggregate"))
        with contextlib.closing(server.connect(self.db)) as con:
            audit=con.execute("SELECT role_key,capability_key,operator_nickname,booth_id FROM pro_audit_effective_v16").fetchone()
            self.assertEqual(("FACILITY_REVIEWER","facility.write","Demo Reviewer",BOOTH_A),tuple(audit))
            self.assertEqual(0,con.execute("SELECT COUNT(*) FROM pro_audit_trail").fetchone()[0])
            with self.assertRaises(sqlite3.IntegrityError):
                con.execute("UPDATE pro_audit_trail_v16 SET role_key='MASTER_ADMIN'")
            with self.assertRaises(sqlite3.IntegrityError):
                con.execute("DELETE FROM pro_audit_trail_v16")

    def test_current_role_capability_revocation_replay_and_restart(self):
        self.assign_custom()
        event=facility(); status,ack=self.submit(event)
        self.assertEqual(200,status)
        self.assertEqual((200,ack),self.submit(event))
        server.configure_role(self.db,"FACILITY_REVIEWER",(),True)
        self.assertEqual([],self.call()[1]["capabilities"])
        self.assertEqual((403,{"error":"write_denied"}),self.submit(event))
        self.assertEqual((403,{"error":"write_denied"}),self.submit(facility()))
        server.initialize(self.db)
        self.assertEqual([],self.call()[1]["capabilities"])
        self.assertEqual((403,{"error":"write_denied"}),self.submit(event))
        with contextlib.closing(server.connect(self.db)) as con:
            self.assertEqual(1,con.execute("SELECT COUNT(*) FROM pro_aggregate_events").fetchone()[0])
            self.assertEqual(1,con.execute("SELECT COUNT(*) FROM pro_audit_effective_v16").fetchone()[0])

    def test_global_feature_disabled_no_restore_on_initialize(self):
        self.assign_custom(("facility.write","document_qa.write"))
        server.set_feature(self.db,"facility.write",False)
        self.assertEqual(["document_qa.write"],self.call()[1]["capabilities"])
        self.assertEqual((403,{"error":"write_denied"}),self.submit(facility()))
        server.initialize(self.db)
        self.assertEqual(["document_qa.write"],self.call()[1]["capabilities"])
        server.set_feature(self.db,"facility.write",True)
        self.assertEqual(200,self.submit(facility())[0])

    def test_role_disabled_and_live_assignment_change(self):
        self.assign_custom(enabled=False)
        self.assertEqual((403,{"error":"role_denied"}),self.call())
        self.assertEqual((403,{"error":"role_denied"}),self.submit(facility()))
        server.configure_role(self.db,"FACILITY_REVIEWER",["facility.write"],True)
        self.assertEqual(200,self.submit(facility())[0])
        server.assign_role(self.db,"new","CANDIDATE")
        self.assertEqual(["public_turnout.read"],self.call()[1]["capabilities"])
        self.assertEqual((403,{"error":"write_denied"}),self.submit(facility()))
        self.assertEqual(200,self.call("/v1/public-aggregate")[0])
        server.set_feature(self.db,"public_turnout.read",False)
        self.assertEqual((403,{"error":"read_denied"}),self.call("/v1/public-aggregate"))
        server.initialize(self.db)
        self.assertEqual((403,{"error":"read_denied"}),self.call("/v1/public-aggregate"))

    def test_unknown_capability_config_rejects_private_operations(self):
        for cap in ("voter.read","voter_status.write","political_support.read","contact.export"):
            with self.subTest(cap=cap):
                with self.assertRaises(ValueError):
                    server.configure_role(self.db,"PRIVATE_ACCESS",[cap],True)
                with self.assertRaises(ValueError):
                    server.set_feature(self.db,cap,True)
        with self.assertRaises(ValueError):
            server.configure_role(self.db,"admin role",["facility.write"],True)
        self.assertEqual((403,{"error":"role_denied"}),self.call())

    def test_no_implicit_capability_for_master_name(self):
        server.assign_role(self.db,"new","MASTER_ADMIN")
        server.configure_role(self.db,"MASTER_ADMIN",[],True)
        self.assertEqual([],self.call()[1]["capabilities"])
        self.assertEqual((403,{"error":"write_denied"}),self.submit(facility()))
        self.assertEqual((403,{"error":"read_denied"}),self.call("/v1/public-aggregate"))
        server.initialize(self.db)
        self.assertEqual([],self.call()[1]["capabilities"])

    def test_old_legacy_audit_and_capability_view_additive(self):
        """Independent SQLite fixture from actual v1.5 schema, no app DB or real records."""
        with tempfile.TemporaryDirectory() as tmp:
            db=Path(tmp)/"legacy.sqlite"
            con=server.connect(db)
            try:
                con.executescript((Path(__file__).parent/"fixtures/v15-schema.sql").read_text())
                with server.transaction(con):
                    con.execute("CREATE TABLE sync_queue(id INTEGER PRIMARY KEY,payload TEXT)")
                    con.execute("INSERT INTO sync_queue VALUES(1,'untouched')")
                    con.execute("INSERT INTO pro_centres VALUES(?)",(BOOTH_A,))
                    con.execute("INSERT INTO pro_principals VALUES('legacy','OPERATOR','Old Demo',1)")
                    con.execute("INSERT INTO pro_grants VALUES('legacy',?)",(BOOTH_A,))
                    e=facility()
                    ts="2026-12-26T00:00:00+00:00"
                    sha=hashlib.sha256(server.canonical(e).encode("ascii")).hexdigest()
                    con.execute("INSERT INTO pro_aggregate_events VALUES(1,'legacy',?,?,?,?,?,?)",
                        (e["event_id"],BOOTH_A,e["kind"],server.canonical(e["payload"]),sha,ts))
                    con.execute("INSERT INTO pro_audit_trail VALUES(1,1,'legacy','Old Demo','OPERATOR',?,?,?)",
                        (BOOTH_A,e["kind"],ts))
                    old_rows=tuple(con.execute("SELECT * FROM pro_aggregate_events").fetchone())
                    old_audit=tuple(con.execute("SELECT * FROM pro_audit_trail").fetchone())
            finally:
                con.close()
            server.initialize(db)
            token=server.issue_session(db,"legacy")
            header="Bearer "+token
            self.assertEqual("OPERATOR",server.capabilities(db,header)["role_key"])
            self.assertEqual("acknowledged",server.sync(db,header,{"events":[e]})["receipts"][0]["status"])
            second=facility()
            server.sync(db,header,{"events":[second]})
            server.initialize(db)
            with contextlib.closing(server.connect(db)) as con:
                self.assertEqual(old_rows,tuple(con.execute("SELECT * FROM pro_aggregate_events WHERE seq=1").fetchone()))
                self.assertEqual(old_audit,tuple(con.execute("SELECT * FROM pro_audit_trail WHERE audit_seq=1").fetchone()))
                self.assertEqual("untouched",con.execute("SELECT payload FROM sync_queue WHERE id=1").fetchone()[0])
                self.assertEqual(2,con.execute("SELECT COUNT(*) FROM pro_audit_effective_v16").fetchone()[0])
                self.assertEqual(1,con.execute("SELECT COUNT(*) FROM pro_audit_trail_v16").fetchone()[0])
                self.assertEqual(2,con.execute("SELECT COUNT(*) FROM pro_aggregate_events").fetchone()[0])


if __name__ == "__main__":
    unittest.main(verbosity=2)
