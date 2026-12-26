"""Additive overlay migration and authenticated fixture assignment/critical flow."""
import contextlib,sqlite3,tempfile,unittest,uuid
from pathlib import Path
import workspace_server as w
import test_workspace as f
import test_warroom as wr

class AddonTest(unittest.TestCase):
    setUp=f.WorkspaceTest.setUp
    tearDown=f.WorkspaceTest.tearDown
    request=f.WorkspaceTest.request
    post=f.WorkspaceTest.post
    invite=f.WorkspaceTest.invite
    create=f.WorkspaceTest.create
    candidate=wr.WarRoomTest.candidate
    teams=wr.WarRoomTest.teams
    get=wr.WarRoomTest.get
    def test_assignment_critical_replay_and_audit(self):
        admins,_,operator=self.teams();a,b=admins[:2];iid=str(uuid.uuid4())
        report={"tenant_id":f.TA,"issue_id":iid,"booth_id":f.A,"issue_type":"MACHINE_FAULT","equipment":"PRINTER","severity":"CRITICAL"}
        self.assertEqual(200,self.post("/v17/warroom/issues/report",operator["session_token"],report)[0])
        self.assertEqual(200,self.post("/v17/warroom/issues/report",operator["session_token"],report)[0])
        self.assertEqual(409,self.post("/v17/warroom/issues/report",operator["session_token"],dict(report,severity="HIGH"))[0])
        self.assertEqual("CRITICAL",self.get("issues",self.candidate)[1]["issues"][0]["severity"])
        body={"tenant_id":f.TA,"issue_id":iid,"expected_revision":1,"expected_updated_at":self.get("issues",self.candidate)[1]["issues"][0]["updated_at"],"status":"ASSIGNED"}
        self.assertEqual(409,self.post("/v17/warroom/issues/change",a["session_token"],body)[0])
        body["status"]="ACKNOWLEDGED";self.assertEqual(200,self.post("/v17/warroom/issues/change",a["session_token"],body)[0])
        body.update(status="ASSIGNED",expected_revision=2,expected_updated_at=self.get("issues",self.candidate)[1]["issues"][0]["updated_at"])
        self.assertEqual(403,self.post("/v17/warroom/issues/change",b["session_token"],body)[0])
        self.assertEqual(200,self.post("/v17/warroom/issues/change",a["session_token"],body)[0])
        self.assertEqual(409,self.post("/v17/warroom/issues/change",a["session_token"],body)[0])
        self.assertEqual("ASSIGNED",self.get("issues",self.candidate)[1]["issues"][0]["status"])
        body.update(status="RESOLVED",expected_revision=3,expected_updated_at=self.get("issues",self.candidate)[1]["issues"][0]["updated_at"]);self.assertEqual(200,self.post("/v17/warroom/issues/change",a["session_token"],body)[0])
        row=self.get("issues",self.candidate)[1]["issues"][0]
        self.assertEqual(["OPEN","ACKNOWLEDGED","ASSIGNED","RESOLVED"],[h["new_status"] for h in row["history"]])
        self.assertEqual(4,row["revision"]);self.assertEqual("RESOLVED",row["status"])
        with sqlite3.connect(self.db) as con:
            self.assertEqual(1,con.execute("SELECT COUNT(*) FROM w19_issue_assignment").fetchone()[0])
            with self.assertRaises(sqlite3.IntegrityError):con.execute("DELETE FROM w19_issue_assignment")
    def test_assignment_audit_failure_rolls_back(self):
        admins,_,operator=self.teams();a=admins[0];iid=str(uuid.uuid4())
        self.assertEqual(200,self.post("/v17/warroom/issues/report",operator["session_token"],{"tenant_id":f.TA,"issue_id":iid,"booth_id":f.A,"issue_type":"DUPLICATE_DOCUMENT","equipment":"NONE","severity":"LOW"})[0])
        body={"tenant_id":f.TA,"issue_id":iid,"expected_revision":1,"expected_updated_at":self.get("issues",self.candidate)[1]["issues"][0]["updated_at"],"status":"ACKNOWLEDGED"}
        self.assertEqual(200,self.post("/v17/warroom/issues/change",a["session_token"],body)[0])
        with sqlite3.connect(self.db) as con:con.execute("CREATE TRIGGER injected_failure BEFORE INSERT ON w18_issue_audit WHEN NEW.new_status='ASSIGNED' BEGIN SELECT RAISE(ABORT,'test only'); END")
        body.update(status="ASSIGNED",expected_revision=2,expected_updated_at=self.get("issues",self.candidate)[1]["issues"][0]["updated_at"])
        self.assertEqual(503,self.post("/v17/warroom/issues/change",a["session_token"],body)[0])
        with sqlite3.connect(self.db) as con:
            self.assertEqual(0,con.execute("SELECT COUNT(*) FROM w19_issue_assignment").fetchone()[0])
            self.assertEqual(("ACKNOWLEDGED",2),con.execute("SELECT status,revision FROM w18_issues WHERE issue_id=?",(iid,)).fetchone())
    def test_wrong_scope_and_old_updated_at_logged_without_mutation(self):
        admins,_,operator=self.teams();a,b=admins[:2];iid=str(uuid.uuid4())
        self.assertEqual(200,self.post("/v17/warroom/issues/report",operator["session_token"],{"tenant_id":f.TA,"issue_id":iid,"booth_id":f.A,"issue_type":"MACHINE_FAULT","equipment":"PRINTER","severity":"HIGH"})[0])
        start=self.get("issues",self.candidate)[1]["issues"][0]
        body={"tenant_id":f.TA,"issue_id":iid,"expected_revision":1,"expected_updated_at":start["updated_at"],"status":"ACKNOWLEDGED"}
        self.assertEqual((403,{"error":"scope_denied"}),self.post("/v17/warroom/issues/change",b["session_token"],body))
        self.assertEqual((409,{"error":"issue_revision_conflict"}),self.post("/v17/warroom/issues/change",a["session_token"],dict(body,expected_updated_at="2000-01-01T00:00:00+00:00")))
        after=self.get("issues",self.candidate)[1]["issues"][0]
        self.assertEqual(("OPEN",1,start["updated_at"]),(after["status"],after["revision"],after["updated_at"]))
        self.assertEqual("STALE_EDIT",after["recent_conflicts"][0]["reason"])
        with sqlite3.connect(self.db) as con:
            self.assertEqual([("SCOPE_DENIED",)],con.execute("SELECT reason FROM w19_issue_scope_denials").fetchall())
            self.assertEqual([("STALE_EDIT",)],con.execute("SELECT reason FROM w19_issue_conflicts").fetchall())
            self.assertEqual(1,con.execute("SELECT COUNT(*) FROM w18_issue_audit").fetchone()[0])
        print("EVIDENCE: wrong booth scope HTTP 403 + 1 denial row; old updated_at HTTP 409 + 1 conflict row; OPEN rev 1 and prior timestamp unchanged.")
    def test_zero_missing_timestamp_and_counts_stale(self):
        self.assertEqual(200,self.post("/v17/master/turnout",self.master,{"tenant_id":f.TA,"booth_id":f.A,"expected_revision":0,"total":100,"counted":0,"polling_status":"NOT_STARTED"})[0])
        self.assertTrue(self.get("status",self.candidate)[1]["booths"][0]["stale"])
        with sqlite3.connect(self.db) as con:con.execute("UPDATE w18_turnout SET updated_at='0' WHERE tenant_id=? AND booth_id=?",(f.TA,f.A))
        rows=self.get("status",self.candidate)[1]["booths"]
        self.assertTrue(rows[0]["stale"]);self.assertTrue(rows[1]["stale"]);self.assertIsNone(rows[1]["updated_at"])
        print("EVIDENCE: zero count, zero timestamp and missing snapshot all stale/unknown; live=false.")
    def test_v174_schema_copy_preserved_repeat(self):
        with tempfile.TemporaryDirectory() as temp:
            db=Path(temp)/"synthetic-v174.sqlite"
            with contextlib.closing(w.connect(db)) as con:
                con.executescript(w.SCHEMA.read_text())
                con.executescript("""CREATE TABLE sync_queue(id INTEGER PRIMARY KEY,payload TEXT);
                  INSERT INTO sync_queue VALUES(1,'legacy opaque sentinel');
                  INSERT INTO w17_baselines VALUES(1,'{}','2020-01-01');
                  INSERT INTO w17_tenants(tenant_id,revision,scope_json) VALUES('DEMO-TENANT',1,'["DEMO-A"]');
                  INSERT INTO w17_principals VALUES('master',NULL,NULL,'MASTER','DEMO-MASTER','[]','[]',1);
                  INSERT INTO w17_principals VALUES('candidate','DEMO-TENANT','master','CANDIDATE','DEMO-CANDIDATE','["DEMO-A"]','[]',1);
                  INSERT INTO w18_issues VALUES('DEMO-TENANT','old-id','DEMO-A','candidate','DEMO-CANDIDATE','DEMO-NONE','MACHINE_FAULT','PRINTER','HIGH','ACKNOWLEDGED',2,'2020-01-01',1);
                  INSERT INTO w18_issue_audit(tenant_id,issue_id,actor_id,actor_nickname,old_status,new_status,revision,updated_at)
                   VALUES('DEMO-TENANT','old-id','candidate','DEMO-CANDIDATE','OPEN','ACKNOWLEDGED',2,'2020-01-01');""")
                before={t:[tuple(r) for r in con.execute("SELECT * FROM "+t)] for t in ("w17_tenants","w17_principals","w18_issues","w18_issue_audit","sync_queue")}
            import shutil,hashlib
            copied=Path(temp)/"copy.sqlite";shutil.copyfile(db,copied);original=hashlib.sha256(db.read_bytes()).hexdigest()
            w.initialize(copied);w.initialize(copied)
            with contextlib.closing(w.connect(copied)) as con:
                self.assertEqual(before,{t:[tuple(r) for r in con.execute("SELECT * FROM "+t)] for t in before})
                self.assertEqual("ok",con.execute("PRAGMA integrity_check").fetchone()[0]);self.assertEqual([],con.execute("PRAGMA foreign_key_check").fetchall())
                self.assertEqual(0,con.execute("SELECT COUNT(*) FROM w19_issue_assignment").fetchone()[0])
                self.assertEqual(0,con.execute("SELECT COUNT(*) FROM w19_issue_critical").fetchone()[0])
            self.assertEqual(original,hashlib.sha256(db.read_bytes()).hexdigest())

if __name__=="__main__":unittest.main()
