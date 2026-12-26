package com.boothmitra.pro.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import com.boothmitra.pro.ProWorkspace;
import java.util.List;
import java.util.ArrayList;
import java.util.UUID;
import com.boothmitra.pro.FacilitySurvey;

/** Isolated public-centre demo catalogue, not a personal voter table or live election database. */
public final class VoterDatabaseHelper extends SQLiteOpenHelper {
    private static final String TABLE="centre_catalogue";
    private static final int DB_VERSION=4;
    private static final String WHERE="state=? AND election=? AND lok_sabha=? AND vidhan_sabha=? AND sector=? AND part=?";
    public VoterDatabaseHelper(Context context) {
        super(context.getApplicationContext(),"booth_mitra_pro_public_centres.db",null,DB_VERSION);
    }
    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE "+TABLE+"(state TEXT NOT NULL,election TEXT NOT NULL,lok_sabha TEXT NOT NULL,vidhan_sabha TEXT NOT NULL,sector TEXT NOT NULL,part INTEGER NOT NULL CHECK(part>0),centre TEXT NOT NULL,latitude REAL CHECK(latitude BETWEEN -90 AND 90),longitude REAL CHECK(longitude BETWEEN -180 AND 180),photo_drive_link TEXT NOT NULL DEFAULT '',PRIMARY KEY(state,election,lok_sabha,vidhan_sabha,sector,part))");
        prepareV4(db);
    }
    @Override public void onUpgrade(SQLiteDatabase db,int oldVersion,int newVersion) {
        if(oldVersion<1||oldVersion>4||newVersion!=4||oldVersion>newVersion)throw new IllegalStateException("Unsupported migration");
        if(oldVersion<2) {
            addIfMissing(db,"latitude","REAL CHECK(latitude BETWEEN -90 AND 90)");
            addIfMissing(db,"longitude","REAL CHECK(longitude BETWEEN -180 AND 180)");
        }
        if(oldVersion<3) addIfMissing(db,"photo_drive_link","TEXT NOT NULL DEFAULT ''");
        if(oldVersion<4)prepareV4(db);
    }
    private void prepareV4(SQLiteDatabase db) {
        addIfMissing(db,"accuracy_m","REAL CHECK(accuracy_m>=0)");
        addIfMissing(db,"landmark","TEXT NOT NULL DEFAULT ''");
        db.execSQL("CREATE TABLE IF NOT EXISTS qa_document_reviews(id INTEGER PRIMARY KEY AUTOINCREMENT, reviewed_at INTEGER NOT NULL, slots TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS survey_responses_v4(id TEXT PRIMARY KEY, booth_id TEXT NOT NULL, facility_type TEXT NOT NULL, condition TEXT NOT NULL, ramp INTEGER NOT NULL CHECK(ramp IN (0,1)), water INTEGER NOT NULL CHECK(water IN (0,1)), signage INTEGER NOT NULL CHECK(signage IN (0,1)), operator_nickname TEXT NOT NULL, role TEXT NOT NULL, updated_at INTEGER NOT NULL)");
        // A dedicated queue avoids changing or assuming an unknown legacy sync_queue schema.
        db.execSQL("CREATE TABLE IF NOT EXISTS centre_sync_queue_v4(event_id TEXT PRIMARY KEY, response_id TEXT NOT NULL UNIQUE, booth_id TEXT NOT NULL, created_at INTEGER NOT NULL, synced INTEGER NOT NULL DEFAULT 0 CHECK(synced IN (0,1)), FOREIGN KEY(response_id) REFERENCES survey_responses_v4(id))");
        db.execSQL("CREATE TABLE IF NOT EXISTS centre_audit_v4(id INTEGER PRIMARY KEY AUTOINCREMENT, action TEXT NOT NULL, booth_id TEXT NOT NULL, operator_nickname TEXT NOT NULL, role TEXT NOT NULL, updated_at INTEGER NOT NULL)");
    }
    @Override public void onOpen(SQLiteDatabase db){
        super.onOpen(db);
        if(db.isReadOnly())return;
        db.execSQL("CREATE TABLE IF NOT EXISTS qa_scan_identity_v16(document_id TEXT PRIMARY KEY, review_id INTEGER NOT NULL UNIQUE, FOREIGN KEY(review_id) REFERENCES qa_document_reviews(id))");
        db.execSQL("CREATE TABLE IF NOT EXISTS qa_scan_attempt_v16(id INTEGER PRIMARY KEY AUTOINCREMENT, document_id TEXT NOT NULL, old_slots TEXT NOT NULL, proposed_slots TEXT NOT NULL, reason TEXT NOT NULL, role TEXT NOT NULL, operator_nickname TEXT NOT NULL, updated_at INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS facility_revision_audit_v16(id INTEGER PRIMARY KEY AUTOINCREMENT, booth_id TEXT NOT NULL, expected_id TEXT NOT NULL, observed_id TEXT NOT NULL, saved_id TEXT NOT NULL, reason TEXT NOT NULL, role TEXT NOT NULL, operator_nickname TEXT NOT NULL, updated_at INTEGER NOT NULL)");
        for(String table:new String[]{"qa_scan_attempt_v16","facility_revision_audit_v16"}){
            db.execSQL("CREATE TRIGGER IF NOT EXISTS "+table+"_no_update BEFORE UPDATE ON "+table+" BEGIN SELECT RAISE(ABORT,'append-only audit'); END");
            db.execSQL("CREATE TRIGGER IF NOT EXISTS "+table+"_no_delete BEFORE DELETE ON "+table+" BEGIN SELECT RAISE(ABORT,'append-only audit'); END");
        }
    }
    @Override public void onConfigure(SQLiteDatabase db) {super.onConfigure(db);db.setForeignKeyConstraintsEnabled(true);}
    public boolean saveFacilitySurvey(ProWorkspace.Role role, ProWorkspace.Centre c, int category,int condition,boolean ramp,boolean water,boolean signage,String expectedId){
        if(!FacilitySurvey.canEdit(role,c))throw new SecurityException("Not authorized");
        String type=FacilitySurvey.category(category),state=FacilitySurvey.condition(condition),id=UUID.randomUUID().toString();long now=System.currentTimeMillis();
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try {
            try(Cursor row=db.query(TABLE,new String[]{"centre"},WHERE,key(c),null,null,null)){
                if(!row.moveToFirst())throw new IllegalStateException("Centre missing");
            }
            String current=latestFacilityId(db,c);
            if(expectedId==null||!current.equals(expectedId)){
                revisionAudit(db,role,c,expectedId==null?"":expectedId,current,"","STALE_EDIT_REJECTED",now);db.setTransactionSuccessful();return false;
            }
            ContentValues values=new ContentValues();values.put("id",id);values.put("booth_id",c.key());values.put("facility_type",type);values.put("condition",state);
            values.put("ramp",ramp?1:0);values.put("water",water?1:0);values.put("signage",signage?1:0);values.put("updated_at",now);values.put("role",role.name());values.put("operator_nickname",FacilitySurvey.demoNickname(role));
            db.insertOrThrow("survey_responses_v4",null,values);
            ContentValues queue=new ContentValues();queue.put("event_id",UUID.randomUUID().toString());queue.put("response_id",id);queue.put("booth_id",c.key());queue.put("created_at",now);
            db.insertOrThrow("centre_sync_queue_v4",null,queue);
            audit(db,role,c.key(),"FACILITY_SURVEY",now);revisionAudit(db,role,c,expectedId,current,id,"APPENDED",now);db.setTransactionSuccessful();return true;
        }finally{db.endTransaction();}
    }
    public String latestFacilityId(ProWorkspace.Role role,ProWorkspace.Centre c){
        if(c==null||!ProWorkspace.allowedDemo(role,c))throw new SecurityException("Not authorized");
        return latestFacilityId(getReadableDatabase(),c);
    }
    private static String latestFacilityId(SQLiteDatabase db,ProWorkspace.Centre c){
        try(Cursor row=db.query("survey_responses_v4",new String[]{"id"},"booth_id=?",new String[]{c.key()},null,null,"rowid DESC","1")){return row.moveToFirst()?row.getString(0):"";}
    }
    private static void revisionAudit(SQLiteDatabase db,ProWorkspace.Role role,ProWorkspace.Centre c,String expected,String observed,String saved,String reason,long now){
        ContentValues v=new ContentValues();v.put("booth_id",c.key());v.put("expected_id",expected);v.put("observed_id",observed);v.put("saved_id",saved);v.put("reason",reason);v.put("role",role.name());v.put("operator_nickname",FacilitySurvey.demoNickname(role));v.put("updated_at",now);db.insertOrThrow("facility_revision_audit_v16",null,v);
    }
    private static void audit(SQLiteDatabase db,ProWorkspace.Role role,String booth,String action,long now){
        ContentValues v=new ContentValues();v.put("action",action);v.put("booth_id",booth);v.put("operator_nickname",FacilitySurvey.demoNickname(role));v.put("role",role.name());v.put("updated_at",now);db.insertOrThrow("centre_audit_v4",null,v);
    }
    public void recordCentreAction(ProWorkspace.Role role,ProWorkspace.Centre c,String action){
        if(c==null||!ProWorkspace.allowedDemo(role,c)||!("CENTRE_QR_OPEN".equals(action)||"CENTRE_SHARE_CHOOSER".equals(action)||"PUBLIC_PRESET_PDF_SAVED".equals(action)))throw new SecurityException("Not authorized");
        audit(getWritableDatabase(),role,c.key(),action,System.currentTimeMillis());
    }
    public String facilityHistory(ProWorkspace.Role role,ProWorkspace.Centre c){
        if(c==null||!ProWorkspace.allowedDemo(role,c))return "";
        StringBuilder b=new StringBuilder();
        try(Cursor row=getReadableDatabase().query("survey_responses_v4",new String[]{"facility_type","condition","ramp","water","signage","updated_at"},"booth_id=?",new String[]{c.key()},null,null,"updated_at DESC, rowid DESC","5")){
            while(row.moveToNext())b.append(row.getString(0)).append(" · ").append(row.getString(1)).append(" · ramp ").append(row.getInt(2)).append(" · water ").append(row.getInt(3)).append(" · signage ").append(row.getInt(4)).append(" · ").append(new java.util.Date(row.getLong(5))).append('\n');
        }
        return b.toString();
    }
    public int pendingFacilityCount(ProWorkspace.Role role,ProWorkspace.Centre c){
        if(c==null||!ProWorkspace.allowedDemo(role,c))return 0;
        try(Cursor row=getReadableDatabase().rawQuery("SELECT COUNT(*) FROM centre_sync_queue_v4 WHERE booth_id=? AND synced=0",new String[]{c.key()})){
            return row.moveToFirst()?row.getInt(0):0;
        }
    }
    public com.boothmitra.pro.backup.PublicFacilitySnapshot publicSnapshot(ProWorkspace.Role role){
        if(!ProWorkspace.canPreviewImport(role))throw new SecurityException("Not authorized");
        List<ProWorkspace.Centre> centres=ProWorkspace.visible(role,ProWorkspace.parsePreview(ProWorkspace.DEMO_CSV),"");
        List<com.boothmitra.pro.backup.PublicFacilitySnapshot.FacilityRecord> facilities=new ArrayList<>();
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{
            long now=System.currentTimeMillis();
            for(ProWorkspace.Centre c:centres){
                try(Cursor row=db.query("survey_responses_v4",new String[]{"facility_type","condition","ramp","water","signage","updated_at"},"booth_id=?",new String[]{c.key()},null,null,"rowid DESC","1")){
                    if(row.moveToFirst()){
                        int category=java.util.Arrays.asList(FacilitySurvey.CATEGORY).indexOf(row.getString(0)),condition=java.util.Arrays.asList(FacilitySurvey.CONDITION).indexOf(row.getString(1));
                        facilities.add(new com.boothmitra.pro.backup.PublicFacilitySnapshot.FacilityRecord(c,category,condition,row.getInt(2)==1,row.getInt(3)==1,row.getInt(4)==1,row.getLong(5)));
                    }
                }
            }
            var snapshot=com.boothmitra.pro.backup.PublicFacilitySnapshot.create(role,centres,facilities,now);db.setTransactionSuccessful();return snapshot;
        }finally{db.endTransaction();}
    }
    public String qaHistory(){
        StringBuilder result=new StringBuilder();
        try(Cursor c=getReadableDatabase().query("qa_document_reviews",new String[]{"reviewed_at","slots"},null,null,null,null,"id DESC","10")){
            while(c.moveToNext())result.append(new java.util.Date(c.getLong(0))).append(": ").append(c.getString(1).isEmpty()?"(0)":c.getString(1)).append('\n');
        }
        return result.toString();
    }
    public String landmark(ProWorkspace.Role role,ProWorkspace.Centre c){
        if(c==null||!ProWorkspace.allowedDemo(role,c))return "";
        try(Cursor row=getReadableDatabase().query(TABLE,new String[]{"landmark"},WHERE,key(c),null,null,null)){
            return row.moveToFirst()?row.getString(0):"";
        }
    }
    public boolean saveQaReview(ProWorkspace.Role role,String documentId,String slots) {
        if(!com.boothmitra.pro.DemoFeatures.base(role,com.boothmitra.pro.DemoFeatures.Feature.QA))throw new SecurityException("Not authorized");
        if(documentId==null||!(documentId.matches("legacy:[0-9a-f]{64}")||documentId.matches("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}")))throw new IllegalArgumentException("Bad QA ID");
        String normalized=com.boothmitra.pro.QaScan.normalize(slots);
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{
            String old=null;try(Cursor c=db.rawQuery("SELECT q.slots FROM qa_scan_identity_v16 i JOIN qa_document_reviews q ON i.review_id=q.id WHERE i.document_id=?",new String[]{documentId})){if(c.moveToFirst())old=c.getString(0);}
            long now=System.currentTimeMillis();
            ContentValues attempt=new ContentValues();attempt.put("document_id",documentId);attempt.put("old_slots",old==null?"":old);attempt.put("proposed_slots",normalized);attempt.put("updated_at",now);attempt.put("role",role.name());attempt.put("operator_nickname",FacilitySurvey.demoNickname(role));
            if(old!=null){attempt.put("reason",old.equals(normalized)?"DUPLICATE_DOCUMENT":"CONFLICT_REVIEW_REJECTED");db.insertOrThrow("qa_scan_attempt_v16",null,attempt);db.setTransactionSuccessful();return false;}
            ContentValues v=new ContentValues();v.put("reviewed_at",now);v.put("slots",normalized);
            long row=db.insertOrThrow("qa_document_reviews",null,v);ContentValues identity=new ContentValues();identity.put("document_id",documentId);identity.put("review_id",row);db.insertOrThrow("qa_scan_identity_v16",null,identity);
            attempt.put("reason","SAVED");db.insertOrThrow("qa_scan_attempt_v16",null,attempt);db.setTransactionSuccessful();return true;
        }finally{db.endTransaction();}
    }
    private void addIfMissing(SQLiteDatabase db,String column,String definition) {
        try(Cursor c=db.rawQuery("PRAGMA table_info("+TABLE+")",null)) {
            int idx=c.getColumnIndexOrThrow("name");
            while(c.moveToNext()) if(column.equals(c.getString(idx))) return;
        }
        db.execSQL("ALTER TABLE "+TABLE+" ADD COLUMN "+column+" "+definition);
    }
    private static String[] key(ProWorkspace.Centre c) {
        return new String[]{c.state,c.election,c.ls,c.vs,c.sector,String.valueOf(c.part)};
    }
    public void seedDemo() {
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try {
            for(ProWorkspace.Centre c:ProWorkspace.parsePreview(ProWorkspace.DEMO_CSV)) db.insertWithOnConflict(TABLE,null,values(c),SQLiteDatabase.CONFLICT_IGNORE);
            db.setTransactionSuccessful();
        } finally {db.endTransaction();}
    }
    private static ContentValues values(ProWorkspace.Centre c) {
        ContentValues v=new ContentValues();v.put("state",c.state);v.put("election",c.election);v.put("lok_sabha",c.ls);v.put("vidhan_sabha",c.vs);v.put("sector",c.sector);v.put("part",c.part);v.put("centre",c.name);return v;
    }
    public int savePreview(ProWorkspace.Role role,List<ProWorkspace.Centre> rows) {
        if(!ProWorkspace.canPreviewImport(role)||rows.isEmpty())throw new SecurityException("Not authorized");
        for(ProWorkspace.Centre c:rows)if(!ProWorkspace.allowedDemo(role,c))throw new SecurityException("Wrong scope");
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try {
            for(ProWorkspace.Centre c:rows) {
                ContentValues name=new ContentValues();name.put("centre",c.name);
                if(db.update(TABLE,name,WHERE,key(c))==0)db.insertOrThrow(TABLE,null,values(c));
                audit(db,role,c.key(),"CATALOGUE_IMPORT",System.currentTimeMillis());
            }
            visible(ProWorkspace.Role.MASTER_ADMIN,""); // Validate the complete bounded catalogue before committing.
            db.setTransactionSuccessful();return rows.size();
        } finally {db.endTransaction();}
    }
    public List<ProWorkspace.Centre> visible(ProWorkspace.Role role,String query) {
        StringBuilder csv=new StringBuilder(ProWorkspace.HEADER);
        try(Cursor c=getReadableDatabase().query(TABLE,new String[]{"state","election","lok_sabha","vidhan_sabha","sector","part","centre"},null,null,null,null,"state,election,lok_sabha,vidhan_sabha,sector,part")) {
            while(c.moveToNext()) {
                csv.append('\n');for(int i=0;i<7;i++){if(i>0)csv.append(',');csv.append(c.getString(i));}
            }
        }
        return ProWorkspace.visible(role,ProWorkspace.parsePreview(csv.toString()),query);
    }
    public String photo(ProWorkspace.Role role,ProWorkspace.Centre c) {
        if(c==null||!ProWorkspace.allowedDemo(role,c))return "";
        try(Cursor cursor=getReadableDatabase().query(TABLE,new String[]{"photo_drive_link"},WHERE,key(c),null,null,null)){
            return cursor.moveToFirst()?cursor.getString(0):"";
        }
    }
    public void savePhoto(ProWorkspace.Role role,ProWorkspace.Centre c,String uri) {
        if(c==null||!ProWorkspace.canPreviewImport(role)||!ProWorkspace.allowedDemo(role,c))throw new SecurityException("Not authorized");
        if(uri==null||!uri.startsWith("content://")||uri.length()>4096)throw new IllegalArgumentException("Only a selected document URI is allowed");
        ContentValues v=new ContentValues();v.put("photo_drive_link",uri);
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{if(db.update(TABLE,v,WHERE,key(c))!=1)throw new IllegalStateException("Centre missing");audit(db,role,c.key(),"PHOTO_REFERENCE_UPDATE",System.currentTimeMillis());db.setTransactionSuccessful();}finally{db.endTransaction();}
    }
    public String location(ProWorkspace.Role role,ProWorkspace.Centre c) {
        if(c==null||!ProWorkspace.allowedDemo(role,c))return "कोई अनुमत केंद्र नहीं";
        try(Cursor cursor=getReadableDatabase().query(TABLE,new String[]{"latitude","longitude"},WHERE,key(c),null,null,null)){
            if(cursor.moveToFirst()&&!cursor.isNull(0)&&!cursor.isNull(1))return cursor.getDouble(0)+", "+cursor.getDouble(1);
            return "लोकेशन अभी उपलब्ध नहीं";
        }
    }
    public void savePin(ProWorkspace.Role role,ProWorkspace.Centre c,double lat,double lng) {savePin(role,c,lat,lng,"",false);}
    public void savePin(ProWorkspace.Role role,ProWorkspace.Centre c,double lat,double lng,String landmark,boolean updateLandmark) {
        if(c==null||!ProWorkspace.canPreviewImport(role)||!ProWorkspace.allowedDemo(role,c))throw new SecurityException("Not authorized");
        if(!Double.isFinite(lat)||!Double.isFinite(lng)||lat< -90||lat>90||lng< -180||lng>180)throw new IllegalArgumentException("Invalid coordinate");
        ContentValues v=new ContentValues();v.put("latitude",lat);v.put("longitude",lng);v.putNull("accuracy_m");if(updateLandmark)v.put("landmark",FacilitySurvey.validLandmark(landmark));
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{if(db.update(TABLE,v,WHERE,key(c))!=1)throw new IllegalStateException("Centre missing");audit(db,role,c.key(),"PUBLIC_PIN_UPDATE",System.currentTimeMillis());db.setTransactionSuccessful();}finally{db.endTransaction();}
    }
}
