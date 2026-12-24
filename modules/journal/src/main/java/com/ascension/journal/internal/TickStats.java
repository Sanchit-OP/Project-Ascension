package com.ascension.journal.internal;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What a minute of ticks amounts to. Times come in nanoseconds and leave in milliseconds.
 *
 * @param ticks how many ticks there were
 * @param middle half of them were faster than this
 * @param p95 nineteen of twenty were faster
 * @param p99 ninety-nine of a hundred were faster
 * @param worst the slowest
 * @param slow how many took longer than a tick may
 * @param lost milliseconds by which the slow ones went over, added up: what the players waited for
 */
public record TickStats(int ticks, double middle, double p95, double p99, double worst, int slow, double lost) {

    private static final double MILLI = 1.0e6;

    /** @param nanos the first {@code count} are read; the array is left as it was */
    public static TickStats of(long[] nanos, int count, double budgetMillis) {
        if (count == 0) {
            return new TickStats(0, 0, 0, 0, 0, 0, 0);
        }
        long[] sorted = Arrays.copyOf(nanos, count);
        Arrays.sort(sorted);
        int slow = 0;
        double lost = 0;
        for (long each : sorted) {
            double millis = each / MILLI;
            if (millis > budgetMillis) {
                slow++;
                lost += millis - budgetMillis;
            }
        }
        return new TickStats(count, at(sorted, 0.50), at(sorted, 0.95), at(sorted, 0.99), sorted[count - 1] / MILLI, slow, lost);
    }

    /** The smallest value that at least {@code share} of all are not above. */
    private static double at(long[] sorted, double share) {
        return sorted[Math.max(0, (int) Math.ceil(share * sorted.length) - 1)] / MILLI;
    }

    Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("n", ticks);
        map.put("mid", Round.two(middle));
        map.put("p95", Round.two(p95));
        map.put("p99", Round.two(p99));
        map.put("max", Round.two(worst));
        map.put("slow", slow);
        map.put("lost_ms", Math.round(lost));
        return map;
    }
}
