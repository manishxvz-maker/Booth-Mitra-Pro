package com.boothmitra.pro.workspace;

import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;

/** Token-free, synthetic team slots. Not a real identity, access or QR provider. */
public final class TeamEnrollmentFixtureStore {
    private final SharedPreferences prefs;
    private final WorkspaceDesignStore workspaces;
    public TeamEnrollmentFixtureStore(SharedPreferences p){prefs=p;workspaces=new WorkspaceDesignStore(p);}
    private String key(String workspace){
        if(!WorkspaceDesign.validWorkspace(workspace)||!workspaces.exists(workspace))throw new IllegalArgumentException("Unknown fixture workspace");
        return "team_enrollment_demo_"+workspace+"_";
    }
    public static boolean previewScope(String role,String workspace){
        return WorkspaceDesign.validWorkspace(workspace)&&("MASTER_ADMIN".equals(role)||("CANDIDATE".equals(role)&&"A".equals(workspace)));
    }
    public boolean delegated(String workspace){return prefs.getBoolean(key(workspace)+"delegated",true);}
    public boolean mayManage(String actor,String workspace){
        return previewScope(actor,workspace)&&("MASTER_ADMIN".equals(actor)||delegated(workspace));
    }
    public boolean setDelegate(String actor,String workspace,boolean enabled){
        if(!"MASTER_ADMIN".equals(actor)||!previewScope(actor,workspace))return false;
        String k=key(workspace);
        return prefs.edit().putBoolean(k+"delegated",enabled).putString(k+"last","DELEGATION "+(enabled?"ON":"OFF")+" • "+actor)
            .putInt(k+"audit_count",prefs.getInt(k+"audit_count",0)+1).commit();
    }
    public static final class Slot {
        public final int id,quota;public final String role,scope;public final boolean active;
        Slot(int i,String r,String s,int q,boolean a){id=i;role=r;scope=s;quota=q;active=a;}
        public String label(String workspace){return "Demo "+workspace+"-"+id+" • "+role;}
    }
    public static boolean validRole(String r){return "ADMIN".equals(r)||"MAIN_OPERATOR".equals(r)||"OPERATOR".equals(r)||"SUB_OPERATOR".equals(r);}
    public static boolean validScope(String scope){return "B1".equals(scope)||"B2".equals(scope)||"B1/B2".equals(scope);}
    public synchronized List<Slot> list(String actor,String workspace){
        if(!previewScope(actor,workspace))throw new SecurityException("Out of fixture scope");
        String k=key(workspace);List<Slot> rows=new ArrayList<>();
        int count=Math.min(20,Math.max(0,prefs.getInt(k+"slots",0)));
        for(int i=1;i<=count;i++){
            String p=k+i+"_";String r=prefs.getString(p+"role","");
            String s=prefs.getString(p+"scope","");int q=prefs.getInt(p+"quota",0);
            if(validRole(r)&&validScope(s)&&q>=1&&q<=5)rows.add(new Slot(i,r,s,q,prefs.getBoolean(p+"active",false)));
        }
        return rows;
    }
    public synchronized boolean add(String actor,String workspace,String role,String scope,int quota){
        if(!mayManage(actor,workspace)||!validRole(role)||!validScope(scope)||quota<1||quota>5)return false;
        String k=key(workspace);int count=prefs.getInt(k+"slots",0);if(count<0||count>=20)return false;
        int n=count+1;String p=k+n+"_";
        return prefs.edit().putInt(k+"slots",n).putString(p+"role",role).putString(p+"scope",scope).putInt(p+"quota",quota)
            .putBoolean(p+"active",true).putInt(k+"audit_count",prefs.getInt(k+"audit_count",0)+1)
            .putString(k+"last","ADD demo slot "+n+" • "+actor).commit();
    }
    public synchronized boolean setActive(String actor,String workspace,int id,boolean active){
        if(!mayManage(actor,workspace)||id<1||!list(actor,workspace).stream().anyMatch(s->s.id==id))return false;
        String k=key(workspace);return prefs.edit().putBoolean(k+id+"_active",active)
            .putInt(k+"audit_count",prefs.getInt(k+"audit_count",0)+1).putString(k+"last",(active?"ACTIVATE":"REVOKE")+" demo slot "+id+" • "+actor).commit();
    }
    public String auditSummary(String actor,String workspace){
        if(!previewScope(actor,workspace))throw new SecurityException("Out of fixture scope");String k=key(workspace);
        return "Local configuration events: "+prefs.getInt(k+"audit_count",0)+"\nLatest: "+prefs.getString(k+"last","None")+
            "\nLive anomaly monitoring: OFFLINE / not configured";
    }
}
