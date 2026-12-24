package com.ascension.journal.internal;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;
import java.util.stream.Stream;

/**
 * Looks over the server thread's shoulder, from a thread of its own.
 *
 * <p>Twice a second it notes what the server is doing, which over an evening adds up to where the time goes. And when a tick has
 * already taken longer than it may, it looks forty times a second until it is over, so that a pause is written down together with
 * what held it up. A tick that is on time costs the server's thread two writes to memory.
 *
 * <p>If the server stands still for ten seconds, that is written at once, with where it stands: it may be the last thing this
 * server ever says.
 */
final class StackWatcher implements Runnable {

    private static final long BEAT_MILLIS = 25;
    private static final long LATE_NANOS = 75_000_000L;
    private static final long[] STUCK_NANOS = {10_000_000_000L, 30_000_000_000L, 55_000_000_000L};
    private static final int MOST_LOOKS = 160;

    private final Thread server;
    private final int lookEveryMillis;
    private final BiConsumer<Double, StackTraceElement[]> stuck;
    private volatile boolean stopped;

    /** Since when the server is where it is, in a tick or between two; and how long it may be there. Written by the server's thread. */
    private volatile long since = System.nanoTime();
    private volatile long allowed = Long.MAX_VALUE;
    private volatile boolean ticking;

    private final List<StackTraceElement[]> looks = new ArrayList<>();
    private long looksSince;

    private final Map<StackReading, Integer> tally = new HashMap<>();
    private int busy;
    private int idle;
    private long lookNanos;

    StackWatcher(Thread server, int lookEveryMillis, BiConsumer<Double, StackTraceElement[]> stuck) {
        this.server = server;
        this.lookEveryMillis = lookEveryMillis;
        this.stuck = stuck;
    }

    void start() {
        Thread thread = new Thread(this, "Ascension journal watcher");
        thread.setDaemon(true);
        thread.start();
    }

    void stop() {
        stopped = true;
    }

    /** The server's thread says where it is. */
    void enter(boolean tick, long nanos, long allowedNanos) {
        allowed = Long.MAX_VALUE;
        ticking = tick;
        since = nanos;
        allowed = allowedNanos;
    }

    /** What was seen during a pause that began at {@code nanos}. The server's thread asks when it is over. */
    List<StackTraceElement[]> looksSince(long nanos) {
        synchronized (looks) {
            return looksSince == nanos ? List.copyOf(looks) : List.of();
        }
    }

    @Override
    public void run() {
        long nextLook = System.nanoTime();
        long stuckSince = 0;
        int stuckTold = 0;
        while (!stopped) {
            try {
                Thread.sleep(BEAT_MILLIS);
            } catch (InterruptedException stop) {
                return;
            }
            long began = since;
            long may = allowed;
            boolean inTick = ticking;
            long now = System.nanoTime();
            if (began != since || may == Long.MAX_VALUE) {
                continue;
            }
            long at = now - began;
            if (at > may + LATE_NANOS) {
                look(began, at);
                if (stuckSince != began) {
                    stuckSince = began;
                    stuckTold = 0;
                }
                if (stuckTold < STUCK_NANOS.length && at > STUCK_NANOS[stuckTold]) {
                    stuckTold++;
                    StackTraceElement[] stack = server.getStackTrace();
                    if (!isIdle(stack)) {
                        stuck.accept(at / 1.0e9, stack);
                    }
                }
            }
            if (lookEveryMillis > 0 && now >= nextLook) {
                // Not on the beat: a tick begins every 50 ms, and looking every 500 would always see the same part of it.
                nextLook = now + (long) (lookEveryMillis * (0.75 + ThreadLocalRandom.current().nextDouble() * 0.5) * 1.0e6);
                long before = System.nanoTime();
                StackTraceElement[] stack = inTick ? server.getStackTrace() : null;
                long looked = System.nanoTime() - before;
                StackReading seen = stack == null ? null : StackReading.of(stack);
                synchronized (tally) {
                    lookNanos += looked;
                    if (seen == null) {
                        idle++;
                    } else {
                        busy++;
                        tally.merge(seen, 1, Integer::sum);
                    }
                }
            }
        }
    }

    private void look(long began, long at) {
        synchronized (looks) {
            if (looksSince != began) {
                looksSince = began;
                looks.clear();
            }
            // A pause of seconds needs fewer looks than one of a quarter second.
            if (looks.size() >= MOST_LOOKS || looks.size() > 40 && (at / 1_000_000L / BEAT_MILLIS) % 4 != 0) {
                return;
            }
        }
        StackTraceElement[] stack = server.getStackTrace();
        if (stack.length == 0 || isIdle(stack)) {
            return;
        }
        synchronized (looks) {
            if (looksSince == began) {
                looks.add(stack);
            }
        }
    }

    /** Whether the thread only waits for the next tick to be due, which a paused single-player world does for minutes. */
    static boolean isIdle(StackTraceElement[] stack) {
        for (int i = 0; i < Math.min(6, stack.length); i++) {
            if (stack[i].getMethodName().equals("waitForTasks")) {
                for (int j = i + 1; j < Math.min(i + 5, stack.length); j++) {
                    if (stack[j].getMethodName().equals("waitUntilNextTick")) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** How long the looks have taken since the last call. The server's thread is held for a part of that, so this is the most it can have cost. */
    long takeLookNanos() {
        synchronized (tally) {
            long nanos = lookNanos;
            lookNanos = 0;
            return nanos;
        }
    }

    /** Where the time went since the last call: the most seen first. */
    Map<String, Object> take() {
        Map<StackReading, Integer> seen;
        int busyNow;
        int idleNow;
        synchronized (tally) {
            seen = new HashMap<>(tally);
            busyNow = busy;
            idleNow = idle;
            tally.clear();
            busy = 0;
            idle = 0;
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("busy", busyNow);
        map.put("idle", idleNow);
        map.put("at", mostSeen(seen, 12));
        return map;
    }

    static List<List<Object>> mostSeen(Map<StackReading, Integer> seen, int most) {
        Stream<Map.Entry<StackReading, Integer>> sorted = seen.entrySet().stream()
                .sorted(Map.Entry.<StackReading, Integer>comparingByValue().reversed());
        return sorted.limit(most).map(each -> List.<Object>of(each.getKey().area(), each.getKey().mod(), each.getKey().where(), each.getValue())).toList();
    }
}
