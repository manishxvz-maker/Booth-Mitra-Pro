package com.boothmitra.pro;
import org.junit.Test;
import static org.junit.Assert.*;
public class DemoRoundReportTest {
    @Test public void sumsTwoRounds() { DemoRoundReport d=DemoRoundReport.example(); assertEquals(2,d.roundCount()); assertEquals(200,d.totalA()); assertEquals(200,d.totalB()); }
    @Test public void duplicateDoesNotAdd() { DemoRoundReport d=DemoRoundReport.example(); assertFalse(d.addRound(1,900,900)); assertEquals(200,d.totalA()); }
    @Test public void correctionReplaces() { DemoRoundReport d=DemoRoundReport.example(); assertTrue(d.replaceRound(1,130,100)); assertEquals(210,d.totalA()); assertEquals(2,d.roundCount()); }
    @Test public void missingCorrectionDoesNotInsert() { DemoRoundReport d=DemoRoundReport.example(); assertFalse(d.replaceRound(4,5,5)); assertEquals(2,d.roundCount()); }
    @Test(expected=IllegalArgumentException.class) public void negativeRejected() { new DemoRoundReport().addRound(1,-1,10); }
}
