import android.content.SharedPreferences;
import com.boothmitra.pro.workspace.MapPresentation;
import com.boothmitra.pro.workspace.MapPresentationStore;
import java.util.*;
public final class TestMapPresentation {
    static final class Prefs implements SharedPreferences {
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
    static int tests=0;
    static void check(boolean x){if(!x)throw new AssertionError("check "+(tests+1));tests++;}
    public static void main(String[] argv){
        Prefs p=new Prefs();MapPresentationStore s=new MapPresentationStore(p);
        MapPresentation.Label map=MapPresentation.Label.MAP;
        MapPresentation.Theme blue=MapPresentation.Theme.ROYAL_BLUE,light=MapPresentation.Theme.LIGHT,contrast=MapPresentation.Theme.HIGH_CONTRAST;
        String[] hi={"पता और स्थान","मानचित्र स्थान","पिन चुनें","स्थान सहेजें"};
        String[] en={"Address and Location","Public Map","Move Pin","Save Public Pin"};
        check(s.label("A",map,"hi").equals(map.hi));check(s.label("A",map,"en").equals(map.en));check(s.theme("A")==blue);
        check(s.save("MASTER_ADMIN","B",hi,en,light));check(s.theme("B")==light);
        check(s.theme("A")==blue&&s.label("A",map,"en").equals(map.en));
        check(s.save("MASTER_ADMIN","A",hi,en,contrast));
        check(s.label("A",map,"hi").equals(hi[1])&&s.label("A",map,"en").equals(en[1])&&s.theme("A")==contrast);
        String[] over={"पता और स्थान","मैप","पिन चुनें","स्थान सहेजें"};
        check(s.save("CANDIDATE","A",over,en,light));check(s.label("A",map,"hi").equals("मैप")&&s.theme("A")==light);
        check(s.save("MASTER_ADMIN","A",hi,en,blue));check(s.theme("A")==light&&s.label("A",map,"hi").equals("मैप"));
        check(!s.save("ADMIN","A",hi,en,blue));check(!s.save("OPERATOR","A",hi,en,blue));check(!s.save("CANDIDATE","B",hi,en,blue));
        check(!s.save("MASTER_ADMIN","../B",hi,en,blue));
        String[] invalid={"पता","\n","पिन","सेव"};
        check(!s.save("CANDIDATE","A",invalid,en,blue));check(s.theme("A")==light);
        check(!s.resetCandidate("ADMIN","A"));check(!s.resetCandidate("CANDIDATE","B"));
        check(s.resetCandidate("CANDIDATE","A"));check(s.theme("A")==blue&&s.label("A",map,"hi").equals(hi[1]));
        check(s.theme("B")==light);
        for(String role:new String[]{"CANDIDATE","ADMIN","OPERATOR"}){
            String w=MapPresentation.assignedWorkspace(role);check("A".equals(w)&&s.label(w,map,"en").equals(en[1]));
        }
        check(MapPresentation.assignedWorkspace("MASTER_ADMIN")==null&&s.theme(null)==blue&&s.label(null,map,"hi").equals(map.hi));
        check(p.data.keySet().stream().allMatch(k->k.startsWith("map_presentation_")));
        check(MapPresentation.validate("  Map Location  ").equals("Map Location"));
        for(String bad:new String[]{"","html<","abc\nxyz","abcdefghijklmnopqrstuvwxyz1234567890123"}){
            try{MapPresentation.validate(bad);throw new AssertionError("invalid allowed");}catch(IllegalArgumentException expected){tests++;}
        }
        System.out.println("PASS "+tests+" Map presentation labels/themes, inheritance, scope, reset and invalid input checks");
    }
}
