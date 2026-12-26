package com.boothmitra.pro.ui.shared.map;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.Gravity;
import android.widget.*;
import com.boothmitra.pro.BuildConfig;
import com.boothmitra.pro.DemoBoundary;
import com.boothmitra.pro.EntryLanguage;
import com.boothmitra.pro.ProWorkspace;
import com.boothmitra.pro.data.VoterDatabaseHelper;
import com.boothmitra.pro.workspace.MapPresentation;
import com.boothmitra.pro.workspace.MapPresentationStore;
import org.osmdroid.config.Configuration;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.tileprovider.tilesource.XYTileSource;
import org.osmdroid.views.overlay.Marker;
import java.io.File;

/** Public-centre map only. Optional own-device foreground position is in-memory only. */
public final class FieldSurveyMapActivity extends Activity {
    private static final int LOCATION_REQUEST=907;
    private MapView map;
    private VoterDatabaseHelper db;
    private MapPresentationStore presentation;
    private MapPresentation.Theme theme;
    private String workspace, lang;
    private TextView gpsStatus;
    private Button gpsButton, ownFocus;
    private final android.os.Handler freshnessHandler=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable freshnessCheck=new Runnable(){
        @Override public void run(){
            if(!visible||!watching)return;
            if(lastPosition!=null&&!fresh(lastPosition)){
                gpsStatus.setText(tr("GPS signal पुराना है","GPS signal is stale"));
                ownFocus.setEnabled(false);
                if(ownPosition!=null){map.getOverlays().remove(ownPosition);ownPosition=null;map.invalidate();}
            }
            freshnessHandler.postDelayed(this,3000L);
        }
    };
    private LocationManager manager;
    private LocationListener listener;
    private Marker ownPosition;
    private boolean visible, watching;
    private Location lastPosition;
    private GeoPoint publicPin;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private String tr(String hi,String en){return "en".equals(lang)?en:hi;}
    private String label(MapPresentation.Label key){return presentation.label(workspace,key,lang);}
    private GradientDrawable card(int color,int radius){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;
    }
    private Button button(String title,Runnable action){
        Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextSize(14);
        b.setTextColor(theme.headerText);b.setBackground(card(theme.header,12));b.setPadding(dp(12),dp(7),dp(12),dp(7));
        b.setOnClickListener(v->action.run());return b;
    }
    private void margin(LinearLayout root,android.view.View v,int top){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(top);root.addView(v,p);
    }
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        DemoBoundary.requireIsolated(BuildConfig.DEMO_ONLY,BuildConfig.LIVE_BACKEND_ENABLED);
        ProWorkspace.Role role;
        try{role=ProWorkspace.Role.valueOf(getIntent().getStringExtra("role"));}catch(Exception e){finish();return;}
        db=new VoterDatabaseHelper(this);
        String key=getIntent().getStringExtra("centre_key");
        ProWorkspace.Centre centre=null;
        for(ProWorkspace.Centre c:db.visible(role,""))if(c.key().equals(key))centre=c;
        if(centre==null){finish();return;}
        final ProWorkspace.Centre selected=centre;
        lang=EntryLanguage.display(getSharedPreferences("pro_entry_preferences",MODE_PRIVATE).getString("language",""));
        workspace=MapPresentation.assignedWorkspace(role.name());
        presentation=new MapPresentationStore(getSharedPreferences("pro_v17_design_fixture",MODE_PRIVATE));
        theme=presentation.theme(workspace);

