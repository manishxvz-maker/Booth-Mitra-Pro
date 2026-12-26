package com.boothmitra.pro.workspace;

import java.util.Locale;

/** Four opaque colors with minimum contrast; independent of real authorization. */
public final class LoginTheme {
    public final int primary, secondary, background, text;
    public LoginTheme(int primary, int secondary, int background, int text) {
        this.primary = primary | 0xff000000;
        this.secondary = secondary | 0xff000000;
        this.background = background | 0xff000000;
        this.text = text | 0xff000000;
        if (contrast(this.primary, this.secondary) < 4.5
                || contrast(this.text, this.background) < 4.5
                || contrast(this.text, 0xffffffff) < 4.5)
            throw new IllegalArgumentException("रंगों का contrast कम है; गहरे/हल्के विरोधी रंग चुनें");
    }
    public static LoginTheme defaults() { return new LoginTheme(0xff153781,0xffF4D575,0xffF1F5FC,0xff253653); }
    public static int parseColor(String s) {
        if (s == null || !s.trim().matches("#[0-9a-fA-F]{6}"))
            throw new IllegalArgumentException("रंग #RRGGBB format में दें");
        return (int)Long.parseLong(s.trim().substring(1),16) | 0xff000000;
    }
    public static String hex(int c) { return String.format(Locale.ROOT,"#%06X",c & 0xffffff); }
    public String encode() { return hex(primary)+"|"+hex(secondary)+"|"+hex(background)+"|"+hex(text); }
    public static LoginTheme decode(String s) {
        String[] a=s.split("\\|",-1);
        if(a.length!=4) throw new IllegalArgumentException("Invalid login theme");
        return new LoginTheme(parseColor(a[0]),parseColor(a[1]),parseColor(a[2]),parseColor(a[3]));
    }
    public static double contrast(int a,int b) {
        double x=luminance(a),y=luminance(b);
        return (Math.max(x,y)+0.05)/(Math.min(x,y)+0.05);
    }
    private static double luminance(int c) {
        return .2126*linear((c>>16)&255)+.7152*linear((c>>8)&255)+.0722*linear(c&255);
    }
    private static double linear(int c) { double a=c/255d;return a<=.04045?a/12.92:Math.pow((a+.055)/1.055,2.4); }
}
