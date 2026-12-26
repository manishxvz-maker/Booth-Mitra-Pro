package com.boothmitra.pro;
import android.graphics.Bitmap;
import com.google.zxing.*;
import com.google.zxing.common.HybridBinarizer;
public final class OmrSheetDeltaScanner {
    public static final class Result {
        public final String marked,uncertain,documentId;
        Result(String m,String u,String id){marked=m;uncertain=u;documentId=id;}
    }
    private static double dark(Bitmap b,float x,float y,float radius){
        int black=0,total=0;
        for(int dy=-3;dy<=3;dy++)for(int dx=-3;dx<=3;dx++){
            if(dx*dx+dy*dy>9)continue;
            int px=Math.round((x+dx*radius/3)*b.getWidth()/595f),py=Math.round((y+dy*radius/3)*b.getHeight()/842f);
            int p=b.getPixel(px,py);
            if(((p>>16)&255)*0.299+((p>>8)&255)*0.587+(p&255)*0.114<115)black++;
            total++;
        }
        return black/(double)total;
    }
    public static Result scan(Bitmap b) throws Exception {
        int w=b.getWidth(),h=b.getHeight();
        if(w<650||h<920||w>2400||h>3400||Math.abs(w/(double)h-595.0/842)>0.012)throw new IllegalArgumentException("Full upright A4 page required");
        for(int x:new int[]{12,583})for(int y:new int[]{12,830})
            if(dark(b,x,y,2.2f)<0.8)throw new IllegalArgumentException("Corner alignment missing");
        int[] pixels=new int[w*h];b.getPixels(pixels,0,w,0,0,w,h);
        String qr=new MultiFormatReader().decode(new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(w,h,pixels)))).getText();
        String documentId=QaScan.documentId(qr);if(documentId==null)documentId=QaScan.fingerprint(pixels,w,h);
        StringBuilder m=new StringBuilder(),u=new StringBuilder();
        for(int n=1;n<=200;n++){
            int type=QaScan.classify(dark(b,QaScan.x(n),QaScan.y(n),3.0f));
            StringBuilder s=type==1?m:type==-1?u:null;
            if(s!=null){if(s.length()>0)s.append(',');s.append(n);}
        }
        return new Result(m.toString(),u.toString(),documentId);
    }
}
