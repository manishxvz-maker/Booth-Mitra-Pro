package com.boothmitra.pro.workspace;

/** Display-only configuration for the fictional public-centre map. Stable keys never authorize an action. */
public final class MapPresentation {
    private MapPresentation() {}
    public enum Label {
        LOCATION("स्थान एवं पता","Location & Address"),
        MAP("मैप लोकेशन","Map Location"),
        MANUAL_PIN("स्थान चुनें","Choose Location"),
        SAVE_LOCATION("लोकेशन सेव करें","Save Location");
        public final String hi,en;
        Label(String hi,String en){this.hi=hi;this.en=en;}
        public String fallback(String lang){return "en".equals(lang)?en:hi;}
    }
    public enum Theme {
        ROYAL_BLUE(0xff153781,0xffFFFFFF,0xffF1F5FC,0xff253653,0xffF4D575),
        LIGHT(0xffFFFFFF,0xff153781,0xffF6F7F5,0xff243444,0xff006B62),
        HIGH_CONTRAST(0xff15212C,0xffFFFFFF,0xff202D36,0xffFFFFFF,0xffFFD666);
        public final int header,headerText,surface,text,pin;
        Theme(int header,int headerText,int surface,int text,int pin){
            this.header=header;this.headerText=headerText;this.surface=surface;this.text=text;this.pin=pin;
        }
    }
    public static String validate(String label){
        if(label==null)throw new IllegalArgumentException("Missing label");
        String trimmed=label.trim();
        if(trimmed.isEmpty()||trimmed.codePointCount(0,trimmed.length())>36
                ||!trimmed.matches("[\\p{L}\\p{M}\\p{N} /&()\\-]+"))
            throw new IllegalArgumentException("Use 1-36 letters, marks, numbers, spaces or simple separators");
        return trimmed;
    }
    public static String assignedWorkspace(String role){
        // The only non-master demo workspace is A. No selection from an untrusted centre label.
        return "CANDIDATE".equals(role)||"ADMIN".equals(role)||"OPERATOR".equals(role)?"A":null;
    }
    public static boolean canEdit(String role,String workspace){
        return WorkspaceDesign.validWorkspace(workspace)&&("MASTER_ADMIN".equals(role)||("CANDIDATE".equals(role)&&"A".equals(workspace)));
    }
}
