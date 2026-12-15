package com.ascension.worlds.client.dev;

import com.ascension.worlds.AscensionWorlds;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/**
 * A development aid, dormant unless a file named {@code space-chart-screenshots.txt} sits in the game directory: opens the
 * singleplayer world {@code chart-test} (copy any world to {@code run/client/saves/chart-test}), flies the player to several
 * places in space and on Earth with the HUD showing, photographs each under {@code <game directory>/screenshots/}, then quits. It
 * exists so the pilot's chart ({@code SpaceChartElement}) can be seen without playing (ADR-0008). Touches no game state beyond
 * teleporting the player and giving them a potion effect.
 */
@EventBusSubscriber(modid = AscensionWorlds.MOD_ID, value = Dist.CLIENT)
public final class SpaceChartScreenshots {

    private static final String WORLD = "chart-test";
    private static final String SPACE = "ascension_worlds:space";

    private record Step(int waitAfter, Runnable action) {
    }

    private static final List<Step> STEPS = new ArrayList<>();
    private static boolean checked;
    private static boolean armed;
    private static boolean opening;
    private static int menuTicks;
    private static int next;
    private static int wait;
    private static String pending;

    private SpaceChartScreenshots() {
    }

    private static void plan() {
        add(60, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.pauseOnLostFocus = false;
            command("gamemode creative @s");
            command("effect clear @s");
        });
        // Earth, not in space: no chart.
        add(2, () -> command("execute in minecraft:overworld run tp @s 0 120 0 0 0"));
        add(100, () -> { });
        add(5, () -> pending = "earth");
        // Midway to the Moon (x 4000), facing it (yaw -90 faces +X).
        view("space-toward-moon", 2000, 0, -90);
        view("space-near-moon", 3300, 0, -90);
        view("space-away-from-moon", 2000, 0, 90);
        // Far out toward the End (-10945, 30070), facing south (+Z, yaw 0).
        view("space-toward-end", -5000, 14000, 0);
        // With a status effect, the chart steps below vanilla's icons.
        add(2, () -> command("effect give @s minecraft:night_vision 600 0 true"));
        add(2, () -> command("effect give @s minecraft:speed 600 0 true"));
        view("space-with-effects", 2000, 0, -90);
        add(20, () -> Minecraft.getInstance().stop());
    }

    private static void view(String name, double x, double z, double yaw) {
        add(2, () -> command(String.format("execute in %s run tp @s %.1f 200 %.1f %.1f 0", SPACE, x, z, yaw)));
        add(100, () -> { });
        add(5, () -> pending = name);
    }

    private static void add(int waitAfter, Runnable action) {
        STEPS.add(new Step(waitAfter, action));
    }

    private static void command(String command) {
        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        if (server == null) {
            return;
        }
        server.execute(() -> {
            Minecraft mc = Minecraft.getInstance();
            ServerPlayer player = mc.player == null ? null : server.getPlayerList().getPlayer(mc.player.getUUID());
            if (player != null) {
                server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(4), command);
            }
        });
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (!checked) {
            checked = true;
            Path trigger = FMLPaths.GAMEDIR.get().resolve("space-chart-screenshots.txt");
            if (Files.exists(trigger)) {
                try {
                    Files.deleteIfExists(trigger);
                    armed = true;
                    plan();
                } catch (IOException e) {
                    armed = false;
                }
            }
        }
        if (!armed) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            menuTicks++;
            if (opening && mc.screen instanceof BackupConfirmScreen backup) {
                String skip = I18n.get("selectWorld.backupJoinSkipButton");
                for (var child : backup.children()) {
                    if (child instanceof Button button && button.getMessage().getString().equals(skip)) {
                        button.onPress();
                    }
                }
            }
            if (!opening && mc.getOverlay() == null && mc.screen != null && menuTicks > 100) {
                opening = true;
                System.out.println("[space-chart-screenshots] opening world " + WORLD);
                mc.createWorldOpenFlows().openWorld(WORLD, () -> mc.setScreen(new TitleScreen()));
            }
            return;
        }
        if (mc.player == null || next >= STEPS.size()) {
            return;
        }
        if (wait > 0) {
            wait--;
            return;
        }
        Step step = STEPS.get(next++);
        step.action().run();
        wait = step.waitAfter();
    }

    @SubscribeEvent
    public static void onGuiRendered(RenderGuiEvent.Post event) {
        if (pending == null) {
            return;
        }
        String name = pending;
        pending = null;
        Minecraft mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, "chart-" + name + ".png", mc.getMainRenderTarget(),
                message -> System.out.println("[space-chart-screenshots] " + name + ": " + message.getString()));
    }
}
