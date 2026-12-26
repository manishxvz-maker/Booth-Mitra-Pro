package com.boothmitra.pro;
import org.junit.Test;
import static org.junit.Assert.*;
public class FacilitySurveyTest{
 @Test public void scope(){var c=ProWorkspace.parsePreview(ProWorkspace.DEMO_CSV);assertTrue(FacilitySurvey.canEdit(ProWorkspace.Role.OPERATOR,c.get(0)));assertFalse(FacilitySurvey.canEdit(ProWorkspace.Role.OPERATOR,c.get(1)));assertFalse(FacilitySurvey.canEdit(ProWorkspace.Role.CANDIDATE,c.get(0)));}
 @Test public void category(){assertEquals("Other",FacilitySurvey.category(3));assertEquals("Ready",FacilitySurvey.condition(1));}
 @Test(expected=IllegalArgumentException.class) public void invalidCategory(){FacilitySurvey.category(4);}
 @Test(expected=IllegalArgumentException.class) public void phoneNotLandmark(){FacilitySurvey.validLandmark("9876543210");}
 @Test public void publicLandmark(){assertEquals("Public Library",FacilitySurvey.validLandmark(" Public Library "));}
}
