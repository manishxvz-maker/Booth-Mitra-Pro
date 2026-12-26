package com.boothmitra.pro.backup;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Password-encrypted public demo backup: PBKDF2-HMAC-SHA256, AES-256-GCM,
 * unique random salt and IV for each export. No plaintext file output.
 * This class is not a migration/restore engine; the caller must keep existing data untouched.
 */
public final class EncryptedPublicSnapshot {
    public static final int ITERATIONS=600000;
    public static final int MAX_PLAINTEXT=512*1024;
    private static final int MAX_ENVELOPE=MAX_PLAINTEXT*2+1024;
    private static final String PREFIX="{\"format\":\"booth-pro-public-v1\",\"kdf\":\"PBKDF2-HMAC-SHA256\",\"iterations\":600000,\"cipher\":\"AES-256-GCM\",\"salt\":\"";
    private static final Pattern FORMAT = Pattern.compile(Pattern.quote(PREFIX)
            +"([0-9a-f]{32})"+Pattern.quote("\",\"nonce\":\"")+"([0-9a-f]{24})"
            +Pattern.quote("\",\"ciphertext\":\"")+"([0-9a-f]+)"+Pattern.quote("\"}"));
    private static final byte[] AAD="booth-pro-public-v1|PBKDF2-HMAC-SHA256|600000|AES-256-GCM"
            .getBytes(StandardCharsets.US_ASCII);
    private static final SecureRandom RANDOM=new SecureRandom();
    private EncryptedPublicSnapshot(){}

    /** Caller retains ownership of passphrase and must clear the array after use. */
    public static byte[] seal(PublicFacilitySnapshot snapshot,char[] passphrase) throws GeneralSecurityException {
        if(snapshot==null)throw new IllegalArgumentException("Snapshot required");
        validatePassphrase(passphrase);
        byte[] plain=snapshot.copyJson(),salt=new byte[16],nonce=new byte[12];
        RANDOM.nextBytes(salt); RANDOM.nextBytes(nonce);
        try {
            byte[] ciphertext=crypt(Cipher.ENCRYPT_MODE,passphrase,salt,nonce,plain);
            return (PREFIX+hex(salt)+"\",\"nonce\":\""+hex(nonce)+"\",\"ciphertext\":\""+hex(ciphertext)+"\"}")
                    .getBytes(StandardCharsets.US_ASCII);
        } finally {
            Arrays.fill(plain,(byte)0);
        }
    }

    /** Integrity/compatibility verification only; returns no plaintext and never writes to DB. */
    public static boolean verify(byte[] envelope,char[] passphrase) {
        byte[] plain=null;
        try { plain=openForTest(envelope,passphrase); return true; }
        catch(GeneralSecurityException|IllegalArgumentException e){ return false; }
        finally { if(plain!=null)Arrays.fill(plain,(byte)0); }
    }

    static byte[] openForTest(byte[] envelope,char[] passphrase) throws GeneralSecurityException {
        validatePassphrase(passphrase);
        if(envelope==null||envelope.length>MAX_ENVELOPE||envelope.length<160)
            throw new IllegalArgumentException("Envelope bounds");
        Matcher m=FORMAT.matcher(new String(envelope,StandardCharsets.US_ASCII));
        if(!m.matches())throw new IllegalArgumentException("Invalid envelope");
        String ct=m.group(3);
        if(ct.length()<32||ct.length()>(MAX_PLAINTEXT+16)*2||(ct.length()&1)!=0)
            throw new IllegalArgumentException("Ciphertext bounds");
        return crypt(Cipher.DECRYPT_MODE,passphrase,unhex(m.group(1)),unhex(m.group(2)),unhex(ct));
    }

    private static byte[] crypt(int mode,char[] passphrase,byte[] salt,byte[] nonce,byte[] bytes)
            throws GeneralSecurityException {
        PBEKeySpec spec=new PBEKeySpec(passphrase,salt,ITERATIONS,256);
        byte[] key=null;
        try {
            key=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            if(key==null||key.length!=32)throw new GeneralSecurityException("KDF unavailable");
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(mode,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,nonce));
            cipher.updateAAD(AAD);
            return cipher.doFinal(bytes);
        } finally {
            spec.clearPassword();
            if(key!=null)Arrays.fill(key,(byte)0);
        }
    }
    private static void validatePassphrase(char[] password){
        if(password==null||password.length<12||password.length>256)
            throw new IllegalArgumentException("Use a passphrase of 12 to 256 characters");
    }
    private static String hex(byte[] bytes) {
        final char[] alphabet="0123456789abcdef".toCharArray();
        char[] out=new char[bytes.length*2];
        for(int i=0;i<bytes.length;i++){
            int v=bytes[i]&255;out[i*2]=alphabet[v>>>4];out[i*2+1]=alphabet[v&15];
        }
        return new String(out);
    }
    private static byte[] unhex(String s){byte[] out=new byte[s.length()/2];for(int i=0;i<out.length;i++)
        out[i]=(byte)((Character.digit(s.charAt(i*2),16)<<4)|Character.digit(s.charAt(i*2+1),16));return out;}
}
