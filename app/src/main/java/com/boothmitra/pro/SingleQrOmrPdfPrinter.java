package com.boothmitra.pro;
import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import com.google.zxing.*;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
public final class SingleQrOmrPdfPrinter {
    private SingleQrOmrPdfPrinter(){}
    public static PdfDocument create() throws WriterException {
        BitMatrix code=new QRCodeWriter().encode(QaScan.newQr(),BarcodeFormat.QR_CODE,88,88);
        PdfDocument doc=new PdfDocument();
        PdfDocument.Page page=doc.startPage(new PdfDocument.PageInfo.Builder(595,842,1).create());
        Canvas c=page.getCanvas();Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        c.drawColor(Color.WHITE);p.setColor(Color.BLACK);p.setTextSize(18);
        c.drawText("Booth Mitra Pro - Document QA",28,44,p);
        p.setTextSize(11);c.drawText("200 fictional QA slots - NOT voter records",28,65,p);
        c.drawText("Fill bubbles; scan flat, full page, upright",28,82,p);
        p.setAntiAlias(false);
        for(int y=0;y<code.getHeight();y++)for(int x=0;x<code.getWidth();x++)if(code.get(x,y))c.drawRect(475+x,22+y,476+x,23+y,p);
        for(int x:new int[]{12,583})for(int y:new int[]{12,830})c.drawRect(x-5,y-5,x+5,y+5,p);
        p.setAntiAlias(true);p.setStrokeWidth(0.7f);
        for(int n=1;n<=200;n++){
            float x=QaScan.x(n),y=QaScan.y(n);
            p.setStyle(Paint.Style.STROKE);c.drawRect(x-37,y-15,x-37+QaScan.CW,y+15,p);c.drawCircle(x,y,6,p);
            p.setStyle(Paint.Style.FILL);p.setTextSize(10);c.drawText(String.valueOf(n),x-31,y+3,p);
        }
        p.setTextSize(11);c.drawText("Review every scan before saving. No attendance or vote recording.",28,777,p);
        doc.finishPage(page);return doc;
    }
}
