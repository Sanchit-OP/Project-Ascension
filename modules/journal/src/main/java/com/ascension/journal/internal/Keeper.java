package com.ascension.journal.internal;

import com.ascension.core.api.journal.JournalEntry;
import com.ascension.core.api.journal.JournalSink;
import java.lang.management.ManagementFactory;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Keeps the journal: opens it with the server, gives every session of play its own file, and closes it.
 *
 * <p>A file begins when the server starts. When everybody has been gone for ten minutes, that session is over: the next player to
 * join begins a new one, so an evening is one file even on a server that never stops.
 *
 * <p>No server, world or player is held here (ADR-0007); every one of them comes with its event and goes with it.
 */
public final class Keeper implements JournalSink {

    private static final double APART = 600;

    private final boolean dedicated;
    /** The game's, kept for the listeners that are only wanted once a journal is. */
    private IEventBus bus;
    private final ErrorBook errors = new ErrorBook();
    private final LogCatcher log = new LogCatcher(errors, (words, urgent) -> tell("error", urgent, 0, () -> words));
    private final PlayerWatch players = new PlayerWatch(this);
    private final FightWatch fights = new FightWatch(this);
    private SpeedWatch speed;
    @Nullable
    private volatile Pen pen;
    private volatile boolean open;
    private boolean listening;
    @Nullable
    private Thread lastWords;
    private int second;
    private double emptySince = -1;
    private boolean anybodyYet;

    public Keeper(boolean dedicated) {
        this.dedicated = dedicated;
        if (dedicated) {
            // Before the settings can be read: what goes wrong while the mods load is wanted too. The queue holds it until then.
            pen = new Pen(folder(), new Pen.Limits(60, 64L << 20, 8L << 20));
            listen();
        }
    }

    public void register(IEventBus bus) {
        bus.addListener(EventPriority.HIGHEST, this::onStarting);
        bus.addListener(EventPriority.LOWEST, this::onStarted);
        bus.addListener(EventPriority.LOWEST, this::onStopping);
        bus.addListener(EventPriority.LOWEST, this::onStopped);
        bus.addListener(EventPriority.LOWEST, this::onTick);
        players.register(bus);
        fights.register(bus);
        JournalCommand.register(bus, this);
        this.bus = bus;
    }

    private static Path folder() {
        return FMLPaths.GAMEDIR.get().resolve("logs").resolve("ascension-journal");
    }

    private void listen() {
        if (!listening) {
            listening = true;
            log.listen();
        }
    }

    // --- What everybody else in here uses -------------------------------------------------------------------------------

    @Override
    public boolean isOpen() {
        return open;
    }

    @Override
    public void write(JournalEntry entry) {
        String mark = entry.mark().name().toLowerCase(Locale.ROOT);
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("mark", mark);
        map.put("what", entry.what());
        map.putAll(entry.fields());
        tell("event", false, 0, () -> map);
    }

    /** One line, if there is room for it. Any thread. */
    void tell(String kind, boolean urgent, double waitSeconds, Supplier<Map<String, Object>> words) {
        Pen now = pen;
        if (now != null) {
            now.write(kind, urgent, waitSeconds, words);
        }
    }

    double now() {
        Pen now = pen;
        return now == null ? 0 : now.now();
    }

    long dropped() {
        Pen now = pen;
        return now == null ? 0 : now.dropped();
    }

    PlayerWatch players() {
        return players;
    }

    /** For {@code /journal}: where it writes, how much, and what it costs. */
    Map<String, Object> state() {
        Map<String, Object> map = new LinkedHashMap<>();
        Pen now = pen;
        Path lying = now == null ? null : now.lying();
        map.put("file", lying == null ? "none" : lying.getFileName().toString());
        map.put("lines", now == null ? 0 : now.written());
        map.put("dropped", dropped());
        map.put("own_ms", speed == null ? 0 : Round.four(speed.ownCost()));
        return map;
    }

    /** For the checks: what is in the queue reaches the disk now. */
    void flush() {
        Pen now = pen;
        if (now != null) {
            now.flushNow();
        }
    }

    // --- A server's life ------------------------------------------------------------------------------------------------

