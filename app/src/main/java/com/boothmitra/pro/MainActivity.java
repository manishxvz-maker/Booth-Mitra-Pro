package com.boothmitra.pro;

import android.app.Activity;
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
        TextView note = new TextView(this); note.setText("डेमो में लाइव QR, AI, क्लाउड, सर्वे और प्रिंटिंग बंद हैं। यह अलग परीक्षण प्रोजेक्ट है।"); root.addView(note);
        scroll.addView(root); setContentView(scroll); show(ConstituencyDemo.SEGMENT_A);
    }
    private void show(String segment) {
        java.util.List<String> parts = ConstituencyDemo.parts(segment, ConstituencyDemo.SEGMENT_A);
        status.setText(parts.isEmpty() ? "इस विधानसभा के भाग की डेमो अनुमति नहीं है।" : "उपलब्ध भाग: " + parts.get(0));
    }
    private int dp(int x) { return Math.round(x * getResources().getDisplayMetrics().density); }
}
