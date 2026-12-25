package com.boothmitra.pro;
import org.junit.Test;
import static org.junit.Assert.*;
public class ReviewSheetTest {
    @Test public void oneFullPage(){assertEquals(1,ReviewSheet.pages(200));assertEquals(1,ReviewSheet.first(200,1));assertEquals(200,ReviewSheet.last(200,1));}
    @Test public void partialSecondPage(){assertEquals(2,ReviewSheet.pages(201));assertEquals(201,ReviewSheet.first(201,2));assertEquals(201,ReviewSheet.last(201,2));}
    @Test public void twoFullPages(){assertEquals(2,ReviewSheet.pages(400));assertEquals(400,ReviewSheet.last(400,2));}
    @Test(expected=IllegalArgumentException.class) public void zeroRejected(){ReviewSheet.pages(0);}
    @Test(expected=IllegalArgumentException.class) public void outOfRangeRejected(){ReviewSheet.last(200,2);}
}
