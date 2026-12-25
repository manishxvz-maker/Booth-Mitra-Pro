package com.boothmitra.pro;

import java.util.Collections;
import java.util.List;

/** Fictional catalogue, no real constituency IDs, voter records, or permissions. */
public final class ConstituencyDemo {
    public static final String PARLIAMENT = "DEMO-LS";
    public static final String SEGMENT_A = "DEMO-VS-A";
    public static final String SEGMENT_B = "DEMO-VS-B";
    private ConstituencyDemo() {}
    public static List<String> parts(String selected, String demoGrant) {
        if (!SEGMENT_A.equals(demoGrant) && !SEGMENT_B.equals(demoGrant)) return Collections.emptyList();
        if (!demoGrant.equals(selected)) return Collections.emptyList();
        return Collections.singletonList(PARLIAMENT + "/" + selected + "/PART-1");
    }
}
