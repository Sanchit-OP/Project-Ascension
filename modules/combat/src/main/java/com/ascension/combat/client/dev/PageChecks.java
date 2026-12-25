package com.ascension.combat.client.dev;

import com.ascension.combat.api.rune.RunePath;
import com.ascension.combat.client.CharacterSheetScreen;
import com.ascension.combat.client.GrowthScreen;
import com.ascension.combat.client.RuneScreen;
import com.ascension.combat.client.smooth.SmoothBatch;
import com.ascension.combat.client.smooth.SmoothPages;
import com.ascension.combat.client.smooth.SmoothPages.Page;
import com.ascension.combat.internal.enchanting.library.LibraryMenu;
import com.ascension.combat.internal.CombatAttachments;
import com.ascension.combat.internal.rune.RuneConfig;
import com.ascension.combat.internal.rune.RuneModifiers;
import com.ascension.combat.internal.rune.RunePage;
import com.ascension.combat.internal.rune.Runes;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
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
 * press | point 300 420 | point off    the library's Take; the pointer, in the window's own pixels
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
        gameBus.addListener((RenderFrameEvent.Post event) -> {
            if (meter != null) {
                meter.frames++;
            }
            if (Minecraft.getInstance().screen == null) {
                photograph();
            }
        });
    }

    private static int ticks(String[] words) {
        return switch (words[0]) {
            case "wait" -> Integer.parseInt(words[1]);
            case "time" -> Integer.parseInt(words[2]);
            case "size", "gui" -> 10;
            case "open" -> 14;
            case "runes", "cmd", "ccmd", "library", "pick", "slot", "sort" -> 12;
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
                if (mc.player.containerMenu instanceof LibraryMenu menu) {
                    mc.gameMode.handleInventoryButtonClick(menu.containerId, menu.catalog().size());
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
            case "shot" -> pending = words[1];
            case "time" -> meter = new Meter(words[1]);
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

        private void report() {
            double whole = (System.nanoTime() - from) / 1e6 / Math.max(1, frames);
            SCRIPT.log(String.format(Locale.ROOT, "TIME %s: page on our thread %.3f ms, on the graphics card %.3f ms; whole frame %.3f ms (%.0f a second)",
                    name, thread / 1e6 / Math.max(1, drawn), card / 1e6 / Math.max(1, read), whole, 1000 / whole));
            GL33C.glDeleteQueries(queries);
        }
    }
}
