package framerate;

import com.mojang.blaze3d.platform.Window;
import java.io.IOException;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.commands.CommandSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.lwjgl.glfw.GLFW;

/**
 * Plays {@code framerate.txt} from the game folder and writes one {@code [framerate]} line a scene to the log: how many frames a second
 * on average and over the slowest 1%, the slowest frame, the memory in use, the pauses of the garbage collector and the server's tick.
 * Asleep without that file. Every scene turns the camera once around at an even speed, so the view is the same in every game measured.
 *
 * <p>One command a line, {@code #} starts a comment: {@code window W H}; {@code create SAVE SEED}; {@code open SAVE};
 * {@code place NAME DIMENSION biome|structure ID} (the nearest to 0 0, a structure by its tag; kept in the save, so every game that opens
 * it uses the same spot); {@code cmd TEXT} (full permission, {@code {NAME}} stands for that place as {@code x 0 z}); {@code ask TEXT} (the same,
 * with the command's answer and the player's place in the log); {@code wait TICKS}; {@code settle} (until the land in view has come and is built, 60 seconds at most);
 * {@code scene NAME SECONDS PITCH [every TICKS COMMAND]}; {@code still NAME SECONDS} (camera left alone, for riding or flying);
 * {@code shot NAME}; {@code hide} (no HUD, no hand, for pictures); {@code shown on|off} (the game's own window);
 * {@code vsync on|off}; {@code shaders PACK|off} (a pack in {@code shaderpacks/}); {@code dh on|off} (Distant Horizons' drawing);
 * {@code dhquiet SECONDS} (wait until it has nothing left on its list of land to bring in for ten seconds, or so long at most); {@code render CHUNKS}; {@code quit}.
 */
@Mod("framerate_check")
@EventBusSubscriber(modid = "framerate_check", value = Dist.CLIENT)
public final class FramerateCheck {

    private record Step(boolean anywhere, Runnable action) {
    }

    private static final int MOST_FRAMES = 400_000;
    private static final ArrayDeque<Step> STEPS = new ArrayDeque<>();
    private static final Properties PLACES = new Properties();
    private static final long[] FRAMES = new long[MOST_FRAMES];

    private static Boolean armed;
    private static boolean titleSeen;
    private static int titleTicks;
    private static int wait;
    private static int settling;
    /** Waiting for Distant Horizons: the most seconds, the seconds so far, and how many of them in a row it has been quiet. */
    private static int quietLimit;
    private static int quietSeconds;
    private static int quietSince;
    private static int quietTick;
    private static int stuck;
    private static String lastList = "";
    private static final Map<Long, Long> threadTimes = new HashMap<>();
    private static int quietTicks;
    private static int lastSections;
    private static long planTime;
    private static int sincePoll;

    private static String scene;
    private static int frames;
    private static long lastFrame;
    private static long anyFrame = System.nanoTime();
    private static long sceneStart;
    private static long sceneLength;
    private static float startYaw;
    private static float pitch;
    private static boolean turning;
    private static int every;
    private static String everyCommand;
    private static int sceneTicks;
    private static long tickNanos;
    private static long gcMillis;
    private static long gcRuns;

    private static void log(String message) {
        System.out.println("[framerate] " + message);
    }

    private static Path plan() {
        return FMLPaths.GAMEDIR.get().resolve("framerate.txt");
    }

    // ------------------------------------------------------------------------------------------ the frames

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onFrame(RenderFrameEvent.Pre event) {
        long now = System.nanoTime();
        if (Boolean.TRUE.equals(armed) && Minecraft.getInstance().level != null && now - anyFrame > 2_000_000_000L) {
            log(String.format(Locale.ROOT, "SILENCE of %.1f s, %s", (now - anyFrame) / 1e9, scene == null ? "between scenes" : "in " + scene));
        }
        anyFrame = now;
        if (scene == null) {
            return;
        }
        if (lastFrame != 0 && frames < MOST_FRAMES) {
            FRAMES[frames++] = now - lastFrame;
        }
        lastFrame = now;
        LocalPlayer player = Minecraft.getInstance().player;
        if (turning && player != null) {
            float yaw = startYaw + 360.0F * (now - sceneStart) / sceneLength;
            player.setYRot(yaw);
            player.yRotO = yaw;
            player.setYHeadRot(yaw);
            player.yHeadRotO = yaw;
            player.setXRot(pitch);
            player.xRotO = pitch;
        }
        if (now - sceneStart >= sceneLength) {
            finishScene();
        }
    }

