package com.boothmitra.pro.ui.master;

import com.boothmitra.pro.workspace.*;
import com.boothmitra.pro.*;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.os.Build;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.view.Gravity;
import android.graphics.Typeface;
import com.boothmitra.pro.BuildConfig;
import com.boothmitra.pro.DemoBoundary;
import com.boothmitra.pro.EntryLanguage;
import com.boothmitra.pro.R;

/** Master demo diagnostics: no credentials, personal records, external requests or DB writes. */
public final class MasterDiagnosticsPreviewActivity extends Activity {
    public static final String ROLE="fixture_role",MODE="diagnostic_mode",APP="APP",LOGIN="LOGIN";
    private static final int BLUE=0xff153781,GOLD=0xffF4D575,INK=0xff253653;
    private LinearLayout body;
    private String mode;
    private TextView dbStatus, checked;
    private int generation=0;
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        DemoBoundary.requireIsolated(BuildConfig.DEMO_ONLY,BuildConfig.LIVE_BACKEND_ENABLED);
        mode=getIntent().getStringExtra(MODE);
        if(!"MASTER_ADMIN".equals(getIntent().getStringExtra(ROLE))||(!APP.equals(mode)&&!LOGIN.equals(mode))){finish();return;}
        render();
    }
    @Override protected void onDestroy(){generation++;super.onDestroy();}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView text(String value,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,Typeface.BOLD);
        t.setPadding(dp(12),dp(10),dp(12),dp(10));body.addView(t);return t;
    }
    private TextView card(String header,String status){
        TextView t=text(header+"\n"+status,15,INK,false);
        t.setBackgroundResource(R.drawable.login_card);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(10);t.setLayoutParams(p);return t;
    }
    private void button(String title,Runnable action){
        Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextColor(0xffffffff);
        b.setBackgroundResource(R.drawable.login_primary);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(50));p.topMargin=dp(12);body.addView(b,p);b.setOnClickListener(v->action.run());
    }
    private void render(){
        generation++;ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setFitsSystemWindows(true);
        body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(18),dp(18),dp(18),dp(18));body.setBackgroundColor(0xffF1F5FC);
        scroll.addView(body);
        TextView banner=text("Booth Mitra Pro\nMASTER ADMIN • DEMO",22,GOLD,true);
        banner.setBackgroundColor(BLUE);banner.setGravity(Gravity.CENTER);
        text(APP.equals(mode)?"App Diagnostic":"Login Diagnostic",23,BLUE,true);
        text("Read-only checks • केवल स्थानीय डेमो",12,0xff76500C,true);
        if(APP.equals(mode))app();else login();
        checked=text("Last checked: "+new java.text.SimpleDateFormat("HH:mm:ss",java.util.Locale.ROOT).format(new java.util.Date()),12,0xff56647D,false);
        button("Refresh checks",()->render());button("वापस",()->finish());setContentView(scroll);
        if(APP.equals(mode))checkDb();
    }
    private void app(){
        card("App version",BuildConfig.VERSION_NAME+" • "+getPackageName());
        card("Android version","API "+Build.VERSION.SDK_INT);
        card("Network connectivity",networkStatus());
        dbStatus=card("SQLite centre catalogue","Checking read-only demo database…");
        card("Cloud sync / Backup","Backend: OFFLINE / not configured\nBackup restore: NOT TESTED");
        card("Printer","NOT TESTED • physical print not verified");
        button("Open existing Printer Test",()->{
            android.content.SharedPreferences flags=getSharedPreferences("fixture_features",MODE_PRIVATE);
            if(com.boothmitra.pro.DemoFeatures.allows(com.boothmitra.pro.ProWorkspace.Role.MASTER_ADMIN,com.boothmitra.pro.DemoFeatures.Feature.PRINT,
                flags.getBoolean(com.boothmitra.pro.DemoFeatures.key(com.boothmitra.pro.ProWorkspace.Role.MASTER_ADMIN,com.boothmitra.pro.DemoFeatures.Feature.PRINT),true))){
                startActivity(new Intent(this,com.boothmitra.pro.ui.shared.print.PrinterTestActivity.class));
            }
        });
        card("Maps / QR / OCR","Demo modules • device tests pending");
    }
    private void login(){
        String lang=getSharedPreferences("pro_entry_preferences",MODE_PRIVATE).getString("language","");
        card("App language",EntryLanguage.selected(lang)?("hi".equals(lang)?"हिंदी":"English"):"NOT SELECTED");
        card("Phone screen lock",screenLockStatus());
        card("Email / Mobile login","DEMO UI • live provider not configured");
        card("QR login","Preview only • no token or camera authorization");
        card("OTP verification / Forgot Password","DEMO ONLY • no OTP sent; no real reset");
        card("Session / Account","No authenticated session; no device unlock granted");
        card("Server authentication","OFFLINE / NOT CONFIGURED • no live credential test");
    }
    private String networkStatus(){
        try{
            ConnectivityManager cm=(ConnectivityManager)getSystemService(Context.CONNECTIVITY_SERVICE);
            if(cm==null)return "UNKNOWN";
            NetworkCapabilities caps=cm.getNetworkCapabilities(cm.getActiveNetwork());
            if(caps==null)return "OFFLINE • no active network";
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)?
                "CONNECTED • internet validated by Android, backend not tested":"NETWORK PRESENT • internet not validated";
        }catch(RuntimeException e){return "UNKNOWN • status unavailable";}
    }
    private String screenLockStatus(){
        try{
            KeyguardManager km=(KeyguardManager)getSystemService(Context.KEYGUARD_SERVICE);
            if(km==null)return "UNKNOWN";
            return km.isDeviceSecure()?"CONFIGURED • device screen lock exists; no authentication performed":
                "NOT CONFIGURED • normal login required";
        }catch(RuntimeException e){return "UNKNOWN • status unavailable";}
    }
    private void checkDb(){
        final int run=generation;
        final java.io.File file=getDatabasePath("booth_mitra_pro_public_centres.db");
        new Thread(()->{
            String result;
            if(!file.isFile()){result="NOT PRESENT • diagnostic never creates a DB";}
            else {
                // Open only the known demo catalogue with read-only flags; no SQLiteOpenHelper migration.
                try(SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY)){
                    boolean ok=false;
                    try(Cursor c=db.rawQuery("PRAGMA quick_check(1)",null)){ok=c.moveToFirst()&&"ok".equalsIgnoreCase(c.getString(0));}
                    result="Schema v"+db.getVersion()+" • integrity "+(ok?"OK":"REVIEW REQUIRED");
                    try(Cursor count=db.rawQuery("SELECT COUNT(*) FROM centre_sync_queue_v4 WHERE synced=0",null)){
                        result+="\nPending demo queue: "+(count.moveToFirst()?count.getInt(0):0);
                    }catch(RuntimeException e){result+="\nQueue count: UNKNOWN";}
                }catch(RuntimeException e){result="CHECK UNAVAILABLE • existing data unchanged";}
            }
            final String status=result;
            runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()&&run==generation){dbStatus.setText("SQLite centre catalogue\n"+status);}});
        },"demo-readonly-diagnostic").start();
    }
}
