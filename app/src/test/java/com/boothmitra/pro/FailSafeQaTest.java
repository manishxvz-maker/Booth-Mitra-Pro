package com.boothmitra.pro;
import org.junit.Test;
import static org.junit.Assert.*;
public class FailSafeQaTest {
 @Test public void uniqueDoc(){String a=QaScan.newQr(),b=QaScan.newQr();assertNotEquals(a,b);assertEquals(a.substring(QaScan.UNIQUE_PREFIX.length()),QaScan.documentId(a));assertNull(QaScan.documentId(QaScan.QR));}
 @Test(expected=IllegalArgumentException.class) public void rejectOtherQr(){QaScan.documentId("bmpro:voter:123");}
 @Test public void legacyFingerprint(){assertEquals(QaScan.fingerprint(new int[]{1,2},2,1),QaScan.fingerprint(new int[]{1,2},2,1));assertNotEquals(QaScan.fingerprint(new int[]{1,2},2,1),QaScan.fingerprint(new int[]{1,2},1,2));}
 @Test public void roleLimits(){assertFalse(DemoFeatures.allows(ProWorkspace.Role.CANDIDATE,DemoFeatures.Feature.PRINT,true));assertFalse(DemoFeatures.allows(ProWorkspace.Role.OPERATOR,DemoFeatures.Feature.BACKUP,true));assertFalse(DemoFeatures.allows(ProWorkspace.Role.ADMIN,DemoFeatures.Feature.PRINT,false));assertTrue(DemoFeatures.allows(ProWorkspace.Role.ADMIN,DemoFeatures.Feature.PRINT,true));}
}
