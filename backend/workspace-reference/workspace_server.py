#!/usr/bin/env python3
"""Synthetic public-centre workspace reference; loopback only, not production auth."""
import contextlib
import datetime as dt
import hashlib
import json
import re
import secrets
import sqlite3
import time
import uuid
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

SCHEMA=Path(__file__).with_name("schema.sql")
WEB=Path(__file__).resolve().parents[2]/"web"
ADDON_SCHEMA=Path(__file__).resolve().parents[1]/"sql"/"warroom_addon_schema.sql"
DEMO_RE=re.compile(r"DEMO-[A-Z0-9][A-Z0-9-]{0,47}",re.ASCII)
TOKEN_RE=re.compile(r"[A-Za-z0-9_-]{43,128}",re.ASCII)
MAX_BODY=262144
MAX_CENTRES=500
MAX_EXPORT_RECORDS=1000
MAX_READ_RECORDS=1000
MAX_EVENTS=20
ROLES=("MASTER","CANDIDATE","SECTOR_ADMIN","MAIN_OPERATOR","TASK_OPERATOR")
NEXT=dict(zip(ROLES,ROLES[1:]))
WAR_REPORT=frozenset({"warroom.issue.report","warroom.contact.self"})
WAR_MANAGE=frozenset({"warroom.status.read","warroom.team.read","warroom.issue.read","warroom.issue.manage"})
WAR_FLAGS=WAR_REPORT | WAR_MANAGE
WORK_CAPS=frozenset({"catalogue.read","issue.read","issue.write","qa.read","qa.write","public_info.print","public_info.share"}) | WAR_REPORT
CEILINGS={"CANDIDATE":WORK_CAPS|WAR_MANAGE|{"delegate","design.write"},
          "SECTOR_ADMIN":WORK_CAPS|WAR_MANAGE|{"delegate"},"MAIN_OPERATOR":WORK_CAPS|WAR_MANAGE|{"delegate"},
          "TASK_OPERATOR":WORK_CAPS}
DESIGN_FIELDS={"primary_color","accent_color","layout","template"}
DEFAULT_ENUMS={"layout":{"STANDARD","COMPACT","LARGE_TYPE"},"template":{"PUBLIC_INFO","FACILITY_QA"}}


class CommittedConflict:
    """A scoped rejected edit whose audit must commit before HTTP 409."""
    def __init__(self,error,status=409):self.error=error;self.status=status


class Fault(Exception):
    def __init__(self,status,error):
        self.status=status; self.error=error


def canonical(obj):
    return json.dumps(obj,sort_keys=True,separators=(",",":"),ensure_ascii=True,allow_nan=False)


def sha(token):
    return hashlib.sha256(token.encode("ascii")).hexdigest()


def now():
    return dt.datetime.now(dt.timezone.utc).isoformat(timespec="milliseconds")


def connect(path):
    con=sqlite3.connect(str(path),timeout=3,isolation_level=None)
    con.row_factory=sqlite3.Row; con.execute("PRAGMA foreign_keys=ON"); return con


@contextlib.contextmanager
def transaction(con):
    con.execute("BEGIN IMMEDIATE")
    try:
        yield
        con.execute("COMMIT")
    except BaseException:
        con.execute("ROLLBACK")
        raise


def initialize(path):
    with contextlib.closing(connect(path)) as con:
        con.executescript("BEGIN IMMEDIATE;\n"+SCHEMA.read_text(encoding="utf-8")+"\n"+ADDON_SCHEMA.read_text(encoding="utf-8")+"\nCOMMIT;")


def exact(obj,keys):
    if type(obj) is not dict or set(obj)!=set(keys):
        raise Fault(400,"invalid_schema")


def demo(value):
    if type(value) is not str or not DEMO_RE.fullmatch(value):
        raise Fault(400,"synthetic_demo_identifier_required")
    return value


def ids(values,minimum=1,maximum=MAX_CENTRES):
    if type(values) is not list or not minimum<=len(values)<=maximum:
        raise Fault(400,"invalid_scope")
    out=[demo(v) for v in values]
    if len(set(out))!=len(out):raise Fault(400,"duplicate_scope")
    return set(out)


def caps(values,role):
    if type(role) is not str or role not in CEILINGS or type(values) is not list or not 1<=len(values)<=len(CEILINGS[role]):
        raise Fault(400,"invalid_capabilities")
    if any(type(v) is not str for v in values) or len(set(values))!=len(values) or not set(values)<=CEILINGS[role]:
        raise Fault(400,"invalid_capabilities")
    return set(values)


def design(values,full=False):
    if type(values) is not dict or (set(values)!=DESIGN_FIELDS if full else not set(values)<=DESIGN_FIELDS):
        raise Fault(400,"invalid_design")
    for key,value in values.items():
        if type(value) is not str:
            raise Fault(400,"invalid_design")
        if key.endswith("_color"):
            if not re.fullmatch(r"#[0-9A-F]{6}",value):raise Fault(400,"invalid_design")
        elif value not in DEFAULT_ENUMS[key]:
            raise Fault(400,"invalid_design")
    return values


def positive_int(value,allow_zero=False):
    if type(value) is not int or not (0 if allow_zero else 1)<=value<=1_000_000:
        raise Fault(400,"invalid_revision")
    return value


def tenant_row(con,tenant):
    demo(tenant)
    r=con.execute("SELECT * FROM w17_tenants WHERE tenant_id=?",(tenant,)).fetchone()
    if not r:raise Fault(403,"tenant_denied")
    return r


def principal(con,pid):
    p=con.execute("SELECT * FROM w17_principals WHERE principal_id=?",(pid,)).fetchone()
    if not p or not p["enabled"]:raise Fault(403,"principal_disabled")
    return p


