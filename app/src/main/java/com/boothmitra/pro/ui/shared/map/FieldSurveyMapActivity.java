package com.boothmitra.pro.ui.shared.map;

import com.boothmitra.pro.map.*;
import com.boothmitra.pro.*;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.Gravity;
import android.widget.*;
import android.graphics.Color;
import com.boothmitra.pro.ProWorkspace;
import com.boothmitra.pro.data.VoterDatabaseHelper;
import org.osmdroid.config.Configuration;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.tileprovider.tilesource.XYTileSource;
import java.io.File;

/** Public-centre map only; no household pins, GPS tracking, or personal data. */
public final class FieldSurveyMapActivity extends Activity {
    private MapView map;
    private VoterDatabaseHelper db;
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        ProWorkspace.Role role;
        try{role=ProWorkspace.Role.valueOf(getIntent().getStringExtra("role"));}catch(Exception e){finish();return;}
        db=new VoterDatabaseHelper(this);
        String key=getIntent().getStringExtra("centre_key");
        ProWorkspace.Centre centre=null;
        for(ProWorkspace.Centre c:db.visible(role,""))if(c.key().equals(key))centre=c;
        if(centre==null){finish();return;}
        final ProWorkspace.Centre selected=centre;
        Configuration.getInstance().load(getApplicationContext(),PreferenceManager.getDefaultSharedPreferences(getApplicationContext()));
        File dir=new File(getFilesDir(),"centre-map");dir.mkdirs();
        Configuration.getInstance().setOsmdroidBasePath(dir);
        Configuration.getInstance().setOsmdroidTileCache(new File(dir,"tiles"));
        Configuration.getInstance().setUserAgentValue("BoothMitraPro/1.5-test");
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        TextView title=new TextView(this);title.setText("सार्वजनिक केंद्र — "+selected.name+"\nकाल्पनिक catalogue; केवल अधिकृत सार्वजनिक स्थान");root.addView(title);
        FrameLayout box=new FrameLayout(this);root.addView(box,new LinearLayout.LayoutParams(-1,0,1));
        map=new MapView(this);map.setTileSource(new XYTileSource("OSM-centre",0,19,256,".png",new String[]{"https://tile.openstreetmap.org/"},"© OpenStreetMap contributors"));
        map.setMultiTouchControls(true);box.addView(map,new FrameLayout.LayoutParams(-1,-1));
        double lat=21.2514,lng=81.6296,zoom=12;
        String savedPin=db.location(role,selected);
        try{String[] xy=savedPin.split(", ");lat=Double.parseDouble(xy[0]);lng=Double.parseDouble(xy[1]);zoom=16;}catch(Exception ignored){}
        map.getController().setZoom(zoom);map.getController().setCenter(new GeoPoint(lat,lng));
        TextView fixed=new TextView(this);fixed.setText("✚");fixed.setTextSize(32);fixed.setTextColor(Color.RED);fixed.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams pin=new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER);box.addView(fixed,pin);
        TextView attr=new TextView(this);attr.setText("© OpenStreetMap contributors · ऑनलाइन map");attr.setBackgroundColor(Color.WHITE);root.addView(attr);
        EditText landmark=new EditText(this);landmark.setHint("केवल सार्वजनिक landmark (कोई निजी विवरण नहीं)");landmark.setSingleLine(true);landmark.setText(db.landmark(role,selected));landmark.setEnabled(ProWorkspace.canPreviewImport(role));root.addView(landmark);
        Button save=new Button(this);save.setText("सेंटर-पिन सेव करें");save.setEnabled(ProWorkspace.canPreviewImport(role));root.addView(save);
        save.setOnClickListener(v->{
            GeoPoint point=(GeoPoint)map.getMapCenter();double y=point.getLatitude(),x=point.getLongitude();
            new AlertDialog.Builder(this).setTitle("सार्वजनिक केंद्र की लोकेशन?").setMessage(y+", "+x)
                .setNegativeButton("रद्द",null).setPositiveButton("सेव",(d,w)->{
                    try{db.savePin(role,selected,y,x,landmark.getText().toString(),true);setResult(RESULT_OK);Toast.makeText(this,"केंद्र pin सेव हुआ।",Toast.LENGTH_SHORT).show();}
                    catch(RuntimeException ex){Toast.makeText(this,"लोकेशन सेव नहीं हुई।",Toast.LENGTH_SHORT).show();}
                }).show();
        });setContentView(root);
    }
    @Override protected void onResume(){super.onResume();if(map!=null)map.onResume();}
    @Override protected void onPause(){if(map!=null)map.onPause();super.onPause();}
    @Override protected void onDestroy(){if(map!=null)map.onDetach();if(db!=null)db.close();super.onDestroy();}
}
