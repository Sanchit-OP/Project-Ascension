package com.ascension.journal.internal;

import com.sun.management.GarbageCollectionNotificationInfo;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.management.ListenerNotFoundException;
import javax.management.Notification;
import javax.management.NotificationEmitter;
import javax.management.NotificationListener;
import javax.management.openmbean.CompositeData;

/**
 * When Java stopped everything to collect garbage, and how much memory was really in use afterwards. Java tells; nothing is
 * polled. Its news comes on a thread of its own, a moment after the fact.
 */
final class GcWatch implements NotificationListener {

    private static final int REMEMBERED = 128;

    /** In milliseconds since Java started. */
    private record Stop(long from, long to) {
    }

    private final List<NotificationEmitter> emitters = new ArrayList<>();
    private final long offset = ManagementFactory.getRuntimeMXBean().getUptime() - System.nanoTime() / 1_000_000L;
    private final Deque<Stop> stops = new ArrayDeque<>();
    private int count;
    private long sum;
    private long worst;
    private int full;
    private long liveBytes = -1;

    void listen() {
        for (GarbageCollectorMXBean each : ManagementFactory.getGarbageCollectorMXBeans()) {
            if (each instanceof NotificationEmitter emitter) {
                emitter.addNotificationListener(this, null, null);
                emitters.add(emitter);
            }
        }
    }

    void stopListening() {
        for (NotificationEmitter each : emitters) {
            try {
                each.removeNotificationListener(this);
            } catch (ListenerNotFoundException gone) {
                // Then there is nothing left to take off.
            }
        }
        emitters.clear();
    }

    @Override
    public void handleNotification(Notification notification, Object handback) {
        if (!GarbageCollectionNotificationInfo.GARBAGE_COLLECTION_NOTIFICATION.equals(notification.getType())) {
            return;
        }
        GarbageCollectionNotificationInfo info = GarbageCollectionNotificationInfo.from((CompositeData) notification.getUserData());
        long live = 0;
        for (MemoryUsage each : info.getGcInfo().getMemoryUsageAfterGc().values()) {
            live += each.getUsed();
        }
        synchronized (this) {
            liveBytes = live;
            if (!stopsEverything(info.getGcName())) {
                return;
            }
            long from = info.getGcInfo().getStartTime();
            long took = info.getGcInfo().getDuration();
            stops.addLast(new Stop(from, from + took));
            if (stops.size() > REMEMBERED) {
                stops.removeFirst();
            }
            count++;
            sum += took;
            worst = Math.max(worst, took);
            if (info.getGcAction().contains("major")) {
                full++;
            }
        }
    }

    /** ZGC reports its cycles and its pauses apart, G1 its concurrent work; only the pauses hold the game up. */
    static boolean stopsEverything(String collector) {
        return !collector.contains("Cycles") && !collector.contains("Concurrent");
    }

    /** Milliseconds of the time between two {@link System#nanoTime()}s in which Java had stopped everything. */
    synchronized long during(long fromNanos, long toNanos) {
        long from = fromNanos / 1_000_000L + offset;
        long to = toNanos / 1_000_000L + offset;
        long total = 0;
        for (Stop each : stops) {
            total += Math.max(0, Math.min(to, each.to) - Math.max(from, each.from));
        }
        return total;
    }

    /** What happened since the last call. */
    synchronized Map<String, Object> take() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("n", count);
        map.put("ms", sum);
        map.put("max", worst);
        if (full > 0) {
            map.put("full", full);
        }
        if (liveBytes >= 0) {
            map.put("live_mb", liveBytes >> 20);
        }
        count = 0;
        sum = 0;
        worst = 0;
        full = 0;
        return map;
    }
}
