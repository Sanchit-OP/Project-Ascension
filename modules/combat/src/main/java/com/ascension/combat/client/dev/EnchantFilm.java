package com.ascension.combat.client.dev;

import com.ascension.combat.internal.enchanting.EnchantingAttachments;
import java.util.Comparator;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Films of the enchantments that change how a player plays (docs/progression/enchantments.md section 4.1c), with the real keys held and let go. A part of
 * {@link RadianceShots}: {@code enchantfilm} in {@code worn-shots.txt} films them all, {@code enchantfilm-grapple} one of them.
 */
final class EnchantFilm {

    private static final int PER_TICK = 2;
    /** Ticks a second while a film is taken. */
    private static final int RATE = 5;
    private static final String HARD_TO_KILL = "attributes:[{id:\"minecraft:generic.max_health\",base:300.0d},{id:\"minecraft:generic.knockback_resistance\",base:1.0d}"
            + ",{id:\"minecraft:generic.movement_speed\",base:%s}]";
    private static DevScript script;
    private static Set<String> only;

    private EnchantFilm() {
    }

    static void steps(DevScript into, Set<String> words) {
        script = into;
        only = words.contains("enchantfilm") ? Set.of() : words;
        into.add(20, () -> {
            run("gamemode survival", "time set 2500", "clear @s", "effect give @s minecraft:resistance 1200 4 true", "effect give @s minecraft:saturation 1200 0 true",
                    "gamerule sendCommandFeedback false");
            onServer(player -> player.getData(com.ascension.combat.internal.CombatAttachments.RUNE_PAGE).set(com.ascension.combat.internal.rune.RunePage.EMPTY));
            options().bobView().set(true);
        });
        if (wanted("grapple")) {
            for (boolean own : new boolean[] {true, false}) {
                grapple("wall", own, -33.0f, "fill -5 181 9 5 187 15 minecraft:stone_bricks", "fill -5 188 9 5 188 15 minecraft:grass_block",
                        "fill -1 181 8 1 183 8 minecraft:mossy_stone_bricks");
                grapple("gap", own, -10.5f, "fill -16 170 3 16 180 19 minecraft:air", "fill -16 169 3 16 169 19 minecraft:grass_block", "fill -16 170 20 16 185 26 minecraft:stone_bricks",
                        "fill -16 186 20 16 186 26 minecraft:grass_block", "fill -16 170 2 16 179 2 minecraft:stone");
                // The whole length of the line: 31 blocks over nothing, and up a cliff of 27 (aimed just under its edge).
                grapple("far", own, -6.5f, "fill -16 169 3 16 180 26 minecraft:air", "fill -9 176 31 9 186 44 minecraft:stone_bricks", "fill -9 187 31 9 187 44 minecraft:grass_block");
                grapple("cliff", own, -64.4f, "fill -9 181 12 9 206 20 minecraft:stone_bricks", "fill -9 207 12 9 207 20 minecraft:grass_block");
            }
        }
        if (wanted("frostbite")) {
            blows("frostbite", "minecraft:diamond_sword", 3, 5, 14, "0.5 181 2.6", "2.2 181 3.4", "-1.4 181 3.8");
        }
        if (wanted("spellburst")) {
            blows("spellburst", "minecraft:diamond_sword", 3, 3, 12, "0.5 181 2.6", "2.4 181 3.4", "-1.6 181 3.6", "0.7 181 5.0");
        }
        if (wanted("blood_price")) {
            blows("blood_price", "minecraft:diamond_sword", 3, 3, 14, "0.5 181 2.6");
        }
        if (wanted("ricochet")) {
            shot("ricochet", 3, 0.0f, "0.5 181 9.5", "4.5 181 12.5", "-3.5 181 14.5", "2.5 181 17.5");
        }
        if (wanted("gravity_shot")) {
            shot("gravity_shot", 2, 3.0f, "0.5 181 12.5", "5.5 181 14.5", "-4.5 181 13.5", "3.0 181 17.5", "-3.0 181 9.0");
        }
        if (wanted("ember_walk")) {
            emberWalk();
        }
        if (wanted("mirror")) {
            mirror();
        }
        if (wanted("shield_rush")) {
            shieldRush();
        }
        if (wanted("meteor_boots")) {
            meteorBoots();
        }
        if (wanted("hunters_sight")) {
            huntersSight();
        }
        if (wanted("tunneler")) {
            tunneler();
        }
        into.add(10, () -> {
            options().bobView().set(false);
            options().setCameraType(CameraType.FIRST_PERSON);
        });
    }

    private static boolean wanted(String name) {
        return only.isEmpty() || only.contains("enchantfilm-" + name);
    }