def effective(con,pid):
    """Intersect current scope/caps along entire ancestor path; no cached authority."""
    p=principal(con,pid)
    if p["role"]=="MASTER":
        return dict(p,scope=set(),caps=set())
    tenant=tenant_row(con,p["tenant_id"])
    scope=set(json.loads(tenant["scope_json"])); allow=None
    child=p; seen=set()
    while True:
        if child["principal_id"] in seen or len(seen)>len(ROLES):
            raise Fault(403,"invalid_hierarchy")
        seen.add(child["principal_id"])
        if child["role"]=="MASTER":break
        if child["tenant_id"]!=p["tenant_id"]:
            raise Fault(403,"tenant_denied")
        role=child["role"]
        if role not in CEILINGS:raise Fault(403,"invalid_hierarchy")
        childcaps=set(json.loads(child["caps_json"])) & CEILINGS[role]
        childcaps -= {r[0] for r in con.execute("SELECT capability FROM w18_disabled_features WHERE principal_id=?",(child["principal_id"],))}
        scope &= set(json.loads(child["scope_json"]))
        allow=childcaps if allow is None else allow & childcaps
        parent=principal(con,child["parent_id"])
        if NEXT.get(parent["role"])!=role:
            raise Fault(403,"invalid_hierarchy")
        if parent["role"]!="MASTER" and "delegate" not in set(json.loads(parent["caps_json"])):
            raise Fault(403,"delegation_revoked")
        child=parent
    if not scope:raise Fault(403,"scope_revoked")
    return dict(p,scope=scope,caps=allow or set())


def audit(con,actor,tenant,action,subject):
    con.execute("INSERT INTO w17_audit(tenant_id,actor_id,role,action,subject_id,at_utc) VALUES(?,?,?,?,?,?)",
                (tenant,actor["principal_id"],actor["role"],action,str(subject),now()))


def new_session(con,pid):
    token=secrets.token_urlsafe(32)
    con.execute("INSERT INTO w17_sessions(token_hash,principal_id,expires_at) VALUES(?,?,?)",
                (sha(token),pid,int(time.time())+3600))
    return token


def provision_master(path,nickname="DEMO-MASTER"):
    """Trusted offline setup, no public master registration route."""
    demo(nickname)
    initialize(path)
    with contextlib.closing(connect(path)) as con,transaction(con):
        if con.execute("SELECT 1 FROM w17_principals WHERE role='MASTER'").fetchone():
            raise Fault(409,"master_already_provisioned")
        pid=str(uuid.uuid4())
        con.execute("INSERT INTO w17_principals VALUES(?,NULL,NULL,'MASTER',?,'[]','[]',1)",(pid,nickname))
        return new_session(con,pid)


def auth(con,header):
    if type(header) is not str or not header.startswith("Bearer ") or not TOKEN_RE.fullmatch(header[7:]):
        raise Fault(401,"session_required")
    s=con.execute("SELECT * FROM w17_sessions WHERE token_hash=?",(sha(header[7:]),)).fetchone()
    if not s or s["revoked"] or s["expires_at"]<=int(time.time()):
        raise Fault(401,"invalid_session")
    return effective(con,s["principal_id"])


def must_master(actor):
    if actor["role"]!="MASTER":raise Fault(403,"master_required")


def same_tenant(actor,tenant):
    demo(tenant)
    if actor["role"]=="MASTER" or actor["tenant_id"]!=tenant:
        raise Fault(403,"tenant_denied")


def require(actor,capability):
    if capability not in actor["caps"]:raise Fault(403,"capability_denied")


def publish_baseline(con,actor,b):
    must_master(actor); exact(b,{"expected_previous","defaults","centres"})
    expected=positive_int(b["expected_previous"],True)
    current=con.execute("SELECT COALESCE(MAX(revision),0) FROM w17_baselines").fetchone()[0]
    if current!=expected:raise Fault(409,"baseline_revision_conflict")
    defaults=design(b["defaults"],True)
    if type(b["centres"]) is not list or not 1<=len(b["centres"])<=MAX_CENTRES:
        raise Fault(400,"invalid_catalogue")
    rows=[]
    for c in b["centres"]:
        exact(c,{"centre_id","sector_id","label"})
        rows.append((demo(c["centre_id"]),demo(c["sector_id"]),demo(c["label"])))
    if len({r[0] for r in rows})!=len(rows):raise Fault(400,"duplicate_centre")
    revision=current+1
    con.execute("INSERT INTO w17_baselines VALUES(?,?,?)",(revision,canonical(defaults),now()))
    con.executemany("INSERT INTO w17_catalogue VALUES(?,?,?,?)",[(revision,*r) for r in rows])
    audit(con,actor,None,"baseline.publish",revision)
    return {"revision":revision}


def create_tenant(con,actor,b):
    must_master(actor); exact(b,{"tenant_id","revision","centre_ids"})
    tenant=demo(b["tenant_id"]); revision=positive_int(b["revision"]); scope=ids(b["centre_ids"])
    if con.execute("SELECT 1 FROM w17_tenants WHERE tenant_id=?",(tenant,)).fetchone():
        raise Fault(409,"tenant_exists")
    known={r[0] for r in con.execute("SELECT centre_id FROM w17_catalogue WHERE revision=?",(revision,))}
    if not scope<=known:raise Fault(400,"catalogue_scope_unknown")
    con.execute("INSERT INTO w17_tenants(tenant_id,revision,scope_json) VALUES(?,?,?)",
                (tenant,revision,canonical(sorted(scope))))
    audit(con,actor,tenant,"tenant.create",tenant)
    return {"tenant_id":tenant,"revision":revision,"record_count":0}


def advance_tenant(con,actor,b):
    must_master(actor); exact(b,{"tenant_id","expected_revision","new_revision"})
    t=tenant_row(con,b["tenant_id"]); expected=positive_int(b["expected_revision"]); new=positive_int(b["new_revision"])
    if t["revision"]!=expected or new<=expected:raise Fault(409,"baseline_revision_conflict")
    scope=set(json.loads(t["scope_json"]))
    old={r[0]:r[1] for r in con.execute("SELECT centre_id,sector_id FROM w17_catalogue WHERE revision=?",(expected,))}
    future={r[0]:r[1] for r in con.execute("SELECT centre_id,sector_id FROM w17_catalogue WHERE revision=?",(new,))}
    if any(c not in future or old[c]!=future[c] for c in scope):
        raise Fault(409,"assigned_scope_requires_review")
    con.execute("UPDATE w17_tenants SET revision=? WHERE tenant_id=?",(new,t["tenant_id"]))
    audit(con,actor,t["tenant_id"],"tenant.advance",new)
    return {"tenant_id":t["tenant_id"],"revision":new}


