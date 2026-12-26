package com.boothmitra.pro;
/** Distinguish an unselected language from the display fallback; only hi/en supported. */
public final class EntryLanguage {
    private EntryLanguage(){}
    public static boolean selected(String value){return "hi".equals(value)||"en".equals(value);}
    public static String display(String value){return selected(value)?value:"hi";}
    public static String destination(String savedLanguage){return selected(savedLanguage)?"LOGIN":"LANGUAGE";}
}
