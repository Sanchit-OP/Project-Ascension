package com.ascension.combat.client.dev;

import com.ascension.combat.api.rune.RunePath;
import com.ascension.combat.internal.CombatAttachments;
import com.ascension.combat.internal.rune.RuneAttachments;
import com.ascension.combat.internal.rune.RunePage;
import com.ascension.combat.internal.rune.Runes;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;

/**
 * Films of what a rune looks like when it goes off: Starfall and Arc, each through the player's own eyes and from behind them, on four zombies that stand
 * still, and then four players' stars at once. What each costs to draw goes to the log ({@link Meter}). A part of {@link RadianceShots}: the word
 * {@code runefilm} in {@code worn-shots.txt}.
 */
final class RuneFilm {

    private static final int PER_TICK = 3;
    private static DevScript script;

    private RuneFilm() {
    }

    static void steps(DevScript into) {
        script = into;
        into.add(20, () -> {
            for (String line : new String[] {"gamemode survival", "time set 2500", "clear @s", "kill @e[type=!player,distance=..90]", "effect give @s minecraft:resistance 600 4 true",
                "item replace entity @s hotbar.0 with ascension_combat:spear_of_shojin"}) {
                GalleryShots.command(line);
            }
            Minecraft.getInstance().player.getInventory().selected = 0;
            // Bosses that earlier films left in the world: their bars would hang in the picture.
            onServer(player -> com.google.common.collect.Lists.newArrayList(player.serverLevel().getAllEntities()).forEach(entity -> {
                if (entity instanceof net.minecraft.world.entity.Mob mob && mob.getMaxHealth() > 1000.0f) {
                    mob.discard();
                }
            }));
        });
        script.add(80, () -> { });      // the server may lag behind after a big scene, and the first swing has to be a full one
        for (String rune : new String[] {"starfall", "arc"}) {
            take(rune, "eyes", CameraType.FIRST_PERSON, 8.0f);
            take(rune, "behind", CameraType.THIRD_PERSON_BACK, 16.0f);
        }
        take("starfall", "four", CameraType.THIRD_PERSON_BACK, 16.0f);
        script.add(5, () -> GalleryShots.command("effect clear @s"));   // the world is saved, and the next check may want to hurt the player
    }

    private static void take(String rune, String from, CameraType camera, float pitch) {
        script.add(24, () -> {
            for (String line : new String[] {"tp @e[type=minecraft:zombie,distance=..60] 0 -200 0", "fill -16 181 -14 16 196 16 minecraft:air",
                "fill -16 180 -14 16 180 16 minecraft:grass_block", "tp @s 0.5 181 -3.0 0 " + pitch}) {
                GalleryShots.command(line);
            }
            for (String at : new String[] {"0.5 181 -0.4", "-1.9 181 1.6", "2.9 181 1.8", "0.7 181 3.9"}) {
                GalleryShots.command("summon minecraft:zombie " + at + " {PersistenceRequired:1b,Health:600f,Rotation:[180f,0f],DeathLootTable:\"minecraft:empty\","
                        + "ArmorItems:[{},{},{},{id:\"minecraft:leather_helmet\",count:1}],attributes:[{id:\"minecraft:generic.movement_speed\",base:0.0d},"
                        + "{id:\"minecraft:generic.max_health\",base:600.0d},{id:\"minecraft:generic.knockback_resistance\",base:1.0d}]}");
            }
            RadianceShots.pitch = pitch;
            SpectacleShots.ownEyes();
            Minecraft.getInstance().options.setCameraType(camera);
            onServer(player -> {
                player.getData(CombatAttachments.RUNE_PAGE).set(new RunePage(Optional.of(RunePath.AETHERWRIGHT), Optional.of(Runes.id(rune)), List.of(), Optional.empty(), List.of(), List.of()));
                player.removeData(RuneAttachments.STARFALL.get());
                player.removeData(RuneAttachments.ARC.get());
            });
        });
        if (rune.equals("arc")) {
            for (int i = 0; i < 4; i++) {   // three hits charge it, the fourth throws
                script.add(14, RuneFilm::hit);
            }
        }
        script.add(6, () -> GalleryShots.command("tick rate " + 20.0f / Film.SLOW));
        script.add(5, () -> {
            Minecraft.getInstance().gui.getChat().clearMessages(false);
            Minecraft.getInstance().getToasts().clear();
            Minecraft.getInstance().gui.getBossOverlay().reset();
            Film.roll(rune + "-" + from, PER_TICK);
            Meter.measure(true);
        });
        if (from.equals("four")) {
            // Your own, and three teammates' stars a little after it, each on another enemy.
            script.add(3, RuneFilm::hit);
            for (int i = 0; i < 3; i++) {
                net.minecraft.world.phys.Vec3 where = new net.minecraft.world.phys.Vec3[] {new net.minecraft.world.phys.Vec3(-1.9, 181, 1.6),
                    new net.minecraft.world.phys.Vec3(2.9, 181, 1.8), new net.minecraft.world.phys.Vec3(0.7, 181, 3.9)}[i];
                int who = -10 - i;
                script.add(i < 2 ? 3 : 66, () -> com.ascension.combat.client.magic.MagicLooks.receive(
                        new com.ascension.combat.internal.net.StarCallPayload(who, where, 3.0f, 20)));
            }
        } else if (rune.equals("arc")) {
            script.add(14, RuneFilm::hit);
            script.add(14, RuneFilm::hit);
        } else {
            script.add(68, RuneFilm::hit);
        }
        script.add(3, () -> {
            Film.cut();
            GalleryShots.command("tick rate 20");
            script.log("--- " + rune + " " + from);
            Meter.report().forEach(line -> script.log("    " + line));
            Meter.measure(false);
        });
    }

    /** A full swing at the nearest zombie, dealt on the server as the player's own. The arm moves after the blow: a swing that reaches the server first empties its charge. */
    private static void hit() {
        onServer(player -> {
            if (player.getAttackStrengthScale(0.5f) < 1.0f) {
                script.log("FAIL not a full swing: " + player.getAttackStrengthScale(0.5f));
            }
            player.level().getEntitiesOfClass(Zombie.class, player.getBoundingBox().inflate(4.0)).stream()
                    .min(java.util.Comparator.comparingDouble((LivingEntity zombie) -> zombie.distanceToSqr(player))).ifPresent(player::attack);
            Minecraft.getInstance().execute(() -> Minecraft.getInstance().player.swing(net.minecraft.world.InteractionHand.MAIN_HAND));
        });
    }

    private static void onServer(java.util.function.Consumer<ServerPlayer> act) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        if (server != null) {
            server.execute(() -> server.getPlayerList().getPlayers().forEach(act));
        }
    }
}