def check_delegation(con,actor,tenant,role,scope,requested_caps,max_children,redeeming_hash=None):
    if actor["role"]!="MASTER":
        same_tenant(actor,tenant); require(actor,"delegate")
    t=tenant_row(con,tenant)
    if NEXT.get(actor["role"])!=role:raise Fault(403,"hierarchy_denied")
    if not scope<=set(json.loads(t["scope_json"])):raise Fault(403,"scope_denied")
    if role not in CEILINGS or not requested_caps<=CEILINGS[role]:raise Fault(403,"capability_denied")
    if type(max_children) is not int or not 0<=max_children<=500 or ("delegate" not in requested_caps and max_children):
        raise Fault(400,"invalid_delegation_limit")
    if actor["role"]!="MASTER":
        limit=con.execute("SELECT max_children FROM w17_delegation_limits WHERE principal_id=?",
                          (actor["principal_id"],)).fetchone()
        quota=limit["max_children"] if limit else 0
        if max_children>quota:raise Fault(403,"delegation_limit_denied")
        active=con.execute("SELECT COUNT(*) FROM w17_principals WHERE parent_id=? AND enabled=1",
                           (actor["principal_id"],)).fetchone()[0]
        pending=con.execute("""SELECT COUNT(*) FROM w17_invites WHERE issuer_id=? AND redeemed_by IS NULL
                  AND cancelled=0 AND expires_at>? AND token_hash<>?""",
                  (actor["principal_id"],int(time.time()),redeeming_hash or "")).fetchone()[0]
        if active+pending>=quota:raise Fault(403,"delegation_limit_reached")
        if not scope<=actor["scope"]:raise Fault(403,"scope_denied")
        if not requested_caps<=actor["caps"]:raise Fault(403,"capability_denied")
    if role=="CANDIDATE" and con.execute("SELECT 1 FROM w17_principals WHERE tenant_id=? AND role='CANDIDATE' AND enabled=1",(tenant,)).fetchone():
        raise Fault(409,"candidate_already_active")


def invite(con,actor,b):
    exact(b,{"tenant_id","role","nickname","centre_ids","capabilities","ttl_seconds","max_children"})
    tenant=demo(b["tenant_id"]); role=b["role"]; nick=demo(b["nickname"]); scope=ids(b["centre_ids"]); allow=caps(b["capabilities"],role)
    ttl=b["ttl_seconds"]
    if type(ttl) is not int or not 1<=ttl<=900:raise Fault(400,"invalid_invite_expiry")
    check_delegation(con,actor,tenant,role,scope,allow,b["max_children"])
    token=secrets.token_urlsafe(32)
    con.execute("""INSERT INTO w17_invites(token_hash,issuer_id,tenant_id,role,nickname,scope_json,caps_json,expires_at)
                 VALUES(?,?,?,?,?,?,?,?)""",(sha(token),actor["principal_id"],tenant,role,nick,canonical(sorted(scope)),canonical(sorted(allow)),int(time.time())+ttl))
    con.execute("INSERT INTO w17_invite_limits VALUES(?,?)",(sha(token),b["max_children"]))
    # Never log the invitation token or a recoverable copy.
    audit(con,actor,tenant,"invite.issue",role)
    return {"invite_token":token,"expires_in":ttl}


def redeem(con,b):
    exact(b,{"invite_token"}); token=b["invite_token"]
    if type(token) is not str or not TOKEN_RE.fullmatch(token):raise Fault(401,"invalid_invite")
    i=con.execute("SELECT * FROM w17_invites WHERE token_hash=?",(sha(token),)).fetchone()
    if not i or i["redeemed_by"] or i["cancelled"] or i["expires_at"]<=int(time.time()):
        raise Fault(401,"invalid_invite")
    issuer=effective(con,i["issuer_id"])
    limit=con.execute("SELECT max_children FROM w17_invite_limits WHERE token_hash=?",(sha(token),)).fetchone()
    max_children=limit["max_children"] if limit else 0
    check_delegation(con,issuer,i["tenant_id"],i["role"],set(json.loads(i["scope_json"])),set(json.loads(i["caps_json"])),max_children,sha(token))
    pid=str(uuid.uuid4())
    con.execute("INSERT INTO w17_principals VALUES(?,?,?,?,?,?,?,1)",
                (pid,i["tenant_id"],i["issuer_id"],i["role"],i["nickname"],i["scope_json"],i["caps_json"]))
    con.execute("INSERT INTO w17_delegation_limits VALUES(?,?)",(pid,max_children))
    con.execute("UPDATE w17_invites SET redeemed_by=? WHERE token_hash=?",(pid,sha(token)))
    actor=effective(con,pid); audit(con,actor,i["tenant_id"],"invite.redeem",pid)
    return {"principal_id":pid,"tenant_id":i["tenant_id"],"role":i["role"],"session_token":new_session(con,pid)}


def descendant(con,actor,target):
    if actor["principal_id"]==target["principal_id"]:return False
    current=target; seen=set()
    while current["parent_id"]:
        parent=current["parent_id"]
        if parent in seen or len(seen)>len(ROLES):return False
        if parent==actor["principal_id"]:return True
        seen.add(parent)
        current=con.execute("SELECT * FROM w17_principals WHERE principal_id=?",(parent,)).fetchone()
        if not current:return False
    return False


def revoke(con,actor,b):
    exact(b,{"tenant_id","principal_id"}); tenant=demo(b["tenant_id"])
    pid=b["principal_id"]
    if type(pid) is not str or len(pid)!=36:raise Fault(400,"invalid_principal")
    if actor["role"]!="MASTER":
        same_tenant(actor,tenant); require(actor,"delegate")
    target=con.execute("SELECT * FROM w17_principals WHERE principal_id=? AND tenant_id=?",(pid,tenant)).fetchone()
    if not target or not descendant(con,actor,target):raise Fault(403,"revoke_denied")
    con.execute("UPDATE w17_principals SET enabled=0 WHERE principal_id=?",(pid,))
    audit(con,actor,tenant,"principal.revoke",pid)
    return {"principal_id":pid,"revoked":True}


def cancel_invite(con,actor,b):
    exact(b,{"tenant_id","invite_token"})
    tenant=demo(b["tenant_id"]); token=b["invite_token"]
    if type(token) is not str or not TOKEN_RE.fullmatch(token):raise Fault(400,"invalid_invite")
    if actor["role"]!="MASTER":
        same_tenant(actor,tenant); require(actor,"delegate")
    item=con.execute("SELECT * FROM w17_invites WHERE token_hash=? AND tenant_id=?",(sha(token),tenant)).fetchone()
    if not item or item["issuer_id"]!=actor["principal_id"] or item["redeemed_by"] or item["cancelled"]:
        raise Fault(403,"invite_cancel_denied")
    con.execute("UPDATE w17_invites SET cancelled=1 WHERE token_hash=?",(sha(token),))
    audit(con,actor,tenant,"invite.cancel",item["role"])
    return {"cancelled":True}


