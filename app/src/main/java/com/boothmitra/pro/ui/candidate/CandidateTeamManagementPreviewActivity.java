package com.boothmitra.pro.ui.candidate;

import com.boothmitra.pro.workspace.*;
import com.boothmitra.pro.*;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.Toast;
import android.graphics.Typeface;
import android.view.Gravity;
import com.boothmitra.pro.BuildConfig;
import com.boothmitra.pro.DemoBoundary;
import com.boothmitra.pro.R;

/** Candidate-owned synthetic team management; scope comes from the explicit demo fixture, never arbitrary real IDs. */
public final class CandidateTeamManagementPreviewActivity extends Activity {
    public static final String ROLE="fixture_role",WORKSPACE="fixture_workspace";
    private static final int BLUE=0xff153781,GOLD=0xffF4D575,INK=0xff253653;
    private String actor,workspace;
    private TeamEnrollmentFixtureStore store;
    private LinearLayout body;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);DemoBoundary.requireIsolated(BuildConfig.DEMO_ONLY,BuildConfig.LIVE_BACKEND_ENABLED);
        actor=getIntent().getStringExtra(ROLE);
        // The Candidate fixture is always assigned A. Master can open the selected known workspace.
        workspace="CANDIDATE".equals(actor)?"A":getIntent().getStringExtra(WORKSPACE);
        android.content.SharedPreferences p=getSharedPreferences("pro_v17_design_fixture",MODE_PRIVATE);
        WorkspaceDesignStore workspaces=new WorkspaceDesignStore(p);
        if(!TeamEnrollmentFixtureStore.previewScope(actor,workspace)||!workspaces.exists(workspace)){finish();return;}
        store=new TeamEnrollmentFixtureStore(p);render();
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView label(String text,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(null,Typeface.BOLD);t.setPadding(dp(8),dp(8),dp(8),dp(8));body.addView(t);return t;
    }
    private void card(String title,Runnable action){
        Button b=new Button(this);b.setText(title);b.setTextColor(BLUE);b.setAllCaps(false);
        b.setBackgroundResource(R.drawable.login_card);b.setCompoundDrawablesWithIntrinsicBounds(R.drawable.master_icon_candidate,0,0,0);
        b.setCompoundDrawablePadding(dp(10));b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        b.setPadding(dp(12),dp(12),dp(12),dp(12));b.setMinHeight(dp(74));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(10);body.addView(b,p);b.setOnClickListener(v->action.run());
    }
    private void render(){
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setFitsSystemWindows(true);
        body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(18),dp(18),dp(18),dp(18));body.setBackgroundColor(0xffF1F5FC);scroll.addView(body);
        TextView banner=label("Booth Mitra Pro\n"+actor+" • DEMO",22,GOLD,true);banner.setGravity(Gravity.CENTER);banner.setBackgroundColor(BLUE);
        label("Candidate "+workspace+" • Team Management",21,BLUE,true);
        label("Candidate delegation: "+(store.delegated(workspace)?"ON":"OFF")+" • स्थानीय fictional slots; कोई login या QR token नहीं",13,INK,false);
        if("MASTER_ADMIN".equals(actor))card("Candidate को संचालन सौंपें / रोकें",()->new AlertDialog.Builder(this).setTitle("Candidate delegation • demo")
            .setItems(new String[]{"Delegate to Candidate","Pause Candidate management"},(d,n)->{
                store.setDelegate(actor,workspace,n==0);render();}).setNegativeButton("रद्द",null).show());
        if(store.mayManage(actor,workspace)){
            card("नया Admin बनाएँ • demo slot",()->create("ADMIN"));
            card("नया Main Operator बनाएँ • demo slot",()->create("MAIN_OPERATOR"));
            card("नया Operator / Sub Operator • demo slot",()->new AlertDialog.Builder(this).setTitle("Role").setItems(new String[]{"OPERATOR","SUB_OPERATOR"},(d,n)->create(n==0?"OPERATOR":"SUB_OPERATOR")).show());
        }else label("Read only • Candidate management paused by Master",14,0xffA05A00,true);
        label("Team list",18,BLUE,true);
        java.util.List<TeamEnrollmentFixtureStore.Slot> slots=store.list(actor,workspace);
        if(slots.isEmpty())label("अभी कोई नया fictional slot नहीं।",13,INK,false);
        for(TeamEnrollmentFixtureStore.Slot slot:slots){
            card(slot.label(workspace)+"\n"+slot.scope+" • Device quota "+slot.quota+" • "+(slot.active?"ACTIVE DEMO":"REVOKED DEMO"),()->slotActions(slot));
        }
        card("Monitoring / Audit और alerts",()->new AlertDialog.Builder(this).setTitle("Workspace "+workspace+" • audit")
            .setMessage(store.auditSummary(actor,workspace)).setPositiveButton("OK",null).show());
        card("वापस",()->finish());setContentView(scroll);
    }
    private void create(String role){
        if(!store.mayManage(actor,workspace))return;
        LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(18),dp(12),dp(18),dp(12));
        TextView desc=new TextView(this);desc.setText("Candidate "+workspace+" • Role "+role+"\nAuto-generated fictional nickname; no real contact.");form.addView(desc);
        String[] scopes={"B1","B2","B1/B2"},quotas={"1","2","3","4","5"};
        Spinner scope=new Spinner(this);scope.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,scopes));form.addView(scope);
        Spinner quota=new Spinner(this);quota.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,quotas));form.addView(quota);
        new AlertDialog.Builder(this).setTitle("नया demo team slot").setView(form).setNegativeButton("रद्द",null)
            .setPositiveButton("बनाएँ",(d,n)->{boolean ok=store.add(actor,workspace,role,scopes[scope.getSelectedItemPosition()],quota.getSelectedItemPosition()+1);
                Toast.makeText(this,ok?"Fictional slot बनाया":"बनाया नहीं गया",Toast.LENGTH_SHORT).show();render();}).show();
    }
    private void slotActions(TeamEnrollmentFixtureStore.Slot slot){
        String[] actions=slot.active?new String[]{"QR जारी करना — preview","Access रोकें (DEMO)"}:new String[]{"Access फिर चालू करें (DEMO)"};
        if(!store.mayManage(actor,workspace))return;
        new AlertDialog.Builder(this).setTitle(slot.label(workspace)).setItems(actions,(d,n)->{
            if(!store.mayManage(actor,workspace))return;
            if(slot.active&&n==0)new AlertDialog.Builder(this).setTitle("Admin-issued QR • PREVIEW")
                .setMessage("Workspace "+workspace+"\nRole "+slot.role+" • "+slot.scope+" • quota "+slot.quota+
                    "\nकोई वास्तविक QR जारी नहीं हुआ। Server पर authorized one-time enrollment, expiry और revoke जरूरी।").setPositiveButton("OK",null).show();
            else new AlertDialog.Builder(this).setTitle(slot.active?"Access रोकें?":"Access चालू करें?")
                .setMessage("केवल fictional slot configuration बदलता है।").setNegativeButton("रद्द",null)
                .setPositiveButton("सेव",(a,b)->{store.setActive(actor,workspace,slot.id,!slot.active);render();}).show();
        }).setNegativeButton("बंद",null).show();
    }
}
