package com.boothmitra.pro.backup;

import com.boothmitra.pro.ProWorkspace;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public final class EncryptedPublicSnapshotTest {
    private static final char[] PASSWORD="fake test password".toCharArray();
    private static final long TIME=1700000000000L;
    private static final List<ProWorkspace.Centre> CENTRES=ProWorkspace.parsePreview(ProWorkspace.DEMO_CSV);
    private static PublicFacilitySnapshot snapshot(){
        return PublicFacilitySnapshot.create(ProWorkspace.Role.ADMIN,Collections.singletonList(CENTRES.get(0)),
                Collections.singletonList(new PublicFacilitySnapshot.FacilityRecord(CENTRES.get(0),0,1,true,true,false,TIME-1)),TIME);
    }

    @Test public void roundtripAndPrivacy() throws Exception {
        byte[] input=snapshot().copyJson(),sealed=EncryptedPublicSnapshot.seal(snapshot(),PASSWORD);
        assertArrayEquals(input,EncryptedPublicSnapshot.openForTest(sealed,PASSWORD));
        String plain=new String(input,StandardCharsets.UTF_8),outer=new String(sealed,StandardCharsets.US_ASCII);
        assertTrue(plain.contains("\"ramp\":true"));
        assertTrue(plain.contains("DEMO-VS-A"));
        assertFalse(plain.contains("DEMO-VS-B"));
        assertFalse(plain.contains(CENTRES.get(0).name));
        assertFalse(plain.contains("photo"));
        assertFalse(plain.contains("latitude"));
        assertFalse(plain.contains("nickname"));
        assertFalse(plain.contains("sync_queue"));
        assertFalse(outer.contains("DEMO-VS-A"));
        assertFalse(outer.contains("fake test password"));
        assertTrue(EncryptedPublicSnapshot.verify(sealed,PASSWORD));
    }

    @Test public void uniqueSaltAndNonce() throws Exception {
        byte[] a=EncryptedPublicSnapshot.seal(snapshot(),PASSWORD),b=EncryptedPublicSnapshot.seal(snapshot(),PASSWORD);
        assertFalse(Arrays.equals(a,b));
        assertArrayEquals(EncryptedPublicSnapshot.openForTest(a,PASSWORD),EncryptedPublicSnapshot.openForTest(b,PASSWORD));
    }

    @Test public void rejectWrongPasswordTamperAndFormat() throws Exception {
        byte[] sealed=EncryptedPublicSnapshot.seal(snapshot(),PASSWORD);
        assertFalse(EncryptedPublicSnapshot.verify(sealed,"different password".toCharArray()));
        sealed[sealed.length-3]=(byte)(sealed[sealed.length-3]=='a'?'b':'a');
        assertFalse(EncryptedPublicSnapshot.verify(sealed,PASSWORD));
        assertFalse(EncryptedPublicSnapshot.verify(Arrays.copyOf(sealed,sealed.length-1),PASSWORD));
        assertFalse(EncryptedPublicSnapshot.verify("{}".getBytes(StandardCharsets.US_ASCII),PASSWORD));
    }

    @Test(expected=SecurityException.class) public void denyCrossScope(){
        PublicFacilitySnapshot.create(ProWorkspace.Role.ADMIN,CENTRES,Collections.emptyList(),TIME);
    }

    @Test(expected=SecurityException.class) public void denyOperatorBackup(){
        PublicFacilitySnapshot.create(ProWorkspace.Role.OPERATOR,Collections.singletonList(CENTRES.get(0)),Collections.emptyList(),TIME);
    }

    @Test(expected=SecurityException.class) public void denyImportedFixtureIds(){
        List<ProWorkspace.Centre> altered=ProWorkspace.parsePreview(ProWorkspace.DEMO_CSV.replace("SECTOR-1,1,","SECTOR-NEW,1,"));
        PublicFacilitySnapshot.create(ProWorkspace.Role.MASTER_ADMIN,altered,Collections.emptyList(),TIME);
    }

    @Test(expected=IllegalArgumentException.class) public void denyDuplicateCentre(){
        PublicFacilitySnapshot.create(ProWorkspace.Role.ADMIN,Arrays.asList(CENTRES.get(0),CENTRES.get(0)),
                Collections.emptyList(),TIME);
    }

    @Test(expected=IllegalArgumentException.class) public void denyDuplicateFacility(){
        var row=new PublicFacilitySnapshot.FacilityRecord(CENTRES.get(0),0,1,true,true,false,TIME);
        PublicFacilitySnapshot.create(ProWorkspace.Role.ADMIN,Collections.singletonList(CENTRES.get(0)),
                Arrays.asList(row,row),TIME);
    }

    @Test(expected=IllegalArgumentException.class) public void denyShortPassword() throws Exception{
        EncryptedPublicSnapshot.seal(snapshot(),"short".toCharArray());
    }
}