def master_design_state(con,t):
    baseline=json.loads(con.execute("SELECT defaults_json FROM w17_baselines WHERE revision=?",(t["revision"],)).fetchone()[0])
    m=con.execute("SELECT revision,patch_json FROM w17_tenant_master_design WHERE tenant_id=?",(t["tenant_id"],)).fetchone()
    patch=json.loads(m["patch_json"]) if m else {}
    return baseline,patch,m["revision"] if m else 0


def workspace(con,actor,tenant):
    same_tenant(actor,tenant); require(actor,"catalogue.read")
    t=tenant_row(con,tenant)
    baseline,master_patch,mrev=master_design_state(con,t)
    defaults=baseline|master_patch
    overrides=json.loads(t["overrides_json"])
    visible=[dict(r) for r in con.execute("SELECT centre_id,sector_id,label FROM w17_catalogue WHERE revision=? ORDER BY centre_id",(t["revision"],)) if r["centre_id"] in actor["scope"]]
    limit=con.execute("SELECT max_children FROM w17_delegation_limits WHERE principal_id=?",(actor["principal_id"],)).fetchone()
    return {"tenant_id":tenant,"role":actor["role"],"capabilities":sorted(actor["caps"]),
            "max_children":limit["max_children"] if limit else 0,"catalogue":visible,
            "baseline_revision":t["revision"],"master_design_revision":mrev,"design_revision":t["design_revision"],
            "baseline_defaults":baseline,"master_defaults_override":master_patch,"defaults":defaults,
            "overrides":overrides,"effective_design":defaults|overrides}


def design_patch(current,b):
    result=dict(current)
    if b["operation"]=="set":
        proposed=design(b["values"])
        if not proposed:raise Fault(400,"invalid_design")
        result.update(proposed)
    elif b["operation"]=="reset":
        fields=b["values"]
        if type(fields) is not list or not fields or any(type(x) is not str or x not in DESIGN_FIELDS for x in fields) or len(set(fields))!=len(fields):
            raise Fault(400,"invalid_design")
        for key in fields:result.pop(key,None)
    else:raise Fault(400,"invalid_design")
    return result


def master_design(con,actor,b):
    must_master(actor)
    exact(b,{"tenant_id","expected_baseline_revision","expected_master_design_revision","operation","values"})
    t=tenant_row(con,b["tenant_id"])
    baseline,current,mrev=master_design_state(con,t)
    if positive_int(b["expected_baseline_revision"])!=t["revision"] or positive_int(b["expected_master_design_revision"],True)!=mrev:
        raise Fault(409,"design_revision_conflict")
    patch=design_patch(current,b)
    con.execute("""INSERT INTO w17_tenant_master_design VALUES(?,?,?)
        ON CONFLICT(tenant_id) DO UPDATE SET revision=excluded.revision,patch_json=excluded.patch_json""",
        (t["tenant_id"],mrev+1,canonical(patch)))
    audit(con,actor,t["tenant_id"],"master_design."+b["operation"],mrev+1)
    return {"tenant_id":t["tenant_id"],"master_design_revision":mrev+1,"defaults":baseline|patch}


def export_workspace(con,actor,tenant):
    """Bounded read-only neutral JSON snapshot; never exports sessions/invites/queue or personal data."""
    must_master(actor);t=tenant_row(con,tenant)
    scope=set(json.loads(t["scope_json"]))
    baseline,patch,mrev=master_design_state(con,t)
    overrides=json.loads(t["overrides_json"])
    catalogue=[dict(r) for r in con.execute("SELECT centre_id,sector_id,label FROM w17_catalogue WHERE revision=? ORDER BY centre_id",(t["revision"],)) if r["centre_id"] in scope]
    rows=con.execute("SELECT centre_id,kind,payload_json,received_at FROM w17_events WHERE tenant_id=? ORDER BY seq LIMIT ?",
                     (tenant,MAX_EXPORT_RECORDS+1)).fetchall()
    if len(rows)>MAX_EXPORT_RECORDS:raise Fault(413,"export_limit_exceeded")
    if any(r["centre_id"] not in scope for r in rows):raise Fault(409,"export_scope_requires_review")
    return {"format":"DEMO-WORKSPACE-SNAPSHOT-V1","tenant_id":tenant,"baseline_revision":t["revision"],
            "master_design_revision":mrev,"design_revision":t["design_revision"],"catalogue":catalogue,
            "baseline_defaults":baseline,"master_defaults_override":patch,"overrides":overrides,
            "records":[{"centre_id":r["centre_id"],"kind":r["kind"],"payload":json.loads(r["payload_json"]),
                        "received_at":r["received_at"]} for r in rows]}


def change_design(con,actor,b):
    exact(b,{"tenant_id","expected_baseline_revision","expected_master_design_revision","expected_design_revision","operation","values"})
    same_tenant(actor,b["tenant_id"]); require(actor,"design.write")
    if actor["role"]!="CANDIDATE":raise Fault(403,"design_denied")
    t=tenant_row(con,b["tenant_id"])
    if positive_int(b["expected_baseline_revision"])!=t["revision"] or positive_int(b["expected_master_design_revision"],True)!=master_design_state(con,t)[2] or positive_int(b["expected_design_revision"],True)!=t["design_revision"]:
        raise Fault(409,"design_revision_conflict")
    overrides=design_patch(json.loads(t["overrides_json"]),b)
    revision=t["design_revision"]+1
    con.execute("UPDATE w17_tenants SET overrides_json=?,design_revision=? WHERE tenant_id=?",(canonical(overrides),revision,t["tenant_id"]))
    audit(con,actor,t["tenant_id"],"design."+b["operation"],revision)
    return workspace(con,actor,t["tenant_id"])


def count(value):
    if type(value) is not int or not 0<=value<=100000:raise Fault(400,"invalid_count")


def event_data(raw):
    exact(raw,{"event_id","centre_id","kind","payload"})
    eid=raw["event_id"]
    try:
        if type(eid) is not str or len(eid)!=36 or uuid.UUID(eid).version!=4 or str(uuid.UUID(eid))!=eid:raise ValueError()
    except ValueError:raise Fault(400,"invalid_event_id")
    demo(raw["centre_id"]); p=raw["payload"]
    if raw["kind"]=="facility_issue":
        exact(p,{"category","status"})
        if p["category"] not in ("RAMP","WATER","SIGNAGE","ACCESS") or p["status"] not in ("OPEN","REVIEWED","RESOLVED"):
            raise Fault(400,"invalid_issue")
        return "issue.write"
    if raw["kind"]=="document_qa":
        exact(p,{"checked","review_needed"}); count(p["checked"]);count(p["review_needed"])
        if p["review_needed"]>p["checked"]:raise Fault(400,"invalid_count")
        return "qa.write"
    raise Fault(400,"invalid_event_kind")


