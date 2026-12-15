package com.ascension.soundtrack.client.dev;

import com.ascension.soundtrack.client.MusicRules;
import com.ascension.soundtrack.client.MusicRules.Rules;
import com.ascension.soundtrack.client.MusicSelector;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.BackupConfirmScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.Musics;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * A development check, dormant unless a file named {@code soundtrack-checks.txt} sits in the game directory
 * (ADR-0008: nothing is done until it is observed in a running client). It proves each track is found, decodes
 * and is <i>playing</i> in the music manager in its place, then quits. It cannot hear, so whether a track sounds
 * right, and is loud enough, is still for a person.
 *
 * <ol>
 *   <li>Title screen: the rules loaded, every sound event resolves to an OGG that exists, and the title theme
 *       plays and is still playing three seconds later (a file that fails to decode stops at once).</li>
 *   <li>Opens the world {@code soundtrack-test} (a copy of {@code runes-test}), creative, Normal difficulty.</li>
 *   <li>Earth by day, our turn: chooses First Light, and it plays. Vanilla's turn: vanilla's choice stands.
 *       Earth at night: vanilla's turn keeps vanilla's choice, our turn chooses Lantern.</li>
 *   <li>A Warden summoned four blocks away, on vanilla's turn: its music (ours only) starts at once; killed,
 *       the music stops.</li>
 *   <li>Space, on vanilla's turn: a space track (ours only) starts by itself, within the rule's delay.</li>
 *   <li>The Moon, on vanilla's turn: a Moon track (ours only) cuts the space track and plays.</li>
 *   <li>The Nether, our turn: chooses Under the Rot, and it plays. Vanilla's turn: vanilla's choice stands.</li>
 *   <li>The dragon fight: our turn swaps in ours, vanilla's turn keeps vanilla's. A summoned dragon has no fight
 *       and no boss bar, so this one is a selection check, not a real fight.</li>
 * </ol>
 *
 * <p>Ours and vanilla's take turns by a roll (Sanchit, 2026-12-14); the check fixes the roll, 0 for our turn
 * and 0.9 for vanilla's, so each case is tested on purpose rather than by luck.
 *
 * <p>Prints {@code [soundtrack] PASS/FAIL} lines and {@code [soundtrack] RESULT: N checks, M failures}.
 */
public final class SoundtrackChecks {

    private static final String WORLD = "soundtrack-test";

    private record Step(String check, Runnable action, BooleanSupplier until, int timeout) {
    }

    private static final List<Step> STEPS = new ArrayList<>();
    private static int next;
    private static int waited;
    private static boolean started;
    private static int menuTicks;
    private static boolean menuChecked;
    private static boolean opening;
    private static int checks;
    private static int failures;
    private static int stillPlayingFrom;

    private SoundtrackChecks() {
    }

    public static void register(IEventBus gameBus) {
        Path trigger = FMLPaths.GAMEDIR.get().resolve("soundtrack-checks.txt");
        if (!Files.exists(trigger)) {
            return;
        }
        try {
            Files.deleteIfExists(trigger);
        } catch (IOException e) {
            return;
        }
        plan();
        MusicSelector.fixRollForChecks(0.0); // our turn, for the title screen
        gameBus.addListener(SoundtrackChecks::onTick);
    }

    private static Rules rules() {
        return MusicRules.current();
    }

    private static Music music(String which) {
        Rules rules = rules();
        return switch (which) {
            case "menu" -> rules.menu().orElseThrow().music();
            case "dragon" -> rules.dragonFight().orElseThrow().music();
            case "warden" -> rules.warden().orElseThrow().music().music();
            case "earth" -> rules.dimensions().get(ResourceLocation.withDefaultNamespace("overworld")).day().orElseThrow().music();
            case "night" -> rules.dimensions().get(ResourceLocation.withDefaultNamespace("overworld")).night().orElseThrow().music();
            case "space" -> rules.dimensions().get(ResourceLocation.fromNamespaceAndPath("ascension_worlds", "space"))
                    .any().orElseThrow().music();
            case "moon" -> rules.dimensions().get(ResourceLocation.fromNamespaceAndPath("ascension_worlds", "moon"))
                    .any().orElseThrow().music();
            case "nether" -> rules.dimensions().get(ResourceLocation.withDefaultNamespace("the_nether")).any().orElseThrow().music();
            default -> throw new IllegalArgumentException(which);
        };
    }

    private static boolean playing(String which) {
        return Minecraft.getInstance().getMusicManager().isPlayingMusic(music(which));
    }

