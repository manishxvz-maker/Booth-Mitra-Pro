package com.boothmitra.pro;

/** Generic public facility inspection facts, not a survey of people. */
public final class FacilitySurvey {
    private FacilitySurvey(){}
    public static final String[] CATEGORY={"School","Community Hall","Public Office","Other"};
    public static final String[] CONDITION={"Unknown","Ready","Needs maintenance"};
    public static boolean canEdit(ProWorkspace.Role role,ProWorkspace.Centre c){
        return c!=null&&role!=null&&role!=ProWorkspace.Role.CANDIDATE&&ProWorkspace.allowedDemo(role,c);
    }
    public static String category(int n){if(n<0||n>=CATEGORY.length)throw new IllegalArgumentException("Category");return CATEGORY[n];}
    public static String condition(int n){if(n<0||n>=CONDITION.length)throw new IllegalArgumentException("Condition");return CONDITION[n];}
    public static String demoNickname(ProWorkspace.Role role){if(role==null)throw new IllegalArgumentException("Role");return "DEMO-"+role.name();}
    public static String validLandmark(String s){
        if(s==null)return "";
        String t=s.trim();
        if(t.length()>100||t.matches(".*[0-9]{5,}.*")||t.contains("@")||t.contains("\n")||t.contains("\r"))throw new IllegalArgumentException("Public landmark only");
        return t;
    }
}
