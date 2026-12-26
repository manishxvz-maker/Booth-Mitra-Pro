"""Loopback HTTP synthetic integration; no user data, live login or external service."""
import contextlib
import copy
import json
import sqlite3
import tempfile
import threading
import unittest
from unittest.mock import patch
import urllib.error
import urllib.request
import uuid
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
import workspace_server as w

A,B,C="DEMO-CENTRE-A","DEMO-CENTRE-B","DEMO-CENTRE-C"
TA,TB,TC="DEMO-TENANT-A","DEMO-TENANT-B","DEMO-TENANT-C"
CENTRES=[{"centre_id":A,"sector_id":"DEMO-SECTOR-1","label":"DEMO-LABEL-A"},
         {"centre_id":B,"sector_id":"DEMO-SECTOR-1","label":"DEMO-LABEL-B"},
         {"centre_id":C,"sector_id":"DEMO-SECTOR-2","label":"DEMO-LABEL-C"}]
DEFAULTS={"primary_color":"#123456","accent_color":"#ABCDEF","layout":"STANDARD","template":"PUBLIC_INFO"}
FULL=sorted(w.CEILINGS["CANDIDATE"]); ADMIN=sorted(w.CEILINGS["SECTOR_ADMIN"])


def event(centre=A):
    return {"event_id":str(uuid.uuid4()),"centre_id":centre,"kind":"facility_issue",
            "payload":{"category":"RAMP","status":"OPEN"}}


