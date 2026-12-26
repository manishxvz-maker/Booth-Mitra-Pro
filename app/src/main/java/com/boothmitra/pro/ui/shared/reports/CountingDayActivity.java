package com.boothmitra.pro.ui.shared.reports;

import com.boothmitra.pro.*;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

public final class CountingDayActivity extends Activity {
    private DemoRoundReport report;
    private EditText round, a, b;
    private TextView summary;
    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        setContentView(R.layout.activity_counting_day);
        report = DemoRoundReport.example();
        round = findViewById(R.id.et_round);
        a = findViewById(R.id.et_option_a);
        b = findViewById(R.id.et_option_b);
        summary = findViewById(R.id.tv_rounds_summary);
        findViewById(R.id.btn_add_round).setOnClickListener(v -> update(false));
        findViewById(R.id.btn_correct_round).setOnClickListener(v -> update(true));
        render();
    }
    private void update(boolean correction) {
        try {
            int key = Integer.parseInt(round.getText().toString().trim());
            long first = Long.parseLong(a.getText().toString().trim());
            long second = Long.parseLong(b.getText().toString().trim());
            if(correction) {
                new AlertDialog.Builder(this).setTitle("काल्पनिक राउंड सुधारें?")
                    .setNegativeButton("रद्द",null).setPositiveButton("सुधारें",(dialog,which)->apply(key,first,second,true)).show();
            } else apply(key,first,second,false);
        } catch(RuntimeException e) { Toast.makeText(this,"सही अभ्यास संख्या दर्ज करें।",Toast.LENGTH_SHORT).show(); }
    }
    private void apply(int key,long first,long second,boolean correction) {
        try {
            boolean changed = correction ? report.replaceRound(key,first,second) : report.addRound(key,first,second);
            if(!changed) { Toast.makeText(this,correction?"राउंड नहीं मिला।":"राउंड पहले से मौजूद है।",Toast.LENGTH_SHORT).show(); return; }
            render();
        } catch(RuntimeException e) { Toast.makeText(this,"अमान्य अभ्यास संख्या।",Toast.LENGTH_SHORT).show(); }
    }
    private void render() { summary.setText(report.display()+"\nकेवल इस स्क्रीन का अभ्यास; स्थायी डेटा सेव नहीं होता।"); }
}