def sync(con,actor,b):
    exact(b,{"tenant_id","events"}); tenant=b["tenant_id"]; same_tenant(actor,tenant)
    events=b["events"]
    if type(events) is not list or not 1<=len(events)<=MAX_EVENTS:raise Fault(400,"invalid_batch_size")
    pairs=[(e,event_data(e)) for e in events]
    if len({e["event_id"] for e,_ in pairs})!=len(pairs):raise Fault(400,"duplicate_batch_event")
    receipts=[]
    for e,cap in pairs:
        require(actor,cap)
        if e["centre_id"] not in actor["scope"]:raise Fault(403,"scope_denied")
        digest=sha(canonical({"tenant_id":tenant,"event":e}))
        prior=con.execute("SELECT request_sha,received_at FROM w17_events WHERE tenant_id=? AND principal_id=? AND event_id=?",
                          (tenant,actor["principal_id"],e["event_id"])).fetchone()
        if prior:
            if prior["request_sha"]!=digest:raise Fault(409,"event_id_conflict")
            timestamp=prior["received_at"]
        else:
            timestamp=now()
            con.execute("""INSERT INTO w17_events(tenant_id,principal_id,event_id,centre_id,kind,payload_json,request_sha,received_at) VALUES(?,?,?,?,?,?,?,?)""",
                        (tenant,actor["principal_id"],e["event_id"],e["centre_id"],e["kind"],canonical(e["payload"]),digest,timestamp))
            audit(con,actor,tenant,"event."+e["kind"],e["event_id"])
        receipts.append({"event_id":e["event_id"],"status":"acknowledged","received_at":timestamp})
    return {"tenant_id":tenant,"receipts":receipts}


def records(con,actor,tenant):
    same_tenant(actor,tenant)
    allowed={"facility_issue" for c in ("issue.read",) if c in actor["caps"]}|{"document_qa" for c in ("qa.read",) if c in actor["caps"]}
    if not allowed:raise Fault(403,"capability_denied")
    rows=con.execute("SELECT centre_id,kind,payload_json,received_at FROM w17_events WHERE tenant_id=? ORDER BY seq",(tenant,))
    visible=[]
    for r in rows:
        if r["centre_id"] not in actor["scope"] or r["kind"] not in allowed:
            continue
        if len(visible)>=MAX_READ_RECORDS:
            raise Fault(413,"read_limit_exceeded")
        visible.append({"centre_id":r["centre_id"],"kind":r["kind"],"payload":json.loads(r["payload_json"]),"received_at":r["received_at"]})
    return {"tenant_id":tenant,"records":visible}


def unique_pairs(values):
    out={}
    for key,value in values:
        if key in out:raise ValueError("duplicate key")
        out[key]=value
    return out


# War Room fixture endpoints are defined below and reuse the same exact, current RBAC.
def manager(actor,tenant,cap):
    same_tenant(actor,tenant); require(actor,cap)
    if actor["role"] not in ("CANDIDATE","SECTOR_ADMIN","MAIN_OPERATOR"):raise Fault(403,"manager_required")


def warroom_flags(con,actor,b):
    exact(b,{"tenant_id","principal_id","capability","enabled"});tenant=demo(b["tenant_id"])
    cap=b["capability"];enabled=b["enabled"];pid=b["principal_id"]
    if type(cap) is not str or cap not in WAR_FLAGS or type(enabled) is not bool or type(pid) is not str or len(pid)!=36:raise Fault(400,"invalid_flag")
    if actor["role"]!="MASTER":same_tenant(actor,tenant);require(actor,"delegate");require(actor,cap)
    target=con.execute("SELECT * FROM w17_principals WHERE tenant_id=? AND principal_id=? AND parent_id=?",(tenant,pid,actor["principal_id"])).fetchone()
    if not target or not target["enabled"] or cap not in set(json.loads(target["caps_json"])):raise Fault(403,"flag_scope_denied")
    if enabled:con.execute("DELETE FROM w18_disabled_features WHERE principal_id=? AND capability=?",(pid,cap))
    else:con.execute("INSERT OR IGNORE INTO w18_disabled_features VALUES(?,?)",(pid,cap))
    audit(con,actor,tenant,"warroom.flag."+("enable" if enabled else "disable"),pid+":"+cap)
    return {"principal_id":pid,"capability":cap,"enabled":enabled}


def contact_self(con,actor,b):
    exact(b,{"tenant_id","demo_mobile","consent"});same_tenant(actor,b["tenant_id"])
    if type(b["consent"]) is not bool or type(b["demo_mobile"]) is not str:raise Fault(400,"invalid_contact")
    # Fictional non-dialable placeholders only, never real personnel phone numbers.
    if b["consent"]:require(actor,"warroom.contact.self")
    if b["consent"] and not re.fullmatch(r"000000[0-9]{4}",b["demo_mobile"]):raise Fault(400,"demo_contact_required")
    if not b["consent"] and b["demo_mobile"]!="":raise Fault(400,"contact_withdrawal_requires_empty")
    con.execute("""INSERT INTO w18_demo_team_contact VALUES(?,?,?,?)
        ON CONFLICT(principal_id) DO UPDATE SET demo_mobile=excluded.demo_mobile,consent=excluded.consent,updated_at=excluded.updated_at""",
        (actor["principal_id"],b["demo_mobile"],int(b["consent"]),now()))
    audit(con,actor,actor["tenant_id"],"warroom.contact."+("consent" if b["consent"] else "withdraw"),actor["principal_id"])
    return {"consent":b["consent"]}


def ancestor_admin(con,p):
    current=p;seen=set()
    while current:
        if current["principal_id"] in seen or len(seen)>len(ROLES):break
        seen.add(current["principal_id"])
        if current["role"]=="SECTOR_ADMIN":return current["nickname"]
        if not current["parent_id"]:break
        current=con.execute("SELECT * FROM w17_principals WHERE principal_id=?",(current["parent_id"],)).fetchone()
    return "DEMO-NONE"


