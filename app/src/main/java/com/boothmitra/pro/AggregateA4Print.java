package com.boothmitra.pro;

import android.app.Activity;
import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.print.*;
import java.io.FileOutputStream;

/** Android print-dialog adapter for one generic aggregate demo report. */
public final class AggregateA4Print {
    private AggregateA4Print(){}
    public static void open(Activity activity,String title,String report){
        PrintManager manager=(PrintManager)activity.getSystemService(Activity.PRINT_SERVICE);
        if(manager==null)throw new IllegalStateException("Print service not available");
        final String[] lines=report.split("\n");
        manager.print("Booth Mitra Pro DEMO report",new PrintDocumentAdapter(){
            @Override public void onLayout(PrintAttributes oldAttr,PrintAttributes newAttr,CancellationSignal cancel,LayoutResultCallback cb,Bundle extras){
                if(cancel.isCanceled()){cb.onLayoutCancelled();return;}
                cb.onLayoutFinished(new PrintDocumentInfo.Builder("Pro-DEMO-Aggregate.pdf").setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(1).build(),!newAttr.equals(oldAttr));
            }
            @Override public void onWrite(PageRange[] pages,ParcelFileDescriptor dest,CancellationSignal cancel,WriteResultCallback cb){
                if(cancel.isCanceled()){cb.onWriteCancelled();return;}
                boolean include=false;for(PageRange r:pages)if(r.getStart()<=0&&r.getEnd()>=0)include=true;
                if(!include){cb.onWriteFailed("No requested page");return;}
                PdfDocument doc=new PdfDocument();
                try {
                    PdfDocument.Page page=doc.startPage(new PdfDocument.PageInfo.Builder(595,842,1).create());
                    Canvas c=page.getCanvas();Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(Color.rgb(21,55,129));p.setTextSize(20);c.drawText("Booth Mitra Pro — "+title,32,55,p);p.setTextSize(12);p.setColor(Color.BLACK);int y=86;
                    c.drawText("Fictional aggregate report only — "+new java.util.Date(),32,y,p);y+=26;
                    for(String line:lines){if(y>770)break;c.drawText(line,32,y,p);y+=22;}
                    doc.finishPage(page);
                    if(cancel.isCanceled()){cb.onWriteCancelled();return;}
                    try(FileOutputStream out=new FileOutputStream(dest.getFileDescriptor())){doc.writeTo(out);out.flush();}
                    if(cancel.isCanceled())cb.onWriteCancelled();else cb.onWriteFinished(new PageRange[]{new PageRange(0,0)});
                }catch(Exception e){cb.onWriteFailed("PDF generation failed");}finally{doc.close();}
            }
        },new PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).setColorMode(PrintAttributes.COLOR_MODE_COLOR).build());
    }
}
