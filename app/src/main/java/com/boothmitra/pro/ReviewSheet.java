package com.boothmitra.pro;

/** Generic document review grid. Numbers are fictional QA slots, not voter serials. */
public final class ReviewSheet {
    public static final int COLUMNS=10, ROWS=20, CELLS=COLUMNS*ROWS;
    public static final int MAX_SLOTS=10000;
    private ReviewSheet() {}
    public static int pages(int slots) {
        checkTotal(slots);return (slots+CELLS-1)/CELLS;
    }
    public static int first(int slots,int page) {
        checkPage(slots,page);return (page-1)*CELLS+1;
    }
    public static int last(int slots,int page) {
        checkPage(slots,page);return Math.min(slots,page*CELLS);
    }
    private static void checkTotal(int slots){if(slots<1||slots>MAX_SLOTS)throw new IllegalArgumentException("Invalid document slot count");}
    private static void checkPage(int slots,int page){if(page<1||page>pages(slots))throw new IllegalArgumentException("Invalid page");}
}
