package com.boothmitra.pro.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import com.boothmitra.pro.ProWorkspace;
import java.util.List;

/** Isolated public-centre demo catalogue, not a personal voter table or live election database. */
public final class VoterDatabaseHelper extends SQLiteOpenHelper {
    private static final String TABLE="centre_catalogue";
    private static final int DB_VERSION=2;
    private static final String WHERE="state=? AND election=? AND lok_sabha=? AND vidhan_sabha=? AND sector=? AND part=?";
    public VoterDatabaseHelper(Context context) {
        super(context.getApplicationContext(),"booth_mitra_pro_public_centres.db",null,DB_VERSION);
    }
    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE "+TABLE+"(state TEXT NOT NULL,election TEXT NOT NULL,lok_sabha TEXT NOT NULL,vidhan_sabha TEXT NOT NULL,sector TEXT NOT NULL,part INTEGER NOT NULL CHECK(part>0),centre TEXT NOT NULL,latitude REAL CHECK(latitude BETWEEN -90 AND 90),longitude REAL CHECK(longitude BETWEEN -180 AND 180),PRIMARY KEY(state,election,lok_sabha,vidhan_sabha,sector,part))");
    }
    @Override public void onUpgrade(SQLiteDatabase db,int oldVersion,int newVersion) {
        if(oldVersion==1 && newVersion==2) {
            addIfMissing(db,"latitude","REAL CHECK(latitude BETWEEN -90 AND 90)");
            addIfMissing(db,"longitude","REAL CHECK(longitude BETWEEN -180 AND 180)");
        } else if(oldVersion!=newVersion) throw new IllegalStateException("Unsupported database migration; no data removed");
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
    public String location(ProWorkspace.Role role,ProWorkspace.Centre c) {
        if(c==null||!ProWorkspace.allowedDemo(role,c))return "कोई अनुमत केंद्र नहीं";
        try(Cursor cursor=getReadableDatabase().query(TABLE,new String[]{"latitude","longitude"},WHERE,key(c),null,null,null)){
            if(cursor.moveToFirst()&&!cursor.isNull(0)&&!cursor.isNull(1))return cursor.getDouble(0)+", "+cursor.getDouble(1);
            return "लोकेशन अभी उपलब्ध नहीं";
        }
    }
    public void savePin(ProWorkspace.Role role,ProWorkspace.Centre c,double lat,double lng) {
        if(c==null||!ProWorkspace.canPreviewImport(role)||!ProWorkspace.allowedDemo(role,c))throw new SecurityException("Not authorized");
        if(!Double.isFinite(lat)||!Double.isFinite(lng)||lat< -90||lat>90||lng< -180||lng>180)throw new IllegalArgumentException("Invalid coordinate");
        ContentValues v=new ContentValues();v.put("latitude",lat);v.put("longitude",lng);
        if(getWritableDatabase().update(TABLE,v,WHERE,key(c))!=1)throw new IllegalStateException("Centre missing");
    }
}
