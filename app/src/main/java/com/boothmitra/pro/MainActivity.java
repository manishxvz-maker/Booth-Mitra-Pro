package com.boothmitra.pro;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.widget.Toast;
import java.io.OutputStream;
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
    private final DemoRoundReport report = DemoRoundReport.example();
    private static final int CREATE_PDF = 301;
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
        TextView ls = new TextView(this); ls.setText("लोकसभा: DEMO-LS\nडेमो अनुमति: विधानसभा A"); root.addView(ls);
        Button a = new Button(this); a.setText("विधानसभा A — Part 1"); a.setOnClickListener(v -> show(ConstituencyDemo.SEGMENT_A)); root.addView(a);
        Button b = new Button(this); b.setText("विधानसभा B — Part 1"); b.setOnClickListener(v -> show(ConstituencyDemo.SEGMENT_B)); root.addView(b);
        status = new TextView(this); status.setTextSize(18); status.setPadding(0,dp(12),0,dp(12)); root.addView(status);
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
        TextView note = new TextView(this); note.setText("लाइव QR, AI, क्लाउड, सर्वे और Bluetooth प्रिंटिंग बंद हैं। रिपोर्ट में केवल काल्पनिक कुल संख्याएँ हैं।"); root.addView(note);
        scroll.addView(root); setContentView(scroll); show(ConstituencyDemo.SEGMENT_A);
    }
    private void show(String segment) {
        java.util.List<String> parts = ConstituencyDemo.parts(segment, ConstituencyDemo.SEGMENT_A);
        status.setText(parts.isEmpty() ? "इस विधानसभा के भाग की डेमो अनुमति नहीं है।" : "उपलब्ध भाग: " + parts.get(0));
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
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
    private int dp(int x) { return Math.round(x * getResources().getDisplayMetrics().density); }
}
