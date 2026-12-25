package com.boothmitra.pro;
import org.junit.Test;
import static org.junit.Assert.*;
public class ConstituencyDemoTest {
    @Test public void allowedSegmentOnly() { assertEquals(1, ConstituencyDemo.parts(ConstituencyDemo.SEGMENT_A, ConstituencyDemo.SEGMENT_A).size()); }
    @Test public void deniedSegmentEmpty() { assertTrue(ConstituencyDemo.parts(ConstituencyDemo.SEGMENT_B, ConstituencyDemo.SEGMENT_A).isEmpty()); }
    @Test public void repeatedPartScopedBySegment() { assertNotEquals(ConstituencyDemo.parts(ConstituencyDemo.SEGMENT_A, ConstituencyDemo.SEGMENT_A), ConstituencyDemo.parts(ConstituencyDemo.SEGMENT_B, ConstituencyDemo.SEGMENT_B)); }
    @Test public void unknownGrantDenied() { assertTrue(ConstituencyDemo.parts(ConstituencyDemo.SEGMENT_A, "unknown").isEmpty()); }
}
