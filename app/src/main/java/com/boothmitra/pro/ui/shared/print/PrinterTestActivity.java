package com.boothmitra.pro.ui.shared.print;

import com.boothmitra.pro.*;
import android.Manifest;
import android.app.*;
import android.bluetooth.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.widget.*;
import java.util.*;
import java.io.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
public final class PrinterTestActivity extends Activity{
    private static final UUID SPP=UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    private TextView status;private Button choose;private Spinner sample;private final ExecutorService worker=Executors.newSingleThreadExecutor();
    @Override public void onCreate(Bundle b){
        super.onCreate(b);LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(24,24,24,24);
        status=new TextView(this);status.setText("● NOT CONNECTED — पहले फोन की Bluetooth settings में ESC/POS printer pair करें। यह केवल नमूना टेस्ट है।");l.addView(status);
        sample=new Spinner(this);sample.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"सार्वजनिक सूचना टेस्ट","काल्पनिक शिक्षा नमूना — actual ballot नहीं"}));l.addView(sample);
        choose=new Button(this);choose.setText("Paired Bluetooth printer चुनें");l.addView(choose);
        choose.setOnClickListener(v->pick());setContentView(l);
    }
    private void pick(){
        if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},401);return;}
        try{
            BluetoothManager manager=getSystemService(BluetoothManager.class);BluetoothAdapter adapter=manager==null?null:manager.getAdapter();
            if(adapter==null||!adapter.isEnabled()){status.setTextColor(android.graphics.Color.RED);status.setText("● PRINTER OFFLINE — Bluetooth उपलब्ध/चालू नहीं है।");return;}
            List<BluetoothDevice> list=new ArrayList<>(adapter.getBondedDevices());if(list.isEmpty()){status.setTextColor(android.graphics.Color.RED);status.setText("● PRINTER NOT PAIRED — कोई paired device नहीं।");return;}
            String[] names=new String[list.size()];for(int i=0;i<names.length;i++)names[i]=String.valueOf(list.get(i).getName())+" ("+list.get(i).getAddress()+")";
            new AlertDialog.Builder(this).setTitle("ESC/POS printer चुनें").setItems(names,(d,i)->new AlertDialog.Builder(this).setTitle("नमूना टेस्ट भेजें?").setMessage(names[i]+" — नमूना test bytes, कोई voter data नहीं।").setNegativeButton("रद्द",null).setPositiveButton("भेजें",(a,w)->send(list.get(i))).show()).show();
        }catch(SecurityException e){status.setTextColor(android.graphics.Color.RED);status.setText("● PRINTER PERMISSION — Bluetooth permission आवश्यक है।");}
    }
    @Override public void onRequestPermissionsResult(int req,String[] permissions,int[] results){super.onRequestPermissionsResult(req,permissions,results);if(req==401&&results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)pick();else status.setText("Bluetooth permission नहीं मिली।");}
    private void send(BluetoothDevice device){
        final String text=PrintPresets.thermalSample(sample.getSelectedItemPosition()==1);choose.setEnabled(false);sample.setEnabled(false);status.setTextColor(android.graphics.Color.rgb(160,90,0));status.setText("● Connecting… printer से जुड़ रहे हैं");
        worker.execute(()->{
            String result;
            try(BluetoothSocket socket=device.createRfcommSocketToServiceRecord(SPP)){
                Handler h=new Handler(Looper.getMainLooper());Runnable timeout=()->{try{socket.close();}catch(IOException ignored){}};h.postDelayed(timeout,15000);
                try {socket.connect();OutputStream out=socket.getOutputStream();out.write(new byte[]{27,64});out.write(text.getBytes(java.nio.charset.StandardCharsets.US_ASCII));out.flush();result="Test bytes भेजे गए; connection बंद। कागज़ पर सही print हुआ या नहीं देखें।";}
                finally{h.removeCallbacks(timeout);}
            }catch(Exception e){result="Bluetooth test नहीं पूरा हुआ; pairing, ESC/POS SPP support और printer जाँचें।";}
            String message=result;runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()){status.setTextColor(message.startsWith("Test bytes")?android.graphics.Color.rgb(0,100,0):android.graphics.Color.RED);status.setText(message.startsWith("Test bytes")?"● Submitted — "+message:"● FAILED — "+message);choose.setEnabled(true);sample.setEnabled(true);}});
        });
    }
    @Override public void onDestroy(){worker.shutdown();super.onDestroy();}
}
