package com.ascension.combat.client.dev;

import com.ascension.combat.api.rune.RunePath;
import com.ascension.combat.client.CharacterSheetScreen;
import com.ascension.combat.client.GrowthScreen;
import com.ascension.combat.client.RuneScreen;
import com.ascension.combat.client.smooth.SmoothBatch;
import com.ascension.combat.client.smooth.SmoothPages.Page;
import com.ascension.combat.client.smooth.SmoothPages;
import com.ascension.combat.internal.CombatAttachments;
import com.ascension.combat.internal.enchanting.library.LibraryMenu;
import com.ascension.combat.internal.rune.RuneConfig;
import com.ascension.combat.internal.rune.RuneModifiers;
import com.ascension.combat.internal.rune.RunePage;
import com.ascension.combat.internal.rune.Runes;
import com.mojang.blaze3d.platform.InputConstants;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL33C;

/**
 * A development aid, dormant unless a file named {@code page-checks.txt} sits in the game directory (it is deleted, so it
 * arms one run): opens the test world, photographs the rune, skill, library and stat pages in the old and the smooth
 * drawing, and times both. {@code tools/smooth_screens/check.py} writes the file and starts the game; one step a line:
 *
 * <pre>
 * stay | join localhost:25565       the first line: another script opens the world | a dedicated server, where commands need an operator
 * after                             the first line: once the films of worn-shots.txt are taken, in the world they were taken in
 * hidden                            among the lines: the game's window is never shown, and it draws just the same
 * size 1920 1080 | gui 4            the window, the GUI scale
 * old runes | new runes             which drawing a page uses: runes, skills, library, sheet
 * open runes | close                a page
 * runes vanguard cadence blooded,giant_slayer bulwark plating,riposte vein_breaker    save a rune page on the server; the last is the world rune, or none
 * hover 98 122 | click 98 122       the pointer, on the page's own 400 x 224; "hover off"
 * cmd give @s stick                 a server command
 * ccmd hudlab clean                 a command as the player types it, which reaches the client's own too
 * library 0 120 0 | pick minecraft:sharpness | slot 1 minecraft:book    use the block there; choose; fill one of its slots
 * sort minecraft:book               a shift-click on it in the inventory, with one of our menus open
 * turn 60 | turn 0                 the player looks round, so many degrees a second
 * switch some.mod.Settings chests off   another mod's public static setting, and all land built anew
 * sections | redraw                 how much land is drawn; all of it built anew
 * count                            which particles there are
 * press | type 5 | press in | press out         the library's Take; the number of levels; its experience buttons
 * point 300 420 | point off            the pointer, in the window's own pixels
 * key key.keyboard.comma              one press of a key; "bind gui.xaero_toggle_minimap" presses a control that has none
 * dh off | particles MINIMAL | render 12     Distant Horizons' drawing; two of the video settings
 * config ascension_compat_iris-client shadowsPerSecond 0             one line of a mod's config file, which NeoForge reads again by itself
 * pack off | pack Ascension Shaders.zip                               the shader pack
 * break                               the smooth drawing fails for the rest of the run
 * hud off                           everything drawn over the world
 * wait 20 | shot name | time name 100    ticks; a picture; frame times over so many ticks
 * quit
 * </pre>
 */
public final class PageChecks {

    private static final DevScript SCRIPT = new DevScript("page-checks");
    private static final int QUERIES = 8;

    private static String pending;
    private static Meter meter;
    /** Degrees a second the player looks round while frames are timed; 0 stands still. */
    private static float turning;
    private static long turnedAt;
    private static int[] pointer;

    private PageChecks() {
    }

