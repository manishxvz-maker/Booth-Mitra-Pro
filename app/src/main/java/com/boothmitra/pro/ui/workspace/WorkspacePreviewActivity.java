package com.boothmitra.pro.ui.workspace;
import com.boothmitra.pro.ui.entry.LoginIdentityPreview;
import com.boothmitra.pro.ui.entry.LoginThemeView;

import com.boothmitra.pro.workspace.*;
import com.boothmitra.pro.*;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;
import android.graphics.Color;

/** Explicit fictional workspace preview. No authentication, credentials, or real user records. */
public final class WorkspacePreviewActivity extends Activity {
    private WorkspaceDesignStore store;
    private LoginThemeStore loginThemes;
    private MapPresentationStore mapPresentation;
    private String workspace="A";
    private LinearLayout body;
    private boolean master=false;
    private boolean masterPreviewAllowed;
    private boolean lockedWorkspace,globalOnly;
    private String pendingWorkspace;
    private String pendingDesign;
    private String pendingRevision;
    private static final int CREATE_FIXTURE_PDF=517;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        String role=getIntent().getStringExtra("fixture_role");
        masterPreviewAllowed="MASTER_ADMIN".equals(role);
        if(!masterPreviewAllowed && !"CANDIDATE".equals(role)){finish();return;}
        master=masterPreviewAllowed;
        globalOnly=masterPreviewAllowed&&getIntent().getBooleanExtra("master_global_only",false);
        store=new WorkspaceDesignStore(getSharedPreferences("pro_v17_design_fixture",MODE_PRIVATE));
        loginThemes=new LoginThemeStore(getSharedPreferences("pro_v17_design_fixture",MODE_PRIVATE));
        mapPresentation=new MapPresentationStore(getSharedPreferences("pro_v17_design_fixture",MODE_PRIVATE));
        String requested=getIntent().getStringExtra("fixture_workspace");
        lockedWorkspace=masterPreviewAllowed&&getIntent().getBooleanExtra("lock_fixture_workspace",false)&&WorkspaceDesign.validWorkspace(requested)&&store.exists(requested);
        if("CANDIDATE".equals(role)){lockedWorkspace=true;workspace="A";}
        else if(lockedWorkspace)workspace=requested;
        if(state!=null){String saved=state.getString("workspace");if(!lockedWorkspace&&WorkspaceDesign.validWorkspace(saved)&&store.exists(saved))workspace=saved;master=masterPreviewAllowed && (lockedWorkspace || globalOnly || state.getBoolean("master",false));}
        render();
    }
    @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);state.putString("workspace",workspace);state.putBoolean("master",master);}
    private TextView text(String value){TextView view=new TextView(this);view.setText(value);view.setTextSize(17);view.setPadding(0,12,0,12);body.addView(view);return view;}
    private void button(String value,Runnable action){
        Button b=new Button(this);b.setText(value);b.setAllCaps(false);b.setTextColor(0xff153781);b.setTextSize(15);
        b.setGravity(android.view.Gravity.START|android.view.Gravity.CENTER_VERTICAL);b.setBackgroundResource(com.boothmitra.pro.R.drawable.login_card);
        int dp=Math.round(12*getResources().getDisplayMetrics().density);b.setPadding(dp,dp,dp,dp);
        b.setCompoundDrawablesWithIntrinsicBounds(com.boothmitra.pro.R.drawable.master_icon_settings,0,0,0);b.setCompoundDrawablePadding(dp);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp;body.addView(b,p);
        b.setOnClickListener(v->action.run());
    }
    private void done(boolean result){Toast.makeText(this,result?"सेव हुआ":"सेव नहीं हुआ",Toast.LENGTH_SHORT).show();render();}
    private void render(){
        ScrollView scroll=new ScrollView(this);body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(20,20,20,20);body.setBackgroundColor(0xffF1F5FC);scroll.addView(body);
        if(globalOnly){
            text("Master neutral default design — Settings • DEMO");
            text("केवल neutral global fallback; Candidate-specific customization Candidate card में।");
            button("Master global design default",()->choose(0));
            button("Login रंग — Master Global default",()->chooseLoginTheme(0));
            button("Global login preview",()->previewLogin(loginThemes.global()));
            button("वापस",()->finish());setContentView(scroll);return;
        }
        text("Workspace Preview — काल्पनिक A/B/C; वास्तविक login या server नहीं");
        text("Master → Candidate → अनेक Sector Admin → Main Operator → Task Operators\nBooth, Survey, Print — अलग सीमित अनुमति (Backend reference)");
        if(masterPreviewAllowed&&!lockedWorkspace)button(master?"डेमो भूमिका: Master (बदलें)":"डेमो भूमिका: Candidate (बदलें)",()->{master=!master;render();});
        else if(lockedWorkspace)text((masterPreviewAllowed?"Master":"Candidate")+" demo • locked Workspace "+workspace);
        else text("Candidate demo preview • no real account");
        if(!lockedWorkspace)for(String id:new String[]{"A","B","C"})if(store.exists(id))button("Workspace "+id+(id.equals(workspace)?" ✓":""),()->{workspace=id;render();});
        if(master){
            button("Workspace "+workspace+" का Master default design",()->choose(1));
            if(store.overridden(workspace))button("Workspace "+workspace+" override स्पष्ट रूप से reset करें",()->new AlertDialog.Builder(this)
                .setTitle("Override reset?").setMessage("केवल active design inherited होगा। पुराने version सुरक्षित रहेंगे।")
                .setNegativeButton("रद्द",null).setPositiveButton("Reset",(d,w)->done(store.resetOverride(workspace))).show());
        }else button("Workspace "+workspace+" design बदलें",()->choose(2));
        if(master) {
            button("Login रंग — Workspace "+workspace+" default", () -> chooseLoginTheme(1));
        } else {
            button("Login रंग — Workspace "+workspace+" override", () -> chooseLoginTheme(2));
            button("Login रंग — वापस default", () -> done(loginThemes.resetOverride(workspace)));
        }
        button("Function Names / Map Theme",this::editMapPresentation);
        if(!master)button("Function Names / Map Theme — वापस default",()->done(mapPresentation.resetCandidate("CANDIDATE",workspace)));
        text("Team map preview: "+mapPresentation.label(workspace,MapPresentation.Label.MAP,"hi")+" / "
            +mapPresentation.label(workspace,MapPresentation.Label.MAP,"en")+" • "+mapPresentation.theme(workspace).name());
        button("Login UI रंग Preview", () -> previewLogin(loginThemes.effective(workspace)));
        WorkspaceDesign design=store.effective(workspace);
        TextView header=text("Workspace "+workspace+" | Booth Mitra Pro\n"+(store.overridden(workspace)?"Override":"Inherited default"));
        header.setTextColor(design.palette.foreground);header.setBackgroundColor(design.palette.background);
        text("Master catalogue revision "+store.catalogue()+" • initial revision "+store.initialCatalogue(workspace)
            +"\nMaster template v"+store.masterRevision()+" • assigned default v"+store.tenantDefaultRevision(workspace)+" • local template v"+store.localRevision(workspace));
        text("Team default — Workspace "+workspace+"\nCandidate / Admin / Main Operator / Sub Operator use this same effective fixture design.");
        LoginTheme currentTheme=loginThemes.effective(workspace);
        TextView themeSample=text("Login UI default • "+LoginTheme.hex(currentTheme.primary)+" / "+LoginTheme.hex(currentTheme.secondary));
        themeSample.setTextColor(currentTheme.secondary);themeSample.setBackgroundColor(currentTheme.primary);
        text("Print preview\n"+design.printPreview());text("WhatsApp neutral message preview\n"+design.sharePreview());
        button("Neutral design PDF सेव करें",()->savePdf());
        button("Neutral message शेयर preview",()->{
            android.content.Intent intent=new android.content.Intent(android.content.Intent.ACTION_SEND);
            intent.setType("text/plain");intent.putExtra(android.content.Intent.EXTRA_TEXT,store.effective(workspace).sharePreview());
            try{startActivity(android.content.Intent.createChooser(intent,"Neutral fixture preview"));}
            catch(RuntimeException e){Toast.makeText(this,"Share विकल्प उपलब्ध नहीं",Toast.LENGTH_SHORT).show();}
        });
        addSurveyButton();
        text("यह अलग UI preview है। पुराने SQLite, sync_queue या अन्य स्क्रीन का डेटा नहीं लिखा जाता।");
        setContentView(scroll);
    }
    private void editMapPresentation(){
        final String target=workspace;
        final String role=master&&masterPreviewAllowed?"MASTER_ADMIN":"CANDIDATE";
        if(globalOnly||!store.exists(target)||!MapPresentation.canEdit(role,target))return;
        final MapPresentation.Label[] keys=MapPresentation.Label.values();
        final android.widget.EditText[] hi=new android.widget.EditText[keys.length],en=new android.widget.EditText[keys.length];
        LinearLayout fields=new LinearLayout(this);fields.setOrientation(LinearLayout.VERTICAL);fields.setPadding(20,10,20,12);
        for(MapPresentation.Label k:keys){
            TextView t=new TextView(this);t.setText(k.name()+" • Hindi / English");fields.addView(t);
            hi[k.ordinal()]=new android.widget.EditText(this);en[k.ordinal()]=new android.widget.EditText(this);
            hi[k.ordinal()].setSingleLine(true);en[k.ordinal()].setSingleLine(true);
            hi[k.ordinal()].setHint("Hindi");en[k.ordinal()].setHint("English");
            hi[k.ordinal()].setText(master?mapPresentation.assigned(target,k,"hi"):mapPresentation.label(target,k,"hi"));
            en[k.ordinal()].setText(master?mapPresentation.assigned(target,k,"en"):mapPresentation.label(target,k,"en"));
            fields.addView(hi[k.ordinal()]);fields.addView(en[k.ordinal()]);
        }
        android.widget.Spinner themes=new android.widget.Spinner(this);
        themes.setAdapter(new android.widget.ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,MapPresentation.Theme.values()));
        themes.setSelection((master?mapPresentation.assignedTheme(target):mapPresentation.theme(target)).ordinal());
        TextView note=new TextView(this);note.setText("Local demo labels only. Public-centre scope and permission checks stay unchanged. Map themes style the controls; map tiles stay standard.");fields.addView(note);fields.addView(themes);
        ScrollView sc=new ScrollView(this);sc.addView(fields);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Function Names / Map Theme — "+target)
            .setView(sc).setNegativeButton("रद्द",null).setPositiveButton("सेव",null).create();
        dialog.setOnShowListener(unused->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(!target.equals(workspace)||!role.equals(master&&masterPreviewAllowed?"MASTER_ADMIN":"CANDIDATE")
                    ||!store.exists(target)||!MapPresentation.canEdit(role,target)){dialog.dismiss();return;}
            String[] a=new String[keys.length],b=new String[keys.length];
            for(int i=0;i<keys.length;i++){a[i]=hi[i].getText().toString();b[i]=en[i].getText().toString();}
            if(mapPresentation.save(role,target,a,b,MapPresentation.Theme.values()[themes.getSelectedItemPosition()])){
                dialog.dismiss();done(true);
            }else Toast.makeText(this,"1–36 letters / numbers / spaces per label",Toast.LENGTH_LONG).show();
        }));
        dialog.show();
    }
    private void addSurveyButton(){
        button("अनाम सार्वजनिक मुद्दे सर्वे / Form Builder",()->{
            android.content.Intent intent=new android.content.Intent(this,com.boothmitra.pro.ui.shared.survey.NeutralSurveyActivity.class);
            intent.putExtra("workspace_id",workspace);intent.putExtra("can_configure",true);intent.putExtra("can_answer",false);
            startActivity(intent);
        });
        button("Survey Operator — काल्पनिक response preview",()->{
            android.content.Intent intent=new android.content.Intent(this,com.boothmitra.pro.ui.shared.survey.NeutralSurveyActivity.class);
            intent.putExtra("workspace_id",workspace);intent.putExtra("can_configure",false);intent.putExtra("can_answer",true);startActivity(intent);
        });
    }
    private void savePdf(){
        pendingWorkspace=workspace;
        pendingDesign=store.effective(workspace).encode();
        pendingRevision=revisionKey();
        android.content.Intent intent=new android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT);
        intent.setType("application/pdf");intent.addCategory(android.content.Intent.CATEGORY_OPENABLE);
        intent.putExtra(android.content.Intent.EXTRA_TITLE,"Pro-Neutral-Template-"+workspace+".pdf");
        try{startActivityForResult(intent,CREATE_FIXTURE_PDF);}
        catch(RuntimeException e){pendingWorkspace=null;Toast.makeText(this,"PDF save उपलब्ध नहीं",Toast.LENGTH_SHORT).show();}
    }
    @Override protected void onActivityResult(int request,int result,android.content.Intent data){
        super.onActivityResult(request,result,data);
        if(request!=CREATE_FIXTURE_PDF)return;
        String work=pendingWorkspace, design=pendingDesign, revision=pendingRevision;
        pendingWorkspace=pendingDesign=pendingRevision=null;
        if(result!=RESULT_OK||data==null||data.getData()==null)return;
        if(work==null||!work.equals(workspace)||!store.effective(workspace).encode().equals(design)
            ||!revision.equals(revisionKey())){
            Toast.makeText(this,"Workspace/design बदल गया; PDF फिर चुनें",Toast.LENGTH_LONG).show();return;
        }
        try(java.io.OutputStream out=getContentResolver().openOutputStream(data.getData(),"w")){
            if(out==null)throw new java.io.IOException("No output stream");
            WorkspaceDesign d=WorkspaceDesign.decode(design);
            android.graphics.pdf.PdfDocument doc=new android.graphics.pdf.PdfDocument();
            try{
                android.graphics.pdf.PdfDocument.Page page=doc.startPage(new android.graphics.pdf.PdfDocument.PageInfo.Builder(595,842,1).create());
                android.graphics.Canvas canvas=page.getCanvas();android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                paint.setColor(d.palette.background);canvas.drawRect(36,36,559,95,paint);
                paint.setColor(d.palette.foreground);paint.setTextSize(20);canvas.drawText("PUBLIC INFORMATION - DEMO",48,70,paint);
                paint.setColor(Color.BLACK);float size=d.print==WorkspaceDesign.PrintLayout.COMPACT?14:d.print==WorkspaceDesign.PrintLayout.LARGE_TEXT?24:18;
                paint.setTextSize(size);float y=132;
                for(String line:new String[]{"Workspace "+work+" | template "+revision,"Layout: "+d.print.name(),"Public centre: Sample centre","Facilities: Fictional information only"}){canvas.drawText(line,48,y,paint);y+=size+18;}
                doc.finishPage(page);doc.writeTo(out);
            }finally{doc.close();}
            Toast.makeText(this,"Neutral template PDF सेव हुआ",Toast.LENGTH_SHORT).show();
        }catch(Exception e){Toast.makeText(this,"PDF सेव नहीं हुआ",Toast.LENGTH_LONG).show();}
    }
    private String revisionKey(){return store.masterRevision()+"/"+store.tenantDefaultRevision(workspace)+"/"+store.localRevision(workspace);}
    private void previewLogin(LoginTheme theme) {
        // Preview only: none of the sample login controls can authenticate or open a dashboard.
        ViewFactory.show(this, theme);
    }
    private void chooseLoginTheme(int mode) {
        final String target=workspace;
        final LoginTheme current=mode==0?loginThemes.global():mode==1?loginThemes.assigned(target):loginThemes.effective(target);
        final LinearLayout form=new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(24,12,24,12);
        final String[] labels={"Primary (header/button)","Secondary (branding)","Background","Text"};
        final int[] colors={current.primary,current.secondary,current.background,current.text};
        final android.widget.EditText[] inputs=new android.widget.EditText[4];
        for(int i=0;i<inputs.length;i++){
            TextView label=new TextView(this);label.setText(labels[i]);form.addView(label);
            inputs[i]=new android.widget.EditText(this);inputs[i].setSingleLine(true);
            inputs[i].setText(LoginTheme.hex(colors[i]));inputs[i].setContentDescription(labels[i]);form.addView(inputs[i]);
        }
        android.app.AlertDialog dialog=new AlertDialog.Builder(this)
            .setTitle("Login रंग बदलें — डेमो")
            .setMessage("#RRGGBB; पढ़ने योग्य contrast आवश्यक है।")
            .setView(form).setNegativeButton("रद्द",null).setNeutralButton("Preview",null)
            .setPositiveButton("Save",null).create();
        dialog.setOnShowListener(v -> {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(w -> {
                try { previewLogin(readTheme(inputs)); } catch(IllegalArgumentException e){ Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show(); }
            });
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w -> {
                if((mode<2)!=master||!target.equals(workspace))return;
                try {
                    LoginTheme chosen=readTheme(inputs);
                    boolean ok=mode==0?loginThemes.publishGlobal(chosen):mode==1?loginThemes.publishAssigned(target,chosen):loginThemes.publishOverride(target,chosen);
                    if(ok)dialog.dismiss();
                    done(ok);
                } catch(IllegalArgumentException e){ Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show(); }
            });
        });
        dialog.show();
    }
    private static LoginTheme readTheme(android.widget.EditText[] v){
        return new LoginTheme(LoginTheme.parseColor(v[0].getText().toString()),LoginTheme.parseColor(v[1].getText().toString()),
            LoginTheme.parseColor(v[2].getText().toString()),LoginTheme.parseColor(v[3].getText().toString()));
    }
    private static final class ViewFactory {
        static void show(Activity activity, LoginTheme theme) {
            android.view.View content=activity.getLayoutInflater().inflate(com.boothmitra.pro.R.layout.activity_login,null,false);
            LoginThemeView.apply(content,theme);
            LoginIdentityPreview.wire(content);
            content.findViewById(com.boothmitra.pro.R.id.login_demo).setEnabled(false);
            content.findViewById(com.boothmitra.pro.R.id.login_help).setEnabled(false);
            content.findViewById(com.boothmitra.pro.R.id.login_forgot).setEnabled(false);
            content.findViewById(com.boothmitra.pro.R.id.login_language).setEnabled(false);
            content.findViewById(com.boothmitra.pro.R.id.login_qr_preview).setEnabled(false);
            ((TextView)content.findViewById(com.boothmitra.pro.R.id.login_version)).setText("DEMO • रंग पूर्वावलोकन");
            new AlertDialog.Builder(activity).setTitle("Login colour preview").setView(content).setPositiveButton("बंद",null).show();
        }
    }
    private void choose(int mode){
        final String target=workspace;WorkspaceDesign current=mode==0?store.masterDesign():mode==1?store.tenantDefault(target):store.effective(target);
        LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);
        android.widget.Spinner palette=spinner(layout,WorkspaceDesign.Palette.values(),current.palette.ordinal());
        android.widget.Spinner print=spinner(layout,WorkspaceDesign.PrintLayout.values(),current.print.ordinal());
        android.widget.Spinner share=spinner(layout,WorkspaceDesign.ShareLayout.values(),current.share.ordinal());
        new AlertDialog.Builder(this).setTitle(mode==0?"Master global default बदलें":mode==1?"Workspace "+target+" का Master default":"Workspace "+target+" override")
            .setMessage(mode==0?"Global inherited workspaces बदलेंगे; existing overrides सुरक्षित रहेंगे।":"केवल चुने हुए काल्पनिक workspace का design बदलेगा।")
            .setView(layout).setNegativeButton("रद्द",null).setPositiveButton("Publish",(d,w)->{
                if((mode<2)!=master||!target.equals(workspace))return;
                WorkspaceDesign design=new WorkspaceDesign(WorkspaceDesign.Palette.values()[palette.getSelectedItemPosition()],WorkspaceDesign.PrintLayout.values()[print.getSelectedItemPosition()],WorkspaceDesign.ShareLayout.values()[share.getSelectedItemPosition()]);
                done(mode==0?store.publishMaster(design):mode==1?store.publishTenantDefault(target,design):store.publishOverride(target,design));
            }).show();
    }
    private android.widget.Spinner spinner(LinearLayout layout,Object[] choices,int selected){
        android.widget.Spinner spinner=new android.widget.Spinner(this);
        spinner.setAdapter(new android.widget.ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,choices));
        spinner.setSelection(selected);layout.addView(spinner);return spinner;
    }
}
