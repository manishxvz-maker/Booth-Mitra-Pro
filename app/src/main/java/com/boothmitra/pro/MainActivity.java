package com.boothmitra.pro;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.widget.Toast;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.AdapterView;
import android.widget.EditText;
import android.text.TextWatcher;
import android.text.Editable;
import java.io.OutputStream;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public final class MainActivity extends Activity {
    private static final int BLUE = Color.rgb(21,55,129), GOLD = Color.rgb(244,213,117);
    private TextView status;
    private TextView catalogue;
    private ProWorkspace.Role role = ProWorkspace.Role.MASTER_ADMIN;
    private EditText search;
    private Button preview;
    private Button importFile;
    private Button exportFile;
    private ProWorkspace.Role pickerRole;
    private final DemoRoundReport report = DemoRoundReport.example();
    private static final int CREATE_PDF = 301, OPEN_CSV=302, CREATE_CSV=303, CREATE_REVIEW_PDF=304;
    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(20), dp(20), dp(20)); root.setBackgroundColor(Color.WHITE);
        TextView title = new TextView(this); title.setText("बूथ मित्र प्रो | Booth Mitra Pro");
        title.setTextColor(GOLD); title.setBackgroundColor(BLUE); title.setTextSize(24);
        title.setTypeface(null, Typeface.BOLD); title.setPadding(dp(16),dp(16),dp(16),dp(16)); root.addView(title);
        TextView label = new TextView(this); label.setText("लोकसभा → विधानसभा → भाग\nकाल्पनिक डेमो • कोई वास्तविक मतदाता डेटा नहीं");
        label.setTextSize(18); label.setPadding(0,dp(16),0,dp(16)); root.addView(label);
        TextView ls = new TextView(this); ls.setText("लोकसभा: DEMO-LS\nभूमिका के अनुसार डेमो अनुमति"); root.addView(ls);
        Button a = new Button(this); a.setText("विधानसभा A — Part 1"); a.setOnClickListener(v -> show(ConstituencyDemo.SEGMENT_A)); root.addView(a);
        Button b = new Button(this); b.setText("विधानसभा B — Part 1"); b.setOnClickListener(v -> show(ConstituencyDemo.SEGMENT_B)); root.addView(b);
        status = new TextView(this); status.setTextSize(18); status.setPadding(0,dp(12),0,dp(12)); root.addView(status);
        TextView roleLabel = new TextView(this); roleLabel.setText("डेमो भूमिका (वास्तविक लॉगिन नहीं)"); root.addView(roleLabel);
        Spinner roles = new Spinner(this); roles.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Master Admin","Admin","Operator"})); root.addView(roles);
        search = new EditText(this); search.setHint("केंद्र/भाग खोजें"); root.addView(search);
        catalogue = new TextView(this); catalogue.setPadding(0,dp(12),0,dp(12)); root.addView(catalogue);
        preview = new Button(this); preview.setText("Data Management — नमूना CSV preview");
        preview.setOnClickListener(v -> {
            String csv=role==ProWorkspace.Role.ADMIN ? ProWorkspace.DEMO_CSV.substring(0,ProWorkspace.DEMO_CSV.lastIndexOf('\n')) : ProWorkspace.DEMO_CSV;
            try { catalogue.setText("पूर्वावलोकन: "+ProWorkspace.previewImport(role,csv).size()+" केंद्र; कोई डेटा सेव नहीं हुआ।"); }
            catch (RuntimeException ex) { catalogue.setText("पूर्वावलोकन अनुमति नहीं या अमान्य डेटा।"); }
        }); root.addView(preview);
        importFile = new Button(this); importFile.setText("फोन से CSV preview");
        importFile.setOnClickListener(v -> { pickerRole=role; Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("text/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,OPEN_CSV); });root.addView(importFile);
        exportFile = new Button(this); exportFile.setText("अपने डेमो केंद्रों का CSV सेव करें");
        exportFile.setOnClickListener(v -> { pickerRole=role; Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("text/csv");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,"Pro-DEMO-centres.csv");startActivityForResult(i,CREATE_CSV); });root.addView(exportFile);
        roles.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> parent,android.view.View v,int position,long id){role=ProWorkspace.Role.values()[position];search.setText("");renderCatalogue();show(ConstituencyDemo.SEGMENT_A);}
            public void onNothingSelected(AdapterView<?> parent){}
        });
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int c,int a){}
            public void onTextChanged(CharSequence s,int st,int before,int count){renderCatalogue();}
            public void afterTextChanged(Editable e){}
        });
        renderCatalogue();
        TextView reportTitle = new TextView(this); reportTitle.setText("कुल गणना रिपोर्ट — काल्पनिक डेमो");
        reportTitle.setTextSize(18); reportTitle.setTypeface(null, Typeface.BOLD); root.addView(reportTitle);
        TextView summary = new TextView(this); summary.setText(report.display()); root.addView(summary);
        Button savePdf = new Button(this); savePdf.setText("A4 डेमो रिपोर्ट PDF सेव करें");
        savePdf.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.setType("application/pdf"); i.addCategory(Intent.CATEGORY_OPENABLE);
            i.putExtra(Intent.EXTRA_TITLE, "Booth-Mitra-Pro-DEMO.pdf");
            startActivityForResult(i, CREATE_PDF);
        }); root.addView(savePdf);
        Button reviewSheet = new Button(this); reviewSheet.setText("A4 दस्तावेज़ समीक्षा शीट (डेमो) ");
        reviewSheet.setOnClickListener(v -> {
            Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT); i.setType("application/pdf");
            i.addCategory(Intent.CATEGORY_OPENABLE); i.putExtra(Intent.EXTRA_TITLE,"Pro-DEMO-Document-Review.pdf");
            startActivityForResult(i,CREATE_REVIEW_PDF);
        });root.addView(reviewSheet);
        TextView note = new TextView(this); note.setText("लाइव QR, AI, क्लाउड, सर्वे और Bluetooth प्रिंटिंग बंद हैं। रिपोर्ट में केवल काल्पनिक कुल संख्याएँ हैं।"); root.addView(note);
        scroll.addView(root); setContentView(scroll); show(ConstituencyDemo.SEGMENT_A);
    }
    private void show(String segment) {
        String selected = null;
        for(ProWorkspace.Centre c:ProWorkspace.visible(role,ProWorkspace.parsePreview(ProWorkspace.DEMO_CSV),"")) if(c.vs.equals(segment)) selected=c.key();
        status.setText(selected==null ? "इस विधानसभा के भाग की डेमो अनुमति नहीं है।" : "उपलब्ध भाग: " + selected);
    }
    private void renderCatalogue(){
        if(catalogue==null||search==null||preview==null)return;
        StringBuilder text=new StringBuilder("काल्पनिक मतदान केंद्र\n");
        for(ProWorkspace.Centre c:ProWorkspace.visible(role,ProWorkspace.parsePreview(ProWorkspace.DEMO_CSV),search.getText().toString())) text.append(c.display()).append('\n');
        catalogue.setText(text.toString());int visibility=ProWorkspace.canPreviewImport(role)?android.view.View.VISIBLE:android.view.View.GONE;preview.setVisibility(visibility);importFile.setVisibility(visibility);exportFile.setVisibility(visibility);
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if ((request==OPEN_CSV||request==CREATE_CSV) && result==RESULT_OK && data!=null && data.getData()!=null) {
            if(pickerRole!=role||!ProWorkspace.canPreviewImport(role)){Toast.makeText(this,"भूमिका बदली; डेटा नहीं खोला",Toast.LENGTH_SHORT).show();return;}
            try {
                if(request==OPEN_CSV){
                    try(InputStream in=getContentResolver().openInputStream(data.getData());ByteArrayOutputStream buffer=new ByteArrayOutputStream()){
                        if(in==null)throw new java.io.IOException("Cannot open");byte[] block=new byte[4096];int n;
                        while((n=in.read(block))!=-1){if(buffer.size()+n>65536)throw new java.io.IOException("CSV too large");buffer.write(block,0,n);}
                        String csv=new String(buffer.toByteArray(),StandardCharsets.UTF_8);
                        catalogue.setText("पूर्वावलोकन: "+ProWorkspace.previewImport(role,csv).size()+" केंद्र; कोई डेटा सेव नहीं हुआ।");
                    }
                } else {
                    StringBuilder csv=new StringBuilder(ProWorkspace.HEADER).append('\n');
                    for(ProWorkspace.Centre c:ProWorkspace.visible(role,ProWorkspace.parsePreview(ProWorkspace.DEMO_CSV),""))csv.append(c.state).append(',').append(c.election).append(',').append(c.ls).append(',').append(c.vs).append(',').append(c.sector).append(',').append(c.part).append(',').append(c.name).append('\n');
                    try(OutputStream out=getContentResolver().openOutputStream(data.getData(),"w")){if(out==null)throw new java.io.IOException("Cannot open");out.write(csv.toString().getBytes(StandardCharsets.UTF_8));}
                    Toast.makeText(this,"डेमो CSV सेव हुई",Toast.LENGTH_SHORT).show();
                }
            } catch(Exception ex){Toast.makeText(this,"CSV स्वीकार/सेव नहीं हुई",Toast.LENGTH_LONG).show();}
            finally {pickerRole=null;}
            return;
        }
        if(request==CREATE_REVIEW_PDF && result==RESULT_OK && data!=null && data.getData()!=null){
            writeReviewPdf(data);return;
        }
        if (request != CREATE_PDF || result != RESULT_OK || data == null || data.getData() == null) return;
        PdfDocument document = new PdfDocument();
        PdfDocument.Page page = document.startPage(new PdfDocument.PageInfo.Builder(595,842,1).create());
        Canvas canvas = page.getCanvas();
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG); paint.setColor(BLUE); paint.setTextSize(24);
        canvas.drawText("Booth Mitra Pro - A4 DEMO", 42,64,paint);
        paint.setTextSize(16); paint.setColor(Color.BLACK); int y = 108;
        for (String line : report.display().split("\\n")) { canvas.drawText(line,42,y,paint); y += 30; }
        paint.setTextSize(12); canvas.drawText("Fictional data only. Not an official election result.",42,y+30,paint);
        document.finishPage(page);
        try (OutputStream out = getContentResolver().openOutputStream(data.getData(),"w")) {
            if (out == null) throw new java.io.IOException("Unable to open chosen file");
            document.writeTo(out); out.flush();
            Toast.makeText(this,"डेमो PDF सेव हुई",Toast.LENGTH_SHORT).show();
        } catch (Exception ex) {
            Toast.makeText(this,"PDF सेव नहीं हुई",Toast.LENGTH_LONG).show();
        } finally { document.close(); }
    }
    private void writeReviewPdf(Intent data){
        final int total=200;
        PdfDocument document=new PdfDocument();
        try {
            for(int index=1;index<=ReviewSheet.pages(total);index++){
                PdfDocument.Page page=document.startPage(new PdfDocument.PageInfo.Builder(595,842,index).create());
                Canvas canvas=page.getCanvas(); Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
                paint.setColor(BLUE);paint.setTextSize(20);canvas.drawText("Booth Mitra Pro - Document Review DEMO",28,42,paint);
                paint.setColor(Color.BLACK);paint.setTextSize(11);canvas.drawText("QA slots only - not voter serials or attendance",28,66,paint);
                canvas.drawText("Page "+index+" | Slots "+ReviewSheet.first(total,index)+" - "+ReviewSheet.last(total,index),28,84,paint);
                float x=28,y=112,w=53.5f,h=32f;
                for(int n=ReviewSheet.first(total,index); n<=ReviewSheet.last(total,index);n++){
                    int offset=n-ReviewSheet.first(total,index),r=offset/ReviewSheet.COLUMNS,c=offset%ReviewSheet.COLUMNS;
                    float left=x+c*w,top=y+r*h;
                    paint.setStyle(Paint.Style.STROKE);canvas.drawRect(left,top,left+w,top+h,paint);canvas.drawCircle(left+37,top+17,6,paint);
                    paint.setStyle(Paint.Style.FILL);paint.setTextSize(10);canvas.drawText(String.valueOf(n),left+6,top+20,paint);
                }
                canvas.drawText("Fictional document QA checklist. Not an official voting record.",28,790,paint);
                document.finishPage(page);
            }
            try(OutputStream out=getContentResolver().openOutputStream(data.getData(),"w")){
                if(out==null)throw new java.io.IOException("Cannot open output");document.writeTo(out);
            }
            Toast.makeText(this,"डेमो समीक्षा शीट सेव हुई",Toast.LENGTH_SHORT).show();
        } catch(Exception ex){Toast.makeText(this,"समीक्षा शीट सेव नहीं हुई",Toast.LENGTH_LONG).show();}
        finally {document.close();}
    }
    private int dp(int x) { return Math.round(x * getResources().getDisplayMetrics().density); }
}
