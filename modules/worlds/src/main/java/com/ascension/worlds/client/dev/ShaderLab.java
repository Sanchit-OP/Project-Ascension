package com.ascension.worlds.client.dev;

import com.ascension.worlds.AscensionWorlds;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Map;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.stream.StreamSupport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import org.lwjgl.glfw.GLFW;

/**
 * A development aid, dormant unless a file named {@code shader-lab.txt} sits in the game directory: the bench our shader
 * pack is judged on (docs/technical/shaders.md). It opens the save {@code shader-world} and plays
 * {@code shader-lab/plan.txt}; <strong>whenever that file changes it is played again</strong>, so one launch serves any
 * number of tries. Pictures go to {@code screenshots/lab-<name>.png}, frame times to {@code shader-lab/frames.tsv}.
 * {@code menu 600} in the first file leaves the title screen up for so many ticks before the save is opened.
 *
 * <p>One command a line, {@code #} starts a comment:
 * <ul>
 *   <li>{@code size W H}, {@code fov N}, {@code dist CHUNKS}, {@code hide}, {@code show}, {@code hand on|off} (the hand with nothing
 *       of the HUD round it: Minecraft hides both together);</li>
 *   <li>{@code pack NAME|off}: switch Iris to a pack in {@code shaderpacks/}, or shaders off; {@code reload} rebuilds it;</li>
 *   <li>{@code options PACK KEY=VALUE ...}: the pack's own settings, as its menu would store them; the next {@code pack}
 *       reads them;</li>
 *   <li>{@code looks [FOLDER ...]}: these resource packs from {@code resourcepacks/} on top of the usual ones, or none;</li>
 *   <li>{@code inventory}, {@code close}: the player's inventory (survival mode), as a picture's subject;</li>
 *   <li>{@code cmd TEXT}: a server command as the player with full permission; {@code ccmd TEXT}: the same typed by the
 *       player, which also reaches client commands ({@code ccmd flywheel backend});</li>
 *   <li>{@code include FILE DIM X Y Z}: every line of a file as a command run at that place;</li>
 *   <li>{@code tp DIM X Y Z YAW PITCH} (the camera is then held there, whatever the mouse does), {@code wait TICKS},
 *       {@code shot NAME};</li>
 *   <li>{@code window hide|show}: the game draws just the same with its window hidden, which is how it starts, so that it
 *       is in nobody's way;</li>
 *   <li>{@code film NAME TICKS X Y Z YAW PITCH}: move the camera there in so many ticks, a picture each tick, for a clip;</li>
 *   <li>{@code chase NAME TICKS WHO DX DY DZ [PER_TICK]}: beside something on the move and looking at it, for so many ticks, with so
 *       many pictures in each (3 make a clip of 60 a second, 0 only rides along). {@code WHO} is a player's or a mob's name, or {@code ship}, the lab
 *       ship. The camera goes along in every frame, not in every tick. The game cannot store 60 pictures a second in real time:
 *       slow it down first ({@code cmd tick rate 5}). {@code WHO} may be {@code -}: the camera is left to the player, who sits in a seat;</li>
 *   <li>{@code look YAW PITCH}: let go of the camera and turn the player's head;</li>
 *   <li>{@code await WHO TICKS}: until the subject {@code WHO} is there, and so many ticks more;</li>
 *   <li>{@code probe NAME}: log what the graphics card is set to as space is drawn, and how many pixels that lit;</li>
 *   <li>{@code cost NAME}: over 400 frames, what drawing them costs by itself, on the processor and on the graphics card;</li>
 *   <li>{@code fps NAME SECONDS}: frame times with nothing else going on; {@code dh on|off}: Distant Horizons;</li>
 *   <li>{@code copy FILE TO}: a file of the lab's folder over one of the game's, for a setting that is read again as it changes;</li>
 *   <li>{@code flywheel}: log which backend Create's renderer is using; {@code quit}.</li>
 * </ul>
 *
 * <p>Iris, Distant Horizons and Flywheel are reached by name only: this module depends on none of them (ADR-0003), and
 * without them those commands say so and do nothing.
 */