    public static void register(IEventBus gameBus) {
        Path file = FMLPaths.GAMEDIR.get().resolve("page-checks.txt");
        List<String> steps;
        try {
            steps = Files.exists(file) ? Files.readAllLines(file) : List.of();
        } catch (IOException e) {
            return;
        }
        if (!DevScript.armed("page-checks.txt")) {
            return;
        }
        if (!steps.isEmpty() && steps.getFirst().startsWith("join ")) {
            SCRIPT.connectTo(steps.getFirst().substring(5).trim());
        } else if (!steps.isEmpty() && steps.getFirst().equals("stay")) {
            SCRIPT.leaveWorldToOthers();
        } else if (!steps.isEmpty() && steps.getFirst().equals("after")) {
            SCRIPT.leaveWorldToOthers();
            SCRIPT.addUntil(() -> { }, () -> !RadianceShots.busy(), 40);
        }
        SCRIPT.add(120, () -> Minecraft.getInstance().options.pauseOnLostFocus = false);
        for (String step : steps) {
            String[] words = step.trim().split(" ");
            if (!words[0].isEmpty()) {
                SCRIPT.add(ticks(words), () -> run(words));
            }
        }
        if (steps.contains("hidden")) {
            gameBus.addListener((ScreenEvent.Opening event) -> GLFW.glfwHideWindow(Minecraft.getInstance().getWindow().getWindow()));
        }
        gameBus.addListener((ClientTickEvent.Post event) -> SCRIPT.tick(Minecraft.getInstance()));
        gameBus.addListener(PageChecks::beforeScreen);
        gameBus.addListener(PageChecks::afterScreen);
        gameBus.addListener((RenderFrameEvent.Pre event) -> {
            long now = System.nanoTime();
            if (turning != 0 && Minecraft.getInstance().player != null) {
                Minecraft.getInstance().player.turn(turning * Math.min(now - turnedAt, 100_000_000L) / 1.0e9 / 0.15, 0);     // turn() counts in mouse steps of 0.15 degrees
            }
            turnedAt = now;
        });
        gameBus.addListener((RenderFrameEvent.Post event) -> {
            if (meter != null) {
                meter.frame();
            }
            if (Minecraft.getInstance().screen == null) {
                photograph();
            }
        });
    }

    /** Which particles there are, the most first: they are a tenth of a frame at a busy base. */
    private static void countParticles() {
        try {
            var field = net.minecraft.client.particle.ParticleEngine.class.getDeclaredField("particles");
            field.setAccessible(true);
            Map<String, Integer> kinds = new HashMap<>();
            for (Object queue : ((Map<?, ?>) field.get(Minecraft.getInstance().particleEngine)).values()) {
                for (Object particle : (Iterable<?>) queue) {
                    kinds.merge(particle.getClass().getSimpleName(), 1, Integer::sum);
                }
            }
            SCRIPT.log("PARTICLES " + kinds.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(14).toList());
        } catch (ReflectiveOperationException e) {
            SCRIPT.log("FAIL cannot count particles: " + e);
        }
    }

    private static int ticks(String[] words) {
        return switch (words[0]) {
            case "wait" -> Integer.parseInt(words[1]);
            case "time" -> Integer.parseInt(words[2]);
            case "size", "gui" -> 10;
            case "pack" -> 160;
            case "open" -> 14;
            case "runes", "cmd", "ccmd", "library", "pick", "slot", "sort", "key" -> 12;
            default -> 5;
        };
    }

