package com.boothmitra.pro.ui.entry;

import com.boothmitra.pro.*;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Isolated fictional preview. No camera, QR token, credential use, biometric prompt, or real contact collection. */
public final class QrLoginUiPreviewActivity extends Activity {
    public static final String MODE="preview_mode", ROLE="fixture_role", ENTRY="ENTRY", ISSUER="ISSUER", PROFILE="PROFILE";
    private static final int BLUE=0xff153781,GOLD=0xffF4D575,INK=0xff253653;
    private LinearLayout body;
    private String mode,stage="SCAN";
    private boolean sampleFilled,english;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable finishSplash=() -> { if(!isFinishing()&&!isDestroyed()){setResult(RESULT_OK);finish();} };
    @Override protected void attachBaseContext(Context base) {
        android.content.res.Configuration c=new android.content.res.Configuration(base.getResources().getConfiguration());
        c.setLocale(java.util.Locale.forLanguageTag(EntryLanguage.display(base.getSharedPreferences("pro_entry_preferences",MODE_PRIVATE).getString("language",""))));
        super.attachBaseContext(base.createConfigurationContext(c));
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        DemoBoundary.requireIsolated(BuildConfig.DEMO_ONLY,BuildConfig.LIVE_BACKEND_ENABLED);
        english="en".equals(getResources().getConfiguration().getLocales().get(0).getLanguage());
        mode=getIntent().getStringExtra(MODE);String role=getIntent().getStringExtra(ROLE);
        if(ISSUER.equals(mode)&&QrEntryPreviewRules.issuerPreview(role)){issuer();return;}
        if(PROFILE.equals(mode)&&QrEntryPreviewRules.profilePreview(role)){profile();return;}
        if(!ENTRY.equals(mode)){finish();return;}
        if(state!=null){stage=state.getString("stage","SCAN");sampleFilled=state.getBoolean("sample_filled");}
        if("DETAIL".equals(stage))details(); else if("SPLASH".equals(stage)&&sampleFilled)secondSplash(); else scan();
    }
    @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);state.putString("stage",stage);state.putBoolean("sample_filled",sampleFilled);}
    @Override protected void onDestroy(){handler.removeCallbacks(finishSplash);super.onDestroy();}
    private String l(String hi,String en){return english?en:hi;}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private void base(String title,String sub) {
        ScrollView s=new ScrollView(this);s.setFillViewport(true);s.setFitsSystemWindows(true);
        body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(22),dp(24),dp(22),dp(24));body.setBackgroundColor(0xffF1F5FC);s.addView(body);
        text("Booth Mitra Pro",24,BLUE,true);
        text("DEMO ONLY • "+l("कोई लाइव पहचान नहीं","No live identity"),12,0xff76500C,true);
        text(title,23,BLUE,true);text(sub,15,INK,false);setContentView(s);
    }
    private TextView text(String value,int size,int color,boolean bold){
        TextView v=new TextView(this);v.setText(value);v.setTextSize(size);v.setTextColor(color);if(bold)v.setTypeface(null,Typeface.BOLD);
        v.setPadding(0,dp(8),0,dp(8));body.addView(v);return v;
    }
    private void button(String label,Runnable action){
        Button b=new Button(this);b.setText(label);b.setTextColor(Color.WHITE);b.setTextAllCaps(false);b.setBackgroundResource(R.drawable.login_primary);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(54));p.topMargin=dp(12);body.addView(b,p);b.setOnClickListener(v->action.run());
    }
    private void placeholder(String value) {
        TextView v=new TextView(this);v.setText(value);v.setGravity(Gravity.CENTER);v.setTextColor(GOLD);v.setTextSize(17);
        GradientDrawable box=new GradientDrawable();box.setColor(0xff111B28);box.setCornerRadius(dp(18));box.setStroke(dp(2),GOLD);
        v.setBackground(box);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(220));p.topMargin=dp(14);p.bottomMargin=dp(8);body.addView(v,p);
    }
    private void scan(){
        stage="SCAN";sampleFilled=false;
        base(l("QR Login • कैमरा पूर्वावलोकन","QR login • camera preview"),l("Admin द्वारा जारी QR को फ्रेम में रखें।","Place the Admin-issued QR inside the frame."));
        placeholder(l("┌                  ┐\n\nCAMERA PREVIEW\nकैमरा अभी बंद है\n\n└                  ┘","┌                  ┐\n\nCAMERA PREVIEW\nCamera off in demo\n\n└                  ┘"));
        text(l("इस डेमो में कैमरा या वास्तविक QR नहीं पढ़ा जाता।","This demo does not access the camera or read a real QR."),13,INK,false);
        button(l("नमूना QR सफल मानकर आगे बढ़ें","Continue with fictional QR"),()->details());
        button(l("वापस","Back"),()->finish());
    }
    private void field(String label,String hint,String value){
        text(label,14,INK,true);
        EditText f=new EditText(this);f.setSingleLine(true);f.setEnabled(false);f.setSaveEnabled(false);
        f.setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_NO);f.setHint(hint);f.setText(value);
        f.setPadding(dp(14),0,dp(14),0);f.setBackgroundResource(R.drawable.login_field);body.addView(f,new LinearLayout.LayoutParams(-1,dp(52)));
    }
    private void details(){
        stage="DETAIL";
        base(l("Operator profile पूरा करें","Complete operator profile"),l("पहली बार QR के बाद नाम और मोबाइल आवश्यक हैं।","Name and mobile are required after the first QR login."));
        text(l("निर्धारित पहचान • Main Operator B1 / B2 (काल्पनिक)","Assigned identity • Main Operator B1 / B2 (fictional)"),16,BLUE,true);
        field(l("नाम *","Name *"),l("अपना नाम","Enter name"),sampleFilled?l("डेमो ऑपरेटर","Demo Operator"):"");
        field(l("मोबाइल नंबर *","Mobile number *"),l("10 अंकों का मोबाइल","10-digit mobile"),sampleFilled?"0000000000":"");
        text(l("केवल नमूना भरें; वास्तविक संपर्क नहीं लिया जाएगा।","Use only the fictional sample; real contact data is not collected."),13,INK,false);
        if(!sampleFilled)button(l("काल्पनिक नमूना भरें","Fill fictional sample"),()->{sampleFilled=true;details();});
        button(l("आगे बढ़ें • डेमो","Continue • demo"),()->{
            if(!sampleFilled||!QrEntryPreviewRules.sampleValid(l("डेमो ऑपरेटर","Demo Operator"),"0000000000")){
                Toast.makeText(this,l("पहले नमूना भरें","Fill the fictional sample first"),Toast.LENGTH_SHORT).show();return;
            }
            if(QrEntryPreviewRules.showSecondSplash("MAIN_OPERATOR"))secondSplash();else{setResult(RESULT_OK);finish();}
        });
        button(l("रद्द करें","Cancel"),()->finish());
    }
    private void secondSplash(){
        stage="SPLASH";
        base(l("दूसरा Splash • Workspace","Second splash • workspace"),l("Main Operator B1 / B2 — डेमो स्वागत स्क्रीन","Main Operator B1 / B2 — demo welcome"));
        placeholder(l("BM\n\nस्वागत है\nWorkspace branding preview","BM\n\nWelcome\nWorkspace branding preview"));
        text(l("फोन Screen Lock से अगली बार केवल वैध session पर खुल सकेगा।","Phone screen lock is available later only for a valid session."),14,INK,false);
        text(l("डेमो मुख्य स्क्रीन खुल रही है…","Opening the demo home…"),14,BLUE,true);
        handler.removeCallbacks(finishSplash);handler.postDelayed(finishSplash,1200L);
    }
    private void issuer(){
        base(l("Admin • QR जारी करें","Admin • Issue QR"),l("असली QR जारी नहीं होगा। केवल फ़ॉर्म preview।","No real invitation is generated. Form preview only."));
        text(l("Assigned booth (read only fixture)","Assigned booth (read-only fixture)"),14,INK,true);
        field("Booth / Part","B1","B1 / B2");
        field(l("भूमिका","Role"),"Main Operator","Main Operator");
        field(l("अनुमत devices","Allowed devices"),"1","1 (demo)");
        text(l("वास्तविक QR server से सीमित अवधि, एक बार उपयोग और role/scope सत्यापन के साथ बनेगा।","Live QR must be server-issued, time-limited, single-use and scope-verified."),13,INK,false);
        button(l("जारी करने का नमूना देखें","Preview issuance"),()->new android.app.AlertDialog.Builder(this)
                .setTitle("DEMO").setMessage(l("QR जारी नहीं किया गया। कोई token नहीं बना।","No QR was issued. No token was created.")).setPositiveButton("OK",null).show());
        button(l("बंद करें","Close"),()->finish());
    }
    private void profile(){
        base(l("Main Operator • प्रोफ़ाइल","Main Operator • Profile"),l("नाम, परिचय, निर्धारित Booth और QR की स्थिति","Name, nickname, assigned booths and QR status"));
        text("Main Operator B1 / B2 (DEMO)",17,BLUE,true);
        text(l("मोबाइल: ••••••••••","Mobile: ••••••••••"),15,INK,false);
        text(l("Admin-issued QR / निमंत्रण","Admin-issued QR / invitation"),15,INK,true);
        placeholder(l("QR PREVIEW\n\nकोई सक्रिय QR नहीं\nAdmin से जारी होगा","QR PREVIEW\n\nNo active QR\nIssued by Admin"));
        text(l("असली QR यहाँ तभी दिखेगा जब सक्रिय और अनुमत हो।","A real QR can appear here only when active and authorized."),13,INK,false);
        button(l("बंद करें","Close"),()->finish());
    }
}
