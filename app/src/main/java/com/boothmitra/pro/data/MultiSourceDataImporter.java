package com.boothmitra.pro.data;

import com.boothmitra.pro.ProWorkspace;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Independently written bounded public-centre CSV preview. No server fetch or persistence. */
public final class MultiSourceDataImporter {
    private MultiSourceDataImporter() {}
    public static List<ProWorkspace.Centre> preview(ProWorkspace.Role role,InputStream input) throws IOException {
        if(!ProWorkspace.canPreviewImport(role))throw new SecurityException("No import permission");
        if(input==null)throw new IOException("Cannot open");
        ByteArrayOutputStream buffer=new ByteArrayOutputStream();
        byte[] block=new byte[4096]; int count;
        while((count=input.read(block))!=-1) {
            if(buffer.size()+count>65536)throw new IOException("CSV too large");
            buffer.write(block,0,count);
        }
        return ProWorkspace.previewImport(role,new String(buffer.toByteArray(),StandardCharsets.UTF_8));
    }
}