    private static void run(String[] words) {
        Minecraft mc = Minecraft.getInstance();
        if (meter != null) {
            meter.report();
            meter = null;
        }
        switch (words[0]) {
            case "size" -> GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), Integer.parseInt(words[1]), Integer.parseInt(words[2]));
            case "gui" -> {
                mc.options.guiScale().set(Integer.parseInt(words[1]));
                mc.resizeDisplay();
            }
            case "old", "new" -> SmoothPages.choose(Page.valueOf(words[1].toUpperCase(Locale.ROOT)), words[0].equals("new"));
            case "open" -> mc.setScreen(page(words[1]));
            case "close" -> mc.setScreen(null);
            case "sections" -> SCRIPT.log("SECTIONS " + mc.levelRenderer.getSectionStatistics() + " | asked for " + mc.options.getEffectiveRenderDistance()
                    + " | " + mc.level.gatherChunkSourceStats() + " | at " + mc.gameRenderer.getMainCamera().getPosition());
            case "redraw" -> mc.levelRenderer.allChanged();
            case "runes" -> save(words);
            case "hover" -> {
                boolean off = words[1].equals("off");
                double x = off ? -1000 : Double.parseDouble(words[1]);
                double y = off ? -1000 : Double.parseDouble(words[2]);
                if (mc.screen instanceof RuneScreen runes) {
                    runes.devHover(x, y);
                } else if (mc.screen instanceof GrowthScreen skills) {
                    skills.devHover(x, y);
                }
            }
            case "click" -> {
                double x = Double.parseDouble(words[1]);
                double y = Double.parseDouble(words[2]);
                if (mc.screen instanceof RuneScreen runes) {
                    runes.devClick(x, y);
                } else if (mc.screen instanceof GrowthScreen skills) {
                    skills.devClick(x, y);
                }
            }
            case "library" -> use(new BlockPos(Integer.parseInt(words[1]), Integer.parseInt(words[2]), Integer.parseInt(words[3])));
            case "pick" -> {
                if (mc.player.containerMenu instanceof LibraryMenu menu) {
                    for (int i = 0; i < menu.catalog().size(); i++) {
                        if (menu.catalog().get(i).is(ResourceLocation.parse(words[1]))) {
                            mc.gameMode.handleInventoryButtonClick(menu.containerId, i);
                        }
                    }
                }
            }
            case "break" -> SmoothBatch.breakForCheck();  // every smooth page fails from here on: the old ones must take over
            case "press" -> {                            // the library's button, as a click would
                String key = "container.ascension_combat.enchantment_library." + (words.length > 1 ? "xp_" + words[1] : "take");
                for (var child : mc.screen.children()) {
                    if (child instanceof Button button && button.getMessage().getContents() instanceof TranslatableContents says && says.getKey().equals(key)) {
                        button.onPress();
                    }
                }
            }
            case "type" -> {                             // into the first field of the page, key by key: also the ones a hotbar slot listens to
                for (var child : mc.screen.children()) {
                    if (child instanceof EditBox field) {
                        mc.screen.setFocused(field);
                        field.setValue("");
                        for (char c : (words.length > 1 ? words[1] : "").toCharArray()) {
                            mc.screen.keyPressed(c, 0, 0);
                            mc.screen.charTyped(c, 0);
                        }
                    }
                }
            }
            case "point" -> pointer = words[1].equals("off") ? null : new int[] {Integer.parseInt(words[1]), Integer.parseInt(words[2])};
            case "slot" -> onServer(player -> player.containerMenu.getSlot(Integer.parseInt(words[1])).set(
                    new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(words[2])), 3)));
            case "sort" -> {
                var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(words[1]));
                mc.player.containerMenu.slots.stream().filter(slot -> slot.container == mc.player.getInventory() && slot.getItem().is(item)).findFirst()
                        .ifPresent(slot -> mc.gameMode.handleInventoryMouseClick(mc.player.containerMenu.containerId, slot.index, 0,
                                ClickType.QUICK_MOVE, mc.player));
            }
            case "stay", "join", "after", "hidden" -> {
            }
            case "hud" -> mc.options.hideGui = words[1].equals("off");
            case "ccmd" -> mc.player.connection.sendCommand(String.join(" ", Arrays.copyOfRange(words, 1, words.length)));
            case "cmd" -> command(String.join(" ", Arrays.copyOfRange(words, 1, words.length)));
            case "key" -> KeyMapping.click(InputConstants.getKey(words[1]));
            case "bind" -> press(words[1]);
            case "config" -> config(words[1], words[2], words[3]);
            case "dh" -> distantHorizons(words[1].equals("on"));
            case "count" -> countParticles();
            case "particles" -> mc.options.particles().set(ParticleStatus.valueOf(words[1]));
            case "render" -> {
                mc.options.renderDistance().set(Integer.parseInt(words[1]));
                mc.options.broadcastOptions();
            }
            case "shot" -> pending = words[1];
            case "pack" -> RadianceShots.pack(String.join(" ", Arrays.copyOfRange(words, 1, words.length)));
            case "time" -> meter = new Meter(words[1]);
            case "switch" -> {
                try {
                    Class.forName(words[1]).getField(words[2]).setBoolean(null, words[3].equals("on"));
                    mc.levelRenderer.allChanged();
                } catch (ReflectiveOperationException e) {
                    SCRIPT.log("FAIL no switch " + words[1] + " " + words[2] + ": " + e);
                }
            }
            case "turn" -> turning = Float.parseFloat(words[1]);
            case "wait" -> {
            }
            case "quit" -> mc.stop();
            default -> SCRIPT.log("FAIL unknown step " + words[0]);
        }
    }

    private static Screen page(String name) {
        return switch (name) {
            case "runes" -> new RuneScreen();
            case "skills" -> new GrowthScreen();
            case "sheet" -> new CharacterSheetScreen();
            default -> throw new IllegalArgumentException(name);
        };
    }

    private static void onServer(java.util.function.Consumer<ServerPlayer> action) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        if (server != null && mc.player != null) {
            var id = mc.player.getUUID();
            server.execute(() -> action.accept(server.getPlayerList().getPlayer(id)));
        }
    }

    private static void command(String command) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSingleplayerServer() == null) {
            mc.player.connection.sendCommand(command);
            return;
        }
        onServer(player -> player.getServer().getCommands().performPrefixedCommand(
                player.createCommandSourceStack().withPermission(4).withSuppressedOutput(), command));
    }

    private static void use(BlockPos pos) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSingleplayerServer() == null) {        // as a player does it: a right click, sent to the server
            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false));
            return;
        }
        onServer(player -> player.serverLevel().getBlockState(pos).useWithoutItem(player.serverLevel(), player,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
    }

    /** Presses a control by its name, whether a key is set for it or not. */
    private static void press(String name) {
        for (KeyMapping mapping : Minecraft.getInstance().options.keyMappings) {
            if (mapping.getName().equals(name)) {
                try {
                    Field clicks = KeyMapping.class.getDeclaredField("clickCount");
                    clicks.setAccessible(true);
                    clicks.setInt(mapping, clicks.getInt(mapping) + 1);
                } catch (ReflectiveOperationException e) {
                    SCRIPT.log("cannot press " + name + ": " + e);
                }
                return;
            }
        }
        SCRIPT.log("no control is called " + name);
    }

    private static void config(String file, String key, String value) {
        Path path = FMLPaths.CONFIGDIR.get().resolve(file + ".toml");
        try {
            Files.writeString(path, Files.readString(path).replaceAll("(?m)^(\\s*" + key + "\\s*=\\s*).*$", "$1" + value));
        } catch (IOException e) {
            SCRIPT.log("FAIL no config " + path);
        }
    }

    private static void distantHorizons(boolean on) {
        String api = "com.seibel.distanthorizons.api.";
        try {
            Object configs = Class.forName(api + "DhApi$Delayed").getField("configs").get(null);
            Object graphics = Class.forName(api + "interfaces.config.IDhApiConfig").getMethod("graphics").invoke(configs);
            Object drawing = Class.forName(api + "interfaces.config.client.IDhApiGraphicsConfig").getMethod("renderingEnabled").invoke(graphics);
            Class.forName(api + "interfaces.config.IDhApiConfigValue").getMethod("setValue", Object.class).invoke(drawing, on);
        } catch (ReflectiveOperationException e) {
            SCRIPT.log("no Distant Horizons: " + e);
        }
    }

    private static void save(String[] words) {
        List<ResourceLocation> minors = Arrays.stream(words[3].split(",")).map(Runes::id).toList();
        List<ResourceLocation> others = words.length < 6 ? List.of() : Arrays.stream(words[5].split(",")).map(Runes::id).toList();
        onServer(player -> {                             // put there, not saved: a save could be refused, or cost chalk and levels
            RuneConfig.INSTANCE.unlocks.set(RuneConfig.Unlocks.ALL);
            player.getData(CombatAttachments.RUNE_PAGE).set(new RunePage(Optional.of(path(words[1])), Optional.of(Runes.id(words[2])), minors,
                    words.length < 6 ? Optional.empty() : Optional.of(path(words[4])), others,
                    List.of(Runes.id("shard_offence_attack_speed"), Runes.id("shard_flex_armor"), Runes.id("shard_defence_health")),
                    words.length < 7 ? Optional.empty() : Optional.of(Runes.id(words[6]))));
            RuneModifiers.refresh(player);
            Runes.sync(player);
        });
    }

    private static RunePath path(String name) {
        return RunePath.valueOf(name.toUpperCase(Locale.ROOT));
    }

    // ------------------------------------------------------------------------------------- frame times

    private static void beforeScreen(ScreenEvent.Render.Pre event) {
        if (meter != null) {
            meter.begin();
        }
        if (pointer != null) {                           // the screen draws as if the pointer were there; the real one is left alone
            double scale = Minecraft.getInstance().getWindow().getGuiScale();
            event.setCanceled(true);
            event.getScreen().renderWithTooltip(event.getGuiGraphics(), (int) (pointer[0] / scale), (int) (pointer[1] / scale), event.getPartialTick());
        }
    }

    private static void afterScreen(ScreenEvent.Render.Post event) {
        if (meter != null) {
            meter.end();
        }
        event.getGuiGraphics().flush();                  // the words of a tooltip are still waiting to be drawn
        photograph();
    }

    private static void photograph() {
        if (pending != null) {
            String name = pending;
            pending = null;
            Minecraft mc = Minecraft.getInstance();
            Screenshot.grab(mc.gameDirectory, "page-" + name + ".png", mc.getMainRenderTarget(), message -> SCRIPT.log("shot " + name));
        }
    }

    /** What a page costs: our thread between the start and the end of its drawing, the graphics card's own time, and whole frames. */
    private static final class Meter {
        private final String name;
        private final long from = System.nanoTime();
        private final int[] queries = new int[QUERIES];
        private int frames;
        private long last;
        private final LongArrayList each = new LongArrayList();
        private int drawn;
        private long thread;
        private long card;
        private int read;
        private long began;

        private Meter(String name) {
            this.name = name;
            Minecraft mc = Minecraft.getInstance();
            mc.options.enableVsync().set(false);
            mc.options.framerateLimit().set(260);
            GL33C.glGenQueries(queries);
        }

        private void frame() {
            long now = System.nanoTime();
            if (last != 0) {
                each.add(now - last);
            }
            last = now;
            frames++;
        }

        private void begin() {
            if (drawn >= QUERIES) {
                card += GL33C.glGetQueryObjecti64(queries[drawn % QUERIES], GL33C.GL_QUERY_RESULT);
                read++;
            }
            GL33C.glBeginQuery(GL33C.GL_TIME_ELAPSED, queries[drawn % QUERIES]);
            began = System.nanoTime();
        }

        private void end() {
            thread += System.nanoTime() - began;
            GL33C.glEndQuery(GL33C.GL_TIME_ELAPSED);
            drawn++;
        }

        /** What the slowest hundredth of the frames start at, in milliseconds: what a player feels as a stutter. */
        private double slowOnes() {
            if (each.isEmpty()) {
                return 0;
            }
            each.sort(null);
            return each.getLong(each.size() * 99 / 100) / 1e6;
        }

        private void report() {
            double whole = (System.nanoTime() - from) / 1e6 / Math.max(1, frames);
            SCRIPT.log(String.format(Locale.ROOT, "TIME %s: page on our thread %.3f ms, on the graphics card %.3f ms; whole frame %.3f ms (%.0f a second), one in a hundred takes %.3f ms",
                    name, thread / 1e6 / Math.max(1, drawn), card / 1e6 / Math.max(1, read), whole, 1000 / whole, slowOnes()));
            GL33C.glDeleteQueries(queries);
        }
    }
}