class WorkspaceTest(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory();self.db=Path(self.temp.name)/"neutral.sqlite"
        with sqlite3.connect(self.db) as con:
            con.executescript("CREATE TABLE sync_queue(id INTEGER PRIMARY KEY,payload TEXT); INSERT INTO sync_queue VALUES(1,'legacy-queue-sentinel'); CREATE TABLE old_records(id INTEGER PRIMARY KEY); INSERT INTO old_records VALUES(42);")
        self.master=w.provision_master(self.db)
        self.http=w.create_server(self.db)
        self.origin=f"http://127.0.0.1:{self.http.server_address[1]}"
        self.worker=threading.Thread(target=self.http.serve_forever,daemon=True);self.worker.start()
        self.assertEqual(200,self.post("/v17/master/baselines",self.master,{"expected_previous":0,"defaults":DEFAULTS,"centres":CENTRES})[0])
        for t,scope in [(TA,[A,B,C]),(TB,[A,C]),(TC,[B])]:
            self.assertEqual((200,{"tenant_id":t,"revision":1,"record_count":0}),self.post("/v17/master/tenants",self.master,{"tenant_id":t,"revision":1,"centre_ids":scope}))
        self.ca=self.create(self.master,TA,"CANDIDATE",[A,B,C],FULL,"DEMO-MANAGER-A")
        self.cb=self.create(self.master,TB,"CANDIDATE",[A,C],FULL,"DEMO-MANAGER-B")

    def tearDown(self):
        self.http.shutdown();self.http.server_close();self.worker.join();self.temp.cleanup()

    def request(self,path,token=None,body=None):
        data=json.dumps(body).encode() if body is not None else None
        headers={"Content-Type":"application/json"} if data is not None else {}
        if token:headers["Authorization"]="Bearer "+token
        req=urllib.request.Request(self.origin+path,data=data,headers=headers)
        try:
            with urllib.request.urlopen(req,timeout=5) as res:return res.status,json.load(res)
        except urllib.error.HTTPError as err:return err.code,json.load(err)

    def post(self,path,token,body):return self.request(path,token,body)

    def invite(self,parent,tenant,role,scope,caps,nick="DEMO-OP",ttl=900,max_children=None):
        if max_children is None:max_children=10 if "delegate" in caps else 0
        return self.post("/v17/invites",parent,{"tenant_id":tenant,"role":role,"nickname":nick,
            "centre_ids":scope,"capabilities":caps,"ttl_seconds":ttl,"max_children":max_children})

    def create(self,parent,tenant,role,scope,caps,nick="DEMO-OP",max_children=None):
        status,inv=self.invite(parent,tenant,role,scope,caps,nick,max_children=max_children)
        self.assertEqual(200,status)
        status,result=self.post("/v17/redeem",None,{"invite_token":inv["invite_token"]})
        self.assertEqual(200,status)
        return result

    def chain(self):
        a=self.create(self.ca["session_token"],TA,"SECTOR_ADMIN",[A,B],ADMIN)
        m=self.create(a["session_token"],TA,"MAIN_OPERATOR",[A,B],ADMIN)
        t1=self.create(m["session_token"],TA,"TASK_OPERATOR",[A],["catalogue.read","issue.read","issue.write","public_info.print"])
        t2=self.create(m["session_token"],TA,"TASK_OPERATOR",[B],["catalogue.read","qa.read","qa.write"])
        return a,m,t1,t2

    def sync(self,token,tenant,*events):
        return self.post("/v17/sync",token,{"tenant_id":tenant,"events":list(events)})

    def test_read_bound_counts_only_visible_records(self):
        a,m,x,y=self.chain()
        token=x["session_token"]
        manager=self.ca["session_token"]
        self.assertEqual(200,self.sync(manager,TA,event(B),event(B))[0])
        self.assertEqual(200,self.sync(token,TA,event(A))[0])
        with patch.object(w,"MAX_READ_RECORDS",1):
            self.assertEqual(1,len(self.request("/v17/records/"+TA,token)[1]["records"]))
            self.assertEqual((413,{"error":"read_limit_exceeded"}),self.request("/v17/records/"+TA,manager))
            self.assertEqual(200,self.sync(token,TA,event(A))[0])
            self.assertEqual((413,{"error":"read_limit_exceeded"}),self.request("/v17/records/"+TA,token))

    def test_fresh_tenant_and_cross_tenant_access(self):
        a,b=self.ca["session_token"],self.cb["session_token"]
        self.assertEqual((200,{"tenant_id":TA,"records":[]}),self.request("/v17/records/"+TA,a))
        self.assertEqual((200,{"tenant_id":TB,"records":[]}),self.request("/v17/records/"+TB,b))
        self.assertEqual(403,self.request("/v17/workspace/"+TB,a)[0])
        self.assertEqual(403,self.request("/v17/workspace/"+TA,b)[0])
        self.assertEqual(403,self.request("/v17/records/"+TA,self.master)[0])
        self.assertEqual(403,self.request("/v17/workspace/"+TC,a)[0])
        self.assertEqual(401,self.request("/v17/workspace/"+TA)[0])

    def test_hierarchy_multiple_task_operators_and_exact_scope(self):
        a,m,t1,t2=self.chain()
        x=t1["session_token"];y=t2["session_token"]
        self.assertEqual([A],[r["centre_id"] for r in self.request("/v17/workspace/"+TA,x)[1]["catalogue"]])
        self.assertIn("public_info.print",self.request("/v17/workspace/"+TA,x)[1]["capabilities"])
        self.assertNotIn("public_info.share",self.request("/v17/workspace/"+TA,x)[1]["capabilities"])
        self.assertNotIn("public_info.print",self.request("/v17/workspace/"+TA,y)[1]["capabilities"])
        self.assertEqual(404,self.post("/v17/print",x,{"tenant_id":TA,"centre_id":A})[0])
        self.assertEqual([B],[r["centre_id"] for r in self.request("/v17/workspace/"+TA,y)[1]["catalogue"]])
        self.assertEqual(200,self.sync(x,TA,event(A))[0])
        self.assertEqual(403,self.sync(x,TA,event(B))[0])
        self.assertEqual(403,self.sync(y,TA,event(B))[0])
        qa={"event_id":str(uuid.uuid4()),"centre_id":B,"kind":"document_qa","payload":{"checked":10,"review_needed":2}}
        self.assertEqual(200,self.sync(y,TA,qa)[0])
        self.assertEqual(1,len(self.request("/v17/records/"+TA,x)[1]["records"]))
        self.assertEqual("document_qa",self.request("/v17/records/"+TA,y)[1]["records"][0]["kind"])
        self.assertEqual(403,self.invite(x,TA,"TASK_OPERATOR",[A],["catalogue.read"])[0])

    def test_delegation_escalation_and_cross_scope_denied(self):
        t=self.ca["session_token"]
        self.assertEqual(403,self.invite(t,TA,"MAIN_OPERATOR",[A],["catalogue.read"])[0])
        self.assertEqual(403,self.invite(t,TB,"SECTOR_ADMIN",[A],["catalogue.read"])[0])
        across=self.create(t,TA,"SECTOR_ADMIN",[A,C],["catalogue.read"])
        self.assertEqual([A,C],[r["centre_id"] for r in self.request("/v17/workspace/"+TA,across["session_token"])[1]["catalogue"]])
        a=self.create(t,TA,"SECTOR_ADMIN",[A],["catalogue.read","delegate","issue.write"])
        self.assertEqual(403,self.invite(a["session_token"],TA,"MAIN_OPERATOR",[B],["catalogue.read"])[0])
        self.assertEqual(403,self.invite(a["session_token"],TA,"MAIN_OPERATOR",[A],["qa.write"])[0])
        self.assertEqual(400,self.invite(t,TA,"SECTOR_ADMIN",[A],["design.write"])[0])

    def test_one_time_invite_concurrent_and_cancellation(self):
        tok=self.ca["session_token"]
        status,v=self.invite(tok,TA,"SECTOR_ADMIN",[A],["catalogue.read"])
        self.assertEqual(200,status)
        with ThreadPoolExecutor(max_workers=3) as pool:
            out=list(pool.map(lambda _:self.post("/v17/redeem",None,{"invite_token":v["invite_token"]}),range(3)))
        self.assertEqual([200,401,401],sorted(x[0] for x in out))
        status,v=self.invite(tok,TA,"SECTOR_ADMIN",[A],["catalogue.read"])
        self.assertEqual(200,status)
        self.assertEqual(200,self.post("/v17/invites/cancel",tok,{"tenant_id":TA,"invite_token":v["invite_token"]})[0])
        self.assertEqual(401,self.post("/v17/redeem",None,{"invite_token":v["invite_token"]})[0])
        status,v=self.invite(tok,TA,"SECTOR_ADMIN",[A],["catalogue.read"])
        self.assertEqual(200,status)
        with contextlib.closing(w.connect(self.db)) as con:
            con.execute("UPDATE w17_invites SET expires_at=0 WHERE token_hash=?",(w.sha(v["invite_token"]),))
        self.assertEqual(401,self.post("/v17/redeem",None,{"invite_token":v["invite_token"]})[0])

    def test_revocation_cascade_and_unredeemed_child(self):
        a,m,x,y=self.chain()
        status,pending=self.invite(m["session_token"],TA,"TASK_OPERATOR",[A],["catalogue.read"])
        self.assertEqual(200,status)
        self.assertEqual(403,self.post("/v17/revoke",self.cb["session_token"],{"tenant_id":TA,"principal_id":m["principal_id"]})[0])
        self.assertEqual(200,self.post("/v17/revoke",self.ca["session_token"],{"tenant_id":TA,"principal_id":a["principal_id"]})[0])
        for actor in (a,m,x,y):
            self.assertEqual(403,self.request("/v17/workspace/"+TA,actor["session_token"])[0])
        self.assertEqual(403,self.post("/v17/redeem",None,{"invite_token":pending["invite_token"]})[0])
        self.assertEqual(200,self.request("/v17/workspace/"+TB,self.cb["session_token"])[0])

    def test_master_revision_override_reset_isolation(self):
        a,b=self.ca["session_token"],self.cb["session_token"]
        val={"tenant_id":TA,"expected_baseline_revision":1,"expected_master_design_revision":0,"expected_design_revision":0,"operation":"set","values":{"layout":"COMPACT"}}
        self.assertEqual("COMPACT",self.post("/v17/design",a,val)[1]["effective_design"]["layout"])
        self.assertEqual("STANDARD",self.request("/v17/workspace/"+TB,b)[1]["effective_design"]["layout"])
        self.assertEqual(409,self.post("/v17/design",a,val)[0])
        self.assertEqual(403,self.post("/v17/design",b,val)[0])
        defaults=DEFAULTS|{"layout":"LARGE_TYPE","accent_color":"#AAAAAA"}
        self.assertEqual(200,self.post("/v17/master/baselines",self.master,{"expected_previous":1,"defaults":defaults,"centres":CENTRES})[0])
        self.assertEqual(200,self.post("/v17/master/advance",self.master,{"tenant_id":TA,"expected_revision":1,"new_revision":2})[0])
        current=self.request("/v17/workspace/"+TA,a)[1]
        self.assertEqual(("COMPACT","#AAAAAA"),(current["effective_design"]["layout"],current["effective_design"]["accent_color"]))
        self.assertEqual(1,self.request("/v17/workspace/"+TB,b)[1]["baseline_revision"])
        self.assertEqual("LARGE_TYPE",self.post("/v17/design",a,{"tenant_id":TA,"expected_baseline_revision":2,"expected_master_design_revision":0,"expected_design_revision":1,"operation":"reset","values":["layout"]})[1]["effective_design"]["layout"])
        self.assertEqual(400,self.post("/v17/design",a,{"tenant_id":TA,"expected_baseline_revision":2,"expected_master_design_revision":0,"expected_design_revision":2,"operation":"set","values":{"candidate_name":"DEMO"}})[0])

    def test_revision_centre_scope_not_silently_reassigned(self):
        altered=copy.deepcopy(CENTRES);altered[0]["sector_id"]="DEMO-SECTOR-9"
        self.assertEqual(200,self.post("/v17/master/baselines",self.master,{"expected_previous":1,"defaults":DEFAULTS,"centres":altered})[0])
        self.assertEqual((409,{"error":"assigned_scope_requires_review"}),self.post("/v17/master/advance",self.master,{"tenant_id":TA,"expected_revision":1,"new_revision":2}))
        self.assertEqual(1,self.request("/v17/workspace/"+TA,self.ca["session_token"])[1]["baseline_revision"])

    def test_queue_idempotency_atomic_scope_and_no_cross_tenant_replay(self):
        a,m,x,y=self.chain(); tok=x["session_token"]; other=self.cb["session_token"]
        e=event(); status,receipt=self.sync(tok,TA,e);self.assertEqual(200,status)
        self.assertEqual((200,receipt),self.sync(tok,TA,e))
        self.assertEqual(403,self.sync(other,TA,e)[0])
        self.assertEqual(403,self.sync(tok,TB,e)[0])
        changed=copy.deepcopy(e);changed["payload"]["status"]="RESOLVED"
        self.assertEqual(409,self.sync(tok,TA,changed)[0])
        self.assertEqual(403,self.sync(tok,TA,event(A),event(B))[0])
        self.assertEqual((200,{"tenant_id":TB,"records":[]}),self.request("/v17/records/"+TB,other))
        self.assertEqual(1,len(self.request("/v17/records/"+TA,tok)[1]["records"]))
        self.assertEqual(404,self.post("/v17/restore",other,{"tenant_id":TA,"events":[e]})[0])
        w.initialize(self.db)
        with contextlib.closing(w.connect(self.db)) as con:
            self.assertEqual("legacy-queue-sentinel",con.execute("SELECT payload FROM sync_queue").fetchone()[0])
            self.assertEqual(42,con.execute("SELECT id FROM old_records").fetchone()[0])
            self.assertEqual(1,con.execute("SELECT COUNT(*) FROM w17_events").fetchone()[0])
            self.assertEqual(1,con.execute("SELECT COUNT(*) FROM w17_audit WHERE action='event.facility_issue'").fetchone()[0])
            for stmt in ("DELETE FROM w17_events","UPDATE w17_audit SET action='changed'","DELETE FROM w17_baselines"):
                with self.assertRaises(sqlite3.IntegrityError):con.execute(stmt)

    def test_master_design_per_tenant_and_export_isolation(self):
        a,b=self.ca["session_token"],self.cb["session_token"]
        payload={"tenant_id":TA,"expected_baseline_revision":1,"expected_master_design_revision":0,"operation":"set","values":{"layout":"COMPACT"}}
        self.assertEqual(200,self.post("/v17/master/design",self.master,payload)[0])
        self.assertEqual(403,self.post("/v17/master/design",a,payload)[0])
        self.assertEqual("COMPACT",self.request("/v17/workspace/"+TA,a)[1]["effective_design"]["layout"])
        self.assertEqual("STANDARD",self.request("/v17/workspace/"+TB,b)[1]["effective_design"]["layout"])
        cand={"tenant_id":TA,"expected_baseline_revision":1,"expected_master_design_revision":1,"expected_design_revision":0,"operation":"set","values":{"layout":"LARGE_TYPE"}}
        self.assertEqual("LARGE_TYPE",self.post("/v17/design",a,cand)[1]["effective_design"]["layout"])
        self.assertEqual(200,self.post("/v17/master/design",self.master,payload|{"expected_master_design_revision":1,"values":{"layout":"STANDARD"}})[0])
        self.assertEqual("LARGE_TYPE",self.request("/v17/workspace/"+TA,a)[1]["effective_design"]["layout"])
        self.assertEqual(409,self.post("/v17/design",a,cand)[0])
        self.assertEqual("STANDARD",self.post("/v17/design",a,cand|{"expected_master_design_revision":2,"expected_design_revision":1,"operation":"reset","values":["layout"]})[1]["effective_design"]["layout"])
        self.assertEqual(200,self.sync(a,TA,event())[0])
        self.assertEqual(200,self.sync(b,TB,event())[0])
        self.assertEqual(403,self.request("/v17/master/export/"+TA,a)[0])
        status,snapshot=self.request("/v17/master/export/"+TA,self.master)
        self.assertEqual(200,status);self.assertEqual(TA,snapshot["tenant_id"])
        self.assertEqual(1,len(snapshot["records"]))
        self.assertEqual({"centre_id","kind","payload","received_at"},set(snapshot["records"][0]))
        self.assertEqual(0,len(self.request("/v17/master/export/"+TC,self.master)[1]["records"]))
        self.assertEqual(404,self.post("/v17/restore",self.master,snapshot)[0])

    def test_400_centre_catalogue_multiple_sector_assignment(self):
        centres=[{"centre_id":f"DEMO-BOOTH-{i:03d}","sector_id":f"DEMO-SECTOR-{i//100}","label":f"DEMO-LABEL-{i:03d}"} for i in range(400)]
        self.assertEqual(200,self.post("/v17/master/baselines",self.master,{"expected_previous":1,"defaults":DEFAULTS,"centres":centres})[0])
        tenant="DEMO-TENANT-LARGE";scope=[c["centre_id"] for c in centres]
        self.assertEqual(200,self.post("/v17/master/tenants",self.master,{"tenant_id":tenant,"revision":2,"centre_ids":scope})[0])
        candidate=self.create(self.master,tenant,"CANDIDATE",scope,FULL)
        self.assertEqual(400,len(self.request("/v17/workspace/"+tenant,candidate["session_token"])[1]["catalogue"]))
        admin_scope=scope[:200]
        admin=self.create(candidate["session_token"],tenant,"SECTOR_ADMIN",admin_scope,ADMIN)
        result=self.request("/v17/workspace/"+tenant,admin["session_token"])[1]["catalogue"]
        self.assertEqual(200,len(result)); self.assertEqual({"DEMO-SECTOR-0","DEMO-SECTOR-1"},{r["sector_id"] for r in result})
        second=self.create(candidate["session_token"],tenant,"SECTOR_ADMIN",scope[200:],ADMIN)
        result2=self.request("/v17/workspace/"+tenant,second["session_token"])[1]["catalogue"]
        self.assertEqual(200,len(result2));self.assertEqual({"DEMO-SECTOR-2","DEMO-SECTOR-3"},{r["sector_id"] for r in result2})
        self.assertEqual(403,self.invite(admin["session_token"],tenant,"MAIN_OPERATOR",[scope[399]],["catalogue.read"])[0])
        subordinate=self.create(admin["session_token"],tenant,"MAIN_OPERATOR",[scope[1],scope[100]],["catalogue.read","issue.write"])
        self.assertEqual(200,self.sync(subordinate["session_token"],tenant,event(scope[100]))[0])
        self.assertEqual(403,self.sync(subordinate["session_token"],tenant,event(scope[399]))[0])

    def test_granted_main_operator_invite_quota_and_pending_reservation(self):
        admin=self.create(self.ca["session_token"],TA,"SECTOR_ADMIN",[A],ADMIN,max_children=2)
        self.assertEqual(403,self.invite(admin["session_token"],TA,"MAIN_OPERATOR",[A],ADMIN,max_children=3)[0])
        main=self.create(admin["session_token"],TA,"MAIN_OPERATOR",[A],ADMIN,max_children=1)
        t=main["session_token"]; caps=["catalogue.read","issue.write"]
        self.assertEqual(1,self.request("/v17/workspace/"+TA,t)[1]["max_children"])
        status,i=self.invite(t,TA,"TASK_OPERATOR",[A],caps);self.assertEqual(200,status)
        self.assertEqual((403,{"error":"delegation_limit_reached"}),self.invite(t,TA,"TASK_OPERATOR",[A],caps))
        self.assertEqual(200,self.post("/v17/invites/cancel",t,{"tenant_id":TA,"invite_token":i["invite_token"]})[0])
        task=self.create(t,TA,"TASK_OPERATOR",[A],caps)
        self.assertEqual((403,{"error":"delegation_limit_reached"}),self.invite(t,TA,"TASK_OPERATOR",[A],caps))
        self.assertEqual(200,self.post("/v17/revoke",t,{"tenant_id":TA,"principal_id":task["principal_id"]})[0])
        self.assertEqual(200,self.invite(t,TA,"TASK_OPERATOR",[A],caps)[0])
        self.assertEqual(400,self.invite(t,TA,"TASK_OPERATOR",[A],caps,max_children=1)[0])

    def test_private_payload_and_fake_role_rejected(self):
        a=self.ca["session_token"];e=event();e["payload"]["voter_id"]="DEMO-ID"
        self.assertEqual(400,self.sync(a,TA,e)[0])
        e=event();e["role"]="MASTER"
        self.assertEqual(400,self.sync(a,TA,e)[0])
        e=event();e["kind"]="voter_turnout"
        self.assertEqual(400,self.sync(a,TA,e)[0])
        self.assertEqual(403,self.post("/v17/master/tenants",a,{"tenant_id":"DEMO-OTHER","revision":1,"centre_ids":[A]})[0])


if __name__=="__main__":unittest.main(verbosity=2)
