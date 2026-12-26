import com.boothmitra.pro.db.QueueLayout;
import java.util.*;
public final class TestQueueLayout {
    static final String ID="12345678-1234-4123-8123-123456789abc";
    static int checks;
    static void check(boolean ok){if(!ok)throw new AssertionError("check "+(checks+1));checks++;}
    static Set<String> set(String... values){return new HashSet<>(Arrays.asList(values));}
    public static void main(String[] args){
        QueueLayout event=new QueueLayout(set("id","neutral_event_id","created_at","event_type","payload_json","synced"));
        Map<String,Object> ev=event.pending(ID,"{}", "DEMO-PUBLIC-A","DEMO-ADMIN","ADMIN",10L);
        check(event.shape==QueueLayout.Shape.LEGACY_EVENT);
        check(ev.get("event_type").equals(QueueLayout.EVENT_TYPE)&&ev.get("synced").equals(0));
        check(ev.get("neutral_event_id").equals(ID)&&ev.get("payload_json").equals("{}"));
        check(!ev.containsKey("status")&&!ev.containsKey("entity_id"));
        check(event.ownedPendingWhere().equals("neutral_event_id=? AND event_type=? AND synced=0"));
        check(event.acknowledged(20).equals(Map.of("synced",1)));
        QueueLayout entity=new QueueLayout(set("id","neutral_event_id","created_at","entity_type","entity_id","payload_json","status","retry_count","operator_nickname","role","booth_id","updated_at"));
        Map<String,Object> e=entity.pending(ID,"{}","DEMO-PUBLIC-A","DEMO-ADMIN","ADMIN",10L);
        check(entity.shape==QueueLayout.Shape.ENTITY);
        check(e.get("entity_id").equals(ID)&&e.get("entity_type").equals(QueueLayout.EVENT_TYPE));
        check(e.get("status").equals("PENDING")&&e.get("retry_count").equals(0));
        check(e.get("operator_nickname").equals("DEMO-ADMIN")&&e.get("role").equals("ADMIN")&&e.get("updated_at").equals(10L));
        check(entity.ownedPendingWhere().equals("neutral_event_id=? AND entity_type=? AND status='PENDING'"));
        check(entity.acknowledged(20).equals(Map.of("status","SYNCED","updated_at",20L)));
        QueueLayout record=new QueueLayout(set("id","neutral_event_id","created_at","record_type","record_id","payload","status","retry_count"));
        check(record.shape==QueueLayout.Shape.RECORD);
        check(record.pending(ID,"{}","x","y","z",10L).get("payload").equals("{}"));
        check(record.ownedPendingWhere().contains("record_type=?"));
        for(Set<String> bad:List.of(set("id"),set("event_type","payload_json","synced","created_at"),set("neutral_event_id","created_at","event_type","payload_json","synced","status"),set("neutral_event_id","created_at","event_type","payload_json","synced","entity_id"),set("neutral_event_id","created_at","entity_type","entity_id","payload_json","status","retry_count","record_id"),set("neutral_event_id","created_at","record_type","record_id","payload","status","retry_count","payload_json"))){
            try{new QueueLayout(bad);throw new AssertionError("unknown accepted");}catch(IllegalArgumentException expected){checks++;}
        }
        try{QueueLayout.requireEventId("VOTER-ID");throw new AssertionError();}catch(IllegalArgumentException expected){checks++;}
        System.out.println(checks+" queue mapping checks passed.");
    }
}
