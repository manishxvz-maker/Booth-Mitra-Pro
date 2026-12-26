package com.boothmitra.pro.backup;

import android.content.ContentResolver;
import android.net.Uri;
import java.io.IOException;
import java.io.OutputStream;
import java.security.GeneralSecurityException;

/** Invoke on a background thread only, after explicit ACTION_CREATE_DOCUMENT consent.
 * Never requests storage permissions and never writes to a raw path. */
public final class EncryptedSnapshotWriter {
    private EncryptedSnapshotWriter(){}
    public static void write(ContentResolver resolver,Uri createdDocument,
                             PublicFacilitySnapshot snapshot,char[] passphrase)
            throws GeneralSecurityException,IOException {
        if(resolver==null||createdDocument==null||!"content".equals(createdDocument.getScheme()))
            throw new IllegalArgumentException("Select a new document through the file picker");
        byte[] encrypted=EncryptedPublicSnapshot.seal(snapshot,passphrase);
        try(OutputStream out=resolver.openOutputStream(createdDocument,"w")){
            if(out==null)throw new IOException("Could not open selected document");
            out.write(encrypted);
            out.flush();
        }
    }
}
