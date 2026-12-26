package com.boothmitra.pro;
import java.util.*;
/** Document QA only. No voter IDs or voting events. */
public final class QaScan {
    public static final String QR="bmpro:qa:document-200:v1";
    public static final String UNIQUE_PREFIX="bmpro:qa:document-200:v2:";
    public static String newQr(){return UNIQUE_PREFIX+UUID.randomUUID();}
    public static String documentId(String qr){
        if(QR.equals(qr))return null; // older sheet is accepted as an unnumbered fixture
        if(qr==null||!qr.startsWith(UNIQUE_PREFIX))throw new IllegalArgumentException("Wrong QA QR");
        String id=qr.substring(UNIQUE_PREFIX.length());
        UUID u=UUID.fromString(id);
        if(u.version()!=4||!u.toString().equals(id))throw new IllegalArgumentException("Wrong QA document ID");
        return id;
    }
    public static String fingerprint(int[] pixels,int width,int height){
        try{java.security.MessageDigest sha=java.security.MessageDigest.getInstance("SHA-256");
        java.nio.ByteBuffer dims=java.nio.ByteBuffer.allocate(8).putInt(width).putInt(height);sha.update(dims.array());
        byte[] block=new byte[4096];int at=0;for(int value:pixels){block[at++]=(byte)(value>>>24);block[at++]=(byte)(value>>>16);block[at++]=(byte)(value>>>8);block[at++]=(byte)value;if(at==block.length){sha.update(block);at=0;}}if(at>0)sha.update(block,0,at);
        byte[] digest=sha.digest();StringBuilder hex=new StringBuilder("legacy:");
        for(byte b:digest)hex.append(String.format(java.util.Locale.ROOT,"%02x",b&255));return hex.toString();
        }catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    public static final int WIDTH=595,HEIGHT=842;
    public static final float LEFT=28,TOP=125,CW=53.5f,CH=30;
    public static float x(int n){return LEFT+((n-1)%10)*CW+37;}
    public static float y(int n){return TOP+((n-1)/10)*CH+15;}
    public static int classify(double darkness){
        if(!Double.isFinite(darkness)||darkness<0||darkness>1)throw new IllegalArgumentException();
        return darkness>=0.65?1:darkness<=0.20?0:-1;
    }
    public static String normalize(String input){
        if(input==null||input.length()>1000)throw new IllegalArgumentException();
        if(input.trim().isEmpty())return "";
        TreeSet<Integer> set=new TreeSet<>();
        for(String item:input.split(",",-1)){
            if(!item.trim().matches("[1-9][0-9]{0,2}"))throw new IllegalArgumentException();
            int n=Integer.parseInt(item.trim());
            if(n>200||!set.add(n))throw new IllegalArgumentException();
        }
        StringBuilder out=new StringBuilder();
        for(int n:set){if(out.length()>0)out.append(',');out.append(n);}
        return out.toString();
    }
}
