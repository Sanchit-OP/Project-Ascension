package com.ascension.combat.client.dev;

import com.ascension.combat.client.lingering.LingeringLook;
import com.ascension.combat.client.lingering.LingeringLook.Look;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/**
 * Films of damage over time through the player's own eyes, each in both looks: one zombie, a boss, a fast weapon for five seconds, ten at once. A part of
 * {@link RadianceShots}: the word {@code lingerfilm} in {@code worn-shots.txt}. What the look costs goes to the log ({@link Meter}).
 */
final class LingeringFilm {

    private static final int PER_TICK = 2;
    /** Ticks a second while a film is taken. */
    private static final int RATE = 4;
    private static final String KIND = "ascension_combat:slow_burn";
    private static DevScript script;

    private LingeringFilm() {
    }

    static void steps(DevScript into, boolean onlyBoss) {
        script = into;
        into.add(20, () -> {
            for (String line : new String[] {"gamemode survival", "time set 2500", "clear @s", "effect give @s minecraft:resistance 1200 4 true",
                "gamerule sendCommandFeedback false"}) {
                GalleryShots.command(line);
            }
            Minecraft.getInstance().player.getInventory().selected = 0;
        });
        for (Look look : Look.values()) {
            boss(look);
            if (!onlyBoss) {
                zombie(look);
                fast(look);
                ten(look);
            }
        }
        into.add(5, () -> LingeringLook.look = Look.RISING);
    }

    private static void zombie(Look look) {
        stage(look, -2.6, 8.0f, "minecraft:zombie", "0.5 181 0.6");
        roll("zombie", look);
        script.add(74, () -> set("minecraft:zombie"));
        cut("zombie", look);
    }

    private static void boss(Look look) {
        stage(look, -6.5, -8.0f, "cataclysm:netherite_monstrosity", "0.5 181 3.5");
        roll("boss", look);
        script.add(74, () -> set("cataclysm:netherite_monstrosity"));
        cut("boss", look);
    }

    /** A blow every five ticks, each one setting it again. */
    private static void fast(Look look) {
        stage(look, -1.6, 10.0f, "minecraft:zombie", "0.5 181 0.6");
        script.add(4, () -> {
            GalleryShots.command("item replace entity @s hotbar.0 with ascension_combat:endless_hunger");
            GalleryShots.command("ascension lingering onhit " + KIND);
        });
        script.add(20, () -> { });
        roll("fast", look);
        for (int i = 0; i < 20; i++) {
            script.add(5, LingeringFilm::hit);
        }
        script.add(20, () -> { });
        cut("fast", look);
        script.add(2, () -> {
            GalleryShots.command("ascension lingering onhit off");
            GalleryShots.command("clear @s");
        });
    }

    private static void ten(Look look) {
        String[] at = new String[10];
        for (int i = 0; i < at.length; i++) {
            at[i] = String.format(Locale.ROOT, "%.1f 181 %.1f", 0.5 + (i % 5 - 2) * 1.7 + (i / 5) * 0.8, 1.5 + (i / 5) * 2.2);
        }
        stage(look, -5.0, 10.0f, "minecraft:zombie", at);
        roll("ten", look);
        for (int i = 0; i < 5; i++) {   // two at a time, as a fight would have it
            int pair = i;
            script.add(2, () -> onServer(player -> {
                List<Mob> mobs = player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(20.0));
                for (int m = pair * 2; m < Math.min(mobs.size(), pair * 2 + 2); m++) {
                    com.ascension.combat.api.lingering.LingeringDamage.set(mobs.get(m), player, kind());
                }
            }));
        }
        script.add(68, () -> { });
        cut("ten", look);
    }

    private static net.minecraft.resources.ResourceKey<com.ascension.combat.api.lingering.LingeringKind> kind() {
        return net.minecraft.resources.ResourceKey.create(com.ascension.combat.api.lingering.LingeringKind.REGISTRY, net.minecraft.resources.ResourceLocation.parse(KIND));
    }

    private static void set(String type) {
        GalleryShots.command("ascension lingering set @e[type=" + type + ",distance=..30] " + KIND);
    }

    private static void stage(Look look, double z, float pitch, String type, String... places) {
        script.add(30, () -> {
            LingeringLook.look = look;
            onServer(player -> player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(60.0)).forEach(net.minecraft.world.entity.Entity::discard));
            for (String line : new String[] {"fill -16 181 -14 16 196 16 minecraft:air",
                "fill -16 180 -14 16 180 16 minecraft:grass_block", "tp @s 0.5 181 " + z + " 0 " + pitch}) {
                GalleryShots.command(line);
            }
            for (String at : places) {
                GalleryShots.command("summon " + type + " " + at + " {PersistenceRequired:1b,NoAI:1b,Rotation:[180f,0f],DeathLootTable:\"minecraft:empty\""
                        + (type.endsWith("zombie") ? ",IsBaby:0b,Health:900f,ArmorItems:[{},{},{},{id:\"minecraft:leather_helmet\",count:1}],"
                        + "attributes:[{id:\"minecraft:generic.max_health\",base:900.0d},{id:\"minecraft:generic.knockback_resistance\",base:1.0d}]" : "") + "}");
            }
            RadianceShots.pitch = pitch;
            RadianceShots.yaw = 0.0f;
            SpectacleShots.ownEyes();
            Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON);
        });
        script.add(20, () -> { });
    }

    private static void roll(String scene, Look look) {
        script.add(4, () -> GalleryShots.command("tick rate " + RATE));
        script.add(4, () -> {
            Minecraft.getInstance().gui.getChat().clearMessages(false);
            Minecraft.getInstance().getToasts().clear();
            Film.roll("linger-" + scene + "-" + look.name().toLowerCase(Locale.ROOT), PER_TICK);
            Meter.measure(true);
        });
    }

    private static void cut(String scene, Look look) {
        script.add(3, () -> {
            Film.cut();
            GalleryShots.command("tick rate 20");
            script.log("--- " + scene + " " + look);
            Meter.report().forEach(line -> script.log("    " + line));
            Meter.measure(false);
            onServer(player -> {
                StringBuilder lost = new StringBuilder("health lost:");
                player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(20.0))
                        .forEach(mob -> lost.append(String.format(Locale.ROOT, " %.2f of %.0f", mob.getMaxHealth() - mob.getHealth(), mob.getMaxHealth())));
                script.log(lost.toString());
            });
        });
    }

    private static void hit() {
        Minecraft.getInstance().player.swing(InteractionHand.MAIN_HAND);
        onServer(player -> player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(4.0)).stream()
                .min(java.util.Comparator.comparingDouble((LivingEntity mob) -> mob.distanceToSqr(player))).ifPresent(mob -> {
                    mob.invulnerableTime = 0; // a blade in each hand strikes this fast
                    player.attack(mob);
                }));
    }

    private static void onServer(Consumer<ServerPlayer> act) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        if (server != null) {
            server.execute(() -> server.getPlayerList().getPlayers().forEach(act));
        }
    }
}