@EventBusSubscriber(modid = AscensionWorlds.MOD_ID, value = Dist.CLIENT)
public final class ShaderLab {

    private static final String WORLD = "shader-world";

    private record Step(int waitAfter, Runnable action) {
    }

    private static final ArrayDeque<Step> STEPS = new ArrayDeque<>();
    private static boolean checked;
    private static boolean armed;
    private static boolean opening;
    private static boolean handOnly;
    private static int menuTicks;
    private static int menuStay = 100;
    private static int wait;
    private static int sincePoll;
    private static long planTime;

    /** Where the plan put the camera. */
    private record Stand(String dimension, double x, double y, double z, float yaw, float pitch) {
    }

    private static Stand stand;

    private static String sampling;
    private static long sampleEnd;
    private static long lastFrame;
    private static long[] samples = new long[1 << 16];
    private static int sampleCount;

    private ShaderLab() {
    }

    private static Path folder() {
        return FMLPaths.GAMEDIR.get().resolve("shader-lab");
    }

    private static void log(String message) {
        System.out.println("[shader-lab] " + message);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (!checked) {
            checked = true;
            try {
                Path trigger = FMLPaths.GAMEDIR.get().resolve("shader-lab.txt");
                String said = Files.exists(trigger) ? Files.readString(trigger).strip() : "";
                menuStay = said.matches("menu \\d+") ? Integer.parseInt(said.substring(5)) : 100;
                armed = Files.deleteIfExists(trigger);
            } catch (IOException e) {
                armed = false;
            }
        }
        if (!armed) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            openWorld(mc);
            return;
        }
        if (mc.player == null || mc.getOverlay() != null) {
            return;
        }
        clientTicks++;
        if (clientTicks % 20 == 0 && deleted("stop")) {
            log("told to stop");
            mc.stop();
            return;
        }
        hold(mc);
        if (sampling != null || chase != null || DrawProbe.busy()) {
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
        Step step = STEPS.poll();
        step.action().run();
        wait = step.waitAfter();
    }

    /** A file named {@code stop} in the lab's folder ends the game from outside, for whoever watches the machine's memory. */
    private static boolean deleted(String name) {
        try {
            return Files.deleteIfExists(folder().resolve(name));
        } catch (IOException e) {
            return false;
        }
    }

    /** A hand on the mouse or the keyboard must not move the picture. */
    private static void hold(Minecraft mc) {
        if (mc.mouseHandler.isMouseGrabbed()) {
            mc.mouseHandler.releaseMouse();
        }
        if (stand != null && mc.player.isSpectator() && mc.level.dimension().location().toString().equals(stand.dimension())) {
            mc.player.setDeltaMovement(0.0, 0.0, 0.0);
            mc.player.absMoveTo(stand.x(), stand.y(), stand.z(), stand.yaw(), stand.pitch());
        }
    }

    @SubscribeEvent
    public static void onGui(RenderGuiEvent.Pre event) {
        if (handOnly) {
            event.setCanceled(true);
        }
    }

    private static void window(boolean show) {
        long window = Minecraft.getInstance().getWindow().getWindow();
        if (show) {
            GLFW.glfwShowWindow(window);
        } else {
            GLFW.glfwHideWindow(window);
        }
    }

    private static void openWorld(Minecraft mc) {
        if (menuTicks == 0) {
            window(false);
        }
        menuTicks++;
        if (opening && mc.screen instanceof BackupConfirmScreen backup) {
            String skip = I18n.get("selectWorld.backupJoinSkipButton");
            for (var child : backup.children()) {
                if (child instanceof Button button && button.getMessage().getString().equals(skip)) {
                    button.onPress();
                }
            }
        }
        if (!opening && mc.getOverlay() == null && mc.screen != null && menuTicks > menuStay) {
            opening = true;
            log("opening world " + WORLD);
            mc.createWorldOpenFlows().openWorld(WORLD, () -> mc.setScreen(new TitleScreen()));
        }
    }

