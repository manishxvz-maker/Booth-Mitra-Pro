import android.content.SharedPreferences;
import com.boothmitra.pro.workspace.*;
import java.util.*;

public final class TestWorkspaceDesign {
    private static final class FakePrefs implements SharedPreferences {
        final Map<String,Object> data=new HashMap<>();
        public int getInt(String k,int f){return (Integer)data.getOrDefault(k,f);}
        public String getString(String k,String f){return (String)data.getOrDefault(k,f);}
        public boolean getBoolean(String k,boolean f){return (Boolean)data.getOrDefault(k,f);}
        public Editor edit(){return new Editor(){
            final Map<String,Object> pending=new HashMap<>();
            public Editor putInt(String k,int v){pending.put(k,v);return this;}
            public Editor putString(String k,String v){pending.put(k,v);return this;}
            public Editor putBoolean(String k,boolean v){pending.put(k,v);return this;}
            public boolean commit(){data.putAll(pending);return true;}
        };}
    }
    static int checks;
    static void check(boolean condition){if(!condition)throw new AssertionError("check "+(checks+1));checks++;}
    public static void main(String[] args){
        FakePrefs prefs=new FakePrefs();
        WorkspaceDesignStore store=new WorkspaceDesignStore(prefs);
        WorkspaceDesign a=new WorkspaceDesign(WorkspaceDesign.Palette.TEAL, WorkspaceDesign.PrintLayout.LARGE_TEXT,WorkspaceDesign.ShareLayout.CHECKLIST);
        WorkspaceDesign b=new WorkspaceDesign(WorkspaceDesign.Palette.GRAPHITE,WorkspaceDesign.PrintLayout.COMPACT,WorkspaceDesign.ShareLayout.SUMMARY);
        check(store.exists("A")&&store.exists("B")&&!store.exists("C"));
        check(store.effective("A").encode().equals(WorkspaceDesign.defaults().encode()));
        check(store.publishOverride("A",a));
        check(store.localRevision("A")==1&&store.localRevision("B")==0);
        check(store.publishMaster(b));
        check(store.effective("A").encode().equals(a.encode())&&store.effective("B").encode().equals(b.encode()));
        check(store.refreshCatalogue()&&store.catalogue()==2);
        check(store.initialCatalogue("A")==1);
        check(store.provisionC()&&store.exists("C")&&store.initialCatalogue("C")==2);
        check(store.localRevision("C")==0&&store.effective("C").encode().equals(b.encode()));
        check(!store.provisionC());
        WorkspaceDesignStore reopened=new WorkspaceDesignStore(prefs);
        check(reopened.effective("A").encode().equals(a.encode()));
        check(reopened.effective("B").encode().equals(b.encode()));
        check(reopened.resetOverride("A")&&reopened.localRevision("A")==2);
        check(reopened.effective("A").encode().equals(b.encode()));
        check(prefs.data.get("tenant_A_design_1").equals(a.encode())&&prefs.data.get("tenant_A_design_2").equals(""));
        check(reopened.localRevision("B")==0&&reopened.localRevision("C")==0);
        check(reopened.publishTenantDefault("B",a)&&reopened.tenantDefaultRevision("B")==1);
        check(reopened.effective("B").encode().equals(a.encode())&&reopened.effective("C").encode().equals(b.encode()));
        check(reopened.publishOverride("B",b));
        check(reopened.publishTenantDefault("B",WorkspaceDesign.defaults()));
        check(reopened.effective("B").encode().equals(b.encode()));
        check(reopened.resetOverride("B"));
        check(reopened.effective("B").encode().equals(WorkspaceDesign.defaults().encode())&&reopened.effective("A").encode().equals(b.encode()));
        check(prefs.data.get("tenant_B_master_default_1").equals(a.encode()));
        try{reopened.effective("../B");throw new AssertionError("invalid tenant allowed");}catch(IllegalArgumentException expected){checks++;}
        try{WorkspaceDesign.decode("ROYAL|COMPACT|unknown");throw new AssertionError("invalid design allowed");}catch(IllegalArgumentException expected){checks++;}
        check(prefs.data.keySet().stream().noneMatch(x->x.contains("sync_queue")));
        System.out.println(checks+" workspace design, refresh, isolation and historical version checks passed.");
    }
}
