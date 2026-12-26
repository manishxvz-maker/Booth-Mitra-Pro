package com.boothmitra.pro.warroom;

/** Fictional, non-dialable team fixture only. Actual permission checks stay server-side. */
public final class TeamMember {
    public final String nickname,role,parentAdmin;
    public final int sector;
    public final boolean active;
    private final String demoMobile;
    private final boolean consent;
    public TeamMember(String nickname,String role,String parentAdmin,int sector,boolean active,String demoMobile,boolean consent){
        if(nickname==null||!nickname.matches("DEMO-[A-Z0-9-]+")||parentAdmin==null||!parentAdmin.equals("DEMO-ADMIN-"+sector)||sector<1||sector>3||
           !java.util.Arrays.asList("ADMIN","MAIN_OPERATOR","TASK_OPERATOR").contains(role)||!nickname.equals("DEMO-"+("ADMIN".equals(role)?"ADMIN":"MAIN_OPERATOR".equals(role)?"MAIN":"SUB")+"-"+sector)||demoMobile==null||(!demoMobile.isEmpty()&&!demoMobile.matches("000000[0-9]{4}")))
            throw new IllegalArgumentException("Only typed demo team members are permitted");
        this.nickname=nickname;this.role=role;this.parentAdmin=parentAdmin;this.sector=sector;this.active=active;this.demoMobile=demoMobile;this.consent=consent;
    }
    public String maskedContact(){return active&&consent&&!demoMobile.isEmpty()?"XXXXXX"+demoMobile.substring(6):"not shared";}
}
