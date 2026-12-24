package com.ascension.combat.client.dev;

import com.ascension.combat.api.rune.RunePath;
import com.ascension.combat.client.ultimate.ClientFinisher;
import com.ascension.combat.internal.CombatAttachments;
import com.ascension.combat.internal.net.AbilitySlot;
import com.ascension.combat.internal.net.ActivateAbilityPayload;
import com.ascension.combat.internal.net.FinishPayload;
import com.ascension.combat.internal.rune.RunePage;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Films of finishers ({@code finisherfilm}) and of the legendaries whose sounds Sanchit is to pick or hear ({@code personafilm}): what each item does, done as a
 * player does it. A part of {@link RadianceShots}.
 */
final class PersonaFilm {

    private static final int PER_TICK = 3;
    private static final int RATE = 6;
    private static DevScript script;

    private PersonaFilm() {
    }

    static void steps(DevScript into, Set<String> words) {
        script = into;
        into.add(20, () -> commands("gamemode survival", "time set 2500", "clear @s", "kill @e[type=!player,distance=..90]", "difficulty hard"));
        if (words.contains("finisherfilm")) {
            finisher("thrust", RunePath.REAVER, "ascension_combat:wraithblade", 1.0f, CameraType.FIRST_PERSON);
            finisher("thrust-behind", RunePath.VANGUARD, "minecraft:diamond_sword", 1.0f, CameraType.THIRD_PERSON_BACK);
            finisher("split", RunePath.VANGUARD, "ascension_combat:darius_axe", 1.0f, CameraType.FIRST_PERSON);
            finisher("split-behind", RunePath.BULWARK, "ascension_combat:veigos_blade", 1.0f, CameraType.THIRD_PERSON_BACK);
            finisher("unmake", RunePath.AETHERWRIGHT, "ascension_combat:heartwood_of_pallas", 5.0f, CameraType.FIRST_PERSON);
            finisher("unmake-behind", RunePath.AETHERWRIGHT, "ascension_combat:ragefang", 4.0f, CameraType.THIRD_PERSON_BACK);
        }
        if (words.contains("personafilm")) {
            take("wraithblade", "mainhand", "wraithblade", -9.0, 60, -1, -1, 12);
            take("darken_blade", "mainhand", "darken_blade", -1.6, 60, 6, 22, -1);
            take("divine_sunderer", "mainhand", "divine_sunderer", -1.6, 70, 34, -1, 8);
            worn("gargoyle_stoneplate", "chest", 50, player -> { }, AbilitySlot.CHEST, 10);
            worn("unending_despair", "legs", 70, PersonaFilm::longFight, null, 4);
            worn("steraks_harness", "steraks", 100, player -> {
                player.setHealth(player.getMaxHealth() * 0.55f);
                player.invulnerableTime = 0;
                player.hurt(player.damageSources().generic(), player.getMaxHealth() * 0.3f);
            }, null, 14);
            worn("edge_of_night", "head", 50, player -> foe(player)
                    .ifPresent(zombie -> player.hurt(player.damageSources().mobAttack(zombie), 8.0f)), null, 14);
            take("spear_of_shojin", "mainhand", "spear_of_shojin", -1.6, 76, 6, 24, 42);
            take("collectors_pants", "legs", "collectors_pants", -1.4, 50, 10, -1, -1);
            axe();
            hunger();
        }
        if (words.contains("personafilm") || words.contains("personafilm-mask")) {
            mask();
        }
        if (words.contains("personafilm-mask")) {
            finisher("thrust-behind", RunePath.VANGUARD, "minecraft:diamond_sword", 1.0f, CameraType.THIRD_PERSON_BACK);
        }
    }

    /** The legs pulse only ten seconds into a fight; their clock is moved instead of filming ten seconds of nothing. The first pulse is two seconds from here. */
    private static void longFight(ServerPlayer player) {
        foe(player).ifPresent(zombie -> player.hurt(player.damageSources().mobAttack(zombie), 1.0f));
        var state = player.getData(CombatAttachments.UNENDING_DESPAIR_STATE);
        state.onOutOfCombat();
        state.onInCombat(player.level().getGameTime() - 400L);
    }

    // --- one film ---

    private static void roll(String name) {
        Minecraft.getInstance().gui.getChat().clearMessages(false);
        Minecraft.getInstance().getToasts().clear();
        Film.roll(name, PER_TICK);
    }

    private static void cut(String name) {
        Film.cut();
        GalleryShots.command("tick rate 20");
        script.log("--- " + name);
    }

