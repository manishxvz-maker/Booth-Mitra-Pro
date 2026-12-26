package com.boothmitra.pro.ui.shared.survey;

import com.boothmitra.pro.survey.*;
import com.boothmitra.pro.*;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import java.util.*;
import java.util.function.Supplier;

/** Internal Android fixture screen; capability extras are local preview settings, not server auth. */
public final class NeutralSurveyActivity extends Activity {
    private NeutralSurveyUiAccess store;
    private String workspace;
    private boolean canConfigure,canAnswer;
    private LinearLayout body;
    private NeutralForm current;
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        try{workspace=getIntent().getStringExtra("workspace_id");NeutralForm.checkWorkspace(workspace);}
        catch(RuntimeException e){finish();return;}
        canConfigure=getIntent().getBooleanExtra("can_configure",false);
        canAnswer=getIntent().getBooleanExtra("can_answer",false);
        store=new NeutralSurveyUiAccess(this);
        ScrollView scroll=new ScrollView(this);body=new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);int pad=Math.round(16*getResources().getDisplayMetrics().density);
        body.setPadding(pad,pad,pad,pad);scroll.addView(body);setContentView(scroll);
        try{current=store.open(workspace);menu();}catch(RuntimeException e){body.removeAllViews();label("स्थानीय डेमो सर्वे नहीं खुला।");}
    }
    private void heading(String text){TextView t=label(text);t.setTextSize(20);t.setTypeface(null,android.graphics.Typeface.BOLD);}
    private TextView label(String text){TextView t=new TextView(this);t.setText(text);body.addView(t);return t;}
    private Button button(String text,Runnable action){Button b=new Button(this);b.setText(text);body.addView(b);b.setOnClickListener(v->action.run());return b;}
    private CheckBox checkbox(String text,boolean checked){CheckBox b=new CheckBox(this);b.setText(text);b.setChecked(checked);body.addView(b);return b;}
    private void section(String title){
        body.removeAllViews();heading(title);
        label("वर्कस्पेस "+workspace+" · स्थानीय नमूना · कोई व्यक्तिगत विवरण नहीं");
        button("सर्वे मेनू",this::menu);
    }
    private void menu(){
        body.removeAllViews();heading("सार्वजनिक सुविधा का अनाम सर्वे");
        label("वर्कस्पेस "+workspace+" · स्थानीय डेमो (असली लॉगिन नहीं)");
        label("न प्रश्नों में नाम/फोन/जाति/राजनीतिक पसंद, न व्यक्ति/घर की लोकेशन। केवल सार्वजनिक सुविधा के पूर्वनिर्धारित विकल्प।");
        try{current=store.open(workspace);label("वर्तमान फ़ॉर्म संशोधन: "+current.revision);}
        catch(RuntimeException e){label("फ़ॉर्म पढ़ना संभव नहीं।");return;}
        if(canConfigure)button("फ़ॉर्म बनाएँ / संशोधित करें",this::builder);
        if(canAnswer)button("अनाम प्रतिक्रिया भरें",this::answer);
        button("समेकित प्रतिक्रिया इतिहास",()->history(current.revision));
        button("वापस",this::finish);
    }
    private static final class QuestionEditor {
        NeutralForm.Prompt prompt;CheckBox enabled,required;
        Spinner kind;List<CheckBox> choices;
        QuestionEditor(NeutralForm.Prompt p){this.prompt=p;}
    }
    private void builder(){
        if(!canConfigure)return;
        section("फ़ॉर्म का नया संशोधन");final NeutralForm base=current;
        label("निर्धारित प्रश्न और विकल्प चुनें। सेव करने पर नया संशोधन बनेगा, पुरानी प्रतिक्रियाएँ जस की तस रहेंगी।");
        EnumMap<NeutralForm.Prompt,NeutralForm.Question> old=new EnumMap<>(NeutralForm.Prompt.class);
        for(NeutralForm.Question q:base.questions)old.put(q.prompt,q);
        ArrayList<QuestionEditor> editors=new ArrayList<>();
        for(NeutralForm.Prompt p:NeutralForm.Prompt.values()){
            NeutralForm.Question q=old.get(p);QuestionEditor e=new QuestionEditor(p);
            e.enabled=checkbox("शामिल करें: "+p.label,q!=null);
            e.required=checkbox("उत्तर आवश्यक",q!=null&&q.required);
            e.kind=new Spinner(this);
            e.kind.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"एक विकल्प","एकाधिक विकल्प / चेकबॉक्स"}));
            e.kind.setSelection(q!=null&&q.kind==NeutralForm.Kind.MULTIPLE?1:0);body.addView(e.kind);
            e.choices=new ArrayList<>();
            for(int i=0;i<p.options().size();i++)e.choices.add(checkbox("विकल्प: "+p.options().get(i),q==null||q.choices.contains(i)));
            editors.add(e);
        }
        Button save=button("नया संशोधन सुरक्षित करें",()->{});
        save.setOnClickListener(v->{
            save.setEnabled(false);
            try{
                List<NeutralForm.Question> qs=new ArrayList<>();
                for(QuestionEditor e:editors)if(e.enabled.isChecked()){
                    List<Integer> choices=new ArrayList<>();for(int n=0;n<e.choices.size();n++)if(e.choices.get(n).isChecked())choices.add(n);
                    qs.add(new NeutralForm.Question(e.prompt,e.kind.getSelectedItemPosition()==0?NeutralForm.Kind.SINGLE:NeutralForm.Kind.MULTIPLE,
                            e.required.isChecked(),choices));
                }
                current=store.saveRevision(workspace,base.revision,qs,canConfigure);
                toast("नया फ़ॉर्म संशोधन सुरक्षित हुआ");menu();
            }catch(RuntimeException e){save.setEnabled(true);toast("फ़ॉर्म सुरक्षित नहीं हुआ। कम से कम एक प्रश्न और प्रति प्रश्न दो विकल्प चुनें; यदि फ़ॉर्म बदला हो तो मेनू से फिर खोलें।");}
        });
    }
    private void answer(){
        if(!canAnswer)return;
        section("अनाम सार्वजनिक सुविधा प्रतिक्रिया");final NeutralForm pinned=current;
        label("फ़ॉर्म संशोधन "+pinned.revision+" · व्यक्ति नहीं, सार्वजनिक सुविधा के बारे में चुनें।");
        EnumMap<NeutralForm.Prompt,Supplier<List<Integer>>> getters=new EnumMap<>(NeutralForm.Prompt.class);
        for(NeutralForm.Question q:pinned.questions){
            heading(q.prompt.label+(q.required?" *":" (वैकल्पिक)"));
            if(q.kind==NeutralForm.Kind.SINGLE){
                RadioGroup group=new RadioGroup(this);group.setOrientation(RadioGroup.VERTICAL);body.addView(group);
                Map<Integer,Integer> selected=new HashMap<>();
                if(!q.required){RadioButton skip=new RadioButton(this);skip.setId(View.generateViewId());skip.setText("उत्तर नहीं देना");group.addView(skip);group.check(skip.getId());}
                for(int k:q.choices){RadioButton b=new RadioButton(this);b.setId(View.generateViewId());b.setText(q.prompt.options().get(k));group.addView(b);selected.put(b.getId(),k);}
                getters.put(q.prompt,()->{Integer n=selected.get(group.getCheckedRadioButtonId());return n==null?Collections.emptyList():Collections.singletonList(n);});
            }else{
                List<CheckBox> boxes=new ArrayList<>();
                for(int k:q.choices)boxes.add(checkbox(q.prompt.options().get(k),false));
                getters.put(q.prompt,()->{List<Integer> choices=new ArrayList<>();for(int i=0;i<boxes.size();i++)if(boxes.get(i).isChecked())choices.add(q.choices.get(i));return choices;});
            }
        }
        CheckBox consent=checkbox("मैं केवल सार्वजनिक सुविधा पर अनाम प्रतिक्रिया दे रहा/रही हूँ। स्थानीय वर्कस्पेस में सुरक्षित करने की सहमति है।",false);
        Button submit=button("प्रतिक्रिया सुरक्षित करें",()->{});
        submit.setOnClickListener(v->{
            if(!consent.isChecked()){toast("पहले सहमति दें");return;}
            Map<NeutralForm.Prompt,List<Integer>> answers=new EnumMap<>(NeutralForm.Prompt.class);
            for(Map.Entry<NeutralForm.Prompt,Supplier<List<Integer>>> e:getters.entrySet())answers.put(e.getKey(),e.getValue().get());
            try{pinned.checkedAnswers(answers);}catch(IllegalArgumentException e){toast(e.getMessage());return;}
            submit.setEnabled(false);
            try{store.saveResponse(pinned,answers,canAnswer);toast("अनाम प्रतिक्रिया सुरक्षित हुई");menu();}
            catch(RuntimeException e){submit.setEnabled(true);toast("प्रतिक्रिया सुरक्षित नहीं हुई। फिर कोशिश करें।");}
        });
    }
    private void history(int revision){
        section("संशोधन "+revision+" की समेकित प्रतिक्रिया");
        try{
            int latest=store.latest(workspace);
            if(revision>1)button("पिछला संशोधन",()->history(revision-1));
            if(revision<latest)button("अगला संशोधन",()->history(revision+1));
            label(store.totals(store.load(workspace,revision)));
            if(canConfigure)button("समेकित संख्या स्थानीय Sync Queue में रखें (डेमो)",()->{
                try{store.queueAggregatePreview(workspace,revision,true);toast("समेकित snapshot, queue और audit एक साथ सुरक्षित; online भेजा नहीं गया।");}
                catch(RuntimeException e){toast("Save विफल; transaction rollback हुआ।");}
            });
            label("एकाधिक विकल्प होने पर विकल्पों की गिनती कुल प्रतिक्रियाओं से अधिक हो सकती है।");
        }catch(RuntimeException e){label("इतिहास पढ़ना संभव नहीं।");}
    }
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    @Override protected void onDestroy(){if(store!=null)store.close();super.onDestroy();}
}
