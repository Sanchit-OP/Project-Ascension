package com.ascension.combat.client.dev;

import com.ascension.combat.api.rune.RunePath;
import com.ascension.combat.client.ultimate.UltimateView;
import com.ascension.combat.internal.CombatAttachments;
import com.ascension.combat.internal.net.UseUltimatePayload;
import com.ascension.combat.internal.rune.RuneConfig;
import com.ascension.combat.internal.rune.RunePage;
import com.ascension.combat.internal.ultimate.UltimateChecks;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Films of the four ultimates, used as a player uses them: the key's own packet, the server's own rules. A part of {@link RadianceShots}: the word
 * {@code ultimatefilm} in {@code worn-shots.txt} films all of them; {@code ultimate-<name>} only that one. What each one did to the four zombies goes to the log.
 */
final class UltimateFilm {

    private static final int PER_TICK = 3;
    /** Ticks a second while a film is taken. */
    private static final int RATE = 4;
    private static DevScript script;

    private UltimateFilm() {
    }

    static void steps(DevScript into, Set<String> words) {
        script = into;
        into.add(20, () -> {
            for (String line : new String[] {"gamemode survival", "time set 2500", "clear @s", "kill @e[type=!player,distance=..90]", "effect give @s minecraft:resistance 1200 4 true"}) {
                GalleryShots.command(line);
            }
            onServer(player -> {
                UltimateChecks.open(player, 640, 0);
                RuneConfig.INSTANCE.unlocks.set(RuneConfig.Unlocks.ALL);
            });
            Minecraft.getInstance().player.getInventory().selected = 0;
        });
        boolean all = words.contains("ultimatefilm");
        if (all) {
            ring();
        }
        if (all || words.contains("ultimate-lastword")) {
            take("lastword", "eyes", RunePath.VANGUARD, "ascension_combat:darius_axe", CameraType.FIRST_PERSON, -5.6, 2.0f, 76);
            take("lastword", "behind", RunePath.VANGUARD, "minecraft:iron_sword", CameraType.THIRD_PERSON_BACK, -5.6, 8.0f, 76);
        }
        if (all || words.contains("ultimate-nobodysaw")) {
            take("nobodysaw", "eyes", RunePath.REAVER, "ascension_combat:wraithblade", CameraType.FIRST_PERSON, -3.4, 6.0f, 66);
            take("nobodysaw", "behind", RunePath.REAVER, "ascension_combat:endless_hunger", CameraType.THIRD_PERSON_BACK, -3.4, 14.0f, 66);
        }
        if (all || words.contains("ultimate-fallingsky")) {
            take("fallingsky", "eyes", RunePath.AETHERWRIGHT, "ascension_combat:ragefang", CameraType.FIRST_PERSON, -7.5, -6.0f, 78);
            take("fallingsky", "behind", RunePath.AETHERWRIGHT, "ascension_combat:heartwood_of_pallas", CameraType.THIRD_PERSON_BACK, -7.5, 4.0f, 78);
        }
        if (all || words.contains("ultimate-holdhere")) {
            take("holdhere", "eyes", RunePath.BULWARK, "ascension_combat:divine_sunderer", CameraType.FIRST_PERSON, -1.5, 10.0f, 124);
            take("holdhere", "behind", RunePath.BULWARK, "ascension_combat:spear_of_shojin", CameraType.THIRD_PERSON_BACK, -1.5, 22.0f, 124);
        }
    }

    /** The ring by the hotbar while it fills, full, and at rest; once for each path's sign. */
    private static void ring() {
        for (RunePath path : RunePath.values()) {
            script.add(4, () -> onServer(player -> {
                page(player, path);
                UltimateChecks.open(player, 640, 0);
            }));
            shot(path, "filling");
            script.add(4, () -> onServer(player -> UltimateChecks.open(player, 1600, 0)));
            shot(path, "ready");
            script.add(4, () -> onServer(player -> UltimateChecks.open(player, 0, 4100)));
            shot(path, "resting");
        }
    }

    private static void shot(RunePath path, String how) {
        script.add(30, () -> { });
        script.add(2, () -> Screenshot.grab(Minecraft.getInstance().gameDirectory, "ring-" + path.name().toLowerCase(Locale.ROOT) + "-" + how + ".png",
                Minecraft.getInstance().getMainRenderTarget(), message -> { }));
    }

    private static void page(ServerPlayer player, RunePath path) {
        player.getData(CombatAttachments.RUNE_PAGE).set(new RunePage(Optional.of(path), Optional.empty(), List.of(), Optional.empty(), List.of(), List.of()));
    }

    private static void take(String move, String from, RunePath path, String weapon, CameraType camera, double z, float pitch, int ticks) {
        script.add(26, () -> {
            for (String line : new String[] {"tp @e[type=minecraft:zombie,distance=..60] 0 -200 0", "fill -16 181 -14 16 196 16 minecraft:air",
                "fill -16 180 -14 16 180 16 minecraft:grass_block", "tp @s 0.5 181 " + z + " 0 " + pitch, "item replace entity @s hotbar.0 with " + weapon}) {
                GalleryShots.command(line);
            }
            for (String at : new String[] {"0.5 181 0.6", "-1.9 181 1.6", "2.9 181 1.8", "0.7 181 3.6"}) {
                GalleryShots.command("summon minecraft:zombie " + at + " {PersistenceRequired:1b,Health:900f,Rotation:[180f,0f],DeathLootTable:\"minecraft:empty\","
                        + "ArmorItems:[{},{},{},{id:\"minecraft:leather_helmet\",count:1}],attributes:[{id:\"minecraft:generic.movement_speed\",base:0.0d},"
                        + "{id:\"minecraft:generic.max_health\",base:900.0d},{id:\"minecraft:generic.knockback_resistance\",base:1.0d}]}");
            }
            RadianceShots.pitch = pitch;
            RadianceShots.yaw = 0.0f;
            SpectacleShots.ownEyes();
            Minecraft.getInstance().options.setCameraType(camera);
            onServer(player -> {
                page(player, path);
                UltimateChecks.open(player, 1600, 0);
            });
        });
        script.add(24, () -> { });
        script.add(4, () -> GalleryShots.command("tick rate " + RATE));
        script.add(3, () -> {
            Minecraft.getInstance().gui.getChat().clearMessages(false);
            Minecraft.getInstance().getToasts().clear();
            Film.roll(move + "-" + from, PER_TICK);
            Meter.measure(true);
        });
        boolean turns = move.equals("nobodysaw");
        script.add(turns ? 49 : ticks, () -> PacketDistributor.sendToServer(UseUltimatePayload.AT_ONCE));
        if (turns) {
            script.add(ticks - 49, () -> RadianceShots.yaw = 180.0f); // as the server turned them; the script holds their head otherwise
        }
        script.add(3, () -> {
            Film.cut();
            GalleryShots.command("tick rate 20");
            script.log("--- " + move + " " + from + ", still showing: " + !UltimateView.isEmpty());
            Meter.report().forEach(line -> script.log("    " + line));
            Meter.measure(false);
            onServer(player -> {
                StringBuilder left = new StringBuilder("health lost by the zombies:");
                player.level().getEntitiesOfClass(Zombie.class, player.getBoundingBox().inflate(20.0)).forEach(z1 -> left.append(String.format(Locale.ROOT, " %.1f", z1.getMaxHealth() - z1.getHealth())));
                script.log(left.toString());
            });
        });
    }

    private static void onServer(Consumer<ServerPlayer> act) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        if (server != null) {
            server.execute(() -> server.getPlayerList().getPlayers().forEach(act));
        }
    }
}
