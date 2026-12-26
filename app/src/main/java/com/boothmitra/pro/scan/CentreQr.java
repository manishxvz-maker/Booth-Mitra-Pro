package com.boothmitra.pro.scan;
import com.boothmitra.pro.ProWorkspace;
import java.util.List;
/** Read-only centre identifier. It is not authentication, voter attendance, or a command. */
public final class CentreQr {
    public static final String PREFIX="bmpro:centre|";
    private CentreQr(){}
    public static ProWorkspace.Centre resolve(ProWorkspace.Role role,List<ProWorkspace.Centre> centres,String payload) {
        if(payload==null||payload.length()>300||!payload.startsWith(PREFIX))return null;
        String key=payload.substring(PREFIX.length());
        for(ProWorkspace.Centre c:centres)if(c.key().equals(key)&&ProWorkspace.allowedDemo(role,c))return c;
        return null;
    }
}