    private static void startScene(String name, double seconds, boolean turn, float lookPitch, int commandEvery, String command) {
        Minecraft mc = Minecraft.getInstance();
        frames = 0;
        lastFrame = 0;
        turning = turn;
        pitch = lookPitch;
        startYaw = mc.player.getYRot();
        every = commandEvery;
        everyCommand = command;
        sceneTicks = 0;
        tickNanos = 0;
        gcMillis = gcMillis();
        gcRuns = gcRuns();
        sceneLength = (long) (seconds * 1e9);
        sceneStart = System.nanoTime();
        scene = name;
        hudCost("start");
    }

    /** What our own HUD took, by the meter it carries: nothing in a game without it. */
    private static String hudCost(String call) {
        try {
            return ", HUD " + Class.forName("com.ascension.hud.client.HudFrameCost").getMethod(call).invoke(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            return "";
        }
    }

    private static void finishScene() {
        Minecraft mc = Minecraft.getInstance();
        String name = scene;
        scene = null;
        long[] sorted = Arrays.copyOf(FRAMES, frames);
        Arrays.sort(sorted);
        long total = Arrays.stream(sorted).sum();
        int slow = Math.max(1, frames / 100);
        long slowTotal = 0;
        for (int i = frames - slow; i < frames; i++) {
            slowTotal += sorted[i];
        }
        Runtime memory = Runtime.getRuntime();
        log(String.format(Locale.ROOT, "SCENE %s: average %.0f fps, slowest 1%% %.0f fps, median %.2f ms, 99th %.2f ms, slowest %.1f ms, %d frames; "
                        + "heap %d MB, %d collector pauses taking %d ms; server tick %.1f ms; %d entities, %d chunks, %s%s, ended %tT",
                name, frames * 1e9 / total, slow * 1e9 / slowTotal, sorted[frames / 2] / 1e6, sorted[(int) (frames * 0.99)] / 1e6, sorted[frames - 1] / 1e6, frames,
                (memory.totalMemory() - memory.freeMemory()) >> 20, gcRuns() - gcRuns, gcMillis() - gcMillis,
                sceneTicks == 0 ? 0 : tickNanos / 1e6 / sceneTicks, mc.level == null ? 0 : mc.level.getEntityCount(),
                mc.level == null ? 0 : mc.level.getChunkSource().getLoadedChunksCount(), land(), hudCost("stop"), System.currentTimeMillis()));
    }

    /** How much of the land the server means this player to see has arrived: a render distance that is only set, not sent, shows here. */
    private static String land() {
        int[] seen = landSeen();
        return seen == null ? "land unknown" : "land " + seen[0] + " of " + seen[1];
    }

    private static int[] landSeen() {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        ServerPlayer player = server == null || mc.player == null ? null : server.getPlayerList().getPlayer(mc.player.getUUID());
        if (player == null || mc.level == null || player.level().dimension() != mc.level.dimension()) {
            return null;
        }
        int[] seen = new int[2];
        player.getChunkTrackingView().forEach(pos -> {
            seen[1]++;
            if (mc.level.getChunkSource().hasChunk(pos.x, pos.z)) {
                seen[0]++;
            }
        });
        return seen;
    }

    private static long gcMillis() {
        return ManagementFactory.getGarbageCollectorMXBeans().stream().filter(FramerateCheck::pauses).mapToLong(GarbageCollectorMXBean::getCollectionTime).sum();
    }

    private static long gcRuns() {
        return ManagementFactory.getGarbageCollectorMXBeans().stream().filter(FramerateCheck::pauses).mapToLong(GarbageCollectorMXBean::getCollectionCount).sum();
    }

    /** ZGC lists whole cycles, which run beside the game, apart from its pauses; G1's concurrent beans are left out the same way. */
    private static boolean pauses(GarbageCollectorMXBean bean) {
        String name = bean.getName();
        return !name.contains("Cycles") && !name.contains("Concurrent");
    }

    // ------------------------------------------------------------------------------------------ the script

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (armed == null) {
            armed = Files.exists(plan());
        }
        if (!armed) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.getOverlay() != null) {
            return;
        }
        if (!titleSeen && mc.screen != null) {
            titleSeen = true;
            log(String.format(Locale.ROOT, "START-UP: %.1f seconds from the start of Java to the title screen, heap %d MB",
                    (System.currentTimeMillis() - ManagementFactory.getRuntimeMXBean().getStartTime()) / 1e3,
                    (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) >> 20));
        }
        if (mc.level == null && ++titleTicks < 60) {
            return;
        }
        if (scene != null) {
            MinecraftServer server = mc.getSingleplayerServer();
            if (server != null) {
                tickNanos += server.getAverageTickTimeNanos();
            }
            if (++sceneTicks % Math.max(1, every) == 0 && everyCommand != null) {
                command(everyCommand);
            }
            return;
        }
        if (wait > 0) {
            wait--;
            return;
        }
        if (quietLimit > 0) {
            if (mc.player != null && ++quietTick % 20 == 0) {
                watchDistantHorizons();
            }
            return;
        }
        if (settling > 0) {
            settling--;
            int sections = mc.levelRenderer.countRenderedSections();
            int[] land = landSeen();
            quietTicks = mc.levelRenderer.hasRenderedAllSections() && (land == null || land[0] == land[1]) && Math.abs(sections - lastSections) < 3 ? quietTicks + 1 : 0;
            lastSections = sections;
            if (quietTicks >= 40 || settling == 0) {
                log("settled with " + sections + " sections in view, " + land() + ", " + (settling == 0 ? "OUT OF TIME" : settling / 20 + " s to spare"));
                settling = 0;
            }
            return;
        }
        boolean playing = mc.level != null && mc.player != null && !(mc.screen instanceof ReceivingLevelScreen);
        if (STEPS.isEmpty()) {
            read();
            return;
        }
        if (!playing && !STEPS.peek().anywhere()) {
            if (mc.level == null && mc.screen instanceof TitleScreen && ++stuck > 600) {
                log("STUCK on the title screen for 30 seconds: the script's next line needs a world, and nothing opens one before it");
                mc.stop();
            }
            skipBackupQuestion(mc);
            return;
        }
        STEPS.poll().action().run();
    }

    private static void read() {
        if (planTime != 0 && ++sincePoll % 10 != 0) {
            return;
        }
        try {
            if (!Files.exists(plan()) || Files.getLastModifiedTime(plan()).toMillis() == planTime) {
                return;
            }
            planTime = Files.getLastModifiedTime(plan()).toMillis();
            Minecraft mc = Minecraft.getInstance();
            Options options = mc.options;
            options.pauseOnLostFocus = false;
            options.framerateLimit().set(260);     // 260 is "Unlimited"
            options.enableVsync().set(false);
            for (String raw : Files.readAllLines(plan(), StandardCharsets.UTF_8)) {
                String line = (raw.contains("#") ? raw.substring(0, raw.indexOf('#')) : raw).trim();
                if (!line.isEmpty()) {
                    queue(line.split("\\s+"), line);
                }
            }
            STEPS.add(new Step(true, () -> log("PLAN DONE")));
        } catch (IOException | RuntimeException e) {
            log("cannot read the plan: " + e);
        }
    }

    private static void add(Runnable action) {
        STEPS.add(new Step(false, action));
    }

    private static void anywhere(Runnable action) {
        STEPS.add(new Step(true, action));
    }

    private static void queue(String[] t, String line) {
        switch (t[0]) {
            case "window" -> anywhere(() -> {
                Window window = Minecraft.getInstance().getWindow();
                GLFW.glfwSetWindowPos(window.getWindow(), 0, 0);
                GLFW.glfwSetWindowSize(window.getWindow(), Integer.parseInt(t[1]), Integer.parseInt(t[2]));
                wait = 20;
            });
            case "report" -> anywhere(FramerateCheck::report);
            case "create" -> anywhere(() -> create(t[1], Long.parseLong(t[2])));
            case "open" -> anywhere(() -> {
                log("opening " + t[1]);
                Minecraft.getInstance().createWorldOpenFlows().openWorld(t[1], () -> Minecraft.getInstance().setScreen(new TitleScreen()));
                wait = 20;
            });
            case "place" -> add(() -> place(t[1], t[2], t[3], ResourceLocation.parse(t[4])));
            case "cmd" -> add(() -> {
                command(line.substring(4).trim());
                wait = 2;
            });
            case "ask" -> add(() -> {
                ask(line.substring(4).trim());
                wait = 2;
            });
            case "wait" -> anywhere(() -> wait = Integer.parseInt(t[1]));
            case "settle" -> add(() -> {
                settling = 1200;
                quietTicks = 0;
            });
            case "render" -> add(() -> {
                Options o = Minecraft.getInstance().options;
                o.renderDistance().set(Integer.parseInt(t[1]));
                o.broadcastOptions();    // the options screen does this when it closes; without it the server goes on sending the old distance
            });
            case "scene" -> add(() -> startScene(t[1], Double.parseDouble(t[2]), true, Float.parseFloat(t[3]),
                    t.length > 6 ? Integer.parseInt(t[5]) : 0, t.length > 6 ? String.join(" ", List.of(t).subList(6, t.length)) : null));
            case "still" -> add(() -> startScene(t[1], Double.parseDouble(t[2]), false, 0, 0, null));
            case "shot" -> add(() -> Screenshot.grab(FMLPaths.GAMEDIR.get().toFile(), t[1] + ".png",
                    Minecraft.getInstance().getMainRenderTarget(), message -> log("shot " + message.getString())));
            case "shown" -> anywhere(() -> {
                long window = Minecraft.getInstance().getWindow().getWindow();
                if (t[1].equals("on")) {
                    GLFW.glfwShowWindow(window);
                } else {
                    GLFW.glfwHideWindow(window);
                }
            });
            case "shaders" -> add(() -> shaders(t[1]));
            case "dh" -> add(() -> distantHorizons(t[1].equals("on")));
            case "dhquiet" -> add(() -> {
                quietLimit = Integer.parseInt(t[1]);
                quietSince = 0;
                quietSeconds = 0;
                threadTimes.clear();
            });
            case "vsync" -> anywhere(() -> Minecraft.getInstance().options.enableVsync().set(t[1].equals("on")));
            case "hide" -> anywhere(() -> Minecraft.getInstance().options.hideGui = true);
            case "mark" -> anywhere(() -> log("MARK " + line.substring(5)));
            case "quit" -> anywhere(() -> Minecraft.getInstance().stop());
            default -> log("unknown command: " + line);
        }
    }

    // ------------------------------------------------------------------------------------------ other mods, by name

    private static void shaders(String name) {
        try {
            Class<?> iris = Class.forName("net.irisshaders.iris.Iris");
            Object config = iris.getMethod("getIrisConfig").invoke(null);
            config.getClass().getMethod("setShadersEnabled", boolean.class).invoke(config, !name.equals("off"));
            if (!name.equals("off")) {
                config.getClass().getMethod("setShaderPackName", String.class).invoke(config, name);
            }
            config.getClass().getMethod("save").invoke(config);
            iris.getMethod("reload").invoke(null);
            log("shaders " + name + ": now " + iris.getMethod("getCurrentPackName").invoke(null) + ", error " + iris.getMethod("getStoredError").invoke(null));
        } catch (ReflectiveOperationException e) {
            log("SHADERS FAILED: " + (e.getCause() == null ? e : e.getCause()));
        }
    }

    private static void distantHorizons(boolean on) {
        String api = "com.seibel.distanthorizons.api.";
        try {
            Object configs = Class.forName(api + "DhApi$Delayed").getField("configs").get(null);
            Object graphics = Class.forName(api + "interfaces.config.IDhApiConfig").getMethod("graphics").invoke(configs);
            Object drawing = Class.forName(api + "interfaces.config.client.IDhApiGraphicsConfig").getMethod("renderingEnabled").invoke(graphics);
            Class.forName(api + "interfaces.config.IDhApiConfigValue").getMethod("setValue", Object.class).invoke(drawing, on);
            log("Distant Horizons draws: " + on);
        } catch (ReflectiveOperationException e) {
            log("no Distant Horizons: " + e);
        }
    }

    /** Once a second: the processor time its threads took, and every ten seconds what it says of its own queues on the F3 screen. */
    private static void watchDistantHorizons() {
        var threads = ManagementFactory.getThreadMXBean();
        long took = 0;
        int counted = 0;
        for (long id : threads.getAllThreadIds()) {
            var info = threads.getThreadInfo(id);
            if (info == null || !info.getThreadName().startsWith("DH-")) {
                continue;
            }
            long time = threads.getThreadCpuTime(id);
            Long before = threadTimes.put(id, time);
            if (before != null) {
                took += time - before;
            }
            counted++;
        }
        quietSeconds++;
        List<String> lines = new java.util.ArrayList<>();
        try {
            Class.forName("com.seibel.distanthorizons.core.logging.f3.F3Screen").getMethod("addStringToDisplay", List.class).invoke(null, lines);
        } catch (ReflectiveOperationException e) {
            lines.add("no F3 lines: " + e);
        }
        // Its own list, not its threads: they never stop, because every block that changes is a little work (2026-12-24: 10 to 40% of one core for good).
        String list = lines.stream().filter(l -> l.contains("World Gen")).findFirst().orElse("").replaceAll("\u00a7.", "").replaceAll(", Active.*", "");
        quietSince = list.contains("Tasks: 0,") && list.equals(lastList) ? quietSince + 1 : 0;
        lastList = list;
        boolean over = quietSince >= 10 || quietSeconds >= quietLimit;
        if (quietSeconds % 10 == 0 || over) {
            log(String.format(Locale.ROOT, "DH after %d s: %d threads used %.0f%% of one core in the last second; %s", quietSeconds, counted, took / 1e7,
                    String.join(" | ", lines).replaceAll("\u00a7.", "")));
        }
        if (over) {
            log("DH " + (quietSince >= 10 ? "FINISHED, nothing on its list for ten seconds, after " + quietSeconds + " s" : "NOT FINISHED after " + quietSeconds + " s"));
            quietLimit = 0;
        }
    }

    /** What the numbers were taken with, so that two logs can be told to be alike. */
    private static void report() {
        Minecraft mc = Minecraft.getInstance();
        Options o = mc.options;
        log(String.format(Locale.ROOT, "SETTINGS: picture %d x %d, render %d, simulation %d, graphics %s, clouds %s, particles %s, mipmaps %d, cap %d, vsync %s, "
                        + "GUI scale %.0f, %s, Java heap limit %d MB, collectors %s, %d mods",
                mc.getWindow().getWidth(), mc.getWindow().getHeight(), o.renderDistance().get(), o.simulationDistance().get(), o.graphicsMode().get(), o.cloudStatus().get(),
                o.particles().get(), o.mipmapLevels().get(), o.framerateLimit().get(), o.enableVsync().get(), mc.getWindow().getGuiScale(),
                org.lwjgl.opengl.GL11.glGetString(org.lwjgl.opengl.GL11.GL_RENDERER), Runtime.getRuntime().maxMemory() >> 20,
                ManagementFactory.getGarbageCollectorMXBeans().stream().map(GarbageCollectorMXBean::getName).toList(), net.neoforged.fml.ModList.get().size()));
    }

    private static void create(String save, long seed) {
        Minecraft mc = Minecraft.getInstance();
        log("creating " + save);
        LevelSettings settings = new LevelSettings(save, GameType.CREATIVE, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(save, settings, new WorldOptions(seed, true, false),
                registries -> WorldPresets.createNormalWorldDimensions(registries), new TitleScreen());
        wait = 20;
    }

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

    private static void place(String name, String dimension, String kind, ResourceLocation id) {
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        Path file = server.getWorldPath(LevelResource.ROOT).resolve("framerate-places.properties");
        try {
            if (Files.exists(file)) {
                try (var in = Files.newInputStream(file)) {
                    PLACES.load(in);
                }
            }
            if (!PLACES.containsKey(name)) {
                ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(dimension)));
                BlockPos found = server.submit(() -> {
                    if (kind.equals("structure")) {
                        return level.findNearestMapStructure(TagKey.create(Registries.STRUCTURE, id), BlockPos.ZERO, 100, false);
                    }
                    var biome = level.findClosestBiome3d(b -> b.is(ResourceKey.create(Registries.BIOME, id)), BlockPos.ZERO, 6400, 32, 64);
                    return biome == null ? null : biome.getFirst();
                }).join();
                if (found == null) {
                    log("NO " + kind + " " + id + " near 0 0");
                    return;
                }
                PLACES.setProperty(name, found.getX() + " 0 " + found.getZ());
                try (var out = Files.newOutputStream(file)) {
                    PLACES.store(out, "where the frame-rate scenes stand");
                }
            }
            log("place " + name + " is at " + PLACES.getProperty(name));
        } catch (IOException e) {
            log("cannot keep the places: " + e);
        }
    }

    private static void command(String written) {
        run(written, false);
    }

    private static void ask(String written) {
        run(written, true);
    }

    /** The answer goes to the log on the server's thread, so it says what was true when the command ran. */
    private static void run(String written, boolean answer) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null || mc.player == null) {
            return;
        }
        String filled = written;
        for (String name : PLACES.stringPropertyNames()) {
            filled = filled.replace("{" + name + "}", PLACES.getProperty(name));
        }
        String text = filled;
        java.util.UUID id = mc.player.getUUID();
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) {
                var source = player.createCommandSourceStack().withPermission(4);
                server.getCommands().performPrefixedCommand(answer ? source.withSource(new Answers(text, player)) : source.withSuppressedOutput(), text);
            }
        });
    }

    private record Answers(String asked, ServerPlayer player) implements CommandSource {

        @Override
        public void sendSystemMessage(Component message) {
            log(String.format(Locale.ROOT, "ANSWER to %s: %s [player at %.1f %.1f %.1f]", asked, message.getString(), player.getX(), player.getY(), player.getZ()));
        }

        @Override
        public boolean acceptsSuccess() {
            return true;
        }

        @Override
        public boolean acceptsFailure() {
            return true;
        }

        @Override
        public boolean shouldInformAdmins() {
            return false;
        }
    }
}
