package com.boothmitra.pro.ui.shared.warroom;

import com.boothmitra.pro.warroom.*;
import com.boothmitra.pro.*;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Toast;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.AdapterView;
import android.view.View;
import java.util.List;

/** Offline, fictional preview; authorization and issue writes belong to the loopback server. */
public final class WarRoomPreviewActivity extends Activity {
    private String role;
    private LinearLayout content;
    private WarRoomCommandStore store;
    private int currentScope=1;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        role=getIntent().getStringExtra("fixture_role");
        if(!WarRoomDemo.allowed(role)){finish();return;}
        try{store=new WarRoomCommandStore(this);store.seedFixtures();}catch(RuntimeException ex){if(store!=null)store.close();store=null;}
        ScrollView scroll=new ScrollView(this);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(16),dp(16),dp(16),dp(16));
        root.setBackgroundColor(Color.WHITE);scroll.addView(root);
        add(root,"Booth Mitra Pro · War Room",21,true);
        add(root,"DEMO • कोई live polling feed नहीं • कोई वास्तविक व्यक्ति का रिकॉर्ड नहीं",12,false);
        add(root,"Preview role: "+role,14,true);
        if("ADMIN".equals(role)){
            add(root,"Assigned sector (DEMO scope preview)",13,false);
            Spinner scope=new Spinner(this);scope.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Admin 1 / Sector 1","Admin 2 / Sector 2","Admin 3 / Sector 3"}));root.addView(scope);
            // Role is a fixture. This control is not a production scope switch.
            scope.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
                public void onItemSelected(AdapterView<?> p,View v,int position,long id){render(position+1);}
                public void onNothingSelected(AdapterView<?> p){}
            });
        }
        content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);root.addView(content);
        setContentView(scroll);render(1);
    }
    private void render(int scope){
        if(content==null)return;currentScope=scope;content.removeAllViews();
        List<WarRoomDemo.Booth> booths=WarRoomDemo.booths(role,scope);
        int total=0,counted=0;for(WarRoomDemo.Booth b:booths){total+=b.total;counted+=b.counted;}
        add(content,"Aggregate snapshot · "+booths.size()+" booths · "+WarRoomDemo.percent(counted,total),18,true);
        add(content,"Last synced: never (offline fixture)",12,false);
        for(WarRoomDemo.Booth b:booths){
            BoothTurnoutStatus snapshot=new BoothTurnoutStatus(b.boothId,b.total,b.counted,0);
            add(content,b.label+" · "+b.boothId+"\n"+b.status+" · "+snapshot.totalMarked+" / "+snapshot.totalAssigned+" · "+WarRoomDemo.percent(b.counted,b.total)+" · "+snapshot.computeBadge(System.currentTimeMillis()),14,false);
        }
        add(content,"Team directory · fictional",18,true);
        for(int sector=1;sector<=3;sector++)if(WarRoomDemo.visible(role,scope,sector)){
            TeamMember main=new TeamMember("DEMO-MAIN-"+sector,"MAIN_OPERATOR","DEMO-ADMIN-"+sector,sector,true,"000000000"+sector,true);
            TeamMember task=new TeamMember("DEMO-SUB-"+sector,"TASK_OPERATOR","DEMO-ADMIN-"+sector,sector,false,"",false);
            add(content,main.parentAdmin+" · Active\n"+main.nickname+" · Active · "+main.maskedContact()+"\n"+task.nickname+" · Revoked · "+task.maskedContact(),14,false);
        }
        add(content,"Equipment and document QA alerts",18,true);
        if(store==null)add(content,"Local demo journal unavailable. Existing data was not changed.",13,false);
        else try{
            for(BoothIssueAlert issue:store.issues(role,scope)){
                add(content,issue.boothId+" · "+issue.issueType+" · "+issue.severity+"\n"+issue.status+" · "+issue.operatorNickname+" · "+issue.parentAdmin+"\nRevision "+issue.revision+" · Local only, not synced",14,false);
                BoothIssueAlert.Status next=issue.status==BoothIssueAlert.Status.OPEN?BoothIssueAlert.Status.ACKNOWLEDGED:issue.status==BoothIssueAlert.Status.ACKNOWLEDGED?BoothIssueAlert.Status.ASSIGNED:issue.status==BoothIssueAlert.Status.ASSIGNED?BoothIssueAlert.Status.RESOLVED:null;
                if("ADMIN".equals(role)&&next!=null){
                    Button action=new Button(this);action.setText("Demo: "+next);content.addView(action);
                    action.setOnClickListener(v->{
                        if(currentScope!=scope)return;
                        try{boolean ok=store.updateIssueStatus(role,scope,issue.id,issue.revision,issue.updatedAt,next);Toast.makeText(this,ok?"Local demo audit saved":"Status unchanged / conflict logged",Toast.LENGTH_SHORT).show();}
                        catch(RuntimeException ex){Toast.makeText(this,"Issue update failed; prior state preserved",Toast.LENGTH_SHORT).show();}
                        render(scope);
                    });
                }
            }
        }catch(RuntimeException ex){add(content,"Demo issue journal could not be read.",13,false);}
        add(content,"Only fictional local issue changes are journaled here; no external sync. Real scoped authorization and configurable permission controls remain in the isolated authenticated localhost reference.",13,false);
    }
    @Override protected void onDestroy(){if(store!=null)store.close();super.onDestroy();}
    private void add(LinearLayout target,String value,int size,boolean bold){
        TextView tv=new TextView(this);tv.setText(value);tv.setTextSize(size);tv.setTextColor(Color.rgb(21,55,129));if(bold)tv.setTypeface(null,Typeface.BOLD);tv.setPadding(dp(8),dp(8),dp(8),dp(8));target.addView(tv);
    }
    private int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
}