    // --- the stage ---

    private static void stage(double z, float pitch, String... more) {
        commands("tp @e[type=minecraft:zombie,distance=..60] 0 -200 0", "fill -16 181 -14 16 196 16 minecraft:air", "fill -16 180 -14 16 180 16 minecraft:grass_block",
                "clear @s", "effect clear @s", "effect give @s minecraft:instant_health 1 9 true", "tp @s 0.5 181 " + z + " 0 " + pitch);
        commands(more);
        RadianceShots.pitch = pitch;
        RadianceShots.yaw = 0.0f;
        SpectacleShots.ownEyes();
        Minecraft.getInstance().player.getInventory().selected = 0;
    }

    private static void zombie(double x, double z, float health) {
        commands("summon minecraft:zombie " + x + " 181 " + z + " {PersistenceRequired:1b,Health:" + health + "f,Rotation:[180f,0f],DeathLootTable:\"minecraft:empty\","
                + "ArmorItems:[{},{},{},{id:\"minecraft:leather_helmet\",count:1}],attributes:[{id:\"minecraft:generic.movement_speed\",base:0.0d},"
                + "{id:\"minecraft:generic.attack_damage\",base:0.0d},{id:\"minecraft:generic.max_health\",base:900.0d},{id:\"minecraft:generic.knockback_resistance\",base:1.0d}]}");
    }

    private static void finisher(String name, RunePath path, String weapon, float far, CameraType camera) {
        script.add(26, () -> {
            stage(-1.4 - far, camera.isFirstPerson() ? 4.0f : 12.0f, "item replace entity @s hotbar.0 with " + weapon);
            zombie(0.5, 0.6, 30.0f);
            Minecraft.getInstance().options.setCameraType(camera);
            onServer(player -> {
                com.ascension.combat.internal.finisher.FinisherChecks.rested(player);
                player.getData(CombatAttachments.RUNE_PAGE).set(new RunePage(Optional.of(path), Optional.empty(), List.of(), Optional.empty(), List.of(), List.of()));
            });
        });
        script.add(20, () -> { });
        script.add(4, () -> GalleryShots.command("tick rate " + RATE));
        script.add(4, () -> roll("finish-" + name));
        // A blow that leaves it nearly dead, so that the server marks it as it does in a fight.
        script.add(24, () -> onServer(player -> player.level().getEntitiesOfClass(Zombie.class, player.getBoundingBox().inflate(9.0)).stream().filter(zombie -> zombie.isAlive() && zombie.getY() > 100.0)
                .findFirst().ifPresent(zombie -> {
                    zombie.setHealth(3.0f);
                    zombie.invulnerableTime = 0;
                    zombie.hurt(player.damageSources().generic(), 1.0f); // nobody's blow, or what the weapon adds to one would kill it
                })));
        script.add(50, () -> {
            var mc = Minecraft.getInstance();
            int aimed = ClientFinisher.aimedAt(mc.player, mc.level);
            script.log("    aimed at " + aimed);
            PacketDistributor.sendToServer(new FinishPayload(aimed));
        });
        script.add(4, () -> cut("finish-" + name));
    }

