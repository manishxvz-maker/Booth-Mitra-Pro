package com.boothmitra.pro.data;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ImageView;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Read-only preview of an authorized public-centre image chosen through Android's document picker.
 * No remote shared-link rewriting, personal voter identifiers, uploads or tap navigation. */
public final class VoterPhotoDriveHelper {
    private static final ExecutorService WORKER=Executors.newSingleThreadExecutor();
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private VoterPhotoDriveHelper(){}
    public static void loadIntoViewOnly(Context context,ImageView view,String link){
        final Object token=new Object();view.setTag(token);view.setImageDrawable(null);view.setVisibility(View.GONE);
        view.setClickable(false);view.setOnClickListener(null);
        if(link==null||!link.startsWith("content://"))return;
        Context app=context.getApplicationContext();
        WORKER.execute(()->{
            Bitmap result=null;
            try {
                Uri uri=Uri.parse(link);ContentResolver resolver=app.getContentResolver();
                String mime=resolver.getType(uri);if(mime==null||!mime.startsWith("image/"))throw new IllegalArgumentException();
                BitmapFactory.Options info=new BitmapFactory.Options();info.inJustDecodeBounds=true;
                try(InputStream in=resolver.openInputStream(uri)){if(in!=null)BitmapFactory.decodeStream(in,null,info);}
                if(info.outWidth<=0||info.outHeight<=0||info.outWidth>16000||info.outHeight>16000)throw new IllegalArgumentException();
                BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=1;
                while(Math.max(info.outWidth,info.outHeight)/opts.inSampleSize>1024)opts.inSampleSize*=2;
                try(InputStream in=resolver.openInputStream(uri)){if(in!=null)result=BitmapFactory.decodeStream(in,null,opts);}
            }catch(Exception ignored){}
            Bitmap image=result;MAIN.post(()->{
                if(view.getTag()!=token||!view.isAttachedToWindow()){if(image!=null)image.recycle();return;}
                if(image!=null){view.setImageBitmap(image);view.setVisibility(View.VISIBLE);}
            });
        });
    }
}
