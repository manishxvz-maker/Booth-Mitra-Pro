package com.boothmitra.pro.workspace;

import java.util.Locale;

/** Neutral, finite design controls. No names, personal data or campaign content. */
public final class WorkspaceDesign {
    public enum Palette {
        ROYAL(0xff153781,0xffF4D575), TEAL(0xff075E63,0xffD4F2EA), GRAPHITE(0xff242B39,0xffFFFFFF);
        public final int background, foreground;
        Palette(int background,int foreground){this.background=background;this.foreground=foreground;}
    }
    public enum PrintLayout { COMPACT, STANDARD, LARGE_TEXT }
    public enum ShareLayout { SUMMARY, CHECKLIST }
    public final Palette palette;
    public final PrintLayout print;
    public final ShareLayout share;
    public WorkspaceDesign(Palette palette,PrintLayout print,ShareLayout share){
        this.palette=java.util.Objects.requireNonNull(palette);
        this.print=java.util.Objects.requireNonNull(print);
        this.share=java.util.Objects.requireNonNull(share);
    }
    public static WorkspaceDesign defaults(){return new WorkspaceDesign(Palette.ROYAL,PrintLayout.STANDARD,ShareLayout.SUMMARY);}
    public String encode(){return palette.name()+"|"+print.name()+"|"+share.name();}
    public static WorkspaceDesign decode(String input){
        String[] parts=input.split("\\|",-1);
        if(parts.length!=3)throw new IllegalArgumentException("Invalid design");
        return new WorkspaceDesign(Palette.valueOf(parts[0]),PrintLayout.valueOf(parts[1]),ShareLayout.valueOf(parts[2]));
    }
    public static boolean validWorkspace(String id){return "A".equals(id)||"B".equals(id)||"C".equals(id);}
    public static WorkspaceDesign effective(String baseline,String override){
        return decode(override==null?baseline:override);
    }
    public String sharePreview(){
        return share==ShareLayout.SUMMARY
            ?"काल्पनिक सार्वजनिक सूचना: केंद्र का नाम, सार्वजनिक पता, सुविधा जानकारी।"
            :"काल्पनिक सार्वजनिक सूचना checklist:\n• सार्वजनिक केंद्र\n• उपलब्ध सुविधाएँ\n• सूचना की तारीख";
    }
    public String printPreview(){return "PUBLIC INFORMATION — DEMO\nLayout: "+print.name()+"\nPublic centre: Sample centre\nFacilities: Sample only";}
}
