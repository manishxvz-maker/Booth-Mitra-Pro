package com.boothmitra.pro.warroom;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Fictional presentation fixtures only. A role preview is not authentication. */
public final class WarRoomDemo {
    private WarRoomDemo() {}
    public static boolean allowed(String role) {
        return "MASTER_ADMIN".equals(role)||"CANDIDATE".equals(role)||"ADMIN".equals(role);
    }
    public static boolean visible(String role,int assignedSector,int sector) {
        if(!allowed(role)||sector<1||sector>3)return false;
        return !"ADMIN".equals(role)||assignedSector==sector;
    }
    public static final class Booth {
        public final int sector,total,counted;
        public final String boothId,label,status;
        Booth(int sector,int n,int total,int counted,String status){
            this.sector=sector;this.boothId="DEMO-"+sector+"-"+n;this.label="Fictional centre "+sector+"/"+n;
            this.total=total;this.counted=counted;this.status=status;
        }
    }
    public static List<Booth> booths(String role,int scope) {
        List<Booth> out=new ArrayList<>();
        for(int sector=1;sector<=3;sector++)if(visible(role,scope,sector)){
            out.add(new Booth(sector,1,500,200+10*sector,"IN_PROGRESS"));
            out.add(new Booth(sector,2,400,100+10*sector,"IN_PROGRESS"));
        }
        return Collections.unmodifiableList(out);
    }
    public static String percent(int counted,int total){
        return total<=0?"—":String.format(java.util.Locale.ROOT,"%.1f%%",100.0*counted/total);
    }
}
