package com.boothmitra.pro;
import org.junit.Test;
import static org.junit.Assert.*;
public final class DemoBoundaryTest {
    @Test public void allModesFailClosedExceptIsolatedDemo() {
        for(boolean demo:new boolean[]{false,true}) for(boolean live:new boolean[]{false,true}) {
            boolean allowed=demo&&!live;
            assertEquals(allowed,DemoBoundary.isIsolated(demo,live));
            try {
                DemoBoundary.requireIsolated(demo,live);
                assertTrue("unsafe mode accepted",allowed);
            } catch(IllegalStateException ex) {
                assertFalse("isolated demo denied",allowed);
            }
        }
    }
}
