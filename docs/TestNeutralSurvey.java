import java.nio.file.*;
import java.net.*;
import java.util.*;
import javax.tools.*;
class TestNeutralSurvey {
 public static void main(String[] args)throws Exception {
  if(args.length!=1)throw new IllegalArgumentException("argument: roadmap-survey-v17 directory");
  Path p=Path.of(args[0]).resolve("app/src/main/java/com/boothmitra/pro/survey/NeutralForm.java");
  Path out=Files.createTempDirectory("neutral-form-check");
  try {
   Path check=out.resolve("Check.java");
   Files.writeString(check,"""
package com.boothmitra.pro.survey;
import java.util.*;
public class Check{
 public static void main(String[] unused){
  var f=NeutralForm.initial("A");var P=NeutralForm.Prompt.FACILITY_NEEDS;
  check(f.revision==1&&f.questions.size()==2);
  check(f.checkedAnswers(Map.of(P,List.of(0,2))).get(P).equals(List.of(0,2)));
  check(!f.checkedAnswers(Map.of(P,List.of(0))).containsKey(NeutralForm.Prompt.MAINTENANCE));
  reject(()->NeutralForm.initial("D"));reject(()->f.checkedAnswers(Map.of()));
  reject(()->f.checkedAnswers(Map.of(NeutralForm.Prompt.WATER,List.of(0))));
  reject(()->f.checkedAnswers(Map.of(P,List.of(0,4))));
  reject(()->f.checkedAnswers(Map.of(P,List.of(0,0))));
  reject(()->f.checkedAnswers(Map.of(P,List.of(8))));
  reject(()->new NeutralForm.Question(P,NeutralForm.Kind.SINGLE,false,List.of(0,0)));
  var options=new ArrayList<>(List.of(0,2));var q=new NeutralForm.Question(P,NeutralForm.Kind.SINGLE,true,options);options.clear();
  check(q.choices.equals(List.of(0,2)));
  var rev=new NeutralForm("C",2,List.of(q));check(rev.revision==2&&f.revision==1);
  reject(()->rev.checkedAnswers(Map.of(P,List.of(1))));
  reject(()->rev.checkedAnswers(Map.of(P,List.of(0,2))));
  reject(()->new NeutralForm("C",1,List.of(q,q)));
  reject(()->new NeutralForm("C",1,List.of()));
  reject(()->new NeutralForm("C",1,List.of(new NeutralForm.Question(P,NeutralForm.Kind.SINGLE,false,List.of(0,2)))).checkedAnswers(Map.of()));
  System.out.println("17 neutral survey model checks passed");
 }
 static void check(boolean b){if(!b)throw new AssertionError();}
 static void reject(Runnable r){try{r.run();throw new AssertionError("expected rejection");}catch(IllegalArgumentException e){}}
}
""");
   int status=ToolProvider.getSystemJavaCompiler().run(null,null,null,"-d",out.toString(),p.toString(),check.toString());
   if(status!=0)throw new AssertionError("Compilation failed");
   try(var loader=new URLClassLoader(new URL[]{out.toUri().toURL()})){
    loader.loadClass("com.boothmitra.pro.survey.Check").getMethod("main",String[].class).invoke(null,(Object)new String[0]);}
  } finally{try(var stream=Files.walk(out)){for(Path f:stream.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(f);}}
 }
}
