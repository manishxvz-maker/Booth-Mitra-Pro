package com.boothmitra.pro.ui.shared.scan;

import com.boothmitra.pro.*;
import android.app.*;
import android.content.*;
import android.os.*;
import android.graphics.*;
import android.widget.*;
import java.io.*;
import com.boothmitra.pro.data.VoterDatabaseHelper;
public final class ReviewScanActivity extends Activity{
    private long scanGeneration;private String documentId;private ProWorkspace.Role fixtureRole;private TextView status;private EditText marks;private Button save;private ImageView picture;private boolean ready;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);try{fixtureRole=ProWorkspace.Role.valueOf(getIntent().getStringExtra("fixture_role"));}catch(Exception e){finish();return;}
        if(!DemoFeatures.base(fixtureRole,DemoFeatures.Feature.QA)||!getSharedPreferences("fixture_features",MODE_PRIVATE).getBoolean(DemoFeatures.key(fixtureRole,DemoFeatures.Feature.QA),true)){finish();return;}
        LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(24,24,24,24);
        status=new TextView(this);status.setText("केवल 200-slot document QA शीट; A4 पूरा, सीधा और cropped image चुनें। वोटर शीट नहीं।");l.addView(status);
        Button choose=new Button(this);choose.setText("स्कैन/फोटो चुनें");l.addView(choose);
        picture=new ImageView(this);picture.setAdjustViewBounds(true);l.addView(picture,new LinearLayout.LayoutParams(-1,480));
        marks=new EditText(this);marks.setHint("जाँचे हुए slot नंबर, comma से अलग");l.addView(marks);
        Button history=new Button(this);history.setText("पिछली QA समीक्षा खोलें");l.addView(history);history.setOnClickListener(v->{try(VoterDatabaseHelper db=new VoterDatabaseHelper(this)){String rows=db.qaHistory();new AlertDialog.Builder(this).setTitle("लोकल QA इतिहास").setMessage(rows.isEmpty()?"कोई समीक्षा नहीं":rows).setPositiveButton("ठीक",null).show();}catch(RuntimeException ex){status.setText("इतिहास नहीं खुला");}});
        save=new Button(this);save.setText("जाँच पूर्ण — लोकल QA रिकॉर्ड सेव");save.setEnabled(false);l.addView(save);
        choose.setOnClickListener(v->{scanGeneration++;documentId=null;ready=false;save.setEnabled(false);marks.setText("");picture.setImageDrawable(null);Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,410);});
        save.setOnClickListener(v->{if(!ready)return;try{
            String m=QaScan.normalize(marks.getText().toString());final String scanned=documentId;final long gen=scanGeneration;
            new AlertDialog.Builder(this).setTitle("सत्यापित QA मार्क सेव करें?").setMessage("केवल काल्पनिक QA slot: "+(m.isEmpty()?"0":m.split(",").length)).setNegativeButton("रद्द",null).setPositiveButton("सेव",(d,w)->{
                try(VoterDatabaseHelper db=new VoterDatabaseHelper(this)){if(gen!=scanGeneration||!ready||!getSharedPreferences("fixture_features",MODE_PRIVATE).getBoolean(DemoFeatures.key(fixtureRole,DemoFeatures.Feature.QA),true))return;boolean saved=db.saveQaReview(fixtureRole,scanned,m);status.setText(saved?"लोकल QA रिकॉर्ड सेव: "+(m.isEmpty()?0:m.split(",").length):"Duplicate/conflict: पुरानी समीक्षा सुरक्षित; प्रयास audit हुआ।");ready=false;save.setEnabled(false);}
                catch(RuntimeException ex){status.setText("QA रिकॉर्ड सेव नहीं हुआ");}
            }).show();
        }catch(RuntimeException e){status.setText("1–200 तक अद्वितीय नंबर लिखें।");}});
        ScrollView s=new ScrollView(this);s.addView(l);setContentView(s);
    }
    @Override protected void onActivityResult(int req,int result,Intent data){
        super.onActivityResult(req,result,data);if(req!=410||result!=RESULT_OK||data==null||data.getData()==null)return;
        final long generation=++scanGeneration;android.net.Uri uri=data.getData();status.setText("शीट जाँच रहे हैं…");
        new Thread(()->{
            Bitmap image=null;
            try{
                BitmapFactory.Options info=new BitmapFactory.Options();info.inJustDecodeBounds=true;
                try(InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,info);}
                if(info.outWidth<650||info.outHeight<920||info.outWidth>16000||info.outHeight>16000)throw new IOException();
                BitmapFactory.Options o=new BitmapFactory.Options();o.inSampleSize=1;
                while(info.outWidth/o.inSampleSize>2400||info.outHeight/o.inSampleSize>3400)o.inSampleSize*=2;
                try(InputStream in=getContentResolver().openInputStream(uri)){image=BitmapFactory.decodeStream(in,null,o);}
                if(image==null)throw new IOException();
                OmrSheetDeltaScanner.Result r=OmrSheetDeltaScanner.scan(image);Bitmap preview=image;
                runOnUiThread(()->{if(isFinishing()||isDestroyed()||generation!=scanGeneration){preview.recycle();return;}documentId=r.documentId;picture.setImageBitmap(preview);marks.setText(r.marked);status.setText((documentId.startsWith("legacy:")?"पुरानी QA शीट: केवल समान image duplicate जाँच।\n":"Unique QA sheet ID.\n")+"अनिश्चित slots: "+(r.uncertain.isEmpty()?"कोई नहीं":r.uncertain)+"। पूरी शीट देखकर नंबर सुधारें।");ready=true;save.setEnabled(true);});
            }catch(Exception e){if(image!=null)image.recycle();runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()&&generation==scanGeneration)status.setText("शीट अस्वीकार: QR/किनारे/पूर्ण सीधी A4 फोटो जाँचें। कोई डेटा सेव नहीं।");});}
        }).start();
    }
}