    private void onStarting(ServerAboutToStartEvent event) {
        boolean wanted = JournalConfig.INSTANCE.enabled.get() && (dedicated || JournalConfig.INSTANCE.inSinglePlayer.get());
        if (!wanted) {
            if (listening) {
                listening = false;
                log.stopListening();
            }
            pen = null;
            return;
        }
        Pen mine = pen;
        if (mine == null) {
            errors.forget();
            mine = new Pen(folder(), new Pen.Limits(60, 64L << 20, 8L << 20));
            pen = mine;
            listen();
        }
        mine.limit(new Pen.Limits(JournalConfig.INSTANCE.keepFiles.get(), (long) JournalConfig.INSTANCE.keepMegabytes.get() << 20,
                (long) JournalConfig.INSTANCE.fileMegabytes.get() << 20));
        mine.beginFirst(() -> Head.machine(dedicated));
        mine.start();
        open = true;
        if (speed == null) {
            speed = new SpeedWatch(this, JournalConfig.INSTANCE.pauseMillis.get(), JournalConfig.INSTANCE.lookEveryMillis.get());
            speed.register(bus);
        }
        Pen dying = mine;
        lastWords = new Thread(dying::flushNow, "Ascension journal's last words");
        Runtime.getRuntime().addShutdownHook(lastWords);
    }

    private void onStarted(ServerStartedEvent event) {
        if (!open) {
            return;
        }
        MinecraftServer server = event.getServer();
        tellSettings(server, true);
        speed.start(server);
        emptySince = now();
        anybodyYet = false;
    }

    private void tellSettings(MinecraftServer server, boolean started) {
        Map<String, Object> map = Head.settings(server);
        if (started) {
            map.put("start_s", Round.one(ManagementFactory.getRuntimeMXBean().getUptime() / 1000.0));
        }
        tell("settings", false, 0, () -> map);
    }

    void somebodyJoined(MinecraftServer server) {
        // The one joining is counted already or not yet, depending on who asks when; what matters is how long it was empty before.
        if (emptySince >= 0 && anybodyYet && now() - emptySince > APART && pen != null) {
            tellEnd("everybody had left");
            errors.forget();
            pen.begin(() -> Head.machine(dedicated));
            tellSettings(server, false);
        }
        anybodyYet = true;
        emptySince = -1;
    }

    void somebodyLeft(MinecraftServer server) {
        // Still counted while the event runs.
        if (server.getPlayerCount() <= 1) {
            emptySince = now();
        }
    }

    private void onTick(ServerTickEvent.Post event) {
        if (!open || ++second < 20) {
            return;
        }
        second = 0;
        long began = System.nanoTime();
        players.look(event.getServer());
        fights.look();
        if (event.getServer().getTickCount() % 1200 < 20) {
            Map<String, Object> again = errors.take();
            if (!again.isEmpty()) {
                tell("again", false, 0, () -> again);
            }
        }
        speed.spent(System.nanoTime() - began);
    }

    private void onStopping(ServerStoppingEvent event) {
        if (open) {
            speed.lastMinute(event.getServer());
            tell("stopping", true, 0, () -> new LinkedHashMap<>(Map.of("online", event.getServer().getPlayerCount())));
        }
    }

    private void tellEnd(String why) {
        Map<String, Object> again = errors.take();
        if (!again.isEmpty()) {
            tell("again", false, 0, () -> again);
        }
        long lost = dropped();
        tell("end", true, 0, () -> new LinkedHashMap<>(Map.of("why", why, "dropped", lost)));
    }

    private void onStopped(ServerStoppedEvent event) {
        if (!open) {
            return;
        }
        open = false;
        tellEnd("the server stopped");
        speed.stop();
        players.clear();
        fights.clear();
        if (listening) {
            listening = false;
            log.stopListening();
        }
        Pen mine = pen;
        if (mine != null) {
            mine.finish();
        }
        pen = null;
        if (lastWords != null) {
            try {
                Runtime.getRuntime().removeShutdownHook(lastWords);
            } catch (IllegalStateException alreadyEnding) {
                // Then it has run or is about to; there is nothing left for it to do.
            }
            lastWords = null;
        }
    }

    /** A player, or the console, marks this moment. */
    void note(@Nullable ServerPlayer player, String text, MinecraftServer server) {
        Map<String, Object> map = player == null ? new LinkedHashMap<>(Map.of("who", "the server")) : PlayerWatch.place(player);
        map.put("text", text);
        map.put("online", server.getPlayerCount());
        if (player != null) {
            map.put("ping", player.connection.latency());
        }
        long[] times = server.getTickTimesNanos().clone();
        tell("note", true, 0, () -> {
            map.put("tick", TickStats.of(times, times.length, 50).toMap());
            return map;
        });
    }
}
