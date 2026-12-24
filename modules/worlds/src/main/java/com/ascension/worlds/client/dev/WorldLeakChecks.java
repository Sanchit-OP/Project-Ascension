package com.ascension.worlds.client.dev;

import com.ascension.worlds.AscensionWorlds;
import com.sun.management.HotSpotDiagnosticMXBean;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * A development aid, dormant unless a file named {@code world-leak.txt} sits in the game directory: counts how many of the
 * worlds and players the client has left are still in memory (ADR-0007, rule 1). It plays {@code world-leak/plan.txt}, and plays it
 * again whenever that file changes, so one launch answers several questions. Results are lines starting with {@code [world-leak]}
 * in the log.
 *
 * <p>One command a line, {@code #} starts a comment:
 * <ul>
 *   <li>{@code open SAVE}, {@code connect HOST}, {@code leave}: into a save, onto a server, back to the title screen;</li>
 *   <li>{@code stop NAME DIM X Y Z YAW PITCH}: names a place to travel to;</li>
 *   <li>{@code trips N TICKS NAME NAME ...}: N changes of dimension round those places, staying TICKS at each;</li>
 *   <li>{@code count LABEL}: a full collection, then how many client worlds and players are alive ({@code 1} is right,
 *       {@code 0} on the title screen);</li>
 *   <li>{@code dump FILE}: a heap dump of live objects only, into {@code world-leak/};</li>
 *   <li>{@code size CLASS FIELD}, {@code clear CLASS FIELD}: a static map or collection of another mod, by name: how many
 *       entries it holds, or empty it. An experiment, to prove or rule out a holder;</li>
 *   <li>{@code off CLASS}, {@code on CLASS}: a class of event listeners, by name, taken off the game's event bus and put back: the
 *       same launch with and without a fix;</li>
 *   <li>{@code call CLASS METHOD TEXT}: a static method of another module taking a string; {@code shot NAME}: a screenshot;</li>
 *   <li>{@code cmd TEXT}: a server command, with full permission in single-player and as the player on a server (make them an
 *       operator); {@code wait TICKS}; {@code quit}.</li>
 * </ul>
 */
@EventBusSubscriber(modid = AscensionWorlds.MOD_ID, value = Dist.CLIENT)
public final class WorldLeakChecks {

    /** {@code anywhere}: a step that also runs on the title screen; the others wait until the player stands in a world. */
    private record Step(int waitAfter, boolean anywhere, Runnable action) {
    }

    private static final ArrayDeque<Step> STEPS = new ArrayDeque<>();
    private static final Map<String, String> STOPS = new java.util.HashMap<>();
    /** Weak on purpose: the check must not be the thing that keeps a world alive. */
    private static final List<WeakReference<ClientLevel>> LEVELS = new ArrayList<>();
    private static final List<WeakReference<LocalPlayer>> PLAYERS = new ArrayList<>();
    private static boolean checked;
    private static boolean armed;
    private static int titleTicks;
    private static int wait;
    private static int sincePoll;
    private static long planTime;

    private WorldLeakChecks() {
    }

    private static Path folder() {
        return FMLPaths.GAMEDIR.get().resolve("world-leak");
    }

    private static void log(String message) {
        System.out.println("[world-leak] " + message);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (!checked) {
            checked = true;
            try {
                armed = Files.deleteIfExists(FMLPaths.GAMEDIR.get().resolve("world-leak.txt"));
            } catch (IOException e) {
                armed = false;
            }
        }
        if (!armed) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.getOverlay() != null) {
            return;
        }
        boolean playing = mc.level != null && mc.player != null && !(mc.screen instanceof ReceivingLevelScreen);
        if (playing) {
            note(LEVELS, mc.level);
            note(PLAYERS, mc.player);
        } else if (mc.level == null && ++titleTicks < 100) {
            return;
        }
        if (wait > 0) {
            wait--;
            return;
        }
        if (STEPS.isEmpty()) {
            pollPlan();
            return;
        }
        if (!playing && !STEPS.peek().anywhere()) {
            skipBackupQuestion(mc);
            return;
        }
        Step step = STEPS.poll();
        step.action().run();
        wait = step.waitAfter();
    }

    private static <T> void note(List<WeakReference<T>> seen, T now) {
        if (seen.isEmpty() || seen.get(seen.size() - 1).get() != now) {
            seen.add(new WeakReference<>(now));
        }
    }

    private static <T> long alive(List<WeakReference<T>> seen) {
        return seen.stream().filter(ref -> ref.get() != null).count();
    }

    /** An old save opened by a newer pack asks whether to make a backup first. */
    private static void skipBackupQuestion(Minecraft mc) {
        if (mc.screen instanceof BackupConfirmScreen backup) {
            String skip = I18n.get("selectWorld.backupJoinSkipButton");
            for (var child : backup.children()) {
                if (child instanceof Button button && button.getMessage().getString().equals(skip)) {
                    button.onPress();
                    return;
                }
            }
        }
    }

    /** What the pause menu's own button does. */
    private static void leave() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        boolean local = mc.isLocalServer();
        mc.level.disconnect();
        if (local) {
            mc.disconnect(new GenericMessageScreen(Component.translatable("menu.savingLevel")));
        } else {
            mc.disconnect();
        }
        mc.setScreen(new TitleScreen());
        log("left to the title screen");
    }

    private static void connect(String host) {
        ConnectScreen.startConnecting(new TitleScreen(), Minecraft.getInstance(), ServerAddress.parseString(host),
                new ServerData("world-leak", host, ServerData.Type.OTHER), false, null);
        log("connecting to " + host);
    }

    private static void open(String save) {
        Minecraft mc = Minecraft.getInstance();
        log("opening world " + save);
        mc.createWorldOpenFlows().openWorld(save, () -> mc.setScreen(new TitleScreen()));
    }

    /** Twice a second while idle: a plan newer than the last one played is read and queued. */
    private static void pollPlan() {
        if (++sincePoll < 10) {
            return;
        }
        sincePoll = 0;
        Path plan = folder().resolve("plan.txt");
        try {
            if (!Files.exists(plan) || Files.getLastModifiedTime(plan).toMillis() == planTime) {
                return;
            }
            planTime = Files.getLastModifiedTime(plan).toMillis();
            Minecraft.getInstance().options.pauseOnLostFocus = false;
            for (String raw : Files.readAllLines(plan, StandardCharsets.UTF_8)) {
                String line = (raw.contains("#") ? raw.substring(0, raw.indexOf('#')) : raw).trim();
                if (!line.isEmpty()) {
                    try {
                        queue(line.split("\\s+"), line);
                    } catch (RuntimeException e) {
                        log("cannot read the line '" + line + "': " + e);
                    }
                }
            }
            addAnywhere(0, () -> log("PLAN DONE"));
        } catch (IOException e) {
            log("cannot read the plan: " + e);
        }
    }

    private static void add(int waitAfter, Runnable action) {
        STEPS.add(new Step(waitAfter, false, action));
    }

    private static void addAnywhere(int waitAfter, Runnable action) {
        STEPS.add(new Step(waitAfter, true, action));
    }

    private static void queue(String[] t, String line) {
        switch (t[0]) {
            case "stop" -> STOPS.put(t[1], "execute in " + t[2] + " run tp @s " + String.join(" ", List.of(t).subList(3, 8)));
            case "trips" -> {
                for (int i = 0; i < Integer.parseInt(t[1]); i++) {
                    String stop = t[3 + i % (t.length - 3)];
                    add(Integer.parseInt(t[2]), () -> command(STOPS.get(stop)));
                }
            }
            case "count" -> {
                addAnywhere(20, System::gc);
                addAnywhere(1, () -> {
                    System.gc();
                    log("count " + t[1] + ": seen " + LEVELS.size() + " worlds and " + PLAYERS.size() + " players, alive "
                            + alive(LEVELS) + " worlds and " + alive(PLAYERS) + " players, heap "
                            + (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / (1 << 20) + " MB");
                });
            }
            case "open" -> addAnywhere(20, () -> open(t[1]));
            case "connect" -> addAnywhere(20, () -> connect(t[1]));
            case "leave" -> add(40, WorldLeakChecks::leave);
            case "dump" -> addAnywhere(1, () -> dump(t[1]));
            case "size" -> addAnywhere(1, () -> foreign(t[1], t[2], false));
            case "clear" -> addAnywhere(1, () -> foreign(t[1], t[2], true));
            case "off", "on" -> addAnywhere(1, () -> listeners(t[1], t[0].equals("on")));
            case "call" -> addAnywhere(1, () -> call(t[1], t[2], String.join(" ", List.of(t).subList(3, t.length))));
            case "shot" -> add(5, () -> Screenshot.grab(FMLPaths.GAMEDIR.get().toFile(), t[1] + ".png",
                    Minecraft.getInstance().getMainRenderTarget(), message -> log("shot " + message.getString())));
            case "cmd" -> add(4, () -> command(line.substring(3).trim()));
            case "wait" -> addAnywhere(Integer.parseInt(t[1]), () -> { });
            case "quit" -> addAnywhere(1, () -> Minecraft.getInstance().stop());
            default -> log("unknown command: " + line);
        }
    }

    private static void command(String text) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        if (mc.player == null) {
            return;
        }
        if (server == null) {
            mc.player.connection.sendCommand(text);
            return;
        }
        java.util.UUID id = mc.player.getUUID();
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) {
                server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(4), text);
            }
        });
    }

    private static void dump(String name) {
        try {
            Path file = folder().resolve(name);
            Files.deleteIfExists(file);
            ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class).dumpHeap(file.toString(), true);
            log("dumped " + file + ", " + Files.size(file) / (1 << 20) + " MB");
        } catch (IOException e) {
            log("cannot dump: " + e);
        }
    }

    private static void listeners(String type, boolean on) {
        try {
            Class<?> listeners = Class.forName(type);
            if (on) {
                NeoForge.EVENT_BUS.register(listeners);
            } else {
                NeoForge.EVENT_BUS.unregister(listeners);
            }
            log(type + (on ? " listens again" : " does not listen now"));
        } catch (ReflectiveOperationException e) {
            log("no " + type + ": " + e);
        }
    }

    private static void call(String type, String method, String text) {
        try {
            Class.forName(type).getMethod(method, String.class).invoke(null, text);
        } catch (ReflectiveOperationException e) {
            log("cannot call " + type + "." + method + ": " + e);
        }
    }

    private static void foreign(String type, String field, boolean clear) {
        try {
            var f = Class.forName(type).getDeclaredField(field);
            f.setAccessible(true);
            Object held = f.get(null);
            int size = held instanceof Map<?, ?> map ? map.size() : ((java.util.Collection<?>) held).size();
            log(type + "." + field + " holds " + size);
            if (clear) {
                if (held instanceof Map<?, ?> map) {
                    map.clear();
                } else {
                    ((java.util.Collection<?>) held).clear();
                }
                log("emptied it");
            }
        } catch (ReflectiveOperationException e) {
            log("no " + type + "." + field + ": " + e);
        }
    }
}
