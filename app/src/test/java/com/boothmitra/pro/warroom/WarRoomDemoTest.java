package com.boothmitra.pro.warroom;
import org.junit.Test;
import static org.junit.Assert.*;
public class WarRoomDemoTest {
 @Test public void candidateAndMasterSeeAllFictionalCentres(){assertEquals(6,WarRoomDemo.booths("CANDIDATE",1).size());assertEquals(6,WarRoomDemo.booths("MASTER_ADMIN",1).size());}
 @Test public void adminPreviewOnlyAssignedSector(){for(int s=1;s<=3;s++){assertEquals(2,WarRoomDemo.booths("ADMIN",s).size());for(WarRoomDemo.Booth b:WarRoomDemo.booths("ADMIN",s))assertEquals(s,b.sector);}}
 @Test public void failClosed(){assertTrue(WarRoomDemo.booths("OPERATOR",1).isEmpty());assertTrue(WarRoomDemo.booths(null,1).isEmpty());assertTrue(WarRoomDemo.booths("ADMIN",4).isEmpty());}
 @Test public void aggregatePercent(){assertEquals("50.0%",WarRoomDemo.percent(1,2));assertEquals("—",WarRoomDemo.percent(0,0));}
}
