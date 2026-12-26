import android.content.SharedPreferences;
import com.boothmitra.pro.workspace.*;
import java.util.*;

public final class TestTeamEnrollmentFixture {
    static final class Prefs implements SharedPreferences {
        final Map<String,Object> data=new HashMap<>();
        public int getInt(String k,int f){return (Integer)data.getOrDefault(k,f);}
        public String getString(String k,String f){return (String)data.getOrDefault(k,f);}
        public boolean getBoolean(String k,boolean f){return (Boolean)data.getOrDefault(k,f);}
        public Editor edit(){return new Editor(){
            final Map<String,Object> values=new HashMap<>();
            public Editor putInt(String k,int v){values.put(k,v);return this;}
            public Editor putString(String k,String v){values.put(k,v);return this;}
            public Editor putBoolean(String k,boolean v){values.put(k,v);return this;}
            public boolean commit(){data.putAll(values);return true;}
        };}
    }
    static int checks;static void check(boolean v){if(!v)throw new AssertionError("check "+(checks+1));checks++;}
    public static void main(String[] args){
        Prefs p=new Prefs();TeamEnrollmentFixtureStore s=new TeamEnrollmentFixtureStore(p);
        check(s.delegated("A"));check(s.mayManage("CANDIDATE","A"));check(!s.mayManage("CANDIDATE","B"));
        check(!s.add("CANDIDATE","B","ADMIN","B1",1));
        check(s.add("CANDIDATE","A","ADMIN","B1",2));check(s.list("MASTER_ADMIN","A").size()==1);
        check(s.list("MASTER_ADMIN","B").isEmpty());
        check(!s.add("CANDIDATE","A","MASTER_ADMIN","B1",1));check(!s.add("CANDIDATE","A","OPERATOR","UNKNOWN",1));
        check(!s.add("CANDIDATE","A","OPERATOR","B1",6));check(!s.setDelegate("CANDIDATE","A",false));
        check(s.setDelegate("MASTER_ADMIN","A",false));check(!s.mayManage("CANDIDATE","A"));
        check(!s.add("CANDIDATE","A","OPERATOR","B2",1));check(!s.setActive("CANDIDATE","A",1,false));
        check(s.mayManage("MASTER_ADMIN","A"));check(s.setActive("MASTER_ADMIN","A",1,false));check(!s.list("MASTER_ADMIN","A").get(0).active);
        check(s.add("MASTER_ADMIN","B","OPERATOR","B2",1));check(s.list("MASTER_ADMIN","A").size()==1&&s.list("MASTER_ADMIN","B").size()==1);
        check(s.setDelegate("MASTER_ADMIN","A",true));check(s.add("CANDIDATE","A","MAIN_OPERATOR","B1/B2",5));
        check(s.auditSummary("MASTER_ADMIN","A").contains("ADD demo slot 2"));
        check(s.auditSummary("MASTER_ADMIN","B").contains("ADD demo slot 1"));
        try{s.list("CANDIDATE","B");throw new AssertionError();}catch(SecurityException ok){checks++;}
        check(p.data.keySet().stream().noneMatch(k->k.contains("sync_queue")||k.contains("credential")||k.contains("token")));
        System.out.println("PASS "+checks+" synthetic delegation/isolation/role/quota/revoke checks");
    }
}
