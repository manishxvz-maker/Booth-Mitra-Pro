import java.nio.file.*;
import java.net.*;
import java.util.*;
import javax.tools.*;
/** Standalone Java launcher (JDK 17+) without dependency installation. */
class TestPublicSnapshot {
 public static void main(String[] args) throws Exception{
  if(args.length!=2)throw new IllegalArgumentException("args: feature-v15 directory, roadmap-backup-v16 directory");
  Path v=Path.of(args[0]).resolve("app/src/main/java/com/boothmitra/pro");
  Path s=Path.of(args[1]).resolve("app/src/main/java/com/boothmitra/pro/backup");
  Path temp=Files.createTempDirectory("pro-backup-test-");
  try{
   Path test=temp.resolve("Check.java");
   Files.writeString(test,"""
package com.boothmitra.pro.backup;
import com.boothmitra.pro.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
public class Check{
 public static void main(String[] unused)throws Exception{
  long t=1700000000000L; var c=ProWorkspace.parsePreview(ProWorkspace.DEMO_CSV);
  char[] pw="fixture password long".toCharArray();
  var r=new PublicFacilitySnapshot.FacilityRecord(c.get(0),0,1,true,true,false,t-1);
  var s=PublicFacilitySnapshot.create(ProWorkspace.Role.ADMIN,List.of(c.get(0)),List.of(r),t);
  var pp=s.copyJson(); String p=new String(pp,StandardCharsets.UTF_8);
  check(p.contains("DEMO-VS-A")&&p.contains("\\\"ramp\\\":true")&&!p.contains("photo")&&!p.contains("sync_queue")&&!p.contains(c.get(0).name)&&!p.contains("DEMO-VS-B"));
  byte[] a=EncryptedPublicSnapshot.seal(s,pw),b=EncryptedPublicSnapshot.seal(s,pw);
  check(!Arrays.equals(a,b));check(Arrays.equals(pp,EncryptedPublicSnapshot.openForTest(a,pw)));
  check(!new String(a,StandardCharsets.US_ASCII).contains("DEMO-VS-A"));
  check(EncryptedPublicSnapshot.verify(a,pw));check(!EncryptedPublicSnapshot.verify(a,"incorrect passphrase".toCharArray()));
  a[a.length-3]=(byte)(a[a.length-3]=='a'?'b':'a');check(!EncryptedPublicSnapshot.verify(a,pw));
  check(!EncryptedPublicSnapshot.verify(Arrays.copyOf(b,b.length-1),pw));
  rejected(()->PublicFacilitySnapshot.create(ProWorkspace.Role.ADMIN,c,List.of(),t));
  rejected(()->PublicFacilitySnapshot.create(ProWorkspace.Role.OPERATOR,List.of(c.get(0)),List.of(),t));
  rejected(()->PublicFacilitySnapshot.create(ProWorkspace.Role.ADMIN,List.of(c.get(0),c.get(0)),List.of(),t));
  rejected(()->PublicFacilitySnapshot.create(ProWorkspace.Role.ADMIN,List.of(c.get(0)),List.of(r,r),t));
  rejected(()->EncryptedPublicSnapshot.seal(s,"short".toCharArray()));
  System.out.println("13 encrypted public snapshot checks passed");
 }
 static void check(boolean b){if(!b)throw new AssertionError();}
 interface Work{void run()throws Exception;}
 static void rejected(Work w)throws Exception{try{w.run();throw new AssertionError("expected rejection");}catch(IllegalArgumentException|SecurityException e){}}
}
""");
   int status=ToolProvider.getSystemJavaCompiler().run(null,null,null,"-d",temp.toString(),v.resolve("ProWorkspace.java").toString(),v.resolve("FacilitySurvey.java").toString(),s.resolve("PublicFacilitySnapshot.java").toString(),s.resolve("EncryptedPublicSnapshot.java").toString(),test.toString());
   if(status!=0)throw new AssertionError("Compile failed");
   try(var loader=new URLClassLoader(new URL[]{temp.toUri().toURL()})){
    loader.loadClass("com.boothmitra.pro.backup.Check").getMethod("main",String[].class).invoke(null,(Object)new String[0]);
   }
  }finally{try(var stream=Files.walk(temp)){for(Path p:stream.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
 }
}
