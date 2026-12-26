"""Create a NEW disposable fictional database; never operate on an existing DB."""
import argparse
import contextlib
from pathlib import Path
import os
import uuid
import workspace_server as w

def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument("--db",required=True,type=Path);args=parser.parse_args()
    # Exclusive create prevents seeding over an old database or existing fixture.
    fd=os.open(args.db,os.O_WRONLY|os.O_CREAT|os.O_EXCL,0o600);os.close(fd)
    master=w.provision_master(args.db)
    tenant="DEMO-TENANT-A"
    centres=[{"centre_id":f"DEMO-{s}-{n}","sector_id":f"DEMO-SECTOR-{s}","label":f"DEMO-PUBLIC-CENTRE-{s}-{n}"} for s in range(1,4) for n in range(1,3)]
    with contextlib.closing(w.connect(args.db)) as con,w.transaction(con):
        sup=w.auth(con,"Bearer "+master)
        w.publish_baseline(con,sup,{"expected_previous":0,"defaults":{"primary_color":"#153781","accent_color":"#F4D575","layout":"STANDARD","template":"PUBLIC_INFO"},"centres":centres})
        allids=[c["centre_id"] for c in centres]
        w.create_tenant(con,sup,{"tenant_id":tenant,"revision":1,"centre_ids":allids})
        def create(parent,role,scope,nick,capabilities,quota):
            invite=w.invite(con,parent,{"tenant_id":tenant,"role":role,"centre_ids":scope,"nickname":nick,"capabilities":sorted(capabilities),"ttl_seconds":900,"max_children":quota})
            result=w.redeem(con,{"invite_token":invite["invite_token"]})
            return w.auth(con,"Bearer "+result["session_token"]),result["session_token"]
        candidate,ctok=create(sup,"CANDIDATE",allids,"DEMO-CANDIDATE",w.CEILINGS["CANDIDATE"],10)
        tokens=[("Candidate",ctok)]
        for s in range(1,4):
            scope=[f"DEMO-{s}-{n}" for n in range(1,3)]
            admin,atok=create(candidate,"SECTOR_ADMIN",scope,f"DEMO-ADMIN-{s}",w.CEILINGS["SECTOR_ADMIN"],5)
            mainop,_=create(admin,"MAIN_OPERATOR",scope,f"DEMO-MAIN-{s}",w.CEILINGS["MAIN_OPERATOR"],3)
            task,_=create(mainop,"TASK_OPERATOR",scope,f"DEMO-SUB-{s}",w.WORK_CAPS,0)
            w.contact_self(con,mainop,{"tenant_id":tenant,"demo_mobile":f"000000000{s}","consent":True})
            w.report_issue(con,task,{"tenant_id":tenant,"issue_id":str(uuid.uuid4()),"booth_id":scope[0],"issue_type":"MACHINE_FAULT","equipment":"PRINTER","severity":"MEDIUM"})
            w.report_issue(con,task,{"tenant_id":tenant,"issue_id":str(uuid.uuid4()),"booth_id":scope[1],"issue_type":"DUPLICATE_DOCUMENT","equipment":"NONE","severity":"LOW"})
            for n,booth in enumerate(scope,1):
                w.publish_turnout(con,sup,{"tenant_id":tenant,"booth_id":booth,"expected_revision":0,"total":500,"counted":100*s+10*n,"polling_status":"IN_PROGRESS"})
            tokens.append((f"Admin {s}",atok))
    print("Disposable DEMO only. Tokens expire after one hour. Do not publish/share them.")
    print("Workspace:",tenant)
    for label,token in tokens:print(label+" temporary bearer:",token)
    print("Run: python workspace_server.py --db",str(args.db),"--port 8766")
    print("Open: http://127.0.0.1:8766/warroom")

if __name__=="__main__":main()