    /** Twice a second while idle: a plan newer than the last one played is read and queued. */
    private static void pollPlan() {
        if (++sincePoll < 10) {
            return;
        }
        sincePoll = 0;
        Path plan = folder().resolve("plan.txt");
        try {
            if (!Files.exists(plan)) {
                return;
            }
            long time = Files.getLastModifiedTime(plan).toMillis();
            if (time == planTime) {
                return;
            }
            planTime = time;
            Minecraft mc = Minecraft.getInstance();
            mc.options.pauseOnLostFocus = false;
            mc.options.hideGui = true;
            mc.options.bobView().set(false);
            mc.options.enableVsync().set(false);
            mc.options.framerateLimit().set(260);
            for (String raw : Files.readAllLines(plan, StandardCharsets.UTF_8)) {
                String line = (raw.contains("#") ? raw.substring(0, raw.indexOf('#')) : raw).trim();
                if (line.isEmpty()) {
                    continue;
                }
                try {
                    if (!queue(line.split("\\s+"), line)) {
                        log("unknown command: " + line);
                    }
                } catch (RuntimeException e) {
                    log("cannot read the line '" + line + "': " + e);
                }
            }
            STEPS.add(new Step(0, () -> log("PLAN DONE")));
            log("plan read, " + STEPS.size() + " steps");
        } catch (IOException e) {
            log("cannot read the plan: " + e);
        }
    }

    private static void add(int waitAfter, Runnable action) {
        STEPS.add(new Step(waitAfter, action));
    }

