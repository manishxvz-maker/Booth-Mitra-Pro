package com.boothmitra.pro.workspace;

import android.content.SharedPreferences;
import com.boothmitra.pro.DemoFeatures;
import com.boothmitra.pro.ProWorkspace;

/** Candidate-scoped local UI configuration only, never server RBAC or voter data. */
public final class MasterCandidateSettings {
    private final SharedPreferences prefs;
    public MasterCandidateSettings(SharedPreferences prefs){this.prefs=prefs;}
    private String key(String id,ProWorkspace.Role role,DemoFeatures.Feature feature){
        if(!WorkspaceDesign.validWorkspace(id)||role==null||role==ProWorkspace.Role.MASTER_ADMIN||feature==null)
            throw new IllegalArgumentException("Invalid fixture scope");
        return "master_candidate_demo_"+id+"_"+DemoFeatures.key(role,feature);
    }
    public boolean enabled(String id,ProWorkspace.Role role,DemoFeatures.Feature f){
        String key=key(id,role,f);
        return DemoFeatures.base(role,f)&&prefs.getBoolean(key,true);
    }
    public boolean save(String id,ProWorkspace.Role role,boolean[] selected){
        DemoFeatures.Feature[] features=DemoFeatures.Feature.values();
        if(selected==null||selected.length!=features.length)return false;
        SharedPreferences.Editor edit=prefs.edit();
        for(int n=0;n<features.length;n++)edit.putBoolean(key(id,role,features[n]),DemoFeatures.base(role,features[n])&&selected[n]);
        return edit.commit();
    }
    private String teamKey(String id,String member){
        if(!WorkspaceDesign.validWorkspace(id)||!java.util.Arrays.asList("ADMIN","MAIN_OPERATOR","SUB_OPERATOR").contains(member))
            throw new IllegalArgumentException("Invalid team fixture");
        return "master_demo_team_"+id+"_"+member;
    }
    public boolean teamActive(String id,String member){return prefs.getBoolean(teamKey(id,member)+"_active",true);}
    public String teamScope(String id,String member){return prefs.getString(teamKey(id,member)+"_scope","B1");}
    public int quota(String id,String member){return prefs.getInt(teamKey(id,member)+"_quota",1);}
    public boolean updateTeam(String id,String member,String scope,int quota,boolean active){
        if(!java.util.Arrays.asList("B1","B2","B1/B2").contains(scope)||quota<1||quota>5)return false;
        String prefix=teamKey(id,member);
        return prefs.edit().putString(prefix+"_scope",scope).putInt(prefix+"_quota",quota).putBoolean(prefix+"_active",active).commit();
    }
    public static boolean aiGuideAllowed(SharedPreferences prefs,ProWorkspace.Role role){
        return role!=null&&prefs.getBoolean("demo_ai_guide_"+role.name(),true);
    }
}
