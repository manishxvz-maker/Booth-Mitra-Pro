import com.boothmitra.pro.DemoBoundary;
public final class TestDemoBoundary {
    public static void main(String[] args) {
        int checks=0;
        for (boolean demo : new boolean[]{false,true}) for (boolean live : new boolean[]{false,true}) {
            boolean allowed=demo && !live;
            if(DemoBoundary.isIsolated(demo,live)!=allowed) throw new AssertionError("flag predicate");
            boolean accepted=true;
            try { DemoBoundary.requireIsolated(demo,live); }
            catch (IllegalStateException e) { accepted=false; }
            if(accepted!=allowed) throw new AssertionError("fail-closed runtime flags");
            checks++;
        }
        System.out.println("PASS "+checks+" demo/live flag combinations; only isolated demo allowed");
    }
}
