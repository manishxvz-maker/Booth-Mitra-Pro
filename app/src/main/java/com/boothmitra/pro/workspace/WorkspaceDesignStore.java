package com.boothmitra.pro.workspace;

import android.content.SharedPreferences;

/** Local fixture only; Atomic per-workspace revisions, never touches SQLite or sync_queue. */
public final class WorkspaceDesignStore {
    private final SharedPreferences prefs;
    public WorkspaceDesignStore(SharedPreferences prefs){this.prefs=prefs;}
    private String id(String workspace){
        if(!WorkspaceDesign.validWorkspace(workspace))throw new IllegalArgumentException("Unknown workspace");
        return "tenant_"+workspace+"_";
    }
    public boolean exists(String workspace){id(workspace);return !"C".equals(workspace)||prefs.getBoolean("tenant_C_created",false);}
    public synchronized boolean provisionC(){
        if(exists("C"))return false;
        return prefs.edit().putBoolean("tenant_C_created",true).putInt("tenant_C_initial_catalogue",catalogue()).commit();
    }
    public int catalogue(){return prefs.getInt("catalogue_revision",1);}
    public synchronized boolean refreshCatalogue(){
        int previous=catalogue();if(previous==Integer.MAX_VALUE)return false;
        return prefs.edit().putInt("catalogue_revision",previous+1).commit();
    }
    public int initialCatalogue(String workspace){require(workspace);return prefs.getInt(id(workspace)+"initial_catalogue",1);}
    private void require(String workspace){if(!exists(workspace))throw new IllegalStateException("Workspace not provisioned");}
    public int masterRevision(){return prefs.getInt("master_design_version",0);}
    private String master(){return prefs.getString("master_design_"+masterRevision(),WorkspaceDesign.defaults().encode());}
    public int tenantDefaultRevision(String workspace){require(workspace);return prefs.getInt(id(workspace)+"master_default_version",0);}
    public WorkspaceDesign tenantDefault(String workspace){
        require(workspace);int revision=tenantDefaultRevision(workspace);
        return WorkspaceDesign.decode(revision==0?master():prefs.getString(id(workspace)+"master_default_"+revision,master()));
    }
    public synchronized boolean publishTenantDefault(String workspace,WorkspaceDesign design){
        require(workspace);String prefix=id(workspace);int current=tenantDefaultRevision(workspace);if(current==Integer.MAX_VALUE)return false;
        int next=current+1;
        return prefs.edit().putString(prefix+"master_default_"+next,design.encode()).putInt(prefix+"master_default_version",next).commit();
    }
    public int localRevision(String workspace){require(workspace);return prefs.getInt(id(workspace)+"design_version",0);}
    public boolean overridden(String workspace){return localRevision(workspace)>0&&!prefs.getString(id(workspace)+"design_"+localRevision(workspace),"").isEmpty();}
    public WorkspaceDesign effective(String workspace){
        require(workspace);
        String override=overridden(workspace)?prefs.getString(id(workspace)+"design_"+localRevision(workspace),null):null;
        return WorkspaceDesign.effective(tenantDefault(workspace).encode(),override);
    }
    public WorkspaceDesign masterDesign(){return WorkspaceDesign.decode(master());}
    public synchronized boolean publishMaster(WorkspaceDesign design){
        int current=masterRevision();if(current==Integer.MAX_VALUE)return false;
        int next=current+1;
        return prefs.edit().putString("master_design_"+next,design.encode()).putInt("master_design_version",next).commit();
    }
    public synchronized boolean publishOverride(String workspace,WorkspaceDesign design){
        return record(workspace,design.encode());
    }
    public synchronized boolean resetOverride(String workspace){return record(workspace,"");}
    private boolean record(String workspace,String value){
        require(workspace);String prefix=id(workspace);int current=localRevision(workspace);if(current==Integer.MAX_VALUE)return false;
        int next=current+1;
        return prefs.edit().putString(prefix+"design_"+next,value).putInt(prefix+"design_version",next).putInt(prefix+"baseline_"+next,masterRevision()).putInt(prefix+"tenant_baseline_"+next,tenantDefaultRevision(workspace)).commit();
    }
}
