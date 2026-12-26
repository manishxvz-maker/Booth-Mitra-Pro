package com.boothmitra.pro;

/** Nonpartisan public information cards and fictional educational samples. */
public final class PrintPresets {
    public enum Preset { PLAIN_18, PLAIN_10, CENTRE_PHOTO, PUBLIC_POSTCARD, EDUCATION_SAMPLE }
    private PrintPresets(){}
    public static int columns(Preset p){if(p==null)throw new IllegalArgumentException("Preset");return p==Preset.PLAIN_18?3:p==Preset.PLAIN_10?2:p==Preset.CENTRE_PHOTO?2:1;}
    public static int rows(Preset p){if(p==null)throw new IllegalArgumentException("Preset");return p==Preset.PLAIN_18?6:p==Preset.PLAIN_10?5:p==Preset.CENTRE_PHOTO?3:p==Preset.PUBLIC_POSTCARD?2:1;}
    public static int perPage(Preset p){return columns(p)*rows(p);}
    public static final String[] LABELS={"सादी सार्वजनिक सूचना 18/page","सादी सार्वजनिक सूचना 10/page","केंद्र फोटो कार्ड 6/page","सार्वजनिक केंद्र postcard 2/page","काल्पनिक मतपत्र शिक्षा नमूना (निरपेक्ष)"};
    public static String thermalSample(boolean education){return education?"EDUCATION EXAMPLE ONLY\nNOT A BALLOT\n[ ] Sample option A\n[ ] Sample option B\nNo selection recorded.\n\n":"BOOTH MITRA PRO\nPUBLIC CENTRE INFO DEMO\nCentre A / Part 1\nPRINTER TEST ONLY\n\n";}
}
