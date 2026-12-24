package com.ascension.journal.internal;

import java.lang.management.ManagementFactory;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * How long the ticks take, and what a long one was busy with.
 *
 * <p>Every tick: two looks at the clock for the tick and two for each world, and a number into an array. Once a minute the array is
 * handed to the writing thread, which sorts it, and the worlds are counted, one per tick so that the count itself is never felt.
 */
final class SpeedWatch {

    private static final long MINUTE = 60_000_000_000L;
    /** With nobody on, one minute in ten is written. */
    private static final int QUIET = 10;
    private static final int PAUSES_A_MINUTE = 20;
    private static final long CENSUS_AGAIN = 10_000_000_000L;
    /** A pause waits this long to be written, for the garbage collector's news of the same moment. */
    private static final double NEWS_SECONDS = 2.0;

    /** One world's share. Chunk counts may come from another thread now and then; a lost one does not matter. */
    private static final class Share {
        long began;
        long tick;
        long minute;
        long worst;
        int made;
        int loaded;
        int madeMinute;
        int loadedMinute;
        boolean saved;
    }

    private final Keeper keeper;
    private final GcWatch gc = new GcWatch();
    private final long pauseNanos;
    private final int lookEveryMillis;
    @Nullable
    private StackWatcher watcher;

    private final Map<ResourceKey<Level>, Share> shares = new ConcurrentHashMap<>();
    private long[] ticks = new long[1300];
    private int count;
    private long between;
    private long began;
    private long ended;
    private long period = 50_000_000L;
    private long minuteBegan;
    private int minutes;
    private int pauses;
    private long pausesUntold;
    private long censusAt;

    /** The journal's own time on the server's thread since the minute began, but for the clock being read twice for each world. */
    private long own;
    private long ownTotal;
    private long tickTotal;

    /** The minute being put together while its worlds are counted. */
    @Nullable
    private Map<String, Object> minute;
    private Supplier<Map<String, Object>> minuteLate = Map::of;
    private Map<String, Object> minuteWorlds = new LinkedHashMap<>();
    private final Deque<ResourceKey<Level>> uncounted = new ArrayDeque<>();

    SpeedWatch(Keeper keeper, int pauseMillis, int lookEveryMillis) {
        this.keeper = keeper;
        this.pauseNanos = pauseMillis * 1_000_000L;
        this.lookEveryMillis = lookEveryMillis;
    }

    void register(IEventBus bus) {
        // First to hear a tick begin and last to hear it end, so that every mod's work is inside.
        bus.addListener(EventPriority.HIGHEST, this::onTickBegins);
        bus.addListener(EventPriority.LOWEST, this::onTickEnds);
        bus.addListener(EventPriority.HIGHEST, this::onWorldBegins);
        bus.addListener(EventPriority.LOWEST, this::onWorldEnds);
        bus.addListener(this::onChunkLoaded);
        bus.addListener(this::onSaved);
    }

