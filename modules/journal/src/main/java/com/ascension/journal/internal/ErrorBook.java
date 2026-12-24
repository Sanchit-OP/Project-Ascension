package com.ascension.journal.internal;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.jetbrains.annotations.Nullable;

/**
 * Every warning and error once, and after that only a number: a mod that complains ten thousand times an hour is one line here and
 * a count.
 *
 * <p>Two are the same if the same logger said the same sentence about the same kind of failure in the same place. What the
 * sentence was filled in with does not count, but a few other fillings are kept, since "could not load X" about five things is
 * five things.
 *
 * <p>Called from whichever thread logs. Bounded: past {@link #MOST} different ones, new ones are only counted.
 */
public final class ErrorBook {

    static final int MOST = 400;
    private static final int OTHER_FILLINGS = 4;

    private static final class Kept {
        final int id;
        final String first;
        long unreported;
        final List<String> others = new ArrayList<>();
        int othersReported;

        Kept(int id, String first) {
            this.id = id;
            this.first = first;
        }
    }

    private final Map<String, Kept> seen = new ConcurrentHashMap<>();
    private final AtomicInteger ids = new AtomicInteger();
    private long beyond;

    /** The key under which a complaint counts as the same. Numbers are taken out of a sentence that was put together beforehand. */
    static String key(String level, String logger, @Nullable String format, @Nullable String failure, @Nullable StackTraceElement at) {
        String sentence = format == null ? "" : format.replaceAll("0x[0-9a-fA-F]+|[0-9a-fA-F]{8}-[0-9a-fA-F-]{27}|-?\\d+(?:\\.\\d+)?", "#");
        return level + '|' + logger + '|' + (sentence.length() > 200 ? sentence.substring(0, 200) : sentence) + '|' + failure + '|'
                + (at == null ? "" : at.getClassName() + '.' + at.getMethodName());
    }

    /**
     * One more complaint.
     *
     * @param message the whole sentence, already scrubbed
     * @return its number if it is new and wants writing down in full, 0 if it was only counted
     */
    public int see(String key, String message) {
        Kept kept = seen.get(key);
        if (kept == null) {
            synchronized (this) {
                kept = seen.get(key);
                if (kept == null) {
                    if (seen.size() >= MOST) {
                        beyond++;
                        return 0;
                    }
                    kept = new Kept(ids.incrementAndGet(), message);
                    seen.put(key, kept);
                    return kept.id;
                }
            }
        }
        synchronized (kept) {
            kept.unreported++;
            if (kept.others.size() < OTHER_FILLINGS && !message.equals(kept.first) && !kept.others.contains(message)) {
                kept.others.add(message.length() > 200 ? message.substring(0, 200) : message);
            }
        }
        return 0;
    }

    /** What was only counted since the last call: how often, by number, and the other fillings met for the first time. */
    public Map<String, Object> take() {
        Map<String, Object> counts = new LinkedHashMap<>();
        Map<String, Object> also = new LinkedHashMap<>();
        for (Kept each : seen.values()) {
            synchronized (each) {
                if (each.unreported > 0) {
                    counts.put(Integer.toString(each.id), each.unreported);
                    each.unreported = 0;
                }
                if (each.others.size() > each.othersReported) {
                    also.put(Integer.toString(each.id), List.copyOf(each.others.subList(each.othersReported, each.others.size())));
                    each.othersReported = each.others.size();
                }
            }
        }
        Map<String, Object> map = new LinkedHashMap<>();
        if (!counts.isEmpty()) {
            map.put("n", counts);
        }
        if (!also.isEmpty()) {
            map.put("also", also);
        }
        synchronized (this) {
            if (beyond > 0) {
                map.put("beyond", beyond);
                beyond = 0;
            }
        }
        return map;
    }

    /** Everything is new again, for a new file that has to stand on its own. */
    public synchronized void forget() {
        seen.clear();
        ids.set(0);
        beyond = 0;
    }
}
