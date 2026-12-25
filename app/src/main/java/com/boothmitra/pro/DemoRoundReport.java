package com.boothmitra.pro;

import java.util.LinkedHashMap;
import java.util.Map;

/** Local, fictional aggregate count only. No person-level records or live results. */
public final class DemoRoundReport {
    private final Map<Integer, long[]> rounds = new LinkedHashMap<>();
    public boolean addRound(int round, long a, long b) {
        validate(round, a, b);
        if (rounds.containsKey(round)) return false;
        rounds.put(round, new long[]{a,b});
        return true;
    }
    public boolean replaceRound(int round, long a, long b) {
        validate(round, a, b);
        if (!rounds.containsKey(round)) return false;
        rounds.put(round, new long[]{a,b});
        return true;
    }
    private static void validate(int round, long a, long b) {
        if (round <= 0 || a < 0 || b < 0 || a > 1_000_000L || b > 1_000_000L) throw new IllegalArgumentException("Invalid demo round");
    }
    public int roundCount() { return rounds.size(); }
    public long totalA() { return total(0); }
    public long totalB() { return total(1); }
    private long total(int index) {
        long value = 0;
        for (long[] row : rounds.values()) value = Math.addExact(value, row[index]);
        return value;
    }
    public String display() {
        return "DEMO ONLY — fictional aggregate totals\nRounds: " + roundCount() + "\nOption A: " + totalA() + "\nOption B: " + totalB();
    }
    public static DemoRoundReport example() {
        DemoRoundReport result = new DemoRoundReport();
        result.addRound(1,120,100);
        result.addRound(2,80,100);
        return result;
    }
}
