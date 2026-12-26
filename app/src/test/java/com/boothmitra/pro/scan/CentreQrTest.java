package com.boothmitra.pro.scan;
import com.boothmitra.pro.ProWorkspace;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.List;
public class CentreQrTest {
 private final List<ProWorkspace.Centre> rows=ProWorkspace.parsePreview(ProWorkspace.DEMO_CSV);
 @Test public void exactCentre(){ assertEquals(rows.get(0).key(),CentreQr.resolve(ProWorkspace.Role.ADMIN,rows,CentreQr.PREFIX+rows.get(0).key()).key());}
 @Test public void crossScopeDenied(){assertNull(CentreQr.resolve(ProWorkspace.Role.OPERATOR,rows,CentreQr.PREFIX+rows.get(1).key()));}
 @Test public void masterCanReadSecond(){assertEquals(rows.get(1).key(),CentreQr.resolve(ProWorkspace.Role.MASTER_ADMIN,rows,CentreQr.PREFIX+rows.get(1).key()).key());}
 @Test public void oldSlipOrLinkRejected(){assertNull(CentreQr.resolve(ProWorkspace.Role.MASTER_ADMIN,rows,"bmpro:v1|B142|ABC1234567|1"));assertNull(CentreQr.resolve(ProWorkspace.Role.MASTER_ADMIN,rows,"https://example.invalid"));}
 @Test public void extraPayloadRejected(){assertNull(CentreQr.resolve(ProWorkspace.Role.MASTER_ADMIN,rows,CentreQr.PREFIX+rows.get(0).key()+"|extra"));}
}
