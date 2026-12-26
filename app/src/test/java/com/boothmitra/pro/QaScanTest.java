package com.boothmitra.pro;
import org.junit.Test;
import static org.junit.Assert.*;
public class QaScanTest {
    @Test public void classification(){assertEquals(0,QaScan.classify(.1));assertEquals(-1,QaScan.classify(.4));assertEquals(1,QaScan.classify(.9));}
    @Test public void grid(){assertEquals(65f,QaScan.x(1),.001f);assertEquals(546.5f,QaScan.x(200),.001f);assertEquals(710f,QaScan.y(200),.001f);}
    @Test public void sanitize(){assertEquals("1,10,200",QaScan.normalize("200, 1, 10"));assertEquals("",QaScan.normalize(" "));}
    @Test(expected=IllegalArgumentException.class) public void duplicate(){QaScan.normalize("2,2");}
    @Test(expected=IllegalArgumentException.class) public void outOfRange(){QaScan.normalize("201");}
}