    /** Throws the hook, waits until it has bitten, reels in and walks on. */
    private static void grapple(String where, boolean own, float pitch, String... built) {
        stage(pitch, built);
        hold("fishing_rod", "grapple", 2);
        script.add(12, () -> options().setCameraType(own ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK));
        roll("grapple-" + where + (own ? "-own" : "-behind"));
        script.add(6, () -> { });
        script.add(0, EnchantFilm::click);
        script.addUntil(() -> { }, new java.util.function.BooleanSupplier() {
            private int waited;

            @Override
            public boolean getAsBoolean() {
                boolean bitten = player().fishing != null && player().fishing.hasData(EnchantingAttachments.BITTEN_AT.get());
                if (bitten || ++waited > 60) {
                    script.log("grapple " + where + ": bitten " + bitten + " after " + waited + " ticks, hook " + (player().fishing == null ? "gone" : player().fishing.position()));
                    return true;
                }
                return false;
            }
        }, 8);
        script.add(2, () -> {
            script.log("before the pull " + player().position());
            options().keyUp.setDown(true);
            click();
        });
        for (int i = 0; i < 24; i++) {     // the head comes down as a player's would
            script.add(0, () -> RadianceShots.pitch += (12.0f - RadianceShots.pitch) * 0.13f);
        }
        script.addUntil(() -> { }, new java.util.function.BooleanSupplier() {     // a long pull is a second and a half in the air
            private int waited;

            @Override
            public boolean getAsBoolean() {
                return ++waited > 60 || waited > 13 && player().onGround();
            }
        }, 1);
        script.add(1, () -> script.log("after the pull " + player().position()));
        script.add(1, () -> {
            options().keyUp.setDown(false);
            script.log("landed at " + player().position() + ", health " + player().getHealth());
        });
        script.add(8, () -> { });
        cut();
    }

    private static void blows(String enchantment, String weapon, int level, int blows, int between, String... places) {
        stage(8.0f);
        monsters("0.0d", places);
        hold(weapon.substring("minecraft:".length()), enchantment, level);
        script.add(14, () -> { });
        roll(enchantment);
        for (int i = 0; i < blows; i++) {
            script.add(between, EnchantFilm::hit);
        }
        script.add(24, () -> script.log(enchantment + ": the player has " + player().getHealth() + " of " + player().getMaxHealth()));
        cut();
    }

    private static void shot(String enchantment, int level, float pitch, String... places) {
        stage(pitch);
        monsters("0.0d", places);
        hold("bow", enchantment, level);
        script.add(14, () -> run("item replace entity @s hotbar.8 with minecraft:arrow 16"));
        roll(enchantment);
        script.add(24, () -> options().keyUse.setDown(true));
        script.add(44, () -> options().keyUse.setDown(false));
        cut();
    }

    private static void emberWalk() {
        stage(30.0f, "fill -7 179 3 7 179 24 minecraft:stone", "fill -7 180 3 7 180 24 minecraft:lava");
        script.add(14, () -> run("item replace entity @s armor.feet with " + with("diamond_boots", "ember_walk", 2)));
        roll("ember_walk");
        script.add(60, () -> options().keyUp.setDown(true));
        script.add(4, () -> {
            options().keyUp.setDown(false);
            RadianceShots.yaw = 180.0f;      // and a look back at what is left of the path
        });
        script.add(50, () -> { });
        cut();
        script.add(1, () -> RadianceShots.yaw = 0.0f);
    }

    private static void mirror() {
        stage(0.0f);
        hold("shield", "mirror", 1);
        script.add(10, () -> run("summon minecraft:skeleton 0.5 181 11.5 {PersistenceRequired:1b,HandItems:[{id:\"minecraft:bow\",count:1},{}],"
                + "ArmorItems:[{},{},{},{id:\"minecraft:leather_helmet\",count:1}],attributes:[{id:\"minecraft:generic.movement_speed\",base:0.0d}]}"));
        script.add(10, () -> options().keyUse.setDown(true));
        roll("mirror");
        script.add(110, () -> { });
        script.add(2, () -> options().keyUse.setDown(false));
        cut();
    }

    private static void shieldRush() {
        stage(4.0f);
        monsters("0.0d", "0.5 181 8.5", "1.6 181 9.5", "-0.8 181 10.2");
        hold("shield", "shield_rush", 2);
        script.add(14, () -> { });
        roll("shield_rush");
        script.add(9, () -> {
            options().keyUp.setDown(true);
            options().keySprint.setDown(true);
        });
        script.add(20, () -> options().keyUse.setDown(true));
        script.add(12, EnchantFilm::keysUp);
        cut();
    }

    private static void meteorBoots() {
        stage(55.0f);
        monsters("0.0d", "2.6 181 2.6", "-2.0 181 3.4", "0.9 181 5.0", "3.6 181 -0.4");
        script.add(14, () -> run("item replace entity @s armor.feet with " + with("diamond_boots", "meteor_boots", 3)));
        roll("meteor_boots");
        script.add(1, () -> run("tp @s 0.5 196 0.5 0 55"));
        script.add(48, () -> { });
        cut();
    }

    private static void huntersSight() {
        stage(2.0f, "fill -9 181 7 9 186 7 minecraft:stone_bricks", "time set 13500");
        monsters("0.0d", "0.5 181 10.5", "4.5 181 13.5", "-5.5 181 12.0");
        script.add(14, () -> run("item replace entity @s armor.head with " + with("diamond_helmet", "hunters_sight", 2)));
        roll("hunters_sight");
        script.add(12, () -> { });
        script.add(45, () -> options().keyShift.setDown(true));
        script.add(20, () -> options().keyShift.setDown(false));
        cut();
        script.add(1, () -> run("time set 2500"));
    }

