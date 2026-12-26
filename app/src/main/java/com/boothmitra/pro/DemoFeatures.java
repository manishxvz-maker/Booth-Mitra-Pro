package com.boothmitra.pro;
import java.util.EnumSet;

/** Fixture-only feature ceilings; runtime server authorization remains separate. */
public final class DemoFeatures {
    public enum Feature { FACILITY, QR, QA, PRINT, PDF_EXPORT, SHARE, BACKUP, TV_VIEW }
    private DemoFeatures(){}
    public static boolean base(ProWorkspace.Role role,Feature f){
        if(role==null||f==null)return false;
        if(role==ProWorkspace.Role.CANDIDATE)return f==Feature.QR||f==Feature.TV_VIEW||f==Feature.SHARE;
        if(role==ProWorkspace.Role.OPERATOR)return f!=Feature.BACKUP;
        return role==ProWorkspace.Role.ADMIN||role==ProWorkspace.Role.MASTER_ADMIN;
    }
    public static boolean allows(ProWorkspace.Role role,Feature f,boolean enabled){return base(role,f)&&enabled;}
    public static String key(ProWorkspace.Role role,Feature f){return "fixture_feature_"+role.name()+"_"+f.name();}
}
