package com.boothmitra.pro;

/** Explicit fictional role routing. Never maps credential data or a real account to a role. */
public final class DemoEntryRouter {
    private DemoEntryRouter(){}
    public static final String ROLE_RESULT="explicit_demo_role";
    public static String[] labels(){return new String[]{"Operator (DEMO)","Admin (DEMO)","Candidate (DEMO)","Master Admin (DEMO)"};}
    public static ProWorkspace.Role choice(int i){
        return i==1?ProWorkspace.Role.ADMIN:i==2?ProWorkspace.Role.CANDIDATE:i==3?ProWorkspace.Role.MASTER_ADMIN:ProWorkspace.Role.OPERATOR;
    }
    public static ProWorkspace.Role parse(String value){
        if(value!=null)for(ProWorkspace.Role role:ProWorkspace.Role.values())if(role.name().equals(value))return role;
        return ProWorkspace.Role.OPERATOR;
    }
    public static String label(ProWorkspace.Role role){
        return role==ProWorkspace.Role.MASTER_ADMIN?"Master Admin":role==ProWorkspace.Role.ADMIN?"Admin":role==ProWorkspace.Role.CANDIDATE?"Candidate":"Operator";
    }
    public static boolean secondSplash(ProWorkspace.Role role){return role!=null&&QrEntryPreviewRules.showSecondSplash(role.name());}
}