    private static boolean queue(String[] t, String line) {
        Minecraft mc = Minecraft.getInstance();
        switch (t[0]) {
            case "size" -> add(20, () -> GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), Integer.parseInt(t[1]), Integer.parseInt(t[2])));
            case "fov" -> add(2, () -> mc.options.fov().set(Integer.parseInt(t[1])));
            case "dist" -> add(2, () -> mc.options.renderDistance().set(Integer.parseInt(t[1])));
            case "hide" -> add(1, () -> mc.options.hideGui = true);
            case "show" -> add(1, () -> mc.options.hideGui = false);
            case "hand" -> add(1, () -> {
                handOnly = t[1].equals("on");
                mc.options.hideGui = !handOnly;
            });
            case "pack" -> add(30, () -> pack(line.substring(4).trim()));
            case "options" -> add(1, () -> options(t));
            case "reload" -> add(30, ShaderLab::reload);
            case "looks" -> add(40, () -> looks(t));
            case "inventory" -> add(10, () -> mc.setScreen(new InventoryScreen(mc.player)));
            case "close" -> add(5, () -> mc.setScreen(null));
            case "cmd" -> add(4, () -> command(line.substring(3).trim()));
            case "ccmd" -> add(4, () -> mc.player.connection.sendCommand(line.substring(4).trim()));
            case "include" -> include(t);
            case "tp" -> add(8, () -> {
                stand = new Stand(t[1], Double.parseDouble(t[2]), Double.parseDouble(t[3]), Double.parseDouble(t[4]),
                        Float.parseFloat(t[5]), Float.parseFloat(t[6]));
                command("execute in " + t[1] + " run tp @s " + t[2] + " " + t[3] + " " + t[4] + " " + t[5] + " " + t[6]);
            });
            case "window" -> add(10, () -> window(t[1].equals("show")));
            case "wait" -> add(Integer.parseInt(t[1]), () -> { });
            case "shot" -> add(4, () -> shoot(t[1]));
            case "film" -> film(t);
            case "chase" -> chase(t);
            case "look" -> add(4, () -> {
                stand = null;
                mc.player.setYRot(Float.parseFloat(t[1]));
                mc.player.setXRot(Float.parseFloat(t[2]));
            });
            case "await" -> add(0, () -> await(t[1], Integer.parseInt(t[2]), 0));
            case "probe" -> add(4, () -> DrawProbe.next(t[1]));
            case "cost" -> add(1, () -> DrawProbe.time(t[1]));
            case "fps" -> add(1, () -> sample(t[1], Double.parseDouble(t[2])));
            case "dh" -> add(20, () -> distantHorizons(t[1].equals("on")));
            case "flywheel" -> add(1, ShaderLab::flywheel);
            case "copy" -> add(60, () -> copy(t[1], t[2]));
            case "quit" -> add(1, mc::stop);
            default -> {
                return false;
            }
        }
        return true;
    }

    private static void include(String[] t) {
        try {
            for (String raw : Files.readAllLines(Path.of(t[1]), StandardCharsets.UTF_8)) {
                String line = raw.trim();
                if (!line.isEmpty() && !line.startsWith("#")) {
                    add(0, () -> command("execute in " + t[2] + " positioned " + t[3] + " " + t[4] + " " + t[5] + " run " + line));
                }
            }
        } catch (IOException e) {
            log("cannot include " + t[1] + ": " + e);
        }
    }

    private static void command(String text) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null || mc.player == null) {
            return;
        }
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(mc.player.getUUID());
            if (player != null) {
                server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(4), text);
            }
        });
    }

    private static void looks(String[] t) {
        Minecraft mc = Minecraft.getInstance();
        PackRepository packs = mc.getResourcePackRepository();
        packs.reload();
        List<String> ids = new ArrayList<>(packs.getSelectedIds());
        ids.removeIf(id -> id.startsWith("file/"));
        for (int i = 1; i < t.length; i++) {
            ids.add("file/" + t[i]);
        }
        packs.setSelected(ids);
        log("looks " + packs.getSelectedIds());
        mc.reloadResourcePacks();
    }

    private static void copy(String from, String to) {
        try {
            Files.copy(folder().resolve(from), FMLPaths.GAMEDIR.get().resolve(to), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            log("cannot copy " + from + ": " + e);
        }
    }

    private static void shoot(String name) {
        Minecraft mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, "lab-" + name + ".png", mc.getMainRenderTarget(),
                message -> log("shot " + name));
    }

    /** film NAME TICKS X Y Z YAW PITCH: from where the camera stands to there, one picture a tick, to be made into a clip of 20 a second. */
    private static void film(String[] t) {
        int ticks = Integer.parseInt(t[2]);
        double[] to = new double[5];
        for (int i = 0; i < to.length; i++) {
            to[i] = Double.parseDouble(t[3 + i]);
        }
        Stand[] from = new Stand[1];
        for (int i = 0; i <= ticks; i++) {
            double along = (double) i / ticks;
            String name = String.format(Locale.ROOT, "film-%s-%03d", t[1], i);
            add(0, () -> {
                if (from[0] == null) {
                    from[0] = stand;
                }
                Stand a = from[0];
                stand = new Stand(a.dimension(), Mth.lerp(along, a.x(), to[0]), Mth.lerp(along, a.y(), to[1]), Mth.lerp(along, a.z(), to[2]),
                        (float) Mth.lerp(along, a.yaw(), to[3]), (float) Mth.lerp(along, a.pitch(), to[4]));
                shoot(name);
            });
        }
    }

    /** Something the lab's camera can go beside: where it is drawn in this very frame, or null while it is nowhere. */
    public interface Subject {
        Vec3 drawnAt(float partialTick);
    }

    /** Looks for the subject twice a second, for a minute at most, and goes on {@code after} ticks later. */
    private static void await(String who, int after, int looks) {
        if (looks < 120 && (!SUBJECTS.containsKey(who) || SUBJECTS.get(who).drawnAt(0.0F) == null)) {
            STEPS.addFirst(new Step(0, () -> await(who, after, looks + 1)));
            STEPS.addFirst(new Step(10, () -> { }));
        } else {
            STEPS.addFirst(new Step(after, () -> { }));
            log(who + (looks < 120 ? " is there" : " never came"));
        }
    }

    private record Chase(String name, int pictures, int perTick, Subject subject, Vec3 offset, float yaw, float pitch) {
    }

    private static final Map<String, Subject> SUBJECTS = new HashMap<>();
    private static Chase chase;
    private static int chaseShot;
    private static double chaseNext;
    private static long clientTicks;

    /** For another module's own test aids, which know where their things are drawn (the ship lab: {@code ship}). */
    public static void subject(String name, Subject subject) {
        SUBJECTS.put(name, subject);
    }

    private static void chase(String[] t) {
        double dx = Double.parseDouble(t[4]);
        double dy = Double.parseDouble(t[5]);
        double dz = Double.parseDouble(t[6]);
        int perTick = t.length > 7 ? Integer.parseInt(t[7]) : 1;
        float yaw = (float) (Mth.atan2(dx, -dz) * Mth.RAD_TO_DEG);
        float pitch = (float) (Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * Mth.RAD_TO_DEG);
        Subject who = t[3].equals("-") ? null : SUBJECTS.getOrDefault(t[3], partial -> StreamSupport.stream(Minecraft.getInstance().level.entitiesForRendering().spliterator(), false)
                .filter(e -> e.getName().getString().equals(t[3])).findFirst().map(e -> e.getPosition(partial)).orElse(null));
        add(0, () -> {
            chaseShot = 0;
            chaseNext = clientTicks + (perTick == 0 ? Integer.parseInt(t[2]) : 2.0);
            chase = new Chase(t[1], Integer.parseInt(t[2]) * perTick, perTick, who, new Vec3(dx, dy, dz), yaw, pitch);
        });
    }

    /** The camera goes to its place beside the subject before the frame is drawn, with nothing left to smooth between two ticks. */
    @SubscribeEvent
    public static void onFrameStart(RenderFrameEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (chase == null || chase.subject() == null || mc.level == null || mc.player == null) {
            return;
        }
        Vec3 at = chase.subject().drawnAt(event.getPartialTick().getGameTimeDeltaPartialTick(true));
        if (at == null) {
            log("chase: " + chase.name() + " has nobody to follow");
            chase = null;
            return;
        }
        Vec3 eye = at.add(chase.offset()).subtract(0.0, mc.player.getEyeHeight(), 0.0);
        stand = new Stand(mc.level.dimension().location().toString(), eye.x, eye.y, eye.z, chase.yaw(), chase.pitch());
        hold(mc);
    }

    /** A picture whenever the game's clock has moved on by its share of a tick. */
    private static void filmChase(RenderFrameEvent.Post event) {
        double now = clientTicks + event.getPartialTick().getGameTimeDeltaPartialTick(true);
        if (chase == null || now < chaseNext) {
            return;
        }
        if (chase.perTick() == 0) {
            chase = null;
            return;
        }
        shoot(String.format(Locale.ROOT, "film-%s-%04d", chase.name(), chaseShot++));
        chaseNext = Math.max(chaseNext + 1.0 / chase.perTick(), now - 1.0);
        if (chaseShot > chase.pictures()) {
            chase = null;
        }
    }

    // --- Other mods, by name ------------------------------------------------------------------------------------------

    private static void pack(String name) {
        try {
            Object config = call(Class.forName("net.irisshaders.iris.Iris"), null, "getIrisConfig");
            boolean on = !name.equals("off");
            config.getClass().getMethod("setShadersEnabled", boolean.class).invoke(config, on);
            if (on) {
                config.getClass().getMethod("setShaderPackName", String.class).invoke(config, name);
            }
            // A reload reads the settings back from the file, so an unsaved change would be lost.
            config.getClass().getMethod("save").invoke(config);
            reload();
            log("pack " + name);
        } catch (ReflectiveOperationException e) {
            log("no Iris to switch: " + e);
        }
    }

    private static void options(String[] t) {
        try {
            Files.write(FMLPaths.GAMEDIR.get().resolve("shaderpacks").resolve(t[1] + ".txt"),
                    Arrays.asList(t).subList(2, t.length), StandardCharsets.UTF_8);
        } catch (IOException e) {
            log("cannot write the pack's settings: " + e);
        }
    }

    private static void reload() {
        long start = System.nanoTime();
        try {
            Class<?> iris = Class.forName("net.irisshaders.iris.Iris");
            call(iris, null, "reload");
            Object error = call(iris, null, "getStoredError");
            log("reloaded in " + (System.nanoTime() - start) / 1_000_000 + " ms, now "
                    + call(iris, null, "getCurrentPackName") + ", error: " + error);
        } catch (ReflectiveOperationException e) {
            log("RELOAD FAILED: " + (e.getCause() == null ? e : e.getCause()));
        }
    }

    private static void distantHorizons(boolean on) {
        try {
            Object configs = Class.forName("com.seibel.distanthorizons.api.DhApi$Delayed").getField("configs").get(null);
            Object graphics = callPublic(configs, "com.seibel.distanthorizons.api.interfaces.config.IDhApiConfig", "graphics");
            Object enabled = callPublic(graphics,
                    "com.seibel.distanthorizons.api.interfaces.config.client.IDhApiGraphicsConfig", "renderingEnabled");
            Class.forName("com.seibel.distanthorizons.api.interfaces.config.IDhApiConfigValue")
                    .getMethod("setValue", Object.class).invoke(enabled, on);
            log("distant horizons " + (on ? "on" : "off"));
        } catch (ReflectiveOperationException e) {
            log("no Distant Horizons to switch: " + e);
        }
    }

    private static void flywheel() {
        try {
            Class<?> manager = Class.forName("dev.engine_room.flywheel.api.backend.BackendManager");
            log("flywheel backend on: " + manager.getMethod("isBackendOn").invoke(null)
                    + ", backend: " + manager.getMethod("currentBackend").invoke(null));
        } catch (ReflectiveOperationException e) {
            log("no Flywheel: " + e);
        }
    }

    private static Object call(Class<?> type, Object target, String method) throws ReflectiveOperationException {
        Method m = type.getMethod(method);
        return m.invoke(target);
    }

    private static Object callPublic(Object target, String type, String method) throws ReflectiveOperationException {
        return Class.forName(type).getMethod(method).invoke(target);
    }

    // --- Frame times --------------------------------------------------------------------------------------------------

    private static void sample(String name, double seconds) {
        sampling = name;
        sampleCount = 0;
        lastFrame = 0;
        sampleEnd = System.nanoTime() + (long) (seconds * 1.0e9);
    }

    @SubscribeEvent
    public static void onFrame(RenderFrameEvent.Post event) {
        filmChase(event);
        if (sampling == null) {
            return;
        }
        long now = System.nanoTime();
        if (lastFrame != 0 && sampleCount < samples.length) {
            samples[sampleCount++] = now - lastFrame;
        }
        lastFrame = now;
        if (now >= sampleEnd && sampleCount > 0) {
            report();
            sampling = null;
        }
    }

    /** Average rate, the median frame, and the slowest hundredth, which is what a stutter is. */
    private static void report() {
        long[] sorted = Arrays.copyOf(samples, sampleCount);
        Arrays.sort(sorted);
        double total = 0;
        for (long s : sorted) {
            total += s;
        }
        String line = String.format(Locale.ROOT, "%s\t%d\t%.1f\t%.2f\t%.2f", sampling, sampleCount,
                sampleCount / (total / 1.0e9), sorted[sampleCount / 2] / 1.0e6, sorted[(int) (sampleCount * 0.99)] / 1.0e6);
        log("fps\t" + line);
        try {
            Path file = folder().resolve("frames.tsv");
            if (!Files.exists(file)) {
                Files.write(file, List.of("name\tframes\tfps\tmedian_ms\tp99_ms"));
            }
            Files.write(file, List.of(line), StandardOpenOption.APPEND);
        } catch (IOException e) {
            log("cannot write the frame times: " + e);
        }
    }
}
