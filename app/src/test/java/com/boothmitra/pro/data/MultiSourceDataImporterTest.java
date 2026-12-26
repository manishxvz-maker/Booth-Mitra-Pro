package com.boothmitra.pro.data;
import com.boothmitra.pro.ProWorkspace;
import org.junit.Test;
import static org.junit.Assert.*;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
public class MultiSourceDataImporterTest {
    private ByteArrayInputStream csv(String text){return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));}
    @Test public void masterPreview() throws Exception {assertEquals(2,MultiSourceDataImporter.preview(ProWorkspace.Role.MASTER_ADMIN,csv(ProWorkspace.DEMO_CSV)).size());}
    @Test(expected=SecurityException.class) public void operatorDenied() throws Exception {MultiSourceDataImporter.preview(ProWorkspace.Role.OPERATOR,csv(ProWorkspace.DEMO_CSV));}
    @Test(expected=SecurityException.class) public void crossScopeDenied() throws Exception {MultiSourceDataImporter.preview(ProWorkspace.Role.ADMIN,csv(ProWorkspace.DEMO_CSV));}
    @Test(expected=IOException.class) public void oversizedRejected() throws Exception {MultiSourceDataImporter.preview(ProWorkspace.Role.MASTER_ADMIN,new ByteArrayInputStream(new byte[65537]));}
    @Test(expected=IOException.class) public void nullStreamRejected() throws Exception {MultiSourceDataImporter.preview(ProWorkspace.Role.MASTER_ADMIN,null);}
}
