package com.boothmitra.pro.ui.master;
import com.boothmitra.pro.ui.candidate.CandidateTeamManagementPreviewActivity;
import com.boothmitra.pro.ui.workspace.WorkspacePreviewActivity;

import com.boothmitra.pro.workspace.*;
import com.boothmitra.pro.*;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import com.boothmitra.pro.BuildConfig;
import com.boothmitra.pro.DemoBoundary;
import com.boothmitra.pro.DemoFeatures;
import com.boothmitra.pro.ProWorkspace;
import com.boothmitra.pro.R;

/** Master role preview: fictional candidates and neutral operational configuration only. */
public final class MasterCandidatePreviewActivity extends Activity {
    public static final String ROLE="fixture_role", MODE="master_preview_mode", CANDIDATES="CANDIDATES", AI="AI";
    private static final int BLUE=0xff153781,GOLD=0xffF4D575,INK=0xff253653;
    private WorkspaceDesignStore store;
    private MasterCandidateSettings settings;
    private LoginThemeStore loginThemes;
    private String workspace=null,mode;
    private LinearLayout body;
    private boolean masterPreviewAllowed;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        DemoBoundary.requireIsolated(BuildConfig.DEMO_ONLY,BuildConfig.LIVE_BACKEND_ENABLED);
        masterPreviewAllowed="MASTER_ADMIN".equals(getIntent().getStringExtra(ROLE));
        mode=getIntent().getStringExtra(MODE);
        if(!masterPreviewAllowed||(!CANDIDATES.equals(mode)&&!AI.equals(mode))){finish();return;}
        android.content.SharedPreferences p=getSharedPreferences("pro_v17_design_fixture",MODE_PRIVATE);
        store=new WorkspaceDesignStore(p);settings=new MasterCandidateSettings(p);loginThemes=new LoginThemeStore(p);
        if(state!=null){String saved=state.getString("workspace");if(WorkspaceDesign.validWorkspace(saved)&&store.exists(saved))workspace=saved;}
        if(AI.equals(mode))aiSettings();else if(workspace==null)list();else details();
    }
    @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);state.putString("workspace",workspace);}
    @Override public void onBackPressed(){if(CANDIDATES.equals(mode)&&workspace!=null){workspace=null;list();}else super.onBackPressed();}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private void base(String title){
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setFitsSystemWindows(true);
        body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(18),dp(18),dp(18),dp(18));body.setBackgroundColor(0xffF1F5FC);
        scroll.addView(body);
        TextView banner=label("Booth Mitra Pro\nMASTER ADMIN • DEMO",22,GOLD,true);
        banner.setGravity(Gravity.CENTER);banner.setBackgroundColor(BLUE);banner.setPadding(dp(8),dp(12),dp(8),dp(12));
        label(title,23,BLUE,true);label("काल्पनिक configuration • कोई वास्तविक account नहीं",12,0xff76500C,true);
        setContentView(scroll);
    }
    private TextView label(String value,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,Typeface.BOLD);
        t.setPadding(dp(8),dp(8),dp(8),dp(8));body.addView(t);return t;
    }
    private void button(String title,Runnable action){
        Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextColor(BLUE);b.setTextSize(15);
        b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);b.setPadding(dp(14),dp(10),dp(14),dp(10));
        b.setBackgroundResource(R.drawable.login_card);
        boolean back="वापस".equals(title);
        int icon=title.startsWith("Candidate ")||title.startsWith("नया Candidate")?R.drawable.master_icon_candidate:
            title.contains("AI")||title.contains("Chat")?R.drawable.master_icon_ai:
            title.contains("War Room")?R.drawable.master_icon_app_diagnostic:
            title.contains("Design")||title.contains("Permission")||title.contains("Workspace")||title.contains("role")?R.drawable.master_icon_settings:R.drawable.master_icon_candidate;
        if(back){b.setGravity(Gravity.CENTER);b.setMinHeight(dp(52));b.setMinimumHeight(dp(52));}
        else{b.setMinimumHeight(dp(64));b.setMinHeight(dp(64));b.setCompoundDrawablesWithIntrinsicBounds(icon,0,0,0);b.setCompoundDrawablePadding(dp(12));}
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(8);body.addView(b,p);
        b.setOnClickListener(v->{if(masterPreviewAllowed)action.run();});
    }
    private void list(){
        workspace=null;base("Candidate Management");
        for(String id:new String[]{"A","B","C"}){
            if(!store.exists(id))continue;
            button("Candidate "+id+"\nविधानसभा "+id+" • काल्पनिक पार्टी "+id+"\nWorkspace "+id,()->{workspace=id;details();});
        }
        if(!store.exists("C"))button("नया Candidate बनाएँ • demo",()->new AlertDialog.Builder(this)
            .setTitle("नई काल्पनिक Candidate C").setMessage("Name: Candidate C\nविधानसभा: C\nपार्टी: काल्पनिक पार्टी C\nWorkspace: C (अलग local fixture)")
            .setNegativeButton("रद्द",null).setPositiveButton("बनाएँ",(d,w)->{
                if(masterPreviewAllowed&&store.provisionC())list();else Toast.makeText(this,"Workspace नहीं बनी",Toast.LENGTH_SHORT).show();
            }).show());
        button("Global role ceiling defaults — DEMO",()->returnMasterAction("GLOBAL_ROLE_DEFAULTS"));
        button("Operational alerts / War Room — aggregate demo",()->{
            android.content.SharedPreferences flags=getSharedPreferences("fixture_features",MODE_PRIVATE);
            if(!DemoFeatures.allows(ProWorkspace.Role.MASTER_ADMIN,DemoFeatures.Feature.TV_VIEW,flags.getBoolean(DemoFeatures.key(ProWorkspace.Role.MASTER_ADMIN,DemoFeatures.Feature.TV_VIEW),true)))return;
            Intent i=new Intent(this,com.boothmitra.pro.ui.shared.warroom.WarRoomPreviewActivity.class);i.putExtra("fixture_role","MASTER_ADMIN");startActivity(i);
        });
        button("वापस",()->finish());
    }
    private void returnMasterAction(String action){
        if(!masterPreviewAllowed)return;
        Intent result=new Intent();result.putExtra("master_demo_action",action);setResult(RESULT_OK,result);finish();
    }
    private void details(){
        if(!WorkspaceDesign.validWorkspace(workspace)||!store.exists(workspace)){list();return;}
        final String id=workspace;base("Candidate "+id);
        label("विधानसभा "+id+" • काल्पनिक पार्टी "+id+"\nWorkspace "+id,16,INK,true);
        button("Team Management\nनया Admin / Operator • QR जारी • Delegate",()->openTeamEnrollment(id));
        button("Existing role settings preview\nBooth scope • device quota",()->team(id));
        button("Feature Permissions\nRole / Booth scope preview",()->permissions(id));
        button("UI & Design Settings\nApp • Banner • Print • Share",()->openDesign(id));
        button("Team Default Design\nCandidate design सभी assigned team के लिए",()->teamDefaultDesign(id));
        button("Workspace & audit\nअलग workspace, design revision और catalogue",()->new AlertDialog.Builder(this).setTitle("Workspace "+id)
            .setMessage("Master template v"+store.masterRevision()+"\nWorkspace baseline v"+store.tenantDefaultRevision(id)+
                "\nOverride v"+store.localRevision(id)+"\nCatalogue revision "+store.catalogue()+"\nकेवल local demo; अन्य workspace का डेटा नहीं बदलता।").setPositiveButton("OK",null).show());
        button("वापस Candidate list",()->list());
    }
    private void openTeamEnrollment(String id){
        if(!masterPreviewAllowed||!id.equals(workspace)||!store.exists(id))return;
        Intent i=new Intent(this,CandidateTeamManagementPreviewActivity.class);
        i.putExtra(CandidateTeamManagementPreviewActivity.ROLE,"MASTER_ADMIN");
        i.putExtra(CandidateTeamManagementPreviewActivity.WORKSPACE,id);startActivity(i);
    }
    private void team(String id){
        if(!id.equals(workspace)||!store.exists(id))return;
        base("Team — Candidate "+id);
        final String[] types={"ADMIN","MAIN_OPERATOR","SUB_OPERATOR"};
        final String[] names={"Sector Admin "+id+"1","Main Operator "+id+"1","Sub Operator "+id+"2"};
        for(int n=0;n<types.length;n++){
            final String type=types[n], name=names[n];
            button(name+"\n"+settings.teamScope(id,type)+" • "+(settings.teamActive(id,type)?"ACTIVE (DEMO)":"REVOKED (DEMO)")+
                " • Devices "+settings.quota(id,type),()->editTeam(id,type,name));
        }
        button("Team Default Design preview",()->teamDefaultDesign(id));
        label("केवल काल्पनिक team configuration; कोई actual login/contact/booth grant नहीं।",13,INK,false);
        button("वापस Candidate details",()->details());
    }
    private void editTeam(String id,String type,String name){
        if(!id.equals(workspace)||!store.exists(id)||!masterPreviewAllowed)return;
        LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(18),dp(10),dp(18),dp(10));
        android.widget.Spinner scope=new android.widget.Spinner(this);
        String[] scopes={"B1","B2","B1/B2"};scope.setAdapter(new android.widget.ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,scopes));
        scope.setSelection(java.util.Arrays.asList(scopes).indexOf(settings.teamScope(id,type))<0?0:java.util.Arrays.asList(scopes).indexOf(settings.teamScope(id,type)));
        android.widget.Spinner quota=new android.widget.Spinner(this);String[] quotas={"1","2","3","4","5"};
        quota.setAdapter(new android.widget.ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,quotas));
        quota.setSelection(Math.max(0,Math.min(4,settings.quota(id,type)-1)));
        android.widget.CheckBox active=new android.widget.CheckBox(this);active.setText("Active (demo)");active.setChecked(settings.teamActive(id,type));
        TextView a=new TextView(this);a.setText("Booth scope • fixture");form.addView(a);form.addView(scope);
        TextView b=new TextView(this);b.setText("Device quota • fixture");form.addView(b);form.addView(quota);form.addView(active);
        new AlertDialog.Builder(this).setTitle(name+" — demo role settings").setView(form)
            .setNegativeButton("रद्द",null).setPositiveButton("सेव",(d,w)->{
                if(!masterPreviewAllowed||!id.equals(workspace)||!store.exists(id))return;
                boolean ok=settings.updateTeam(id,type,scopes[scope.getSelectedItemPosition()],quota.getSelectedItemPosition()+1,active.isChecked());
                Toast.makeText(this,ok?"Local team fixture सेव":"सेव नहीं हुआ",Toast.LENGTH_SHORT).show();team(id);
            }).show();
    }
    private void permissions(String id){
        if(!id.equals(workspace)||!store.exists(id))return;
        String[] labels={"Candidate","Admin","Operator"};
        ProWorkspace.Role[] roles={ProWorkspace.Role.CANDIDATE,ProWorkspace.Role.ADMIN,ProWorkspace.Role.OPERATOR};
        new AlertDialog.Builder(this).setTitle("Workspace "+id+" • role preview").setItems(labels,(d,i)->{
            if(!id.equals(workspace)||!store.exists(id))return;
            ProWorkspace.Role role=roles[i];DemoFeatures.Feature[] f=DemoFeatures.Feature.values();boolean[] checked=new boolean[f.length];String[] names=new String[f.length];
            for(int j=0;j<f.length;j++){checked[j]=settings.enabled(id,role,f[j]);names[j]=f[j].name()+(DemoFeatures.base(role,f[j])?"":" (role ceiling)");}
            new AlertDialog.Builder(this).setTitle("Candidate "+id+" • "+labels[i]+" demo permissions")
                .setMultiChoiceItems(names,checked,(dialog,j,on)->{
                    checked[j]=DemoFeatures.base(role,f[j])&&on;
                    if(!checked[j]&&on)((AlertDialog)dialog).getListView().setItemChecked(j,false);
                }).setNegativeButton("रद्द",null).setPositiveButton("सेव",(dialog,j)->{
                    if(masterPreviewAllowed&&id.equals(workspace)&&store.exists(id)){
                        boolean success=settings.save(id,role,checked);
                        Toast.makeText(this,success?"Workspace config demo सेव हुआ":"सेव नहीं हुआ",Toast.LENGTH_SHORT).show();
                    }
                }).show();
        }).show();
    }
    private void teamDefaultDesign(String id){
        if(!masterPreviewAllowed||!id.equals(workspace)||!store.exists(id))return;
        // Read a single effective design from the selected workspace; no per-team copy or cross-workspace writes.
        WorkspaceDesign effective=store.effective(id);
        LoginTheme theme=loginThemes.effective(id);
        LinearLayout preview=new LinearLayout(this);preview.setOrientation(LinearLayout.VERTICAL);
        preview.setPadding(dp(16),dp(12),dp(16),dp(12));preview.setBackgroundColor(theme.background);
        TextView banner=new TextView(this);banner.setText("Booth Mitra Pro • Workspace "+id+"\nTeam default preview");
        banner.setTextColor(effective.palette.foreground);banner.setBackgroundColor(effective.palette.background);
        banner.setTextSize(19);banner.setGravity(Gravity.CENTER);banner.setPadding(dp(12),dp(20),dp(12),dp(20));preview.addView(banner);
        for(String role:new String[]{"Candidate","Admin","Main Operator","Sub Operator"}){
            TextView row=new TextView(this);row.setText(role+" • SAME WORKSPACE DESIGN");row.setTextColor(theme.text);
            row.setBackgroundResource(R.drawable.login_card);row.setPadding(dp(10),dp(12),dp(10),dp(12));
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(6);preview.addView(row,p);
        }
        TextView summary=new TextView(this);
        summary.setText("App palette: "+effective.palette.name()+"\nPrint: "+effective.print.name()+"\nShare: "+effective.share.name()+
            "\nLogin colors: "+LoginTheme.hex(theme.primary)+" / "+LoginTheme.hex(theme.secondary)+
            "\nWorkspace version "+store.localRevision(id)+" • local demo only");
        summary.setTextColor(theme.text);summary.setPadding(0,dp(10),0,dp(10));preview.addView(summary);
        new AlertDialog.Builder(this).setTitle("Candidate "+id+" • inherited team design").setView(preview).setPositiveButton("OK",null).show();
    }
    private void openDesign(String id){
        if(!id.equals(workspace)||!store.exists(id))return;
        Intent i=new Intent(this,WorkspacePreviewActivity.class);
        i.putExtra("fixture_role","MASTER_ADMIN");i.putExtra("fixture_workspace",id);i.putExtra("lock_fixture_workspace",true);startActivity(i);
    }
    private void aiSettings(){
        base("AI Settings");
        label("AI provider: OFFLINE\nServer proxy: not configured\nकोई API key ऐप में नहीं",15,INK,true);
        button("AI guide role permissions",()->{
            ProWorkspace.Role[] roles=ProWorkspace.Role.values();String[] names=new String[roles.length];boolean[] checks=new boolean[roles.length];
            android.content.SharedPreferences p=getSharedPreferences("fixture_features",MODE_PRIVATE);
            for(int i=0;i<roles.length;i++){names[i]=roles[i].name()+" • offline help";checks[i]=MasterCandidateSettings.aiGuideAllowed(p,roles[i]);}
            new AlertDialog.Builder(this).setTitle("Offline AI guide • demo roles")
                .setMultiChoiceItems(names,checks,(d,i,on)->checks[i]=on)
                .setNegativeButton("रद्द",null).setPositiveButton("सेव",(d,n)->{
                    if(!masterPreviewAllowed)return;
                    android.content.SharedPreferences.Editor e=p.edit();for(int i=0;i<roles.length;i++)e.putBoolean("demo_ai_guide_"+roles[i].name(),checks[i]);
                    boolean ok=e.commit();Toast.makeText(this,ok?"डेमो access सेव":"सेव नहीं हुआ",Toast.LENGTH_SHORT).show();
                }).show();
        });
        button("Offline AI help / guide",()->returnMasterAction("OFFLINE_GUIDE"));
        button("Chat / Voice / Model settings — preview",()->new AlertDialog.Builder(this).setTitle("AI Settings")
            .setMessage("Chat: OFFLINE\nVoice: not connected\nModel/provider: not configured\nServer authorization required.").setPositiveButton("OK",null).show());
        button("वापस",()->finish());
    }
}
