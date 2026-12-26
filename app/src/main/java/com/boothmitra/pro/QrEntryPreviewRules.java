package com.boothmitra.pro;

/** UI fixture routing only; not a credential validator or permission issuer. */
public final class QrEntryPreviewRules {
    private QrEntryPreviewRules(){}
    public static boolean showSecondSplash(String role){
        return "ADMIN".equals(role)||"CANDIDATE".equals(role)||"MAIN_OPERATOR".equals(role)||"OPERATOR".equals(role)
                ||"SUB_OPERATOR".equals(role);
    }
    public static boolean issuerPreview(String role){return "ADMIN".equals(role)||"MASTER_ADMIN".equals(role);}
    public static boolean profilePreview(String role){return "OPERATOR".equals(role);}
    public static boolean sampleValid(String name,String tenDigits) {
        return ("Demo Operator".equals(name)||"डेमो ऑपरेटर".equals(name)) && "0000000000".equals(tenDigits);
    }
}