def historical_scope(con,p):
    # Preserve revoked status without exposing foreign-scope rows, even via old grants.
    scope=set(json.loads(tenant_row(con,p["tenant_id"])["scope_json"]));child=p;seen=set()
    while child["role"]!="MASTER":
        if child["principal_id"] in seen or len(seen)>len(ROLES) or child["tenant_id"]!=p["tenant_id"]:return set()
        seen.add(child["principal_id"]);scope&=set(json.loads(child["scope_json"]))
        parent=con.execute("SELECT * FROM w17_principals WHERE principal_id=?",(child["parent_id"],)).fetchone()
        if not parent or NEXT.get(parent["role"])!=child["role"]:return set()
        child=parent
    return scope


def team_directory(con,actor,tenant):
    manager(actor,tenant,"warroom.team.read")
    out=[]
    for p in con.execute("SELECT * FROM w17_principals WHERE tenant_id=? ORDER BY nickname,principal_id",(tenant,)):
        if not descendant(con,actor,p):continue
        visible=historical_scope(con,p)&actor["scope"]
        if not visible:continue
        if len(out)>=MAX_READ_RECORDS:raise Fault(413,"read_limit_exceeded")
        try:
            current=effective(con,p["principal_id"]);active=True;visible&=current["scope"]
        except Fault:
            active=False;current={"caps":set()}
        if not visible:continue
        contact=con.execute("SELECT demo_mobile FROM w18_demo_team_contact WHERE principal_id=? AND consent=1",(p["principal_id"],)).fetchone() if active and "warroom.contact.self" in current["caps"] else None
        toggles={}
        if active and p["parent_id"]==actor["principal_id"] and "delegate" in actor["caps"]:
            disabled={r[0] for r in con.execute("SELECT capability FROM w18_disabled_features WHERE principal_id=?",(p["principal_id"],))}
            toggles={cap:cap not in disabled for cap in sorted(set(json.loads(p["caps_json"]))&WAR_FLAGS&actor["caps"])}
        out.append({"principal_id":p["principal_id"],"nickname":p["nickname"],"role":p["role"],"parent_admin":ancestor_admin(con,p),
                    "booth_ids":sorted(visible),"status":"ACTIVE" if active else "REVOKED_OR_DISABLED","mobile_number":contact[0] if contact else None,"manageable_flags":toggles})
    return {"tenant_id":tenant,"demo_only":True,"team":out}


def publish_turnout(con,actor,b):
    must_master(actor);exact(b,{"tenant_id","booth_id","expected_revision","total","counted","polling_status"})
    tenant=demo(b["tenant_id"]);booth=demo(b["booth_id"]);t=tenant_row(con,tenant)
    if booth not in set(json.loads(t["scope_json"])):raise Fault(403,"scope_denied")
    count(b["total"]);count(b["counted"])
    if b["counted"]>b["total"] or b["polling_status"] not in ("NOT_STARTED","IN_PROGRESS","CLOSED","UNKNOWN") or (b["polling_status"]=="NOT_STARTED" and b["counted"]!=0):raise Fault(400,"invalid_aggregate")
    old=con.execute("SELECT revision FROM w18_turnout WHERE tenant_id=? AND booth_id=?",(tenant,booth)).fetchone()
    rev=old[0] if old else 0
    if positive_int(b["expected_revision"],True)!=rev:raise Fault(409,"turnout_revision_conflict")
    ts=now()
    con.execute("""INSERT INTO w18_turnout VALUES(?,?,?,?,?,?,?)
        ON CONFLICT(tenant_id,booth_id) DO UPDATE SET revision=excluded.revision,total=excluded.total,counted=excluded.counted,polling_status=excluded.polling_status,updated_at=excluded.updated_at""",
        (tenant,booth,rev+1,b["total"],b["counted"],b["polling_status"],ts))
    audit(con,actor,tenant,"warroom.demo_snapshot",booth)
    return {"booth_id":booth,"revision":rev+1,"updated_at":ts}


def warroom_status(con,actor,tenant):
    manager(actor,tenant,"warroom.status.read");t=tenant_row(con,tenant);at=dt.datetime.now(dt.timezone.utc)
    rows=[]
    for c in con.execute("SELECT centre_id,sector_id,label FROM w17_catalogue WHERE revision=? ORDER BY centre_id",(t["revision"],)):
        booth=c["centre_id"]
        if booth not in actor["scope"]:continue
        data=con.execute("SELECT * FROM w18_turnout WHERE tenant_id=? AND booth_id=?",(tenant,booth)).fetchone()
        if not data:
            rows.append({"booth_id":booth,"label":c["label"],"sector_id":c["sector_id"],"polling_status":"UNKNOWN","total":None,"counted":None,"turnout_percent":None,"updated_at":None,"stale":True});continue
        try:
            snapshot_at=dt.datetime.fromisoformat(data["updated_at"])
            if snapshot_at.tzinfo is None or snapshot_at>at:raise ValueError()
            age=(at-snapshot_at).total_seconds()
        except (ValueError,TypeError):age=float("inf")
        rows.append({"booth_id":booth,"label":c["label"],"sector_id":c["sector_id"],"polling_status":data["polling_status"],"total":data["total"],
                     "counted":data["counted"],"turnout_percent":round(100*data["counted"]/data["total"],2) if data["total"] else None,"updated_at":data["updated_at"],"stale":age>=60 or data["total"]==0 or data["counted"]==0})
    known=[r for r in rows if r["total"] is not None];total=sum(r["total"] for r in known);counted=sum(r["counted"] for r in known)
    return {"tenant_id":tenant,"demo_only":True,"source":"FICTIONAL_AGGREGATE_SNAPSHOT","live":False,"role":actor["role"],"capabilities":sorted(actor["caps"]),"booths":rows,
            "summary":{"known_booths":len(known),"assigned_booths":len(rows),"known_total":total,"known_counted":counted,
                       "turnout_percent":round(100*counted/total,2) if total else None}}


def issue_uuid(value):
    try:
        if type(value) is not str or uuid.UUID(value).version!=4 or str(uuid.UUID(value))!=value:raise ValueError()
    except ValueError:raise Fault(400,"invalid_issue_id")
    return value


def issue_audit(con,actor,tenant,iid,old,new,rev,ts):
    con.execute("INSERT INTO w18_issue_audit(tenant_id,issue_id,actor_id,actor_nickname,old_status,new_status,revision,updated_at) VALUES(?,?,?,?,?,?,?,?)",
                (tenant,iid,actor["principal_id"],actor["nickname"],old,new,rev,ts))


