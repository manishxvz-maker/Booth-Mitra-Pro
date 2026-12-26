package com.boothmitra.pro.warroom;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.ArrayList;
import java.util.List;

/** Isolated DEMO-only issue journal. Never accepts legacy DB handles or touches sync_queue. */
public final class WarRoomCommandStore extends SQLiteOpenHelper {
    static final String DB="booth_pro_warroom_fixture_v1.db";
    static final String ISSUE="w19_local_issue",AUDIT="w19_local_issue_audit",CONFLICT="w19_local_issue_conflict",DENIAL="w19_local_scope_denial";
    public WarRoomCommandStore(Context context){super(context,DB,null,2);}
    @Override public void onConfigure(SQLiteDatabase db){super.onConfigure(db);db.setForeignKeyConstraintsEnabled(true);}
    @Override public void onCreate(SQLiteDatabase db){ensureTables(db);}
    @Override public void onUpgrade(SQLiteDatabase db,int old,int next){ensureTables(db);}
    private static void ensureTables(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS w19_local_issue (id TEXT PRIMARY KEY,booth_id TEXT NOT NULL,sector INTEGER NOT NULL CHECK(sector BETWEEN 1 AND 3),operator_nickname TEXT NOT NULL,parent_admin TEXT NOT NULL,issue_type TEXT NOT NULL CHECK(issue_type IN ('MACHINE_FAULT','AGGREGATE_CONFLICT','DUPLICATE_DOCUMENT')),severity TEXT NOT NULL CHECK(severity IN ('LOW','MEDIUM','HIGH','CRITICAL')),status TEXT NOT NULL CHECK(status IN ('OPEN','ACKNOWLEDGED','ASSIGNED','RESOLVED')),revision INTEGER NOT NULL CHECK(revision>=1),updated_at INTEGER NOT NULL,synced INTEGER NOT NULL DEFAULT 0 CHECK(synced=0))");
        db.execSQL("CREATE TABLE IF NOT EXISTS w19_local_issue_audit (id INTEGER PRIMARY KEY AUTOINCREMENT,issue_id TEXT NOT NULL REFERENCES w19_local_issue(id),actor_nickname TEXT NOT NULL,old_status TEXT,new_status TEXT NOT NULL,revision INTEGER NOT NULL,updated_at INTEGER NOT NULL,UNIQUE(issue_id,revision))");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS w19_local_audit_no_update BEFORE UPDATE ON w19_local_issue_audit BEGIN SELECT RAISE(ABORT,'append-only demo audit'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS w19_local_audit_no_delete BEFORE DELETE ON w19_local_issue_audit BEGIN SELECT RAISE(ABORT,'append-only demo audit'); END");
        db.execSQL("CREATE TABLE IF NOT EXISTS w19_local_issue_conflict (id INTEGER PRIMARY KEY AUTOINCREMENT,issue_id TEXT NOT NULL REFERENCES w19_local_issue(id),actor_nickname TEXT NOT NULL,reason TEXT NOT NULL,expected_revision INTEGER NOT NULL,observed_revision INTEGER NOT NULL,expected_updated_at INTEGER NOT NULL,observed_updated_at INTEGER NOT NULL,logged_at INTEGER NOT NULL)");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS w19_local_conflict_no_update BEFORE UPDATE ON w19_local_issue_conflict BEGIN SELECT RAISE(ABORT,'append-only demo conflict log'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS w19_local_conflict_no_delete BEFORE DELETE ON w19_local_issue_conflict BEGIN SELECT RAISE(ABORT,'append-only demo conflict log'); END");
        db.execSQL("CREATE TABLE IF NOT EXISTS w19_local_scope_denial (id INTEGER PRIMARY KEY AUTOINCREMENT,actor_nickname TEXT NOT NULL,sector INTEGER NOT NULL,reason TEXT NOT NULL,logged_at INTEGER NOT NULL)");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS w19_local_denial_no_update BEFORE UPDATE ON w19_local_scope_denial BEGIN SELECT RAISE(ABORT,'append-only demo denial log'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS w19_local_denial_no_delete BEFORE DELETE ON w19_local_scope_denial BEGIN SELECT RAISE(ABORT,'append-only demo denial log'); END");
    }
    public void seedFixtures(){
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{
            for(int sector=1;sector<=3;sector++)for(int n=1;n<=2;n++){
                String id="DEMO-ISSUE-"+sector+"-"+n;try(Cursor c=db.rawQuery("SELECT 1 FROM "+ISSUE+" WHERE id=?",new String[]{id})){if(c.moveToFirst())continue;}
                long now=System.currentTimeMillis();ContentValues v=new ContentValues();v.put("id",id);v.put("booth_id","DEMO-"+sector+"-"+n);v.put("sector",sector);v.put("operator_nickname","DEMO-MAIN-"+sector);v.put("parent_admin","DEMO-ADMIN-"+sector);
                v.put("issue_type",n==1?"MACHINE_FAULT":"DUPLICATE_DOCUMENT");v.put("severity",n==1?"HIGH":"LOW");v.put("status","OPEN");v.put("revision",1);v.put("updated_at",now);v.put("synced",0);
                db.insertOrThrow(ISSUE,null,v);appendAudit(db,id,"DEMO-MAIN-"+sector,null,"OPEN",1,now);
            }
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    public List<BoothIssueAlert> issues(String role,int scope){
        List<BoothIssueAlert> out=new ArrayList<>();
        if(!WarRoomDemo.allowed(role))return out;
        if("ADMIN".equals(role)&&(scope<1||scope>3))return out;
        String where="ADMIN".equals(role)?"sector=?":null;String[] args=where==null?null:new String[]{Integer.toString(scope)};
        try(Cursor c=getReadableDatabase().query(ISSUE,new String[]{"id","booth_id","sector","operator_nickname","parent_admin","issue_type","severity","status","revision","updated_at"},where,args,null,null,"id")){
            while(c.moveToNext())out.add(new BoothIssueAlert(c.getString(0),c.getString(1),c.getInt(2),c.getString(3),c.getString(4),BoothIssueAlert.Type.valueOf(c.getString(5)),BoothIssueAlert.Severity.valueOf(c.getString(6)),BoothIssueAlert.Status.valueOf(c.getString(7)),c.getInt(8),c.getLong(9)));
        }return out;
    }
    public boolean updateIssueStatus(String role,int scope,String issueId,int expected,long expectedUpdatedAt,BoothIssueAlert.Status next){
        // UI fixture scope only, not external authentication; only demo Admin can edit.
        if(!"ADMIN".equals(role)||!WarRoomDemo.visible(role,scope,scope)||issueId==null||expected<1||expectedUpdatedAt<=0||next==null)return false;
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        if(!issueId.matches("DEMO-ISSUE-"+scope+"-[12]")){
            try{
                ContentValues denied=new ContentValues();denied.put("actor_nickname","DEMO-ADMIN-"+scope);denied.put("sector",scope);denied.put("reason","SCOPE_DENIED");denied.put("logged_at",System.currentTimeMillis());
                db.insertOrThrow(DENIAL,null,denied);db.setTransactionSuccessful();return false;
            }finally{db.endTransaction();}
        }
        try{
            BoothIssueAlert.Status old;int observed;long observedAt;
            try(Cursor c=db.rawQuery("SELECT status,revision,updated_at FROM "+ISSUE+" WHERE id=? AND sector=?",new String[]{issueId,Integer.toString(scope)})){
                if(!c.moveToFirst())return false;
                old=BoothIssueAlert.Status.valueOf(c.getString(0));observed=c.getInt(1);observedAt=c.getLong(2);
            }
            if(observed!=expected||observedAt!=expectedUpdatedAt||!BoothIssueAlert.transitionAllowed(old,next)){
                appendConflict(db,issueId,"DEMO-ADMIN-"+scope,observed!=expected||observedAt!=expectedUpdatedAt?"STALE_EDIT":"INVALID_TRANSITION",expected,observed,expectedUpdatedAt,observedAt);
                db.setTransactionSuccessful();return false;
            }
            long now=Math.max(System.currentTimeMillis(),observedAt+1);ContentValues v=new ContentValues();v.put("status",next.name());v.put("revision",expected+1);v.put("updated_at",now);v.put("synced",0);
            if(db.update(ISSUE,v,"id=? AND sector=? AND revision=? AND updated_at=?",new String[]{issueId,Integer.toString(scope),Integer.toString(expected),Long.toString(expectedUpdatedAt)})!=1)return false;
            appendAudit(db,issueId,"DEMO-ADMIN-"+scope,old.name(),next.name(),expected+1,now);
            db.setTransactionSuccessful();return true;
        }finally{db.endTransaction();}
    }
    private static void appendConflict(SQLiteDatabase db,String issue,String actor,String reason,int expected,int observed,long wantAt,long observedAt){
        ContentValues v=new ContentValues();v.put("issue_id",issue);v.put("actor_nickname",actor);v.put("reason",reason);v.put("expected_revision",expected);v.put("observed_revision",observed);v.put("expected_updated_at",wantAt);v.put("observed_updated_at",observedAt);v.put("logged_at",System.currentTimeMillis());db.insertOrThrow(CONFLICT,null,v);
    }
    private static void appendAudit(SQLiteDatabase db,String issue,String actor,String old,String next,int revision,long ts){
        ContentValues v=new ContentValues();v.put("issue_id",issue);v.put("actor_nickname",actor);if(old==null)v.putNull("old_status");else v.put("old_status",old);v.put("new_status",next);v.put("revision",revision);v.put("updated_at",ts);db.insertOrThrow(AUDIT,null,v);
    }
}
