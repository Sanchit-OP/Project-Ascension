package com.ascension.firstwindow;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns the loader's milestones into a steady share from 0 to 1.
 *
 * <p>FML reports what it is doing, never how much is left. But the same milestones come in the same order at every launch,
 * so the last launch says what share of the time each one marks. Between two milestones the share moves at the last
 * launch's speed and slows down before the next one: a launch that is stuck looks stuck, and never runs ahead.
 */
final class Pace {
    private static final double STEADY = 0.7;

    private final Map<String, Long> last;
    private final long lastTotal;
    private final Map<String, Long> now = new LinkedHashMap<>();
    private long reachedLast;
    private long reachedNow;

    /** @param last milestone to milliseconds after the start, from an earlier launch, with its {@code total} */
    Pace(Map<String, Long> last, long total) {
        this.last = last;
        this.lastTotal = Math.max(1, total);
    }

    void reached(String milestone, long millis) {
        if (now.putIfAbsent(milestone, millis) != null) {
            return;
        }
        Long then = last.get(milestone);
        if (then != null && then > reachedLast && then <= lastTotal) {
            reachedLast = then;
            reachedNow = millis;
        }
    }

    double at(long millis) {
        long next = lastTotal;
        for (long mark : last.values()) {
            if (mark > reachedLast && mark < next) {
                next = mark;
            }
        }
        double gap = Math.max(1, next - reachedLast);
        double share = Math.max(0, millis - reachedNow) / gap;
        double eased = share < STEADY ? share : 1 - (1 - STEADY) * Math.exp(-(share - STEADY) / (1 - STEADY));
        return Math.min(1, (reachedLast + gap * eased) / lastTotal);
    }

    List<String> lines(long total) {
        List<String> lines = new ArrayList<>();
        now.forEach((milestone, millis) -> lines.add(millis + " " + milestone));
        lines.add(total + " total");
        return lines;
    }

    /** Reads {@link #lines}; anything unreadable falls back to {@code otherwise}. */
    static Pace read(List<String> lines, List<String> otherwise) {
        Map<String, Long> marks = new LinkedHashMap<>();
        long total = 0;
        for (String line : lines) {
            String[] pair = line.strip().split(" ", 2);
            if (pair.length == 2 && !pair[0].isEmpty() && pair[0].length() < 10 && pair[0].chars().allMatch(Character::isDigit)) {
                if (pair[1].equals("total")) {
                    total = Long.parseLong(pair[0]);
                } else {
                    marks.put(pair[1], Long.parseLong(pair[0]));
                }
            }
        }
        return total > 0 || otherwise.isEmpty() ? new Pace(marks, total) : read(otherwise, List.of());
    }
}