    private static void plan() {
        add(null, () -> log("in the world; letting it settle"), () -> false, 100);
        add(null, () -> command("difficulty normal"), () -> false, 20);
        add(null, () -> command("gamemode creative"), () -> false, 10);
        add(null, () -> command("kill @e[type=minecraft:warden]"), () -> false, 10);

        // Earth, by day: our track is chosen. Vanilla waits ten to twenty minutes after joining a world before
        // its first song, so the check starts what the game would choose now (vanilla's situational music,
        // through our selector) instead of waiting; then the music manager has to keep it going.
        add(null, () -> command("time set 1000"), () -> false, 40);
        add("Earth by day chooses First Light (decision: overworld day)",
                () -> { }, () -> MusicSelector.lastDecision().equals("minecraft:overworld day"), 60);
        add("Earth by day: First Light starts", () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.getMusicManager().stopPlaying();
            mc.getMusicManager().startPlaying(MusicSelector.select(mc.getSituationalMusic(), null));
        }, () -> playing("earth"), 100);
        stillPlaying("Earth by day: First Light is still playing 3 s later", "earth");
        add("Earth by day, vanilla's turn: vanilla's choice stands", () -> MusicSelector.fixRollForChecks(0.9),
                () -> MusicSelector.lastDecision().equals("vanilla"), 60);