        Configuration.getInstance().load(getApplicationContext(),PreferenceManager.getDefaultSharedPreferences(getApplicationContext()));
        File dir=new File(getFilesDir(),"centre-map");dir.mkdirs();
        Configuration.getInstance().setOsmdroidBasePath(dir);
        Configuration.getInstance().setOsmdroidTileCache(new File(dir,"tiles"));
        Configuration.getInstance().setUserAgentValue("BoothMitraPro/1.7.6-test");
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(theme.surface);
        TextView header=new TextView(this);header.setText("Booth Mitra Pro  •  DEMO\n"+label(MapPresentation.Label.MAP));
        header.setTextColor(theme.headerText);header.setBackgroundColor(theme.header);header.setTextSize(19);header.setPadding(dp(16),dp(12),dp(16),dp(12));root.addView(header);
        TextView scope=new TextView(this);scope.setText(tr("काल्पनिक सार्वजनिक केंद्र • निजी पता / मतदाता डेटा नहीं","Fictional public centre • no private addresses or voter records"));
        scope.setTextColor(theme.text);scope.setPadding(dp(12),dp(5),dp(12),dp(5));root.addView(scope);
        FrameLayout box=new FrameLayout(this);root.addView(box,new LinearLayout.LayoutParams(-1,0,1));
        map=new MapView(this);map.setTileSource(new XYTileSource("OSM-centre",0,19,256,".png",new String[]{"https://tile.openstreetmap.org/"},"© OpenStreetMap contributors"));
        map.setMultiTouchControls(true);box.addView(map,new FrameLayout.LayoutParams(-1,-1));
        double lat=21.2514,lng=81.6296,zoom=17;
        String savedPin=db.location(role,selected);
        try{String[] xy=savedPin.split(", ");double y=Double.parseDouble(xy[0]),x=Double.parseDouble(xy[1]);
            if(Double.isFinite(y)&&Double.isFinite(x)&&Math.abs(y)<=90&&Math.abs(x)<=180){publicPin=new GeoPoint(y,x);lat=y;lng=x;zoom=17;}}
        catch(Exception ignored){}
        final GeoPoint initial=new GeoPoint(lat,lng);
        map.getController().setZoom(zoom);map.getController().setCenter(initial);