def reject_logged(con,actor,row,reason,error,expected_revision=None,expected_updated_at=None):
    con.execute("INSERT INTO w19_issue_conflicts(tenant_id,issue_id,actor_id,reason,expected_revision,observed_revision,expected_updated_at,observed_updated_at,logged_at) VALUES(?,?,?,?,?,?,?,?,?)",
                (row["tenant_id"],row["issue_id"],actor["principal_id"],reason,expected_revision,row["revision"],expected_updated_at,row["updated_at"],now()))
    return CommittedConflict(error)


def issue_severity(con,row):
    return "CRITICAL" if con.execute("SELECT 1 FROM w19_issue_critical WHERE tenant_id=? AND issue_id=?",(row["tenant_id"],row["issue_id"])).fetchone() else row["severity"]


def issue_status(con,row):
    if row["status"]=="ACKNOWLEDGED" and con.execute("SELECT 1 FROM w19_issue_assignment WHERE tenant_id=? AND issue_id=?",(row["tenant_id"],row["issue_id"])).fetchone():
        return "ASSIGNED"
    return row["status"]


def report_issue(con,actor,b):
    exact(b,{"tenant_id","issue_id","booth_id","issue_type","equipment","severity"});tenant=b["tenant_id"]
    same_tenant(actor,tenant);require(actor,"warroom.issue.report")
    if actor["role"] not in ("SECTOR_ADMIN","MAIN_OPERATOR","TASK_OPERATOR"):raise Fault(403,"reporter_required")
    iid=issue_uuid(b["issue_id"]);booth=demo(b["booth_id"])
    if booth not in actor["scope"]:raise Fault(403,"scope_denied")
    typ=b["issue_type"];equipment=b["equipment"];severity=b["severity"]
    if typ not in ("MACHINE_FAULT","AGGREGATE_CONFLICT","DUPLICATE_DOCUMENT") or severity not in ("LOW","MEDIUM","HIGH","CRITICAL") or (typ=="MACHINE_FAULT" and equipment not in ("PUBLIC_EQUIPMENT","EVM_PUBLIC_FAULT_NOTICE","PRINTER")) or (typ!="MACHINE_FAULT" and equipment!="NONE"):raise Fault(400,"invalid_issue")
    existing=con.execute("SELECT * FROM w18_issues WHERE tenant_id=? AND issue_id=?",(tenant,iid)).fetchone()
    if existing:
        if (existing["reporter_id"],existing["booth_id"])!=(actor["principal_id"],booth):raise Fault(409,"issue_id_conflict")
        if (existing["issue_type"],existing["equipment"],issue_severity(con,existing))!=(typ,equipment,severity):
            return reject_logged(con,actor,existing,"REPORT_REPLAY_MISMATCH","issue_id_conflict")
        return {"issue_id":iid,"synced":1,"revision":existing["revision"],"updated_at":existing["updated_at"]}
    ts=now()
    con.execute("INSERT INTO w18_issues VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",
      (tenant,iid,booth,actor["principal_id"],actor["nickname"],ancestor_admin(con,actor),typ,equipment,"HIGH" if severity=="CRITICAL" else severity,"OPEN",1,ts,1))
    if severity=="CRITICAL":con.execute("INSERT INTO w19_issue_critical VALUES(?,?)",(tenant,iid))
    issue_audit(con,actor,tenant,iid,None,"OPEN",1,ts)
    return {"issue_id":iid,"synced":1,"revision":1,"updated_at":ts}


def change_issue(con,actor,b):
    exact(b,{"tenant_id","issue_id","expected_revision","expected_updated_at","status"});tenant=b["tenant_id"];manager(actor,tenant,"warroom.issue.manage")
    iid=issue_uuid(b["issue_id"]);r=con.execute("SELECT * FROM w18_issues WHERE tenant_id=? AND issue_id=?",(tenant,iid)).fetchone()
    if not r or r["booth_id"] not in actor["scope"]:
        # Same-tenant authorized manager denial; never expose/record inaccessible row contents.
        con.execute("INSERT INTO w19_issue_scope_denials(tenant_id,actor_id,request_sha,reason,logged_at) VALUES(?,?,?,?,?)",
                    (tenant,actor["principal_id"],sha(iid),"SCOPE_DENIED",now()))
        return CommittedConflict("scope_denied",403)
    expected=positive_int(b["expected_revision"]);expected_at=b["expected_updated_at"]
    try:
        if type(expected_at) is not str or len(expected_at)>40 or dt.datetime.fromisoformat(expected_at).tzinfo is None:raise ValueError()
    except (TypeError,ValueError):raise Fault(400,"invalid_expected_updated_at")
    if expected!=r["revision"] or expected_at!=r["updated_at"]:
        return reject_logged(con,actor,r,"STALE_EDIT","issue_revision_conflict",expected,expected_at)
    state=b["status"];old=issue_status(con,r)
    if (old,state) not in (("OPEN","ACKNOWLEDGED"),("ACKNOWLEDGED","ASSIGNED"),("ACKNOWLEDGED","RESOLVED"),("ASSIGNED","RESOLVED")):
        return reject_logged(con,actor,r,"INVALID_TRANSITION","invalid_status_transition",expected,expected_at)
    # Monotonic status timestamp even for rapid consecutive updates.
    ts=max(dt.datetime.now(dt.timezone.utc),dt.datetime.fromisoformat(r["updated_at"])+dt.timedelta(milliseconds=1)).isoformat(timespec="milliseconds");rev=r["revision"]+1
    if state=="ASSIGNED":con.execute("INSERT INTO w19_issue_assignment VALUES(?,?,?,?)",(tenant,iid,actor["principal_id"],ts))
    base="ACKNOWLEDGED" if state=="ASSIGNED" else state
    if con.execute("UPDATE w18_issues SET status=?,revision=?,updated_at=? WHERE tenant_id=? AND issue_id=? AND revision=? AND updated_at=?",(base,rev,ts,tenant,iid,r["revision"],r["updated_at"])).rowcount!=1:raise Fault(409,"issue_revision_conflict")
    issue_audit(con,actor,tenant,iid,old,state,rev,ts)
    return {"issue_id":iid,"synced":1,"revision":rev,"status":state,"updated_at":ts}


