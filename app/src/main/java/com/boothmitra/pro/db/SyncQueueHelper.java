package com.boothmitra.pro.db;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;

/**
 * Opt-in neutral aggregate adapter. No voter/profile data, raw queue reader,
 * generic payload API, or uploader. Only the separate neutral survey DB uses it.
 */
public final class SyncQueueHelper {
    static final String SURVEY="survey_responses", QUEUE="sync_queue", AUDIT="vote_audit_log";
    private SyncQueueHelper(){}
    public static Set<String> getExistingColumns(SQLiteDatabase db,String table){
        if(!Arrays.asList(SURVEY,QUEUE,AUDIT).contains(table))throw new IllegalArgumentException("Unknown table");
        Set<String> columns=new HashSet<>();
        try(Cursor c=db.rawQuery("PRAGMA table_info("+table+")",null)){
            while(c.moveToNext())columns.add(c.getString(1).toLowerCase(Locale.ROOT));
        }
        return columns;
    }
    private static void addIfMissing(SQLiteDatabase db,String table,String column,String definition){
        if(!getExistingColumns(db,table).contains(column))db.execSQL("ALTER TABLE "+table+" ADD COLUMN "+column+" "+definition);
    }
    /** Must be called inside SQLiteOpenHelper's creation/migration transaction. */
    public static void prepareV4(SQLiteDatabase db){
        if(!db.inTransaction())throw new IllegalStateException("Migration must be transactional");
        db.execSQL("CREATE TABLE IF NOT EXISTS survey_responses (id INTEGER PRIMARY KEY AUTOINCREMENT,neutral_event_id TEXT,workspace_id TEXT,booth_id TEXT,form_revision INTEGER,response_count INTEGER,operator_nickname TEXT,role TEXT,updated_at INTEGER)");
        db.execSQL("CREATE TABLE IF NOT EXISTS sync_queue (id INTEGER PRIMARY KEY AUTOINCREMENT,event_type TEXT NOT NULL,payload_json TEXT NOT NULL,created_at INTEGER NOT NULL,synced INTEGER NOT NULL DEFAULT 0,neutral_event_id TEXT)");
        db.execSQL("CREATE TABLE IF NOT EXISTS vote_audit_log (id INTEGER PRIMARY KEY AUTOINCREMENT,neutral_event_id TEXT,booth_id TEXT,action_type TEXT,operator_nickname TEXT,role TEXT,updated_at INTEGER)");
        for(String table:new String[]{SURVEY,QUEUE,AUDIT})addIfMissing(db,table,"neutral_event_id","TEXT");
        addIfMissing(db,SURVEY,"workspace_id","TEXT");addIfMissing(db,SURVEY,"booth_id","TEXT");
        addIfMissing(db,SURVEY,"form_revision","INTEGER");addIfMissing(db,SURVEY,"response_count","INTEGER");
        for(String table:new String[]{SURVEY,AUDIT}){
            addIfMissing(db,table,"operator_nickname","TEXT");addIfMissing(db,table,"role","TEXT");addIfMissing(db,table,"updated_at","INTEGER");
        }
        addIfMissing(db,AUDIT,"booth_id","TEXT");addIfMissing(db,AUDIT,"action_type","TEXT");
        // Unknown/hybrid layouts remain untouched and fail closed on attempted append.
        for(String table:new String[]{SURVEY,QUEUE,AUDIT}){
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_neutral_event_"+table+" ON "+table+"(neutral_event_id)");
            requireOwnedIndex(db,table);
        }
    }
    /** IF NOT EXISTS alone can silently accept an unrelated index name. */
    private static void requireOwnedIndex(SQLiteDatabase db,String table){
        String index="idx_neutral_event_"+table;
        boolean unique=false;
        try(Cursor c=db.rawQuery("PRAGMA index_list("+table+")",null)){
            while(c.moveToNext())if(index.equals(c.getString(1))&&c.getInt(2)==1&&c.getInt(4)==0){unique=true;break;}
        }
        if(!unique)throw new IllegalStateException("Neutral ownership index missing or ambiguous");
        try(Cursor c=db.rawQuery("PRAGMA index_info("+index+")",null)){
            if(!c.moveToFirst()||!"neutral_event_id".equalsIgnoreCase(c.getString(2))||c.moveToNext())
                throw new IllegalStateException("Wrong neutral ownership index columns");
        }
    }
    private static ContentValues androidValues(Map<String,Object> raw){
        ContentValues out=new ContentValues();
        for(Map.Entry<String,Object> e:raw.entrySet()){
            Object value=e.getValue();
            if(value instanceof Integer)out.put(e.getKey(),(Integer)value);
            else if(value instanceof Long)out.put(e.getKey(),(Long)value);
            else if(value instanceof String)out.put(e.getKey(),(String)value);
            else throw new IllegalArgumentException("Invalid queue value");
        }
        return out;
    }
    private static long checkedInsert(SQLiteDatabase db,String table,ContentValues values){
        long row=db.insert(table,null,values);
        if(row==-1L)throw new android.database.sqlite.SQLiteException("Insert failed for "+table);
        return row;
    }
    private static ContentValues auditFields(String id,String booth,String role,long now){
        ContentValues row=new ContentValues();row.put("neutral_event_id",id);row.put("booth_id",booth);
        row.put("operator_nickname","DEMO-"+role);row.put("role",role);row.put("updated_at",now);return row;
    }
    public static long saveSurveyAndQueueSync(SQLiteDatabase db,String workspace,int formRevision,int responseCount,String role){
        if(!Arrays.asList("A","B","C").contains(workspace)||formRevision<1||responseCount<0||responseCount>100000)
            throw new IllegalArgumentException("Invalid neutral fixture aggregate");
        if(!Arrays.asList("MASTER_ADMIN","CANDIDATE","ADMIN").contains(role))throw new SecurityException("Fixture aggregate export denied");
        // Never pass a person ID, voter row, free text, contact, exact location, preference or arbitrary JSON.
        String id=UUID.randomUUID().toString(), booth="DEMO-PUBLIC-"+workspace;
        long now=System.currentTimeMillis();
        String payload="{\"kind\":\"neutral_aggregate\",\"event_id\":\""+id+"\",\"workspace\":\""+workspace+"\",\"booth_id\":\""+booth+"\",\"form_revision\":"+formRevision+",\"response_count\":"+responseCount+"}";
        db.beginTransaction();
        try{
            for(String table:new String[]{SURVEY,QUEUE,AUDIT})requireOwnedIndex(db,table);
            QueueLayout layout=new QueueLayout(getExistingColumns(db,QUEUE));
            ContentValues survey=auditFields(id,booth,role,now);
            survey.put("workspace_id",workspace);survey.put("form_revision",formRevision);survey.put("response_count",responseCount);
            long row=checkedInsert(db,SURVEY,survey);
            checkedInsert(db,QUEUE,androidValues(layout.pending(id,payload,booth,"DEMO-"+role,role,now)));
            ContentValues audit=auditFields(id,booth,role,now);audit.put("action_type","NEUTRAL_AGGREGATE_SAVE");
            if(getExistingColumns(db,AUDIT).contains("timestamp"))audit.put("timestamp",now);
            checkedInsert(db,AUDIT,audit);
            db.setTransactionSuccessful();return row;
        }finally{db.endTransaction();}
    }
    /** Local fixture acknowledgement adapter. No network caller; never touches non-owned rows. */
    public static boolean markConfirmedFixtureEvent(SQLiteDatabase db,String neutralId){
        QueueLayout.requireEventId(neutralId);
        db.beginTransaction();
        try{
            for(String table:new String[]{SURVEY,QUEUE,AUDIT})requireOwnedIndex(db,table);
            // Cross-check the adapter's complete atomic triplet before acknowledging.
            // A queue marker alone does not establish ownership.
            try(Cursor c=db.rawQuery("SELECT COUNT(*) FROM survey_responses s JOIN vote_audit_log a ON a.neutral_event_id=s.neutral_event_id AND a.booth_id=s.booth_id AND a.role=s.role AND a.operator_nickname=s.operator_nickname AND a.updated_at=s.updated_at WHERE s.neutral_event_id=? AND a.action_type='NEUTRAL_AGGREGATE_SAVE' AND s.workspace_id IN ('A','B','C') AND s.booth_id='DEMO-PUBLIC-'||s.workspace_id",new String[]{neutralId})){
                if(!c.moveToFirst()||c.getLong(0)!=1L)return false;
            }
            QueueLayout layout=new QueueLayout(getExistingColumns(db,QUEUE));
            int updated=db.update(QUEUE,androidValues(layout.acknowledged(System.currentTimeMillis())),layout.ownedPendingWhere(),new String[]{neutralId,QueueLayout.EVENT_TYPE});
            if(updated!=1)return false;
            db.setTransactionSuccessful();return true;
        }finally{db.endTransaction();}
    }
}
