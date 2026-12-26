package com.boothmitra.pro.workspace;

import android.content.SharedPreferences;

/** Separate, local presentation settings; default then candidate override, never data/permission changes. */
public final class MapPresentationStore {
    private final SharedPreferences prefs;
    public MapPresentationStore(SharedPreferences prefs){this.prefs=prefs;}
    private String prefix(String workspace,boolean override){
        if(!WorkspaceDesign.validWorkspace(workspace))throw new IllegalArgumentException("Unknown fixture");
        return "map_presentation_"+workspace+(override?"_override_":"_default_");
    }
    private String read(String key,String fallback){
        try{return MapPresentation.validate(prefs.getString(key,null));}
        catch(IllegalArgumentException e){return fallback;}
    }
    public String assigned(String workspace, MapPresentation.Label key,String lang){
        String l="en".equals(lang)?"en":"hi";
        return read(prefix(workspace,false)+key.name()+"_"+l,key.fallback(l));
    }
    public String label(String workspace, MapPresentation.Label key,String lang){
        if(workspace==null)return key.fallback(lang);
        String l="en".equals(lang)?"en":"hi";
        return read(prefix(workspace,true)+key.name()+"_"+l,assigned(workspace,key,l));
    }
    private MapPresentation.Theme parseTheme(String key,MapPresentation.Theme fallback){
        try{return MapPresentation.Theme.valueOf(prefs.getString(key,""));}catch(IllegalArgumentException e){return fallback;}
    }
    public MapPresentation.Theme assignedTheme(String workspace){
        return parseTheme(prefix(workspace,false)+"theme",MapPresentation.Theme.ROYAL_BLUE);
    }
    public MapPresentation.Theme theme(String workspace){
        if(workspace==null)return MapPresentation.Theme.ROYAL_BLUE;
        return parseTheme(prefix(workspace,true)+"theme",assignedTheme(workspace));
    }
    public boolean save(String role,String workspace,String[] hi,String[] en,MapPresentation.Theme theme){
        if(!MapPresentation.canEdit(role,workspace)||theme==null||hi==null||en==null
                ||hi.length!=MapPresentation.Label.values().length||en.length!=hi.length)return false;
        String[] a=new String[hi.length],b=new String[en.length];
        try{for(int i=0;i<hi.length;i++){a[i]=MapPresentation.validate(hi[i]);b[i]=MapPresentation.validate(en[i]);}}
        catch(IllegalArgumentException invalid){return false;}
        String p=prefix(workspace,"CANDIDATE".equals(role));
        SharedPreferences.Editor e=prefs.edit().putString(p+"theme",theme.name());
        for(MapPresentation.Label k:MapPresentation.Label.values()){
            e.putString(p+k.name()+"_hi",a[k.ordinal()]);e.putString(p+k.name()+"_en",b[k.ordinal()]);
        }
        return e.commit();
    }
    public boolean resetCandidate(String role,String workspace){
        if(!"CANDIDATE".equals(role)||!MapPresentation.canEdit(role,workspace))return false;
        String p=prefix(workspace,true);
        SharedPreferences.Editor e=prefs.edit().putString(p+"theme","");
        for(MapPresentation.Label k:MapPresentation.Label.values()){
            e.putString(p+k.name()+"_hi","");e.putString(p+k.name()+"_en","");
        }
        return e.commit();
    }
}