    /** {@code first}, {@code second}: the ticks of two swings; {@code use}: of a right click, or for the spear the third swing. */
    private static void take(String item, String slot, String film, double z, int ticks, int first, int second, int use) {
        script.add(26, () -> {
            stage(z, 8.0f, slot.equals("mainhand") ? "item replace entity @s hotbar.0 with ascension_combat:" + item : "item replace entity @s armor.legs with ascension_combat:" + item);
            if (!slot.equals("mainhand")) {
                commands("item replace entity @s hotbar.0 with minecraft:diamond_sword");
            }
            zombie(0.5, 0.6, item.equals("collectors_pants") ? 40.0f : 900.0f);
            Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON);
        });
        script.add(20, () -> { });
        script.add(4, () -> GalleryShots.command("tick rate " + RATE));
        script.add(2, () -> roll("persona-" + film));
        boolean spear = item.equals("spear_of_shojin");
        for (int tick = 0; tick < ticks; tick++) {
            int now = tick;
            script.add(1, () -> {
                if (now == first || now == second || spear && now == use) {
                    hit(item.equals("collectors_pants"));
                } else if (now == use) {
                    var mc = Minecraft.getInstance();
                    mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                }
            });
        }
        script.add(4, () -> cut("persona-" + film));
    }

    /** Something worn, seen from outside: {@code act} on the server or the ability's own key, at this tick. */
    private static void worn(String item, String slot, int ticks, Consumer<ServerPlayer> act, AbilitySlot key, int at) {
        script.add(30, () -> {
            stage(-3.0, 14.0f, slot.equals("steraks") ? "curios replace ascension_relic 0 @s with ascension_combat:steraks_harness" : "item replace entity @s armor." + slot + " with ascension_combat:" + item);
            zombie(-0.9, 0.0, 900.0f);
            zombie(1.9, 0.2, 900.0f);
            Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
        });
        script.add(30, () -> { });
        script.add(4, () -> GalleryShots.command("tick rate " + RATE));
        script.add(2, () -> roll("persona-" + item));
        script.add(Math.max(1, at), () -> { });
        script.add(ticks - at, () -> {
            if (key != null) {
                PacketDistributor.sendToServer(new ActivateAbilityPayload(key));
            } else {
                onServer(act);
            }
        });
        script.add(4, () -> cut("persona-" + item));
    }

    /** Two blades, and a player near death: a drink at every hit, but no oftener than once a second. */
    private static void hunger() {
        script.add(26, () -> {
            stage(-1.6, 8.0f, "item replace entity @s hotbar.0 with ascension_combat:endless_hunger");
            zombie(0.5, 0.6, 900.0f);
            Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON);
        });
        script.add(20, () -> { });
        script.add(4, () -> GalleryShots.command("tick rate " + RATE));
        script.add(2, () -> {
            onServer(player -> player.setHealth(player.getMaxHealth() * 0.3f));
            roll("persona-endless_hunger");
        });
        for (int i = 0; i < 3; i++) {
            script.add(24, () -> hit(false));
        }
        script.add(4, () -> cut("persona-endless_hunger"));
    }

    /** The mask is full after eight seconds of a fight; the first six are not filmed. */
    private static void mask() {
        Consumer<ServerPlayer> fight = player -> foe(player).ifPresent(zombie -> {
            player.invulnerableTime = 0;
            player.hurt(player.damageSources().mobAttack(zombie), 1.0f);
        });
        script.add(30, () -> {
            stage(-3.0, 14.0f, "item replace entity @s armor.head with ascension_combat:protean_mask");
            zombie(-0.9, 0.0, 900.0f);
            zombie(1.9, 0.2, 900.0f);
            Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        });
        script.add(20, () -> { });
        script.add(60, () -> onServer(fight));
        script.add(60, () -> onServer(fight));
        script.add(4, () -> GalleryShots.command("tick rate " + RATE));
        script.add(2, () -> roll("persona-protean_mask"));
        script.add(70, () -> onServer(fight));
        script.add(4, () -> cut("persona-protean_mask"));
    }

    /** Twelve plates: the dents at four and eight and the last with its rivets, with the blows between them left out. */
    private static void axe() {
        script.add(26, () -> {
            stage(-1.6, 8.0f, "item replace entity @s hotbar.0 with ascension_combat:darius_axe");
            zombie(0.5, 0.6, 900.0f);
            Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON);
        });
        script.add(20, () -> { });
        script.add(4, () -> GalleryShots.command("tick rate " + RATE));
        script.add(2, () -> roll("persona-darius_axe"));
        for (int part = 0; part < 3; part++) {
            script.add(2, () -> onServer(player -> foe(player).ifPresent(zombie -> {
                for (int i = 0; i < 3; i++) {
                    zombie.invulnerableTime = 0;
                    zombie.hurt(player.damageSources().playerAttack(player), 1.0f);
                }
                zombie.invulnerableTime = 0;
                zombie.hurtTime = 0;
            })));
            script.add(20, () -> hit(false));
        }
        script.add(20, () -> cut("persona-darius_axe"));
    }

    private static Optional<Zombie> foe(ServerPlayer player) {
        return player.level().getEntitiesOfClass(Zombie.class, player.getBoundingBox().inflate(6.0)).stream().filter(zombie -> zombie.isAlive() && zombie.getY() > 100.0).findFirst();
    }

    /** A swing at what stands in front: seen on this client, dealt on the server as the player's own. */
    private static void hit(boolean weakly) {
        Minecraft.getInstance().player.swing(InteractionHand.MAIN_HAND);
        onServer(player -> foe(player).ifPresent(zombie -> {
            zombie.invulnerableTime = 0;
            if (weakly) {
                zombie.setHealth(30.0f); // it was given its world's health, and all of it, as it came
            }
            zombie.hurt(player.damageSources().playerAttack(player), weakly ? 1.0f : 8.0f);
        }));
    }

    private static void commands(String... lines) {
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
}