    void start(MinecraftServer server) {
        gc.listen();
        minuteBegan = System.nanoTime();
        watcher = new StackWatcher(server.getRunningThread(), lookEveryMillis, (seconds, stack) -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("s", Round.one(seconds));
            map.put("doing", List.of(StackReading.of(stack).area(), StackReading.of(stack).mod(), StackReading.of(stack).where()));
            map.put("stack", frames(stack, 60));
            keeper.tell("stuck", true, 0, () -> map);
        });
        watcher.start();
    }

    void stop() {
        gc.stopListening();
        if (watcher != null) {
            watcher.stop();
            watcher = null;
        }
        shares.clear();
        uncounted.clear();
        minute = null;
        began = 0;
        ended = 0;
        count = 0;
    }

    /** Somebody else in this module did something on the server's thread that is worth counting. */
    void spent(long nanos) {
        own += nanos;
    }

    /** Milliseconds a tick the journal has cost since it began. */
    double ownCost() {
        return tickTotal == 0 ? 0 : (ownTotal + own) / 1.0e6 / tickTotal;
    }

    private Share share(ResourceKey<Level> world) {
        return shares.computeIfAbsent(world, key -> new Share());
    }

    private void onTickBegins(ServerTickEvent.Pre event) {
        if (watcher == null) {
            return;
        }
        long now = System.nanoTime();
        if (ended != 0) {
            // The next tick was due when the last one was over, or a period after it began if it was quick.
            long late = now - Math.max(ended, began + period);
            if (late > 1_000_000L) {
                if (late < pauseNanos) {
                    between += late;
                } else {
                    List<StackTraceElement[]> looks = watcher.looksSince(ended);
                    // Without a look it was no work but waiting: a paused single-player world.
                    if (!looks.isEmpty()) {
                        between += late;
                        pause(event.getServer(), "between ticks", ended, now, late, looks);
                    }
                }
            }
        }
        began = now;
        watcher.enter(true, now, 0);
        own += System.nanoTime() - now;
    }

    private void onTickEnds(ServerTickEvent.Post event) {
        if (watcher == null || began == 0) {
            return;
        }
        long now = System.nanoTime();
        MinecraftServer server = event.getServer();
        long took = now - began;
        if (count == ticks.length) {
            ticks = Arrays.copyOf(ticks, count * 2);
        }
        ticks[count++] = took;
        tickTotal++;
        if (took >= pauseNanos) {
            pause(server, "tick", began, now, took, watcher.looksSince(began));
        }
        for (Share each : shares.values()) {
            each.tick = 0;
            each.made = 0;
            each.loaded = 0;
            each.saved = false;
        }
        if (now - minuteBegan >= MINUTE) {
            endMinute(server, now);
        } else if (minute != null) {
            countOneWorld(server);
        }
        period = (long) (server.tickRateManager().millisecondsPerTick() * 1.0e6);
        ended = System.nanoTime();
        watcher.enter(false, ended, Math.max(0, period - took));
        own += ended - now;
    }

    private void onWorldBegins(LevelTickEvent.Pre event) {
        if (watcher != null && event.getLevel() instanceof ServerLevel level) {
            share(level.dimension()).began = System.nanoTime();
        }
    }

    private void onWorldEnds(LevelTickEvent.Post event) {
        if (watcher != null && event.getLevel() instanceof ServerLevel level) {
            Share share = share(level.dimension());
            long took = System.nanoTime() - share.began;
            share.tick = took;
            share.minute += took;
            share.worst = Math.max(share.worst, took);
        }
    }

    private void onChunkLoaded(ChunkEvent.Load event) {
        if (watcher != null && event.getLevel() instanceof ServerLevel level) {
            Share share = share(level.dimension());
            if (event.isNewChunk()) {
                share.made++;
                share.madeMinute++;
            } else {
                share.loaded++;
                share.loadedMinute++;
            }
        }
    }

    private void onSaved(LevelEvent.Save event) {
        if (watcher != null && event.getLevel() instanceof ServerLevel level) {
            share(level.dimension()).saved = true;
        }
    }

    private void pause(MinecraftServer server, String in, long from, long to, long took, List<StackTraceElement[]> looks) {
        if (++pauses > PAUSES_A_MINUTE) {
            pausesUntold += took;
            return;
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("ms", took / 1_000_000L);
        map.put("in", in);
        map.put("online", server.getPlayerCount());
        Map<String, Object> worlds = new LinkedHashMap<>();
        shares.forEach((world, share) -> {
            Map<String, Object> each = new LinkedHashMap<>();
            if (share.tick > 5_000_000L) {
                each.put("ms", share.tick / 1_000_000L);
            }
            if (share.made > 0) {
                each.put("made", share.made);
            }
            if (share.loaded > 0) {
                each.put("loaded", share.loaded);
            }
            if (share.saved) {
                each.put("saved", true);
            }
            if (!each.isEmpty()) {
                worlds.put(world.location().toString(), each);
            }
        });
        map.put("worlds", worlds);
        if (to - censusAt > CENSUS_AGAIN && took > 2 * pauseNanos) {
            censusAt = to;
            Map<String, Object> census = new LinkedHashMap<>();
            for (ServerLevel level : server.getAllLevels()) {
                if (!level.players().isEmpty()) {
                    census.put(level.dimension().location().toString(), Census.of(level));
                }
            }
            map.put("there", census);
        }
        keeper.tell("pause", false, NEWS_SECONDS, () -> {
            map.put("gc_ms", gc.during(from, to));
            describe(looks, map);
            return map;
        });
    }

    /** The looks taken during a pause, put into words: what was seen how often, and the whole stack of what was seen most. */
    static void describe(List<StackTraceElement[]> looks, Map<String, Object> map) {
        if (looks.isEmpty()) {
            return;
        }
        Map<StackReading, Integer> seen = new HashMap<>();
        Map<StackReading, StackTraceElement[]> example = new HashMap<>();
        for (StackTraceElement[] each : looks) {
            StackReading reading = StackReading.of(each);
            seen.merge(reading, 1, Integer::sum);
            example.putIfAbsent(reading, each);
        }
        map.put("looks", looks.size());
        map.put("at", StackWatcher.mostSeen(seen, 5));
        StackReading most = seen.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey();
        map.put("stack", frames(example.get(most), 36));
    }

    private static List<String> frames(StackTraceElement[] stack, int most) {
        return Arrays.stream(stack).limit(most).map(StackReading::frame).toList();
    }

    private void endMinute(MinecraftServer server, long now) {
        double seconds = (now - minuteBegan) / 1.0e9;
        minuteBegan = now;
        boolean quiet = server.getPlayerCount() == 0 && minutes % QUIET != 0;
        minutes++;
        long[] times = ticks;
        int timed = count;
        double budget = period / 1.0e6;
        long lost = between;
        int told = pauses;
        long untold = pausesUntold;
        ticks = new long[Math.max(1300, timed + 100)];
        count = 0;
        between = 0;
        pauses = 0;
        pausesUntold = 0;
        long looks = watcher == null ? 0 : watcher.takeLookNanos();
        long cost = own + looks;
        ownTotal += cost;
        own = 0;
        Supplier<Map<String, Object>> where = watcher == null ? Map::of : watcher::take;
        if (quiet) {
            where.get();
            gc.take();
            shares.values().forEach(SpeedWatch::forgetMinute);
            return;
        }

        Map<String, Object> map = new LinkedHashMap<>();
        map.put("s", Round.one(seconds));
        map.put("online", server.getPlayerCount());
        // Its place in the line; the writing thread fills it in.
        map.put("tick", Map.of());
        minuteWorlds = new LinkedHashMap<>();
        uncounted.clear();
        for (ServerLevel level : server.getAllLevels()) {
            Share share = shares.get(level.dimension());
            if (share != null && timed > 0) {
                Map<String, Object> each = new LinkedHashMap<>();
                each.put("ms", Round.two(share.minute / 1.0e6 / timed));
                each.put("max", Round.one(share.worst / 1.0e6));
                each.put("made", share.madeMinute);
                each.put("loaded", share.loadedMinute);
                minuteWorlds.put(level.dimension().location().toString(), each);
                forgetMinute(share);
                if (level.getChunkSource().getLoadedChunksCount() > 0) {
                    uncounted.add(level.dimension());
                }
            }
        }
        map.put("worlds", minuteWorlds);
        map.put("players", keeper.players().describe(server));
        minute = map;
        minuteLate = () -> {
            map.put("tick", TickStats.of(times, timed, budget).toMap());
            map.put("between_ms", lost / 1_000_000L);
            if (told > 0) {
                map.put("pauses", told);
            }
            if (untold > 0) {
                map.put("untold_ms", untold / 1_000_000L);
            }
            map.put("where", where.get());
            map.put("gc", gc.take());
            map.put("mem", memory());
            map.put("own_ms", timed == 0 ? 0 : Round.four(cost / 1.0e6 / timed));
            map.put("dropped", keeper.dropped());
            return map;
        };
    }

    private static void forgetMinute(Share share) {
        share.minute = 0;
        share.worst = 0;
        share.madeMinute = 0;
        share.loadedMinute = 0;
    }

    /** The server is stopping: what there is of this minute is told as it is, without counting the worlds again. */
    void lastMinute(MinecraftServer server) {
        if (watcher == null || count == 0) {
            return;
        }
        if (minute != null) {
            uncounted.clear();
            countOneWorld(server);
        }
        minutes = 0;
        endMinute(server, System.nanoTime());
        uncounted.clear();
        countOneWorld(server);
    }

    private void countOneWorld(MinecraftServer server) {
        ResourceKey<Level> next = uncounted.poll();
        ServerLevel level = next == null ? null : server.getLevel(next);
        if (level != null && minuteWorlds.get(next.location().toString()) instanceof Map<?, ?> each) {
            @SuppressWarnings("unchecked")
            Map<String, Object> world = (Map<String, Object>) each;
            world.putAll(Census.of(level));
        }
        if (uncounted.isEmpty()) {
            minute = null;
            keeper.tell("minute", false, 0, minuteLate);
            minuteLate = Map::of;
        }
    }

    private static Map<String, Object> memory() {
        Runtime runtime = Runtime.getRuntime();
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("used_mb", (runtime.totalMemory() - runtime.freeMemory()) >> 20);
        map.put("max_mb", runtime.maxMemory() >> 20);
        if (ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean system) {
            map.put("cpu", Round.two(Math.max(0, system.getProcessCpuLoad())));
            map.put("cpu_all", Round.two(Math.max(0, system.getCpuLoad())));
            map.put("free_mb", system.getFreeMemorySize() >> 20);
        }
        return map;
    }
}
