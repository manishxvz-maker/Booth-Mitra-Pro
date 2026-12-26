package com.boothmitra.pro;
import org.junit.Test;
import static org.junit.Assert.*;
public class PrintPresetsTest {
 @Test public void grids(){assertEquals(18,PrintPresets.perPage(PrintPresets.Preset.PLAIN_18));assertEquals(10,PrintPresets.perPage(PrintPresets.Preset.PLAIN_10));assertEquals(6,PrintPresets.perPage(PrintPresets.Preset.CENTRE_PHOTO));assertEquals(2,PrintPresets.perPage(PrintPresets.Preset.PUBLIC_POSTCARD));assertEquals(1,PrintPresets.perPage(PrintPresets.Preset.EDUCATION_SAMPLE));}
 @Test public void equalExamples(){String s=PrintPresets.thermalSample(true);assertTrue(s.contains("NOT A BALLOT"));assertTrue(s.contains("[ ] Sample option A"));assertTrue(s.contains("[ ] Sample option B"));}
}
