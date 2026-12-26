package com.boothmitra.pro.workspace;

import android.content.SharedPreferences;

/** Local fictional configuration. Login screen before identity only shows global default. */
public final class LoginThemeStore {
    private final SharedPreferences prefs;
    public LoginThemeStore(SharedPreferences prefs){this.prefs=prefs;}
    private String key(String workspace) {
        if(!WorkspaceDesign.validWorkspace(workspace))throw new IllegalArgumentException("Unknown workspace");
        return "login_theme_workspace_"+workspace;
    }
    private LoginTheme read(String value,LoginTheme fallback) {
        if(value==null)return fallback;
        try{return LoginTheme.decode(value);}catch(IllegalArgumentException bad){return fallback;}
    }
    public LoginTheme global(){return read(prefs.getString("login_theme_master",null),LoginTheme.defaults());}
    public LoginTheme assigned(String workspace){return read(prefs.getString(key(workspace)+"_default",null),global());}
    public LoginTheme effective(String workspace){return read(prefs.getString(key(workspace)+"_override",null),assigned(workspace));}
    public boolean publishGlobal(LoginTheme theme){return prefs.edit().putString("login_theme_master",theme.encode()).commit();}
    public boolean publishAssigned(String workspace,LoginTheme theme){return prefs.edit().putString(key(workspace)+"_default",theme.encode()).commit();}
    public boolean publishOverride(String workspace,LoginTheme theme){return prefs.edit().putString(key(workspace)+"_override",theme.encode()).commit();}
    public boolean resetOverride(String workspace){return prefs.edit().remove(key(workspace)+"_override").commit();}
}
