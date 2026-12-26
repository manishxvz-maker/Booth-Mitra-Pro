package com.boothmitra.pro.workspace;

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
    private String workspace="A";
    private LinearLayout body;
    private boolean master=false;
    private boolean masterPreviewAllowed;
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
        store=new WorkspaceDesignStore(getSharedPreferences("pro_v17_design_fixture",MODE_PRIVATE));
        if(state!=null){String saved=state.getString("workspace");if(WorkspaceDesign.validWorkspace(saved)&&store.exists(saved))workspace=saved;master=masterPreviewAllowed && state.getBoolean("master",false);}
        render();
    }
    @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);state.putString("workspace",workspace);state.putBoolean("master",master);}
    private TextView text(String value){TextView view=new TextView(this);view.setText(value);view.setTextSize(17);view.setPadding(0,12,0,12);body.addView(view);return view;}
    private void button(String value,Runnable action){Button b=new Button(this);b.setText(value);b.setOnClickListener(v->action.run());body.addView(b);}
    private void done(boolean result){Toast.makeText(this,result?"सेव हुआ":"सेव नहीं हुआ",Toast.LENGTH_SHORT).show();render();}
    private void render(){
        ScrollView scroll=new ScrollView(this);body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(20,20,20,20);body.setBackgroundColor(Color.WHITE);scroll.addView(body);
        text("Workspace Preview — काल्पनिक A/B/C; वास्तविक login या server नहीं");
        text("Master → Candidate → अनेक Sector Admin → Main Operator → Task Operators\nBooth, Survey, Print — अलग सीमित अनुमति (Backend reference)");
        if(masterPreviewAllowed)button(master?"डेमो भूमिका: Master (बदलें)":"डेमो भूमिका: Candidate (बदलें)",()->{master=!master;render();});
        else text("Candidate demo preview • no real account");
        for(String id:new String[]{"A","B","C"})if(store.exists(id))button("Workspace "+id+(id.equals(workspace)?" ✓":""),()->{workspace=id;render();});
        if(master){
            if(!store.exists("C"))button("नया काल्पनिक Workspace C",()->{boolean result=store.provisionC();if(result)workspace="C";done(result);});
            button("Master catalogue refresh — demo revision",()->done(store.refreshCatalogue()));
            button("Master global design default",()->choose(0));
            button("Workspace "+workspace+" का Master default design",()->choose(1));
            if(store.overridden(workspace))button("Workspace "+workspace+" override स्पष्ट रूप से reset करें",()->new AlertDialog.Builder(this)
                .setTitle("Override reset?").setMessage("केवल active design inherited होगा। पुराने version सुरक्षित रहेंगे।")
                .setNegativeButton("रद्द",null).setPositiveButton("Reset",(d,w)->done(store.resetOverride(workspace))).show());
        }else button("Workspace "+workspace+" design बदलें",()->choose(2));
        WorkspaceDesign design=store.effective(workspace);
        TextView header=text("Workspace "+workspace+" | Booth Mitra Pro\n"+(store.overridden(workspace)?"Override":"Inherited default"));
        header.setTextColor(design.palette.foreground);header.setBackgroundColor(design.palette.background);
        text("Master catalogue revision "+store.catalogue()+" • initial revision "+store.initialCatalogue(workspace)
            +"\nMaster template v"+store.masterRevision()+" • assigned default v"+store.tenantDefaultRevision(workspace)+" • local template v"+store.localRevision(workspace));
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
    private void addSurveyButton(){
        button("अनाम सार्वजनिक मुद्दे सर्वे / Form Builder",()->{
            android.content.Intent intent=new android.content.Intent(this,com.boothmitra.pro.survey.NeutralSurveyActivity.class);
            intent.putExtra("workspace_id",workspace);intent.putExtra("can_configure",true);intent.putExtra("can_answer",false);
            startActivity(intent);
        });
        button("Survey Operator — काल्पनिक response preview",()->{
            android.content.Intent intent=new android.content.Intent(this,com.boothmitra.pro.survey.NeutralSurveyActivity.class);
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