def issue_list(con,actor,tenant):
    manager(actor,tenant,"warroom.issue.read")
    out=[]
    for r in con.execute("SELECT * FROM w18_issues WHERE tenant_id=? ORDER BY updated_at DESC,issue_id",(tenant,)):
        if r["booth_id"] not in actor["scope"]:continue
        if len(out)>=MAX_READ_RECORDS:raise Fault(413,"read_limit_exceeded")
        item={k:r[k] for k in ("issue_id","booth_id","operator_nickname","parent_admin","issue_type","equipment","severity","status","revision","updated_at","synced")}
        item["status"]=issue_status(con,r);item["severity"]=issue_severity(con,r)
        history=con.execute("SELECT actor_nickname,old_status,new_status,revision,updated_at FROM w18_issue_audit WHERE tenant_id=? AND issue_id=? ORDER BY audit_id LIMIT 5",(tenant,r["issue_id"])).fetchall()
        if len(history)>4:raise Fault(409,"issue_history_requires_review")
        item["history"]=[dict(h) for h in history]
        conflicts=con.execute("SELECT reason,expected_revision,observed_revision,expected_updated_at,observed_updated_at,logged_at FROM w19_issue_conflicts WHERE tenant_id=? AND issue_id=? ORDER BY conflict_id DESC LIMIT 21",(tenant,r["issue_id"])).fetchall()
        item["recent_conflicts"]=[dict(h) for h in conflicts[:20]];item["more_conflicts"]=len(conflicts)>20;out.append(item)
    return {"tenant_id":tenant,"demo_only":True,"can_manage":"warroom.issue.manage" in actor["caps"],"issues":out}


POST={
 "/v17/master/baselines":publish_baseline,"/v17/master/tenants":create_tenant,
 "/v17/master/advance":advance_tenant,"/v17/master/design":master_design,"/v17/invites":invite,"/v17/invites/cancel":cancel_invite,
 "/v17/revoke":revoke,"/v17/design":change_design,"/v17/sync":sync,
 "/v17/warroom/flags":warroom_flags,"/v17/warroom/contact":contact_self,
 "/v17/master/turnout":publish_turnout,"/v17/warroom/issues/report":report_issue,"/v17/warroom/issues/change":change_issue,
}


class Handler(BaseHTTPRequestHandler):
    protocol_version="HTTP/1.0"
    def log_message(self,*_):pass
    def send_json(self,status,obj):
        raw=canonical(obj).encode("ascii"); self.send_response(status)
        self.send_header("Content-Type","application/json; charset=utf-8")
        self.send_header("Cache-Control","no-store"); self.send_header("X-Content-Type-Options","nosniff"); self.send_header("Content-Length",str(len(raw)))
        self.end_headers(); self.wfile.write(raw)
    def authorization(self):
        h=self.headers.get_all("Authorization")
        if len(h or ())!=1:raise Fault(401,"session_required")
        return h[0]
    def json_body(self):
        if self.headers.get_all("Transfer-Encoding"):raise Fault(400,"invalid_body")
        if self.headers.get("Content-Type","").split(";")[0].strip().lower()!="application/json":raise Fault(415,"json_required")
        sizes=self.headers.get_all("Content-Length")
        if len(sizes or ())!=1 or not re.fullmatch(r"[0-9]{1,6}",sizes[0]):raise Fault(400,"invalid_body")
        length=int(sizes[0])
        if not 1<=length<=MAX_BODY:raise Fault(413,"body_too_large")
        try:
            raw=self.rfile.read(length)
            if len(raw)!=length:raise ValueError()
            return json.loads(raw.decode("utf-8"),object_pairs_hook=unique_pairs,parse_constant=lambda _: (_ for _ in ()).throw(ValueError()))
        except (ValueError,UnicodeError,RecursionError):raise Fault(400,"invalid_json")
    def do_POST(self):
        try:
            if self.path not in POST and self.path!="/v17/redeem":raise Fault(404,"not_found")
            self.connection.settimeout(5)
            b=self.json_body()
            with contextlib.closing(connect(self.server.db_path)) as con,transaction(con):
                value=redeem(con,b) if self.path=="/v17/redeem" else POST[self.path](con,auth(con,self.authorization()),b)
            if isinstance(value,CommittedConflict):self.send_json(value.status,{"error":value.error})
            else:self.send_json(200,value)
        except Fault as f:self.send_json(f.status,{"error":f.error})
        except (sqlite3.Error,TimeoutError):self.send_json(503,{"error":"retry_later"})
    def do_GET(self):
        try:
            assets={"/warroom":("warroom.html","text/html; charset=utf-8"),"/warroom.js":("warroom.js","application/javascript; charset=utf-8"),"/warroom.css":("warroom.css","text/css; charset=utf-8"),"/warroom_helpers.js":("warroom_helpers.js","application/javascript; charset=utf-8")}
            if self.path in assets:
                filename,mime=assets[self.path]
                try: raw=(WEB/filename).read_bytes()
                except OSError:raise Fault(404,"asset_not_found")
                self.send_response(200);self.send_header("Content-Type",mime)
                self.send_header("Cache-Control","no-store");self.send_header("X-Content-Type-Options","nosniff")
                self.send_header("Content-Security-Policy","default-src 'none'; script-src 'self'; style-src 'self'; connect-src 'self'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'")
                self.send_header("Content-Length",str(len(raw)));self.end_headers();self.wfile.write(raw);return
            if self.path=="/healthz":
                self.send_json(200,{"status":"local-synthetic-reference-only"});return
            match=re.fullmatch(r"/v17/(workspace|records|master/export|warroom/status|warroom/team|warroom/issues)/(DEMO-[A-Z0-9][A-Z0-9-]{0,47})",self.path)
            if not match:raise Fault(404,"not_found")
            with contextlib.closing(connect(self.server.db_path)) as con,transaction(con):
                actor=auth(con,self.authorization())
                handler={"workspace":workspace,"records":records,"master/export":export_workspace,
                         "warroom/status":warroom_status,"warroom/team":team_directory,"warroom/issues":issue_list}[match[1]]
                value=handler(con,actor,match[2])
            self.send_json(200,value)
        except Fault as f:self.send_json(f.status,{"error":f.error})
        except sqlite3.Error:self.send_json(503,{"error":"retry_later"})


def create_server(path,port=0):
    initialize(path)
    srv=ThreadingHTTPServer(("127.0.0.1",port),Handler); srv.db_path=path;return srv


if __name__=="__main__":
    import argparse
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--db",required=True);parser.add_argument("--port",type=int,default=8766)
    ns=parser.parse_args()
    with create_server(ns.db,ns.port) as server:
        print("Local synthetic workspace reference on 127.0.0.1; no external login.")
        server.serve_forever()
