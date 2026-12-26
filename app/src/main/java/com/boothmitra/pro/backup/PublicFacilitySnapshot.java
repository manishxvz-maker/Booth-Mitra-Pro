package com.boothmitra.pro.backup;

import com.boothmitra.pro.ProWorkspace;
import com.boothmitra.pro.FacilitySurvey;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Explicitly scoped public demo snapshot. Excludes names, photo links, people, coordinates,
 * contact/identity, and all queues. Free-form strings are never serialized. */
public final class PublicFacilitySnapshot {
    private static final int MAX_ROWS = 500;
    private final byte[] json;
    private PublicFacilitySnapshot(byte[] json) { this.json = json; }

    public static final class FacilityRecord {
        private final ProWorkspace.Centre centre;
        private final int category, condition;
        private final boolean ramp, water, signage;
        private final long observedAt;
        public FacilityRecord(ProWorkspace.Centre centre, int category, int condition,
                              boolean ramp, boolean water, boolean signage, long observedAt) {
            this.centre = Objects.requireNonNull(centre);
            FacilitySurvey.category(category);
            FacilitySurvey.condition(condition);
            if (observedAt <= 0) throw new IllegalArgumentException("Invalid observation timestamp");
            this.category=category; this.condition=condition; this.ramp=ramp;
            this.water=water; this.signage=signage; this.observedAt=observedAt;
        }
    }

    public static PublicFacilitySnapshot create(ProWorkspace.Role role,
                                                 List<ProWorkspace.Centre> centres,
                                                 List<FacilityRecord> facilities, long createdAt) {
        if (!ProWorkspace.canPreviewImport(role)) throw new SecurityException("Snapshot role denied");
        if (createdAt <= 0 || centres == null || facilities == null || centres.isEmpty()
                || centres.size() > MAX_ROWS || facilities.size() > MAX_ROWS) {
            throw new IllegalArgumentException("Snapshot bounds");
        }
        Set<String> included = new HashSet<>(), inspected = new HashSet<>();
        StringBuilder body = new StringBuilder("{\"type\":\"public-demo-centres-v1\",\"created_at\":")
                .append(createdAt).append(",\"centres\":[");
        boolean comma=false;
        for (ProWorkspace.Centre c : centres) {
            String key = checkedKey(role,c);
            if (!included.add(key)) throw new IllegalArgumentException("Duplicate centre");
            if(comma)body.append(','); comma=true;
            body.append("{\"centre_id\":\"").append(key).append("\"}");
        }
        body.append("],\"latest_facility_checks\":[");
        comma=false;
        for (FacilityRecord r : facilities) {
            if(r==null)throw new IllegalArgumentException("Missing facility");
            String key=checkedKey(role,r.centre);
            if(!included.contains(key)||!inspected.add(key)||r.observedAt>createdAt)
                throw new IllegalArgumentException("Invalid latest facility record");
            if(comma)body.append(','); comma=true;
            body.append("{\"centre_id\":\"").append(key).append("\",\"facility_type\":\"")
                .append(FacilitySurvey.category(r.category)).append("\",\"condition\":\"")
                .append(FacilitySurvey.condition(r.condition)).append("\",\"ramp\":").append(r.ramp)
                .append(",\"drinking_water\":").append(r.water).append(",\"signage\":").append(r.signage)
                .append(",\"observed_at\":").append(r.observedAt).append('}');
        }
        byte[] data = body.append("]}").toString().getBytes(StandardCharsets.UTF_8);
        if(data.length>EncryptedPublicSnapshot.MAX_PLAINTEXT)throw new IllegalArgumentException("Snapshot too large");
        return new PublicFacilitySnapshot(data);
    }

    private static String checkedKey(ProWorkspace.Role role,ProWorkspace.Centre c) {
        if(c==null || !ProWorkspace.allowedDemo(role,c))throw new SecurityException("Centre scope denied");
        String key=c.key();
        // Restrict exported IDs to the actual builtin fixture centre keys. Imported arbitrary
        // identifiers or names, even under a demo scope, are not accepted for this snapshot.
        boolean builtin=false;
        for(ProWorkspace.Centre demo:ProWorkspace.parsePreview(ProWorkspace.DEMO_CSV))
            if(demo.key().equals(key))builtin=true;
        if(!builtin)throw new SecurityException("Non-fixture centre excluded");
        return key;
    }

    byte[] copyJson() { return json.clone(); }
}
