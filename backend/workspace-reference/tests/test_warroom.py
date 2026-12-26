"""Synthetic localhost HTTP; no actual voter, employee records, or live input."""
import sqlite3, unittest, uuid, urllib.request
import test_workspace as f
import workspace_server as w

class WarRoomTest(unittest.TestCase):
    setUp=f.WorkspaceTest.setUp
    tearDown=f.WorkspaceTest.tearDown
    request=f.WorkspaceTest.request
    post=f.WorkspaceTest.post
    invite=f.WorkspaceTest.invite
    create=f.WorkspaceTest.create
    @property
    def candidate(self):return self.ca["session_token"]
    def teams(self):
        admins=[self.create(self.candidate,f.TA,"SECTOR_ADMIN",[b],f.ADMIN,"DEMO-ADMIN-"+str(n)) for n,b in enumerate((f.A,f.B,f.C),1)]
        main=self.create(admins[0]["session_token"],f.TA,"MAIN_OPERATOR",[f.A],f.ADMIN,"DEMO-MAIN-1")
        task=self.create(main["session_token"],f.TA,"TASK_OPERATOR",[f.A],["warroom.issue.report","warroom.contact.self"],"DEMO-SUB-1")
        return admins,main,task
    def snapshot(self,booth,total,counted,expected=0,status="IN_PROGRESS"):
        return self.post("/v17/master/turnout",self.master,{"tenant_id":f.TA,"booth_id":booth,"expected_revision":expected,"total":total,"counted":counted,"polling_status":status})
    def issue(self,token,booth=f.A,iid=None,typ="MACHINE_FAULT",equipment="PRINTER"):
        return self.post("/v17/warroom/issues/report",token,{"tenant_id":f.TA,"booth_id":booth,"issue_id":iid or str(uuid.uuid4()),"issue_type":typ,"equipment":equipment,"severity":"HIGH"})
    def get(self,kind,token,tenant=f.TA):return self.request("/v17/warroom/"+kind+"/"+tenant,token)
    def flag(self,token,principal,cap,enabled):
        return self.post("/v17/warroom/flags",token,{"tenant_id":f.TA,"principal_id":principal,"capability":cap,"enabled":enabled})
    def test_loopback_page_and_csp(self):
        for path,needle in [("/warroom",b"Scoped session"),("/warroom.js",b"/v17/warroom/"),("/warroom.css",b"@media")]:
            with urllib.request.urlopen(self.origin+path,timeout=5) as res:
                self.assertEqual(200,res.status);self.assertIn("connect-src 'self'",res.headers["Content-Security-Policy"]);self.assertIn(needle,res.read())
        self.assertEqual(401,self.get("status",None)[0])
    def test_three_admins_and_missing_turnout(self):
        admins,_,_=self.teams()
        self.assertEqual(200,self.snapshot(f.A,100,50)[0]);self.assertEqual(200,self.snapshot(f.B,200,150)[0])
        result=self.get("status",self.candidate)[1]
        self.assertEqual([f.A,f.B,f.C],[r["booth_id"] for r in result["booths"]]);self.assertEqual(66.67,result["summary"]["turnout_percent"])
        self.assertEqual(2,result["summary"]["known_booths"]);self.assertIsNone(result["booths"][2]["total"]);self.assertFalse(result["live"])
        for admin,booth in zip(admins,(f.A,f.B,f.C)):
            self.assertEqual([booth],[r["booth_id"] for r in self.get("status",admin["session_token"])[1]["booths"]])
        self.assertEqual(403,self.get("status",self.cb["session_token"])[0])
        self.assertEqual(403,self.get("status",self.candidate,f.TB)[0])
    def test_status_input_revision_and_stale(self):
        self.assertEqual(400,self.snapshot(f.A,2,3)[0]);self.assertEqual(400,self.snapshot(f.A,3,1,status="NOT_STARTED")[0])
        self.assertEqual(200,self.snapshot(f.A,100,50)[0]);self.assertEqual(409,self.snapshot(f.A,100,51)[0])
        with sqlite3.connect(self.db) as con:con.execute("UPDATE w18_turnout SET updated_at='2001-01-01T00:00:00+00:00'")
        self.assertTrue(self.get("status",self.candidate)[1]["booths"][0]["stale"])
    def test_team_contact_scope_and_revocation(self):
        admins,main,task=self.teams();token=task["session_token"]
        self.assertEqual(400,self.post("/v17/warroom/contact",token,{"tenant_id":f.TA,"demo_mobile":"1234567890","consent":True})[0])
        self.assertEqual(200,self.post("/v17/warroom/contact",token,{"tenant_id":f.TA,"demo_mobile":"0000000001","consent":True})[0])
        allteam=self.get("team",self.candidate)[1]["team"];self.assertEqual(5,len(allteam))
        sub=next(x for x in allteam if x["nickname"]=="DEMO-SUB-1");self.assertEqual("0000000001",sub["mobile_number"]);self.assertEqual("DEMO-ADMIN-1",sub["parent_admin"])
        admin1,admin2=admins[:2]
        self.assertEqual(2,len(self.get("team",admin1["session_token"])[1]["team"]));self.assertEqual([],self.get("team",admin2["session_token"])[1]["team"])
        self.assertEqual(403,self.get("team",token)[0])
        self.assertEqual(200,self.post("/v17/revoke",admin1["session_token"],{"tenant_id":f.TA,"principal_id":main["principal_id"]})[0])
        revoked=next(x for x in self.get("team",self.candidate)[1]["team"] if x["nickname"]=="DEMO-SUB-1")
        self.assertEqual("REVOKED_OR_DISABLED",revoked["status"]);self.assertIsNone(revoked["mobile_number"])
        self.assertEqual(403,self.get("status",token)[0])
    def test_issue_creation_scope_replay_and_audit(self):
        admins,_,task=self.teams();a,b=admins[:2];t=task["session_token"];iid=str(uuid.uuid4())
        self.assertEqual(403,self.issue(t,f.B)[0]);self.assertEqual(200,self.issue(t,iid=iid)[0]);self.assertEqual(200,self.issue(t,iid=iid)[0])
        self.assertEqual(409,self.issue(t,iid=iid,typ="DUPLICATE_DOCUMENT",equipment="NONE")[0])
        self.assertEqual(400,self.issue(t,typ="WRONG_VOTE",equipment="NONE")[0])
        rows=self.get("issues",self.candidate)[1]["issues"];self.assertEqual(1,len(rows));self.assertEqual("DEMO-ADMIN-1",rows[0]["parent_admin"]);self.assertEqual("DEMO-SUB-1",rows[0]["operator_nickname"])
        self.assertEqual(1,rows[0]["synced"]);self.assertEqual([],self.get("issues",b["session_token"])[1]["issues"])
        body={"tenant_id":f.TA,"issue_id":iid,"expected_revision":1,"expected_updated_at":rows[0]["updated_at"],"status":"ACKNOWLEDGED"}
        self.assertEqual(403,self.post("/v17/warroom/issues/change",b["session_token"],body)[0])
        self.assertEqual(200,self.post("/v17/warroom/issues/change",a["session_token"],body)[0]);self.assertEqual(409,self.post("/v17/warroom/issues/change",a["session_token"],body)[0])
        body.update(expected_revision=2,expected_updated_at=self.get("issues",self.candidate)[1]["issues"][0]["updated_at"],status="RESOLVED");self.assertEqual(200,self.post("/v17/warroom/issues/change",a["session_token"],body)[0])
        history=self.get("issues",self.candidate)[1]["issues"][0]["history"];self.assertEqual(["OPEN","ACKNOWLEDGED","RESOLVED"],[h["new_status"] for h in history])
        with sqlite3.connect(self.db) as con:
            self.assertEqual([(None,"OPEN"),("OPEN","ACKNOWLEDGED"),("ACKNOWLEDGED","RESOLVED")],con.execute("SELECT old_status,new_status FROM w18_issue_audit ORDER BY audit_id").fetchall())
            self.assertEqual([("legacy-queue-sentinel",)],con.execute("SELECT payload FROM sync_queue").fetchall())
            with self.assertRaises(sqlite3.IntegrityError):con.execute("DELETE FROM w18_issue_audit")
    def test_public_fault_generic_notice_and_aggregate_conflict(self):
        admins,_,task=self.teams();token=task["session_token"]
        self.assertEqual(200,self.issue(token,typ="MACHINE_FAULT",equipment="EVM_PUBLIC_FAULT_NOTICE")[0])
        self.assertEqual(200,self.issue(token,typ="AGGREGATE_CONFLICT",equipment="NONE")[0])
        self.assertEqual(200,self.issue(token,typ="DUPLICATE_DOCUMENT",equipment="NONE")[0])
        self.assertEqual(400,self.issue(token,typ="MACHINE_FAULT",equipment="NONE")[0])
        self.assertEqual(3,len(self.get("issues",admins[0]["session_token"])[1]["issues"]))
        body={"tenant_id":f.TA,"issue_id":str(uuid.uuid4()),"booth_id":f.A,"issue_type":"DUPLICATE_DOCUMENT","equipment":"NONE","severity":"HIGH","epic_no":"NOT-PERMITTED"}
        self.assertEqual(400,self.post("/v17/warroom/issues/report",token,body)[0])
    def test_manage_feature_toggles_and_no_escalation(self):
        admins,_,task=self.teams();a,b=admins[:2]
        self.assertEqual(403,self.flag(a["session_token"],b["principal_id"],"warroom.status.read",False)[0])
        self.assertEqual(200,self.flag(self.candidate,a["principal_id"],"warroom.status.read",False)[0])
        self.assertEqual(403,self.get("status",a["session_token"])[0]);self.assertEqual(200,self.get("status",b["session_token"])[0])
        self.assertEqual(200,self.flag(self.candidate,a["principal_id"],"warroom.status.read",True)[0])
        self.assertEqual(200,self.get("status",a["session_token"])[0])
        self.assertEqual(200,self.flag(self.candidate,a["principal_id"],"warroom.issue.report",False)[0]);self.assertEqual(403,self.issue(task["session_token"])[0])
    def test_contact_withdraw_while_flag_disabled(self):
        admins,main,task=self.teams();token=task["session_token"]
        self.assertEqual(200,self.post("/v17/warroom/contact",token,{"tenant_id":f.TA,"demo_mobile":"0000000010","consent":True})[0])
        self.assertEqual(200,self.flag(main["session_token"],task["principal_id"],"warroom.contact.self",False)[0])
        self.assertIsNone(next(x for x in self.get("team",self.candidate)[1]["team"] if x["nickname"]=="DEMO-SUB-1")["mobile_number"])
        self.assertEqual(200,self.post("/v17/warroom/contact",token,{"tenant_id":f.TA,"demo_mobile":"","consent":False})[0])
        self.assertEqual(200,self.flag(main["session_token"],task["principal_id"],"warroom.contact.self",True)[0])
        self.assertIsNone(next(x for x in self.get("team",self.candidate)[1]["team"] if x["nickname"]=="DEMO-SUB-1")["mobile_number"])

if __name__=="__main__":unittest.main()