    /** Digs three deep into a wall of stone and ore: three by three, and the ore comes out smelted. */
    private static void tunneler() {
        stage(12.0f, "fill -6 181 4 6 188 12 minecraft:stone", "fill -1 181 4 2 183 5 minecraft:iron_ore replace minecraft:stone", "setblock 1 181 4 minecraft:copper_ore",
                "setblock 0 183 5 minecraft:gold_ore", "setblock -1 182 6 minecraft:gold_ore");
        script.add(4, () -> run("item replace entity @s hotbar.0 with minecraft:diamond_pickaxe[minecraft:enchantments={levels:{\"ascension_combat:tunneler\":1,"
                + "\"ascension_combat:forge_touch\":1,\"minecraft:efficiency\":3}}]"));
        script.add(14, () -> { });
        roll("tunneler");
        for (int tick = 0; tick < 70; tick++) {
            script.add(1, EnchantFilm::dig);
        }
        script.add(2, () -> options().keyUp.setDown(true));
        script.add(24, EnchantFilm::keysUp);
        cut();
    }

    /** The mouse button held down for a tick; the game reads the real one only while its window has the mouse. */
    private static void dig() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && mc.gameMode.continueDestroyBlock(hit.getBlockPos(), hit.getDirection())) {
            player().swing(InteractionHand.MAIN_HAND);
        }
    }

    // --- the parts of a scene ---

    private static void stage(float pitch, String... built) {
        script.add(26, () -> {
            keysUp();
            onServer(player -> {
                player.clearFire();
                player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(60.0)).forEach(Entity::discard);
            });
            run("clear @s", "fill -16 169 -14 16 179 26 minecraft:stone", "fill -16 180 -14 16 180 26 minecraft:grass_block", "fill -16 181 -14 16 200 26 minecraft:air",
                    "fill -16 201 -14 16 216 26 minecraft:air", "fill -16 170 27 16 200 46 minecraft:air",
                    "kill @e[type=item,distance=..60]", "effect give @s minecraft:instant_health 1 10 true", "tp @s 0.5 181 0.5 0 " + pitch);
            run(built);
            RadianceShots.pitch = pitch;
            RadianceShots.yaw = 0.0f;
            player().getInventory().selected = 0;
            SpectacleShots.ownEyes();
            options().setCameraType(CameraType.FIRST_PERSON);
        });
    }

    private static void monsters(String speed, String... places) {
        script.add(6, () -> {
            for (String at : places) {
                run("summon minecraft:zombie " + at + " {PersistenceRequired:1b,IsBaby:0b,Health:300f,Rotation:[180f,0f],DeathLootTable:\"minecraft:empty\","
                        + "ArmorItems:[{},{},{},{id:\"minecraft:leather_helmet\",count:1}]," + String.format(Locale.ROOT, HARD_TO_KILL, speed) + "}");
            }
        });
    }

    private static void hold(String item, String enchantment, int level) {
        script.add(4, () -> run("item replace entity @s hotbar.0 with " + with(item, enchantment, level)));
    }

    private static String with(String item, String enchantment, int level) {
        return "minecraft:" + item + "[minecraft:enchantments={levels:{\"ascension_combat:" + enchantment + "\":" + level + "}}]";
    }

    private static void roll(String scene) {
        script.add(4, () -> run("tick rate " + RATE));
        script.add(3, () -> {
            Minecraft.getInstance().gui.getChat().clearMessages(false);
            Minecraft.getInstance().getToasts().clear();
            Film.roll("ench-" + scene, PER_TICK);
            script.log("--- " + scene);
        });
    }

    private static void cut() {
        script.add(3, () -> {
            Film.cut();
            run("tick rate 20");
            keysUp();
            onServer(player -> {
                StringBuilder lost = new StringBuilder("health lost:");
                player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(40.0))
                        .forEach(mob -> lost.append(String.format(Locale.ROOT, " %.1f", mob.getMaxHealth() - mob.getHealth())));
                script.log(lost.toString());
            });
        });
    }

    private static void hit() {
        player().swing(InteractionHand.MAIN_HAND);
        onServer(player -> player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(4.0)).stream()
                .min(Comparator.comparingDouble((LivingEntity mob) -> mob.distanceToSqr(player))).ifPresent(player::attack));
    }

    private static void click() {
        KeyMapping.click(options().keyUse.getKey());
    }

    private static void keysUp() {
        for (KeyMapping key : new KeyMapping[] {options().keyUp, options().keySprint, options().keyShift, options().keyUse}) {
            key.setDown(false);
        }
    }

    private static void run(String... lines) {
        for (String line : lines) {
            GalleryShots.command(line);
        }
    }

    private static void onServer(Consumer<ServerPlayer> act) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        if (server != null) {
            server.execute(() -> server.getPlayerList().getPlayers().forEach(act));
        }
    }

    private static Options options() {
        return Minecraft.getInstance().options;
    }

    private static LocalPlayer player() {
        return Minecraft.getInstance().player;
    }
}
