package com.boothmitra.pro;

import org.junit.Test;
import static org.junit.Assert.*;
public class ProWorkspaceTest {
    @Test public void masterSeesTwo(){assertEquals(2,ProWorkspace.visible(ProWorkspace.Role.MASTER_ADMIN,ProWorkspace.parsePreview(ProWorkspace.DEMO_CSV),"").size());}
    @Test public void operatorGetsAssignedOnly(){assertEquals(1,ProWorkspace.visible(ProWorkspace.Role.OPERATOR,ProWorkspace.parsePreview(ProWorkspace.DEMO_CSV),"").size());}
    @Test public void hindiSearch(){assertEquals(1,ProWorkspace.visible(ProWorkspace.Role.MASTER_ADMIN,ProWorkspace.parsePreview(ProWorkspace.DEMO_CSV),"केंद्र B").size());}
    @Test(expected=SecurityException.class) public void operatorCannotPreview(){ProWorkspace.previewImport(ProWorkspace.Role.OPERATOR,ProWorkspace.DEMO_CSV);}
    @Test(expected=SecurityException.class) public void adminCannotPreviewOtherSegment(){ProWorkspace.previewImport(ProWorkspace.Role.ADMIN,ProWorkspace.DEMO_CSV);}
    @Test(expected=IllegalArgumentException.class) public void duplicateRejected(){ProWorkspace.parsePreview(ProWorkspace.DEMO_CSV+"\nDEMO-ST,DEMO-2026,DEMO-LS,DEMO-VS-A,SECTOR-1,1,Duplicate");}
}
