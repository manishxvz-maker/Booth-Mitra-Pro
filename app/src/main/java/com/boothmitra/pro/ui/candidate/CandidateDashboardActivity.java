package com.boothmitra.pro.ui.candidate;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.boothmitra.pro.BuildConfig;
import com.boothmitra.pro.DemoBoundary;

/** Candidate demo dashboard: fixed fictional numbers only; nothing is stored or sent. */
public final class CandidateDashboardActivity extends Activity {
    private static final int BLUE=0xff153781,GREEN=0xff166534,AMBER=0xff92400e,WHITE=0xffffffff;
    private LinearLayout body;
    private String page="HOME";

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        DemoBoundary.requireIsolated(BuildConfig.DEMO_ONLY,BuildConfig.LIVE_BACKEND_ENABLED);
        if(!"CANDIDATE".equals(getIntent().getStringExtra("fixture_role"))){finish();return;}
        if(state!=null)page=state.getString("page","HOME");
        show(page);
    }
    @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);state.putString("page",page);}
    @Override public void onBackPressed(){if("HOME".equals(page))super.onBackPressed();else show("HOME");}

    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable round(int color){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(16));return d;}
    private LinearLayout.LayoutParams gap(){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(10);return p;}
    private TextView text(String value,int size,int color,int back){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);
        t.setPadding(dp(14),dp(12),dp(14),dp(12));t.setBackground(round(back));body.addView(t,gap());return t;
    }
    private void card(String value){text(value,15,BLUE,WHITE);}
    private void go(String label,String target){
        Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextColor(WHITE);b.setBackground(round(BLUE));
        b.setMinHeight(dp(50));b.setOnClickListener(v->show(target));body.addView(b,gap());
    }
    private void show(String target){
        page=target;
        ScrollView scroll=new ScrollView(this);scroll.setFitsSystemWindows(true);scroll.setBackgroundColor(0xffeef2fb);
        body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(14),dp(14),dp(14),dp(20));
        scroll.addView(body);
        text("Candidate A • विधानसभा A • DEMO\nनमूना आँकड़े",17,WHITE,BLUE).setTypeface(null,Typeface.BOLD);
        switch(page){
            case "LIVE":
                text("वोट कर चुके: 6,490",20,GREEN,0xffdcfce7);text("बाकी: 5,310",20,AMBER,0xfffef3c7);
                card("✓ मतदाता 001 • बूथ 220\n✓ मतदाता 002 • बूथ 220\n✓ मतदाता 003 • बूथ 221");
                card("बाकी: मतदाता 004 • बूथ 231\nबाकी: मतदाता 005 • बूथ 232");
                card("टीम entry का नमूना • आधिकारिक आँकड़ा नहीं");break;
            case "AREA":
                card("पुरैना • बूथ 220–230\n11 बूथ • Active 6,200");card("अमलीडीह • बूथ 231–240\n10 बूथ • Active 5,600");
                card("केंद्र • बूथ 220\nपता: [केंद्र का पता]\nMap और photo अभी नहीं जुड़े");break;
            case "VOTERS":
                card("कुल मतदाता: 12,500\nActive: 11,800\nDelete हुए: 300\nजा चुके: 250\nUnverified (survey): 150");
                card("पुरैना 220–230: 6,200\nअमलीडीह 231–240: 5,600");break;
            case "SEARCH":
                EditText q=new EditText(this);q.setHint("नमूना: 001 या 004");q.setSingleLine(true);body.addView(q,gap());
                TextView result=text("Number लिखें",15,BLUE,WHITE);
                q.addTextChangedListener(new TextWatcher(){
                    public void beforeTextChanged(CharSequence s,int a,int b,int c){}
                    public void onTextChanged(CharSequence s,int a,int b,int c){
                        String k=s.toString().trim();
                        result.setText("001".equals(k)?"मतदाता 001 • बूथ 220 • पड़ा":"004".equals(k)?"मतदाता 004 • बूथ 231 • बाकी":"कोई नमूना record नहीं");
                    }
                    public void afterTextChanged(Editable e){}
                });break;
            case "TEAM":
                card("एजेंट A • बूथ 220 • हाज़िर");card("एजेंट B • बूथ 221 • हाज़िर");card("एजेंट C • बूथ 231 • गैर-हाज़िर");break;
            case "INCIDENT":
                card("नमूना report\nबूथ 224 • लंबी line • 1:40 PM\nस्थिति: जाँच में");
                card("नई report भेजना अभी नहीं जुड़ा। गंभीर घटना में तुरंत पुलिस या निर्वाचन अधिकारी को बताएँ।");break;
            case "MORE":
                card("Alerts\nबूथ 231: मतदान कम\nबूथ 224: entry रुकी");card("AI सहायक और Settings अभी नहीं जुड़े");break;
            default:
                text("वोट पड़े: 6,490 (55%)",20,GREEN,0xffdcfce7);text("बाकी: 5,310",20,AMBER,0xfffef3c7);
                go("लाइव मतदान","LIVE");go("क्षेत्र और केंद्र","AREA");go("मतदाता","VOTERS");go("Voter search","SEARCH");
                go("Booth team","TEAM");go("घटना report","INCIDENT");go("Alerts और अन्य","MORE");
        }
        if(!"HOME".equals(page))go("होम पर वापस","HOME");
        setContentView(scroll);
    }
}
