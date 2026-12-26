package com.boothmitra.pro;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Offline fixture for public polling-centre directory. Role switch is a demo, not login. */
public final class ProWorkspace {
    public enum Role { MASTER_ADMIN, ADMIN, OPERATOR, CANDIDATE }
    public static final String HEADER="state,election,lok_sabha,vidhan_sabha,sector,part,centre";
    public static final String DEMO_CSV=HEADER+"\nDEMO-ST,DEMO-2026,DEMO-LS,DEMO-VS-A,SECTOR-1,1,काल्पनिक केंद्र A\nDEMO-ST,DEMO-2026,DEMO-LS,DEMO-VS-B,SECTOR-1,1,काल्पनिक केंद्र B";
    private ProWorkspace() {}
    public static final class Centre {
        public final String state,election,ls,vs,sector,name;
        public final int part;
        private Centre(String[] c) { state=c[0]; election=c[1]; ls=c[2]; vs=c[3]; sector=c[4]; part=Integer.parseInt(c[5]); name=c[6]; }
        public String scope() { return state+"/"+election+"/"+ls+"/"+vs; }
        public String key() { return scope()+"/"+sector+"/"+part; }
        public String display() { return key()+" — "+name; }
    }
    public static List<Centre> parsePreview(String csv) {
        if(csv==null||csv.length()>65536)throw new IllegalArgumentException("File too large or missing");
        String[] lines=csv.replace("\r\n","\n").split("\n",-1);
        if(lines.length<2||!HEADER.equals(lines[0].replace("\uFEFF","")))throw new IllegalArgumentException("Unexpected header");
        List<Centre> rows=new ArrayList<>(); Set<String> keys=new HashSet<>();
        for(int i=1;i<lines.length;i++) {
            if(lines[i].trim().isEmpty())continue;
            // Deliberate limited demo schema: no quoting, multiline values, or personal data columns.
            String[] c=lines[i].split(",",-1);
            if(c.length!=7)throw new IllegalArgumentException("Expected seven columns");
            for(int j=0;j<c.length;j++)c[j]=c[j].trim();
            for(int j=0;j<5;j++)if(!c[j].matches("[A-Z0-9-]{1,40}"))throw new IllegalArgumentException("Invalid catalogue ID");
            if(!c[5].matches("[1-9][0-9]{0,5}")||c[6].isEmpty()||c[6].length()>200||c[6].contains("\""))throw new IllegalArgumentException("Invalid part or centre");
            Centre row=new Centre(c);if(!keys.add(row.key()))throw new IllegalArgumentException("Duplicate scoped part");
            rows.add(row);if(rows.size()>500)throw new IllegalArgumentException("Demo row limit");
        }
        if(rows.isEmpty())throw new IllegalArgumentException("No catalogue rows");
        return Collections.unmodifiableList(rows);
    }
    public static boolean canPreviewImport(Role r) { return r==Role.MASTER_ADMIN||r==Role.ADMIN; }
    public static boolean allowedDemo(Role r,Centre c) {
        String a="DEMO-ST/DEMO-2026/DEMO-LS/DEMO-VS-A", b="DEMO-ST/DEMO-2026/DEMO-LS/DEMO-VS-B";
        return r!=null && (a.equals(c.scope()) || (r==Role.MASTER_ADMIN && b.equals(c.scope())));
    }
    public static List<Centre> visible(Role r,List<Centre> rows,String query) {
        String q=query==null?"":query.toLowerCase(Locale.ROOT).trim();List<Centre> out=new ArrayList<>();
        for(Centre c:rows)if(allowedDemo(r,c)&&c.display().toLowerCase(Locale.ROOT).contains(q))out.add(c);
        return Collections.unmodifiableList(out);
    }
    public static List<Centre> previewImport(Role r,String csv) {
        if(!canPreviewImport(r))throw new SecurityException("Demo role cannot import");
        List<Centre> rows=parsePreview(csv);for(Centre c:rows)if(!allowedDemo(r,c))throw new SecurityException("Out-of-scope catalogue row");return rows;
    }
}
