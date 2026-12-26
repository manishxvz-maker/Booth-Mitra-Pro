package com.boothmitra.pro;
import android.content.Context;
import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import java.io.InputStream;

/** A4 public-centre info, no personal voter slips or campaign content. */
public final class PublicInfoPdf {
    private PublicInfoPdf(){}
    private static Bitmap photo(Context ctx,String uri){
        if(uri==null||!uri.startsWith("content://"))return null;
        try{
            Uri u=Uri.parse(uri);String mime=ctx.getContentResolver().getType(u);
            if(mime==null||!mime.startsWith("image/"))return null;
            BitmapFactory.Options dims=new BitmapFactory.Options();dims.inJustDecodeBounds=true;
            try(InputStream in=ctx.getContentResolver().openInputStream(u)){BitmapFactory.decodeStream(in,null,dims);}
            if(dims.outWidth<1||dims.outHeight<1||dims.outWidth>16000||dims.outHeight>16000)return null;
            BitmapFactory.Options opt=new BitmapFactory.Options();opt.inSampleSize=1;
            while(Math.max(dims.outWidth,dims.outHeight)/opt.inSampleSize>1024)opt.inSampleSize*=2;
            try(InputStream in=ctx.getContentResolver().openInputStream(u)){return BitmapFactory.decodeStream(in,null,opt);}
        }catch(Exception e){return null;}
    }
    private static void text(Canvas c,Paint p,String value,float x,float y,float max){
        int count=p.breakText(value,true,max,null);
        if(count<value.length()){String ellipsis="…";count=p.breakText(value,true,Math.max(1,max-p.measureText(ellipsis)),null);value=value.substring(0,count)+ellipsis;}
        c.drawText(value,x,y,p);
    }
    public static PdfDocument create(Context ctx,PrintPresets.Preset p,ProWorkspace.Centre centre,String photoRef){
        if(centre==null)throw new IllegalArgumentException("Centre required");
        PdfDocument doc=new PdfDocument();PdfDocument.Page page=doc.startPage(new PdfDocument.PageInfo.Builder(595,842,1).create());
        Canvas c=page.getCanvas();Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);int blue=Color.rgb(21,55,129),gold=Color.rgb(244,213,117);
        c.drawColor(Color.WHITE);paint.setColor(blue);paint.setTextSize(18);c.drawText("Booth Mitra Pro — DEMO public information",20,30,paint);
        paint.setTextSize(10);c.drawText("Fictional fixture only. Not a voter slip or official ballot.",20,47,paint);
        Bitmap image=p==PrintPresets.Preset.CENTRE_PHOTO?photo(ctx,photoRef):null;
        int cols=PrintPresets.columns(p),rows=PrintPresets.rows(p);float x0=20,y0=60,cellW=555f/cols,cellH=760f/rows;
        for(int j=0;j<rows;j++)for(int i=0;i<cols;i++){
            float x=x0+i*cellW,y=y0+j*cellH,w=cellW-3,h=cellH-3;
            paint.setColor(blue);paint.setStyle(Paint.Style.STROKE);c.drawRect(x,y,x+w,y+h,paint);paint.setStyle(Paint.Style.FILL);
            paint.setColor(blue);c.drawRect(x,y,x+w,y+24,paint);paint.setColor(gold);paint.setTextSize(11);
            text(c,paint,p==PrintPresets.Preset.EDUCATION_SAMPLE?"EDUCATION EXAMPLE — NOT A BALLOT":"PUBLIC CENTRE INFORMATION — DEMO",x+6,y+16,w-12);
            paint.setColor(Color.BLACK);paint.setTextSize(10);
            if(p==PrintPresets.Preset.EDUCATION_SAMPLE){
                paint.setTextSize(16);c.drawText("Fictional options (no actual candidates)",x+20,y+65,paint);
                for(int k=0;k<2;k++){float top=y+100+k*55;paint.setStyle(Paint.Style.STROKE);c.drawRect(x+20,top,x+42,top+22,paint);paint.setStyle(Paint.Style.FILL);c.drawText("Sample option "+(char)('A'+k),x+55,top+18,paint);}
                c.drawText("No selection is recorded or transmitted.",x+20,y+250,paint);continue;
            }
            text(c,paint,centre.name,x+6,y+43,w-12);
            text(c,paint,"Assembly: "+centre.vs,x+6,y+59,w-12);
            text(c,paint,"Sector: "+centre.sector+" | Part: "+centre.part,x+6,y+75,w-12);
            if(p==PrintPresets.Preset.CENTRE_PHOTO){
                if(image==null)c.drawText("Public-centre photo unavailable",x+6,y+96,paint);
                else {float maxW=w-20,maxH=h-112,scale=Math.min(maxW/image.getWidth(),maxH/image.getHeight()),iw=image.getWidth()*scale,ih=image.getHeight()*scale;
                    c.drawBitmap(image,null,new RectF(x+(w-iw)/2,y+88,x+(w+iw)/2,y+88+ih),paint);}
            }
            if(p==PrintPresets.Preset.PUBLIC_POSTCARD){paint.setColor(blue);paint.setTextSize(14);c.drawText("Public information card",x+12,y+115,paint);paint.setColor(Color.BLACK);paint.setTextSize(11);c.drawText("Verify centre details with the official election authority.",x+12,y+140,paint);}
            paint.setTextSize(8);paint.setColor(Color.BLACK);c.drawText("DEMO • no personal records",x+6,y+h-7,paint);
        }
        doc.finishPage(page);if(image!=null)image.recycle();return doc;
    }
}