        TextView fixed=new TextView(this);fixed.setText("✚");fixed.setTextSize(34);fixed.setTextColor(theme.header);fixed.setGravity(Gravity.CENTER);
        fixed.setBackground(card(theme.pin,32));fixed.setPadding(dp(6),0,dp(6),0);
        fixed.setContentDescription(tr("सेंटर पिन","Map center pin"));
        FrameLayout.LayoutParams pin=new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.CENTER);box.addView(fixed,pin);
        LinearLayout controls=new LinearLayout(this);controls.setOrientation(LinearLayout.VERTICAL);
        FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(dp(60),-2,Gravity.TOP|Gravity.END);cp.setMargins(0,dp(10),dp(10),0);box.addView(controls,cp);
        margin(controls,button("+",()->map.getController().zoomIn()),2);
        margin(controls,button("−",()->map.getController().zoomOut()),6);
        Button reset=button("⌖",()->{map.getController().setCenter(publicPin==null?initial:publicPin);map.getController().setZoom(17.0);});
        reset.setContentDescription(tr("सेव सार्वजनिक केंद्र पर लौटें","Return to saved public centre"));margin(controls,reset,7);

        // Permanent attribution and explicit privacy/status information cannot be renamed.
        TextView attr=new TextView(this);attr.setText("© OpenStreetMap contributors • "+tr("ऑनलाइन मैप","online map"));
        attr.setTextColor(theme.text);attr.setBackgroundColor(theme.surface);root.addView(attr);
        LinearLayout bottom=new LinearLayout(this);bottom.setOrientation(LinearLayout.VERTICAL);bottom.setPadding(dp(14),dp(8),dp(14),dp(10));root.addView(bottom);
        TextView title=new TextView(this);title.setText(label(MapPresentation.Label.LOCATION)+" — "+selected.name+(publicPin==null?tr(" • कोई सेव pin नहीं"," • no saved pin"):""));
        title.setTextSize(18);title.setTextColor(theme.text);bottom.addView(title);
        gpsStatus=new TextView(this);gpsStatus.setText(tr("GPS बंद • केवल अपना स्थान देख सकते हैं","GPS off • view own location only"));gpsStatus.setTextColor(theme.text);bottom.addView(gpsStatus);
        gpsButton=button(tr("Live Location देखें","Show Live Location"),()->{
            if(watching){stopGps();return;}
            startGps();
        });margin(bottom,gpsButton,5);
        ownFocus=button(tr("मेरे स्थान पर जाएँ","Center on my location"),()->{
            if(visible&&watching&&lastPosition!=null&&fresh(lastPosition)){
                map.getController().setCenter(new GeoPoint(lastPosition.getLatitude(),lastPosition.getLongitude()));map.getController().setZoom(17.0);
            }
        });ownFocus.setEnabled(false);margin(bottom,ownFocus,4);
        EditText landmark=new EditText(this);landmark.setHint(tr("केवल सार्वजनिक landmark","Public landmark only"));landmark.setSingleLine(true);landmark.setText(db.landmark(role,selected));landmark.setTextColor(theme.text);landmark.setHintTextColor(theme.text);landmark.setEnabled(ProWorkspace.canPreviewImport(role));bottom.addView(landmark);
        Button save=button(label(MapPresentation.Label.SAVE_LOCATION),()->{
            if(!ProWorkspace.canPreviewImport(role)||!ProWorkspace.allowedDemo(role,selected))return;
            GeoPoint point=(GeoPoint)map.getMapCenter();double y=point.getLatitude(),x=point.getLongitude();
            new AlertDialog.Builder(this).setTitle(tr("काल्पनिक सार्वजनिक केंद्र की लोकेशन?","Save fictional public centre location?")).setMessage(y+", "+x)
                .setNegativeButton(tr("रद्द","Cancel"),null).setPositiveButton(tr("सेव","Save"),(d,w)->{
                    try{db.savePin(role,selected,y,x,landmark.getText().toString(),true);publicPin=new GeoPoint(y,x);title.setText(label(MapPresentation.Label.LOCATION)+" — "+selected.name);setResult(RESULT_OK);Toast.makeText(this,tr("सार्वजनिक केंद्र pin सेव हुआ।","Public centre pin saved."),Toast.LENGTH_SHORT).show();}
                    catch(RuntimeException ex){Toast.makeText(this,tr("लोकेशन सेव नहीं हुई।","Location was not saved."),Toast.LENGTH_SHORT).show();}
                }).show();
        });
        save.setEnabled(ProWorkspace.canPreviewImport(role));margin(bottom,save,6);
        setContentView(root);
    }
    private boolean permitted(){
        return checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED
            ||checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED;
    }
    private void startGps(){
        if(!visible||map==null||watching)return;
        if(!permitted()){
            new AlertDialog.Builder(this).setTitle(tr("अपने फोन की लोकेशन देखें?","View this phone's location?"))
                .setMessage(tr("केवल मैप खुला रहने पर। कोई GPS रिकॉर्ड या सिंक नहीं। अपने स्थान पर मैप ले जाने पर ऑनलाइन tiles लोड हो सकती हैं।","Foreground map only. No GPS storage or sync. Online tiles may load if you center the map on your location."))
                .setNegativeButton(tr("रद्द","Cancel"),null).setPositiveButton("OK",(d,w)->requestPermissions(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},LOCATION_REQUEST)).show();return;
        }
        // The listener only updates in-memory display state; no database, queue, analytics, or sharing.
        manager=(LocationManager)getSystemService(LOCATION_SERVICE);
        if(manager==null){gpsStatus.setText(tr("GPS उपलब्ध नहीं","GPS unavailable"));return;}
        listener=new LocationListener(){
            @Override public void onLocationChanged(Location location){if(visible&&watching)displayPosition(location);}
            @Override public void onProviderEnabled(String provider){}
            @Override public void onProviderDisabled(String provider){if(visible&&watching)gpsStatus.setText(tr("GPS provider बंद / अन्य signal की प्रतीक्षा","Provider disabled / waiting for other signal"));}
            @Override public void onStatusChanged(String provider,int status,Bundle extras){}
        };
        watching=true;boolean active=false;
        boolean fine=checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED;
        for(String provider:new String[]{LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER}){
            if(!fine&&LocationManager.GPS_PROVIDER.equals(provider))continue;
            try{if(manager.isProviderEnabled(provider)){manager.requestLocationUpdates(provider,2000L,2f,listener);active=true;}}
            catch(SecurityException|IllegalArgumentException ignored){}
        }
        if(!active){stopGps();gpsStatus.setText(tr("लोकेशन सेवा चालू करें","Enable location services"));return;}
        gpsStatus.setText(tr("GPS signal की प्रतीक्षा…","Waiting for GPS signal…"));
        gpsButton.setText(tr("Live Location बंद करें","Stop Live Location"));
        freshnessHandler.removeCallbacks(freshnessCheck);freshnessHandler.postDelayed(freshnessCheck,3000L);
    }
    private boolean fresh(Location location){
        long age=android.os.SystemClock.elapsedRealtimeNanos()-location.getElapsedRealtimeNanos();
        return age>=0&&age<=20_000_000_000L;
    }
    private void displayPosition(Location location){
        if(location==null||!location.hasAccuracy())return;
        // A stale cached reading is never described as live.
        if(!fresh(location)){gpsStatus.setText(tr("नए GPS signal की प्रतीक्षा…","Waiting for a fresh GPS signal…"));return;}
        lastPosition=new Location(location);ownFocus.setEnabled(true);
        GeoPoint point=new GeoPoint(location.getLatitude(),location.getLongitude());
        if(ownPosition==null){ownPosition=new Marker(map);ownPosition.setAnchor(Marker.ANCHOR_CENTER,Marker.ANCHOR_BOTTOM);
            ownPosition.setTitle(tr("मेरी लोकेशन (सेव नहीं)","My location (not saved)"));map.getOverlays().add(ownPosition);}
        ownPosition.setPosition(point);map.invalidate();
        // Do not auto-follow or move the centre pin. Marker tap uses a user gesture to focus on self.
        ownPosition.setOnMarkerClickListener((marker,m)->{if(visible&&watching&&lastPosition!=null&&fresh(lastPosition)){map.getController().setCenter(marker.getPosition());map.getController().setZoom(17.0);}return true;});
        String status=tr("Live GPS • अनुमानित ","Live GPS • approx. ")+Math.round(location.getAccuracy())+" m";
        if(publicPin!=null){float[] meters=new float[1];Location.distanceBetween(location.getLatitude(),location.getLongitude(),publicPin.getLatitude(),publicPin.getLongitude(),meters);
            status+=tr(" • केंद्र की सीधी दूरी "," • straight-line to centre ")+Math.round(meters[0])+" m";}
        gpsStatus.setText(status+tr(" • निजी रिकॉर्ड में सेव नहीं"," • not saved"));
    }
    private void stopGps(){
        watching=false;freshnessHandler.removeCallbacks(freshnessCheck);if(ownFocus!=null)ownFocus.setEnabled(false);if(manager!=null&&listener!=null){try{manager.removeUpdates(listener);}catch(RuntimeException ignored){}}
        listener=null;manager=null;lastPosition=null;
        if(map!=null&&ownPosition!=null){map.getOverlays().remove(ownPosition);map.invalidate();}ownPosition=null;
        if(gpsStatus!=null)gpsStatus.setText(tr("GPS बंद","GPS off"));
        if(gpsButton!=null)gpsButton.setText(tr("Live Location देखें","Show Live Location"));
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){
        super.onRequestPermissionsResult(request,permissions,results);
        if(request==LOCATION_REQUEST&&gpsStatus!=null){
            if(permitted())gpsStatus.setText(tr("अनुमति मिली; Live Location दबाएँ","Permission granted; tap Show Live Location"));
            else gpsStatus.setText(tr("GPS अनुमति नहीं मिली","Location permission denied"));
        }
    }
    @Override protected void onResume(){super.onResume();visible=true;if(map!=null)map.onResume();}
    @Override protected void onPause(){visible=false;stopGps();if(map!=null)map.onPause();super.onPause();}
    @Override protected void onDestroy(){stopGps();if(map!=null)map.onDetach();if(db!=null)db.close();super.onDestroy();}
}
