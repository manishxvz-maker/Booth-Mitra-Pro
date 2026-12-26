package com.boothmitra.pro.db;

import java.util.*;

/** Strict shape selection, independent of Android. Never interprets old payloads. */
public final class QueueLayout {
    public static final String EVENT_TYPE="NEUTRAL_AGGREGATE_V1";
    public enum Shape { LEGACY_EVENT, ENTITY, RECORD }
    private final Set<String> columns;
    public final Shape shape;
    public QueueLayout(Set<String> columns) {
        Set<String> lower=new HashSet<>();
        for(String key:columns)lower.add(key.toLowerCase(Locale.ROOT));
        this.columns=Collections.unmodifiableSet(lower);
        if(!has("neutral_event_id","created_at"))throw new IllegalArgumentException("Missing neutral queue marker or clock");
        if(has("event_type","payload_json","synced") && !any("entity_type","entity_id","record_type","record_id","status","retry_count","payload"))shape=Shape.LEGACY_EVENT;
        else if(has("entity_type","entity_id","payload_json","status","retry_count")&&!any("event_type","record_type","record_id","synced","payload"))shape=Shape.ENTITY;
        else if(has("record_type","record_id","payload","status","retry_count")&&!any("event_type","entity_type","entity_id","synced","payload_json"))shape=Shape.RECORD;
        else throw new IllegalArgumentException("Unsupported or ambiguous queue schema");
    }
    private boolean has(String... keys){return columns.containsAll(Arrays.asList(keys));}
    private boolean any(String... keys){for(String key:keys)if(columns.contains(key))return true;return false;}
    public static void requireEventId(String id){
        if(id==null||!id.matches("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}"))throw new IllegalArgumentException("Invalid event ID");
    }
    public Map<String,Object> pending(String id,String payload,String booth,String nickname,String role,long now){
        requireEventId(id);
        Map<String,Object> values=new LinkedHashMap<>();
        values.put("neutral_event_id",id);
        values.put("created_at",now);
        if(shape==Shape.LEGACY_EVENT){
            values.put("event_type",EVENT_TYPE);values.put("payload_json",payload);values.put("synced",0);
        }else{
            String prefix=shape==Shape.ENTITY?"entity":"record";
            values.put(prefix+"_type",EVENT_TYPE);values.put(prefix+"_id",id);
            values.put(shape==Shape.ENTITY?"payload_json":"payload",payload);values.put("status","PENDING");values.put("retry_count",0);
        }
        if(columns.contains("operator_nickname"))values.put("operator_nickname",nickname);
        if(columns.contains("role"))values.put("role",role);
        if(columns.contains("booth_id"))values.put("booth_id",booth);
        if(columns.contains("updated_at"))values.put("updated_at",now);
        return values;
    }
    public String ownedPendingWhere(){
        return "neutral_event_id=? AND "+(shape==Shape.LEGACY_EVENT?"event_type=? AND synced=0":(shape==Shape.ENTITY?"entity_type":"record_type")+"=? AND status='PENDING'");
    }
    public Map<String,Object> acknowledged(long now){
        Map<String,Object> result=new LinkedHashMap<>();
        if(shape==Shape.LEGACY_EVENT)result.put("synced",1);else result.put("status","SYNCED");
        if(columns.contains("updated_at"))result.put("updated_at",now);
        return result;
    }
}
