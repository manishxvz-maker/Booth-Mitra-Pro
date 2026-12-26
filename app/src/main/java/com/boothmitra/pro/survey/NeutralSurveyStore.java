package com.boothmitra.pro.survey;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import java.util.*;

/** Independent local demo store. Append-only revisions and responses; never accesses a legacy database/queue. */
final class NeutralSurveyStore extends SQLiteOpenHelper {
    NeutralSurveyStore(Context context){super(context.getApplicationContext(),"booth_pro_neutral_survey_v1.db",null,4);}
    @Override public void onConfigure(SQLiteDatabase db){super.onConfigure(db);db.setForeignKeyConstraintsEnabled(true);}
    @Override public void onCreate(SQLiteDatabase db){
        db.execSQL("CREATE TABLE form_revisions(workspace_id TEXT NOT NULL,revision INTEGER NOT NULL CHECK(revision>0),PRIMARY KEY(workspace_id,revision))");
        db.execSQL("CREATE TABLE questions(workspace_id TEXT NOT NULL,revision INTEGER NOT NULL,prompt TEXT NOT NULL,position INTEGER NOT NULL,kind TEXT NOT NULL,required INTEGER NOT NULL CHECK(required IN (0,1)),PRIMARY KEY(workspace_id,revision,prompt),FOREIGN KEY(workspace_id,revision) REFERENCES form_revisions(workspace_id,revision))");
        db.execSQL("CREATE TABLE question_choices(workspace_id TEXT NOT NULL,revision INTEGER NOT NULL,prompt TEXT NOT NULL,choice INTEGER NOT NULL,PRIMARY KEY(workspace_id,revision,prompt,choice),FOREIGN KEY(workspace_id,revision,prompt) REFERENCES questions(workspace_id,revision,prompt))");
        db.execSQL("CREATE TABLE anonymous_responses(id INTEGER PRIMARY KEY AUTOINCREMENT,workspace_id TEXT NOT NULL,revision INTEGER NOT NULL,UNIQUE(id,workspace_id,revision),FOREIGN KEY(workspace_id,revision) REFERENCES form_revisions(workspace_id,revision))");
        db.execSQL("CREATE TABLE answers(response_id INTEGER NOT NULL,workspace_id TEXT NOT NULL,revision INTEGER NOT NULL,prompt TEXT NOT NULL,choice INTEGER NOT NULL,PRIMARY KEY(response_id,prompt,choice),FOREIGN KEY(response_id,workspace_id,revision) REFERENCES anonymous_responses(id,workspace_id,revision),FOREIGN KEY(workspace_id,revision,prompt,choice) REFERENCES question_choices(workspace_id,revision,prompt,choice))");
        com.boothmitra.pro.db.SyncQueueHelper.prepareV4(db);
    }
    @Override public void onUpgrade(SQLiteDatabase db,int oldVersion,int newVersion){if(oldVersion<1||oldVersion>=4||newVersion!=4)throw new IllegalStateException("Unsupported neutral survey migration; existing data retained");com.boothmitra.pro.db.SyncQueueHelper.prepareV4(db);}
    NeutralForm open(String workspace){
        NeutralForm.checkWorkspace(workspace);
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{
            int n=latest(db,workspace);
            if(n==0){append(db,NeutralForm.initial(workspace));n=1;}
            NeutralForm out=load(db,workspace,n);db.setTransactionSuccessful();return out;
        }finally{db.endTransaction();}
    }
    NeutralForm load(String workspace,int revision){
        NeutralForm.checkWorkspace(workspace);return load(getReadableDatabase(),workspace,revision);
    }
    int latest(String workspace){NeutralForm.checkWorkspace(workspace);return latest(getReadableDatabase(),workspace);}
    NeutralForm saveRevision(String workspace,int expected,List<NeutralForm.Question> questions,boolean configurePreview){
        NeutralForm.checkWorkspace(workspace);if(!configurePreview)throw new SecurityException("Fixture configure disabled");
        if(expected<1||expected==Integer.MAX_VALUE)throw new IllegalArgumentException("Invalid revision");
        NeutralForm next=new NeutralForm(workspace,expected+1,questions);
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{if(latest(db,workspace)!=expected)throw new IllegalStateException("Form changed; reload");
            append(db,next);db.setTransactionSuccessful();return next;
        }finally{db.endTransaction();}
    }
    void saveResponse(NeutralForm pinned,Map<NeutralForm.Prompt,? extends Collection<Integer>> input,boolean answerPreview){
        if(!answerPreview)throw new SecurityException("Fixture answer disabled");
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{
            // Load the exact persisted revision, not untrusted activity/dialog state.
            NeutralForm stored=load(db,pinned.workspace,pinned.revision);
            Map<NeutralForm.Prompt,List<Integer>> checked=stored.checkedAnswers(input);
            ContentValues r=revisionValues(stored);long id=db.insertOrThrow("anonymous_responses",null,r);
            for(Map.Entry<NeutralForm.Prompt,List<Integer>> e:checked.entrySet())for(int choice:e.getValue()){
                ContentValues v=revisionValues(stored);v.put("response_id",id);v.put("prompt",e.getKey().name());v.put("choice",choice);
                db.insertOrThrow("answers",null,v);
            }
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    long queueAggregatePreview(String workspace,int revision,boolean configurePreview){
        if(!configurePreview)throw new SecurityException("Fixture aggregate permission denied");
        NeutralForm form=load(workspace,revision);SQLiteDatabase db=getWritableDatabase();int count;
        try(Cursor c=db.rawQuery("SELECT COUNT(*) FROM anonymous_responses WHERE workspace_id=? AND revision=?",new String[]{form.workspace,String.valueOf(form.revision)})){
            c.moveToFirst();count=c.getInt(0);
        }
        return com.boothmitra.pro.db.SyncQueueHelper.saveSurveyAndQueueSync(db,form.workspace,form.revision,count,"ADMIN");
    }
    /** Aggregate only; no raw response IDs, clocks or identity are returned. */
    String totals(NeutralForm form){
        SQLiteDatabase db=getReadableDatabase();String[] scope={form.workspace,String.valueOf(form.revision)};
        StringBuilder b=new StringBuilder();
        try(Cursor c=db.rawQuery("SELECT COUNT(*) FROM anonymous_responses WHERE workspace_id=? AND revision=?",scope)){
            c.moveToFirst();b.append("कुल अनाम प्रतिक्रियाएँ: ").append(c.getInt(0)).append("\n");
        }
        for(NeutralForm.Question q:form.questions){b.append("\n").append(q.prompt.label).append("\n");
            for(int choice:q.choices){
                try(Cursor c=db.rawQuery("SELECT COUNT(*) FROM answers WHERE workspace_id=? AND revision=? AND prompt=? AND choice=?",
                        new String[]{scope[0],scope[1],q.prompt.name(),String.valueOf(choice)})){
                    c.moveToFirst();b.append(q.prompt.options().get(choice)).append(": ").append(c.getInt(0)).append("\n");
                }
            }
        }
        return b.toString();
    }
    private static ContentValues revisionValues(NeutralForm form){ContentValues v=new ContentValues();v.put("workspace_id",form.workspace);v.put("revision",form.revision);return v;}
    private static int latest(SQLiteDatabase db,String workspace){
        try(Cursor c=db.rawQuery("SELECT COALESCE(MAX(revision),0) FROM form_revisions WHERE workspace_id=?",new String[]{workspace})){c.moveToFirst();return c.getInt(0);}
    }
    private static void append(SQLiteDatabase db,NeutralForm form){
        db.insertOrThrow("form_revisions",null,revisionValues(form));int position=0;
        for(NeutralForm.Question q:form.questions){ContentValues v=revisionValues(form);v.put("prompt",q.prompt.name());v.put("position",position++);v.put("kind",q.kind.name());v.put("required",q.required?1:0);db.insertOrThrow("questions",null,v);
            for(int choice:q.choices){ContentValues c=revisionValues(form);c.put("prompt",q.prompt.name());c.put("choice",choice);db.insertOrThrow("question_choices",null,c);}
        }
    }
    private static NeutralForm load(SQLiteDatabase db,String workspace,int revision){
        NeutralForm.checkWorkspace(workspace);List<NeutralForm.Question> qs=new ArrayList<>();String n=String.valueOf(revision);
        try(Cursor c=db.rawQuery("SELECT prompt,kind,required FROM questions WHERE workspace_id=? AND revision=? ORDER BY position",new String[]{workspace,n})){
            while(c.moveToNext()){String key=c.getString(0);List<Integer> choices=new ArrayList<>();
                try(Cursor k=db.rawQuery("SELECT choice FROM question_choices WHERE workspace_id=? AND revision=? AND prompt=? ORDER BY choice",new String[]{workspace,n,key})){while(k.moveToNext())choices.add(k.getInt(0));}
                qs.add(new NeutralForm.Question(NeutralForm.Prompt.valueOf(key),NeutralForm.Kind.valueOf(c.getString(1)),c.getInt(2)==1,choices));
            }
        }
        return new NeutralForm(workspace,revision,qs);
    }
}
