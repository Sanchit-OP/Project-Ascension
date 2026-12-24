package com.ascension.journal.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TickStatsTest {

    private static long[] millis(double... values) {
        long[] nanos = new long[values.length];
        for (int i = 0; i < values.length; i++) {
            nanos[i] = (long) (values[i] * 1.0e6);
        }
        return nanos;
    }

    @Test
    void aHundredTicksFromOneToAHundred() {
        long[] nanos = new long[100];
        for (int i = 0; i < 100; i++) {
            nanos[i] = (100 - i) * 1_000_000L;
        }
        TickStats stats = TickStats.of(nanos, 100, 50);
        assertEquals(50, stats.middle());
        assertEquals(95, stats.p95());
        assertEquals(99, stats.p99());
        assertEquals(100, stats.worst());
        assertEquals(50, stats.slow(), "51 to 100");
        assertEquals(1275, stats.lost(), 1.0e-6, "1 + 2 + ... + 50 over the budget");
    }

    @Test
    void onlyTheFirstOnesCount() {
        TickStats stats = TickStats.of(millis(10, 20, 9000), 2, 50);
        assertEquals(2, stats.ticks());
        assertEquals(20, stats.worst());
        assertEquals(0, stats.slow());
    }

    @Test
    void oneSlowTickShowsInTheWorstAndNotInTheMiddle() {
        long[] nanos = millis(new double[1200]);
        nanos[7] = 800_000_000L;
        TickStats stats = TickStats.of(nanos, 1200, 50);
        assertEquals(0, stats.p99());
        assertEquals(800, stats.worst());
        assertEquals(750, stats.lost(), 1.0e-6);
    }

    @Test
    void noTicksAreNoNumbers() {
        assertEquals(new TickStats(0, 0, 0, 0, 0, 0, 0), TickStats.of(new long[4], 0, 50));
    }
}
