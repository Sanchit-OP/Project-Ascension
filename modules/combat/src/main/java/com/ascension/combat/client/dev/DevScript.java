package com.ascension.combat.client.dev;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.resources.language.I18n;
import net.neoforged.fml.loading.FMLPaths;

/**
 * The shared spine of the development harnesses ({@link RuneScreenshots}, {@link RuneEffectChecks}):
 * a list of steps, each an action and a number of client ticks to wait after it, that opens the
 * singleplayer test world by itself once the game has settled on a menu, then runs the steps one
 * after another. Dormant unless the harness's trigger file sits in the game directory.
 */
final class DevScript {

    /** The singleplayer save the client opens by itself: a folder named this in the game directory's saves. */
    private static final String WORLD = "runes-test";

    private record Step(int waitAfter, Runnable action, BooleanSupplier done) {
    }

    private final String tag;
    private final String world;
    private String server;
    private final List<Step> steps = new ArrayList<>();
    private int next;
    private int wait;
    private BooleanSupplier holding;
    private int menuTicks;
    private boolean opening;
    private boolean cutOff;

    DevScript(String tag) {
        this(tag, WORLD);
    }

    /** A script that opens the save named {@code world} instead of the shared test world. */
    DevScript(String tag, String world) {
        this.tag = tag;
        this.world = world;
    }

    /** Whether the trigger file {@code name} is in the game directory; it is deleted, so it arms one run. */
    static boolean armed(String name) {
        Path trigger = FMLPaths.GAMEDIR.get().resolve(name);
        if (!Files.exists(trigger)) {
            return false;
        }

        try {
            Files.deleteIfExists(trigger);
        } catch (IOException e) {
            return false;
        }
        return true;
    }

    /** Join the server at {@code address} ({@code host} or {@code host:port}) instead of opening a singleplayer world. */
    void connectTo(String address) {
        this.server = address;
    }

    /** Another script opens the world; this one only waits for it. */
    void leaveWorldToOthers() {
        this.opening = true;
    }

    /** After leaving the world: let the script open it again, once the menu has settled. */
    void reopenWorld() {
        this.opening = false;
        this.menuTicks = 0;
    }

    void add(int waitAfter, Runnable action) {
        this.steps.add(new Step(waitAfter, action, null));
    }

    /** A step that, once run, holds the script until {@code done} says so (checked each tick), then waits {@code waitAfter}. */
    void addUntil(Runnable action, BooleanSupplier done, int waitAfter) {
        this.steps.add(new Step(waitAfter, action, done));
    }

    /**
     * Whether every step has run and nothing is holding: the script has run out. The last step's wait is not counted,
     * since {@link #tick} stops counting it down once there is nothing left to run; steps added later wait it out first.
     */
    boolean idle() {
        return this.next >= this.steps.size() && this.holding == null;
    }

    /** Drops the steps not yet run (a camera told to cut to its next shot). */
    void skipRest() {
        this.next = this.steps.size();
        this.holding = null;
        this.wait = 0;
    }

    void log(String message) {
        System.out.println("[" + this.tag + "] " + message);
    }

    /** Call every client tick: opens the world, then runs the next step when the wait is over. */
    void tick(Minecraft mc) {
        if (mc.level == null) {
            if (mc.screen instanceof DisconnectedScreen) {
                // Kicked, or the server went away: nobody is there to press the button, and a game left open holds up everyone waiting for the machine.
                if (!this.cutOff) {
                    this.cutOff = true;
                    log("STOPPED: disconnected (" + mc.screen.getTitle().getString() + ") after step " + this.next + " of " + this.steps.size() + "; closing the game");
                    skipRest();
                    mc.stop();
                }
                return;
            }
            // Not in a world yet: once the game has settled on a menu, open the test world once.
            this.menuTicks++;
            if (this.menuTicks % 100 == 0) {
                log("waiting: screen=" + (mc.screen == null ? "none" : mc.screen.getClass().getName())
                        + " overlay=" + (mc.getOverlay() != null));
            }
            if (this.opening && mc.screen instanceof BackupConfirmScreen backup) {
                // A world made by the dedicated server asks whether to back up before opening: no.
                String skip = I18n.get("selectWorld.backupJoinSkipButton");
                for (var child : backup.children()) {
                    if (child instanceof Button button && button.getMessage().getString().equals(skip)) {
                        button.onPress();
                    }
                }
            }
            if (!this.opening && mc.getOverlay() == null && mc.screen != null && this.menuTicks > 100) {
                this.opening = true;
                if (this.server != null) {
                    log("joining server " + this.server);
                    ConnectScreen.startConnecting(new TitleScreen(), mc, ServerAddress.parseString(this.server),
                            new ServerData(this.tag, this.server, ServerData.Type.OTHER), false, null);
                } else {
                    log("opening world " + this.world);
                    mc.createWorldOpenFlows().openWorld(this.world, () -> mc.setScreen(new TitleScreen()));
                }
            }
            return;
        }

        if (mc.player == null || (this.next >= this.steps.size() && this.holding == null)) {
            return;
        }

        if (this.holding != null) {
            if (!this.holding.getAsBoolean()) {
                return;
            }
            this.holding = null;
        }

        if (this.wait > 0) {
            this.wait--;
            return;
        }

        if (this.next >= this.steps.size()) {
            return;
        }

        Step step = this.steps.get(this.next++);
        step.action().run();
        this.holding = step.done();
        this.wait = step.waitAfter();
    }
}