        // Night: Lantern on our turn, vanilla's choice on vanilla's.
        add("Earth at night, vanilla's turn: vanilla's choice stands", () -> command("time set 18000"),
                () -> MusicSelector.lastDecision().equals("vanilla"), 60);
        add("Earth at night, our turn: chooses Lantern (decision: overworld night)", () -> MusicSelector.fixRollForChecks(0.0),
                () -> MusicSelector.lastDecision().equals("minecraft:overworld night"), 60);
        add("Earth at night: Lantern starts", () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.getMusicManager().stopPlaying();
            mc.getMusicManager().startPlaying(MusicSelector.select(mc.getSituationalMusic(), null));
        }, () -> playing("night"), 100);
        stillPlaying("Earth at night: Lantern is still playing 3 s later", "night");
        add(null, () -> { MusicSelector.fixRollForChecks(0.9); command("time set 1000"); }, () -> false, 20);

        // The Warden, on vanilla's turn: its music is ours only (share 1).
        add("A Warden nearby starts its music at once, even on vanilla's turn", () -> command("summon minecraft:warden ~4 ~ ~"),
                () -> playing("warden"), 100);
        stillPlaying("The Warden's music is still playing 3 s later", "warden");
        add("Killing the Warden stops its music", () -> command("kill @e[type=minecraft:warden]"),
                () -> !playing("warden") && !MusicSelector.lastDecision().equals("warden"), 100);

        // Space.
        // Space at x 2000, halfway to the Moon: at 0 0 the player is over Earth's body and is sent straight down.
        add("Space: a space track starts, even on vanilla's turn (share 1)",
                () -> {
                    // Creative flight on, so the player hangs in empty space instead of falling through it.
                    var player = Minecraft.getInstance().player;
                    if (player != null) {
                        player.getAbilities().flying = true;
                        player.onUpdateAbilities();
                    }
                    command("execute in ascension_worlds:space run tp @s 2000 200 0");
                }, () -> playing("space"), 1400);
        stillPlaying("Space: the space track is still playing 3 s later", "space");

        // The Moon, still on vanilla's turn: ours only, and it cuts the space track on arrival.
        add("The Moon: a Moon track replaces the space track, even on vanilla's turn (share 1)",
                () -> command("execute in ascension_worlds:moon run tp @s 0 200 0"),
                () -> playing("moon") && !playing("space"), 400);
        stillPlaying("The Moon: the Moon track is still playing 3 s later", "moon");

        // The Nether: half ours. Vanilla's turn first, then ours.
        add("The Nether, vanilla's turn: vanilla's choice stands",
                () -> command("execute in minecraft:the_nether run tp @s 0 200 0"),
                () -> MusicSelector.lastDecision().equals("vanilla"), 200);
        add("The Nether, our turn: chooses Under the Rot (decision: the_nether any)", () -> MusicSelector.fixRollForChecks(0.0),
                () -> MusicSelector.lastDecision().equals("minecraft:the_nether any"), 60);
        add("The Nether: Under the Rot starts", () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.getMusicManager().stopPlaying();
            mc.getMusicManager().startPlaying(MusicSelector.select(mc.getSituationalMusic(), null));
        }, () -> playing("nether"), 100);
        stillPlaying("The Nether: Under the Rot is still playing 3 s later", "nether");
        add(null, () -> MusicSelector.fixRollForChecks(0.9), () -> false, 1);

        // The dragon fight, as a selection.
        add("The dragon fight on vanilla's turn keeps vanilla's dragon music", () -> { }, () -> {
            Music chosen = MusicSelector.select(Musics.END_BOSS, null);
            return chosen.getEvent().value().getLocation().equals(Musics.END_BOSS.getEvent().value().getLocation());
        }, 5);
        add("The dragon fight on our turn plays ours", () -> MusicSelector.fixRollForChecks(0.0), () -> {
            Music chosen = MusicSelector.select(Musics.END_BOSS, null);
            return chosen.getEvent().value().getLocation().equals(music("dragon").getEvent().value().getLocation());
        }, 5);
        add(null, () -> MusicSelector.fixRollForChecks(null), () -> false, 1);

        add(null, () -> command("execute in minecraft:overworld run tp @s 0 200 0"), () -> false, 40);
        add(null, () -> {
            log("RESULT: " + checks + " checks, " + failures + " failures");
            Minecraft.getInstance().stop();
        }, () -> false, 1000);
    }

    private static void stillPlaying(String check, String which) {
        add(null, () -> stillPlayingFrom = 0, () -> ++stillPlayingFrom >= 60 || !playing(which), 70);
        add(check, () -> { }, () -> playing(which), 1);
    }

    private static void add(String check, Runnable action, BooleanSupplier until, int timeout) {
        STEPS.add(new Step(check, action, until, timeout));
    }

    private static void record(String check, boolean pass) {
        checks++;
        if (!pass) {
            failures++;
        }
        log((pass ? "PASS " : "FAIL ") + check + "  [decision: " + MusicSelector.lastDecision() + "]");
    }

    private static void log(String message) {
        System.out.println("[soundtrack] " + message);
    }

    /** Runs a command as the player, with full permission, on the singleplayer server. */
    private static void command(String command) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null || mc.player == null) {
            return;
        }
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(mc.player.getUUID());
            if (player != null) {
                server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(4), command);
            }
        });
    }

    private static void checkMenu() {
        Minecraft mc = Minecraft.getInstance();
        Rules rules = rules();
        record("The rules loaded (menu, dragon, warden, 4 dimensions)",
                rules.menu().isPresent() && rules.dragonFight().isPresent() && rules.warden().isPresent()
                        && rules.dimensions().size() == 4);
        for (String which : new String[] {"menu", "earth", "night", "space", "moon", "nether", "warden", "dragon"}) {
            ResourceLocation event = music(which).getEvent().value().getLocation();
            var sounds = mc.getSoundManager().getSoundEvent(event);
            boolean found = sounds != null;
            boolean file = false;
            if (found) {
                ResourceLocation location = sounds.getSound(net.minecraft.util.RandomSource.create()).getPath();
                file = mc.getResourceManager().getResource(location).isPresent();
            }
            record("The " + which + " sound event " + event + " resolves to an OGG that exists", found && file);
        }
    }

    private static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            menuTicks++;
            if (mc.getOverlay() != null || mc.screen == null) {
                return;
            }
            if (!started) {
                started = true;
                // The checks need sound on; a muted music slider means nothing ever becomes active.
                if (mc.options.getSoundSourceVolume(SoundSource.MASTER) < 0.05f) {
                    mc.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.3);
                }
                if (mc.options.getSoundSourceVolume(SoundSource.MUSIC) < 0.05f) {
                    mc.options.getSoundSourceOptionInstance(SoundSource.MUSIC).set(0.3);
                }
                checkMenu();
                menuTicks = 0;
            }
            if (!menuChecked) {
                if (playing("menu") && menuTicks > 60) {
                    menuChecked = true;
                    record("The title theme plays on the title screen", true);
                } else if (menuTicks > 900) {
                    menuChecked = true;
                    record("The title theme plays on the title screen", false);
                }
                return;
            }
            if (opening && mc.screen instanceof BackupConfirmScreen backup) {
                String skip = I18n.get("selectWorld.backupJoinSkipButton");
                for (var child : backup.children()) {
                    if (child instanceof Button button && button.getMessage().getString().equals(skip)) {
                        button.onPress();
                    }
                }
            }
            if (!opening) {
                opening = true;
                log("opening world " + WORLD);
                mc.createWorldOpenFlows().openWorld(WORLD, () -> mc.setScreen(new TitleScreen()));
            }
            return;
        }
        if (mc.player == null || next >= STEPS.size()) {
            return;
        }
        Step step = STEPS.get(next);
        if (waited == 0) {
            step.action().run();
        }
        waited++;
        boolean done = step.until().getAsBoolean();
        if (done || waited >= step.timeout()) {
            if (step.check() != null) {
                record(step.check(), done);
            }
            next++;
            waited = 0;
        }
    }

}
