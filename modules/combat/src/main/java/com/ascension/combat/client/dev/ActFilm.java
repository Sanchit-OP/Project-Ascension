package com.ascension.combat.client.dev;

import com.ascension.combat.api.rune.RunePath;
import com.ascension.combat.client.CombatKeybinds;
import com.ascension.combat.client.ultimate.ClientFinisher;
import com.ascension.combat.client.ultimate.ClientUltimate;
import com.ascension.combat.internal.CombatAttachments;
import com.ascension.combat.internal.dev.StandIn;
import com.ascension.combat.internal.finisher.FinisherChecks;
import com.ascension.combat.internal.finisher.Finishers;
import com.ascension.combat.internal.net.FinishPayload;
import com.ascension.combat.internal.net.UseUltimatePayload;
import com.ascension.combat.internal.rune.RuneConfig;
import com.ascension.combat.internal.rune.RunePage;
import com.ascension.combat.internal.ultimate.UltimateChecks;
import com.ascension.combat.internal.ultimate.Ultimates;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Films of a player who acts (docs/progression/combat-spectacle.md section 12), out in the open on real ground: Last Word and the sword's finisher, once as
 * their own player sees them, with the real key held and let go, and once by somebody who stands near, for which another player is let in ({@link StandIn}). A
 * part of {@link RadianceShots}: the word {@code act-<take>} films one, {@code aimchecks} tries the key without filming.
 */
final class ActFilm {

    private static final int PER_TICK = 3;
    private static final int RATE = 4;
    private static DevScript script;
    /** Where it is played: found once, level grass with nothing on it. */
    private static volatile Vec3 stage;
    private static volatile boolean moved;
    /** How far over the grass it is played, on something that was built there. */
    private static double up;
    /** Pushing the ship along, as hard as it takes to go four blocks a second; 0 when nothing is to move. */
    private static double push;
    private static double wasAt;
    private static int driven;
    /** For pictures, not for a film: larger, fewer, and the other player is dressed as somebody who has come this far. */
    static boolean stills;

    private ActFilm() {
    }

    static void steps(DevScript into, Set<String> words) {
        script = into;
        into.addUntil(() -> {
            commands("fill -16 180 -14 16 196 16 minecraft:air", "gamemode spectator", "weather clear 100000", "gamerule sendCommandFeedback false", "gamerule doMobSpawning false",
                    "gamerule doDaylightCycle false", "gamerule doImmediateRespawn true", "clear @s", "effect give @s minecraft:resistance 1200 4 true", "time set 3200");
            onServer(player -> {
                var plains = player.serverLevel().findClosestBiome3d(biome -> biome.is(Biomes.PLAINS), player.blockPosition().offset(1400, 0, 1400), 6400, 32, 64);
                BlockPos there = plains == null ? player.blockPosition() : plains.getFirst();
                player.teleportTo(player.serverLevel(), there.getX() + 0.5, 110.0, there.getZ() + 0.5, 0.0f, 30.0f);
                moved = true;
            });
            KeyMapping key = key();
            key.setKey(InputConstants.getKey("key.keyboard.g"));
            KeyMapping.resetMapping();
            Minecraft.getInstance().player.getInventory().selected = 0;
        }, () -> moved, 260);
        into.addUntil(() -> onServer(player -> stage = flat(player.serverLevel(), player.blockPosition())), () -> stage != null, 5);
        into.add(100, () -> {
            into.log("the stage is at " + stage);
            commands("tp @s " + stage.x + " " + stage.y + " " + stage.z + " 0 5", "gamemode survival", "kill @e[type=!player,distance=..160]");
            // The meadow is made level, or half of what lies on the ground would be behind its next step.
            commands(box("fill", -12, 0, -8, 12, 10, 22) + " minecraft:air", box("fill", -12, -4, -8, 12, -2, 22) + " minecraft:dirt", box("fill", -12, -1, -8, 12, -1, 22) + " minecraft:grass_block");
            for (int[] tuft : new int[][] {{-3, 3}, {4, 2}, {-5, 8}, {5, 7}, {-7, 12}, {7, 13}, {-4, 17}, {3, 19}, {8, 4}, {-9, 5}, {-10, 15}, {10, 10}, {-2, -4}, {5, -5}}) {
                commands(box("setblock", tuft[0], 0, tuft[1], 0, 0, 0).replaceAll("( -?\\d+){3}$", "") + " minecraft:short_grass");
            }
        });
        if (words.contains("aimchecks")) {
            aimChecks();
        }
        boolean dusk = false;
        for (String word : words.stream().filter(word -> word.startsWith("act-")).sorted((a, b) -> Boolean.compare(a.endsWith("dusk"), b.endsWith("dusk"))).toList()) {
            String[] part = word.split("-"); // act-lastword-own-group-day
            if (part[4].equals("dusk") && !dusk) {
                dusk = true;
                into.add(300, () -> RadianceShots.pack("Ascension"));
            }
            boolean own = part[2].equals("own");
            into.add(2, () -> hand(part[3].equals("left") ? HumanoidArm.LEFT : HumanoidArm.RIGHT));
            if (part[1].equals("nobodysaw") || part[1].equals("holdhere")) {
                atOnce(word.substring(4), own, part[3], part[4].equals("dusk"));
            } else if (part[1].equals("lastword") || part[1].equals("fallingsky")) {
                boolean built = part[3].equals("ship") || part[3].equals("roof") || part[3].equals("sail");
                if (built) {
                    if (part[3].equals("sail")) {
                        lane();
                    }
                    build(!part[3].equals("roof"));
                }
                lastWord(word.substring(4), own, part[3].equals("big"), part[4].equals("dusk"));
                if (built) {
                    into.add(20, () -> {
                        commands("kill @e[type=!player,distance=..160]", box("fill", -9, 0, -7, 9, 6, 21) + " minecraft:air", "sable remove @l");
                        up = 0.0;
                    });
                }
            } else {
                finisher(word.substring(4), part[1], own, part[3].equals("big"), part[4].equals("dusk"));
            }
        }
        into.add(10, () -> {
            hand(HumanoidArm.RIGHT);
            onServer(player -> StandIn.leave());
        });
    }

    private static void hand(HumanoidArm arm) {
        Minecraft.getInstance().options.mainHand().set(arm);
        Minecraft.getInstance().options.broadcastOptions();
    }

    /** Ice to slide a ship along, straight on from the stage. */
    private static void lane() {
        script.add(60, () -> commands(box("fill", -9, 0, -8, 9, 9, 40) + " minecraft:air", box("fill", -9, 0, 41, 9, 9, 100) + " minecraft:air",
                box("fill", -9, -2, -8, 9, -1, 100) + " minecraft:blue_ice"));
    }

    /** Every tick while a ship is to move. */
    static void drive() {
        Minecraft mc = Minecraft.getInstance();
        if (push <= 0.0 || mc.player == null) {
            return;
        }
        double fast = mc.player.getZ() - wasAt;
        wasAt = mc.player.getZ();
        push = Math.clamp(push * (fast < 0.2 ? 1.25 : 0.75), 20.0, 200000.0);
        commands("sable physics impulse @l linear 0 0 " + String.format(Locale.ROOT, "%.1f", push) + " global");
        if (driven++ % 8 == 0) {
            script.log(String.format(Locale.ROOT, "    on the ship: z %.2f, %.2f blocks a tick, y %.2f, pushed with %.0f", wasAt - stage.z, fast, mc.player.getY() - stage.y, push));
        }
    }

    /** Something to stand on or under: a deck that Sable has made a ship of, lying on the grass, or a hall three blocks high. */
    private static void build(boolean ship) {
        script.add(20, () -> commands("kill @e[type=!player,distance=..160]", "gamemode creative", "tp @s " + (stage.x + 14) + " " + (stage.y + 8) + " " + stage.z,
                ship ? box("fill", -6, 2, -5, 6, 2, 18) + " minecraft:spruce_planks" : box("fill", -8, 0, -6, 8, 4, 20) + " minecraft:stone_bricks hollow",
                ship ? box("fill", -6, 3, -5, 6, 3, 18) + " minecraft:spruce_fence outline" : box("fill", 0, 4, -2, 0, 4, 16) + " minecraft:sea_lantern",
                ship ? box("fill", -5, 3, -4, 5, 3, 17) + " minecraft:air" : box("fill", -7, 0, -5, 7, 0, 19) + " minecraft:polished_andesite"));
        if (ship) {
            script.add(100, () -> commands(box("sable assemble area", -6, 2, -5, 6, 3, 18)));
        }
        script.add(10, () -> up = ship ? 3.3 : 1.0);
    }

    private static String box(String command, int x, int y, int z, int toX, int toY, int toZ) {
        BlockPos at = BlockPos.containing(stage);
        return command + " " + (at.getX() + x) + " " + (at.getY() + y) + " " + (at.getZ() + z) + " " + (at.getX() + toX) + " " + (at.getY() + toY) + " " + (at.getZ() + toZ);
    }

    private static KeyMapping key() {
        KeyMapping[] keys = CombatKeybinds.abilityKeys();
        return keys[keys.length - 1];
    }

    private static void press(boolean down) {
        if (down) {
            KeyMapping.click(key().getKey());
        }
        key().setDown(down);
    }

    // --- the place ---

    /** The most level bit of open grass within a hundred blocks. */
    private static Vec3 flat(ServerLevel level, BlockPos near) {
        BlockPos best = near;
        double least = Double.MAX_VALUE;
        for (int x = -112; x <= 112; x += 8) {
            for (int z = -112; z <= 112; z += 8) {
                int low = Integer.MAX_VALUE;
                int high = Integer.MIN_VALUE;
                int bad = 0;
                for (int dx = -9; dx <= 9; dx += 3) {
                    for (int dz = -6; dz <= 18; dz += 3) {
                        BlockPos at = new BlockPos(near.getX() + x + dx, 0, near.getZ() + z + dz);
                        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ());
                        low = Math.min(low, top);
                        high = Math.max(high, top);
                        if (!level.getBlockState(at.atY(top - 1)).is(BlockTags.DIRT)) {
                            bad++;
                        }
                    }
                }
                double cost = (high - low) + bad * 0.8 + Math.sqrt(x * x + z * z) * 0.004;
                if (cost < least) {
                    least = cost;
                    best = new BlockPos(near.getX() + x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, near.getX() + x, near.getZ() + z), near.getZ() + z);
                }
            }
        }
        return new Vec3(best.getX() + 0.5, best.getY(), best.getZ() + 0.5);
    }

    private static double ground(double x, double z) {
        return Minecraft.getInstance().level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z));
    }

    /** A place on the ground, this far to the side of the stage and this far on. */
    private static Vec3 place(double aside, double on) {
        double x = stage.x + aside;
        double z = stage.z + on;
        return new Vec3(x, up > 0.0 ? stage.y + up : ground(x, z), z);
    }

    /** Where a bystander sees both the player and the mark best: near by, on ground as high as theirs, with nothing higher in between. */
    private static Vec3 seat(double far) {
        double[][] seats = {{-6.8, -1.8}, {6.8, -1.8}, {-8.0, -0.5}, {8.0, -0.5}, {-9.0, 1.5}, {9.0, 1.5}, {-7.5, -3.5}, {7.5, -3.5}};
        Vec3 best = null;
        double least = Double.MAX_VALUE;
        for (int i = 0; i < seats.length; i++) {
            Vec3 at = place(seats[i][0], seats[i][1]);
            double cost = Math.abs(at.y - stage.y) + i * 0.05;
            for (double on : new double[] {0.0, far}) {
                for (double t = 0.1; t < 0.95; t += 0.1) {
                    Vec3 between = place(seats[i][0] * (1.0 - t), Math.max(0.0, seats[i][1] * (1.0 - t) + on * t));
                    cost += Math.max(0.0, between.y - at.y) * 2.0;
                }
            }
            if (cost < least) {
                least = cost;
                best = at;
            }
        }
        script.log("    seat " + best + ", in the way " + least);
        return best;
    }

    private static void summon(String type, double aside, double on, float health, boolean still) {
        Vec3 at = place(aside, on);
        commands("summon " + type + " " + at.x + " " + at.y + " " + at.z + " {PersistenceRequired:1b,NoAI:1b,Tags:[\"" + (still ? "still" : "goes") + "\"],Rotation:[180f,0f],"
                + "DeathLootTable:\"minecraft:empty\",ArmorItems:[{},{},{},{id:\"minecraft:" + (stills ? "iron" : "leather") + "_helmet\",count:1}]"
                + (health > 0.0f ? ",Health:" + health + "f,attributes:[{id:\"minecraft:generic.max_health\",base:" + health + "d}]" : "") + "}");
    }

    private static void clear(boolean own, boolean dusk, String weapon, RunePath path) {
        commands("kill @e[type=!player,distance=..160]", "time set " + (dusk ? stills ? 11000 : 12450 : 3200),
                own ? "gamemode survival" : stills ? "gamemode spectator" : "gamemode creative", "clear @s"); // a spectator throws no shadow into the picture
        Minecraft mc = Minecraft.getInstance();
        SpectacleShots.ownEyes();
        if (stills) {
            mc.options.fov().set(70);
        }
        mc.options.hideGui = !own;
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        onServer(player -> {
            RuneConfig.INSTANCE.unlocks.set(RuneConfig.Unlocks.ALL);
            if (player == StandIn.player()) {
                return;
            }
            if (own) {
                StandIn.leave();
            }
            ServerPlayer actor = own ? player : StandIn.join(player.serverLevel(), "Vanguard");
            if (stills && !own) {
                commands("item replace entity Vanguard armor.chest with minecraft:netherite_chestplate", "item replace entity Vanguard armor.legs with minecraft:netherite_leggings",
                        "item replace entity Vanguard armor.feet with minecraft:netherite_boots");
            }
            actor.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(weapon))));
            actor.getData(CombatAttachments.RUNE_PAGE).set(new RunePage(Optional.of(path), Optional.empty(), List.of(), Optional.empty(), List.of(), List.of()));
            actor.setHealth(actor.getMaxHealth());
            UltimateChecks.open(actor, 1600, 0);
            FinisherChecks.rested(actor);
        });
    }

    /** The bystander's place, looking at a spot between the two. */
    private static void watch(Vec3 from, Vec3 at) {
        commands("tp @s " + from.x + " " + from.y + " " + from.z);
        Vec3 way = at.subtract(from.add(0.0, 1.62, 0.0));
        RadianceShots.yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        RadianceShots.pitch = (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
    }

    private static void roll(String name) {
        Minecraft.getInstance().gui.getChat().clearMessages(false);
        Minecraft.getInstance().getToasts().clear();
        Film.roll(name, stills ? 2 : PER_TICK);
        Meter.measure(true);
    }

    private static void cut(String name) {
        Film.cut();
        commands("tick rate 20");
        script.log("--- " + name);
        Meter.report().forEach(line -> script.log("    " + line));
        Meter.measure(false);
    }

    // --- the takes ---

    private static void lastWord(String name, boolean own, boolean big, boolean dusk) {
        boolean sky = name.startsWith("fallingsky");
        String weapon = big ? "minecraft:netherite_sword" : sky ? "ascension_combat:heartwood_of_pallas" : "ascension_combat:darius_axe";
        double far = big ? 9.5 : sky ? 8.5 : 11.5;
        script.add(30, () -> clear(own, dusk, weapon, sky ? RunePath.AETHERWRIGHT : RunePath.VANGUARD));
        script.add(30, () -> {
            if (big) {
                summon("cataclysm:netherite_monstrosity", 0.0, far, 0.0f, true);
            } else {
                double[][] spots = {{0.2, 0.0}, {-1.6, 0.9}, {1.8, 0.7}, {-0.6, 2.1}, {1.1, 2.6}, {-2.4, 2.8}, {2.9, 2.4}};
                for (double[] spot : spots) {
                    summon(spot == spots[3] ? "minecraft:husk" : "minecraft:zombie", spot[0], far + spot[1], spot == spots[1] || spot == spots[4] ? 260.0f : 38.0f, false);
                }
            }
            if (own) {
                commands("tp @s " + stage.x + " " + (stage.y + up) + " " + stage.z + " 24 6");
                RadianceShots.yaw = 24.0f;
                RadianceShots.pitch = 6.0f;
            } else {
                watch(seat(far), place(0.0, far * 0.60).add(0.0, big ? 5.4 : stills ? 4.8 : 4.4, 0.0));
                onServer(player -> {
                    if (player == StandIn.player()) {
                        StandIn.put(stage, 0.0f);
                    }
                });
            }
        });
        script.add(4, () -> commands("tick rate " + RATE));
        script.add(own ? 6 : 4, () -> {
            roll(name);
            push = name.contains("-sail-") ? 200.0 : 0.0;
            driven = 0;
            commands("execute as @e[tag=goes,distance=..60] run data merge entity @s {NoAI:0b}");
        });
        if (own) {
            script.add(8, () -> press(true));
            for (int i = 0; i < 16; i++) {
                float t = (i + 1) / 16.0f;
                script.add(1, () -> {
                    RadianceShots.yaw = 24.0f * (1.0f - t * t * (3.0f - 2.0f * t));
                    RadianceShots.pitch = 6.0f + 7.0f * t;
                });
            }
            script.add(10, () -> script.log("    aiming, camera " + Minecraft.getInstance().options.getCameraType()));
            script.add(100, () -> press(false));
        } else {
            script.add(104, () -> onServer(player -> {
                if (player == StandIn.player()) {
                    Ultimates.tryUse(player, UseUltimatePayload.AT_ONCE);
                }
            }));
        }
        script.add(6, () -> {
            push = 0.0;
            cut(name);
            script.log("    camera after: " + Minecraft.getInstance().options.getCameraType() + ", ready: " + ClientUltimate.isReady());
        });
    }

    /** Those that need no aiming. */
    private static void atOnce(String name, boolean own, String who, boolean dusk) {
        boolean big = who.equals("big");
        boolean hold = name.startsWith("holdhere");
        String weapon = hold ? "ascension_combat:divine_sunderer" : own ? big ? "ascension_combat:wraithblade" : "ascension_combat:darken_blade" : "minecraft:netherite_sword";
        script.add(30, () -> clear(own, dusk, weapon, hold ? RunePath.BULWARK : RunePath.REAVER));
        script.add(30, () -> {
            if (big) {
                summon("cataclysm:netherite_monstrosity", 0.0, 6.5, 0.0f, true);
            } else if (who.equals("one")) {
                summon("minecraft:zombie", 0.0, 4.0, 400.0f, false);
            } else {
                double[][] spots = hold ? new double[][] {{-1.2, 2.4}, {3.4, 6.0}, {-0.4, 7.4}, {-5.8, 4.6}, {6.6, 2.2}, {-7.0, -1.5}, {1.9, 8.6}}
                        : new double[][] {{-1.9, 3.3}, {1.7, 3.9}, {-0.2, 5.2}, {-2.9, 6.4}, {2.6, 6.6}};
                for (double[] spot : spots) {
                    summon(spot == spots[2] ? "minecraft:husk" : spot == spots[4] ? "minecraft:vindicator" : "minecraft:zombie", spot[0], spot[1], spot == spots[1] ? 260.0f : 30.0f, false);
                }
            }
            if (own) {
                commands("tp @s " + stage.x + " " + (stage.y + up) + " " + stage.z + " 8 6");
                RadianceShots.yaw = 8.0f;
                RadianceShots.pitch = 6.0f;
            } else {
                watch(place(-7.4, 3.0), place(0.0, 4.4).add(0.0, 1.0, 0.0));
                onServer(player -> {
                    if (player == StandIn.player()) {
                        StandIn.put(stage, 0.0f);
                    }
                });
            }
        });
        script.add(4, () -> commands("tick rate " + RATE));
        script.add(own ? 10 : 8, () -> {
            roll(name);
            if (hold) {
                commands("execute as @e[tag=goes,distance=..60] run data merge entity @s {NoAI:0b}");
            }
        });
        script.add(own ? 2 : 0, () -> {
            if (own) {
                press(true);
            }
        });
        script.add(32, () -> {
            if (own) {
                press(false);
            }
            onServer(player -> {
                if (player == StandIn.player()) {
                    Ultimates.tryUse(player, UseUltimatePayload.AT_ONCE);
                }
            });
        });
        script.add(hold ? 82 : 46, () -> {
            if (own && !hold) {
                RadianceShots.yaw = 180.0f; // as the server has turned them: the script holds their head
                RadianceShots.pitch = 0.0f;
            }
        });
        script.add(6, () -> {
            cut(name);
            script.log("    camera after: " + Minecraft.getInstance().options.getCameraType() + ", ready: " + ClientUltimate.isReady());
            onServer(player -> {
                ServerPlayer actor = own ? player : StandIn.player();
                if (player == actor) {
                    StringBuilder left = new StringBuilder(String.format(Locale.ROOT, "    they stand %.1f on, %.1f aside; health left:", actor.getZ() - stage.z, actor.getX() - stage.x));
                    actor.level().getEntitiesOfClass(Mob.class, actor.getBoundingBox().inflate(20.0)).forEach(mob -> left.append(String.format(Locale.ROOT, " %.0f/%.0f", mob.getHealth(), mob.getMaxHealth())));
                    script.log(left.toString());
                }
            });
        });
    }

    private static void finisher(String name, String kind, boolean own, boolean big, boolean dusk) {
        String weapon = switch (kind) {
            case "axe" -> "ascension_combat:darius_axe";
            case "mace" -> "minecraft:mace";
            case "bow" -> "ascension_combat:mortal_reminder";
            case "spear" -> "ascension_combat:spear_of_shojin";
            case "sickle" -> "ascension_combat:endless_hunger";
            default -> own ? "minecraft:netherite_sword" : "ascension_combat:veigos_blade";
        };
        double away = kind.equals("bow") ? 4.6 : big ? 3.2 : 2.2;
        RunePath path = own ? RunePath.REAVER : RunePath.VANGUARD;
        script.add(30, () -> clear(own, dusk, weapon, path));
        script.add(30, () -> {
            summon(big ? "minecraft:ravager" : "minecraft:zombie", 0.0, away, 30.0f, true);
            summon("minecraft:zombie", 2.6, 7.5, 30.0f, true);
            if (own) {
                commands("tp @s " + stage.x + " " + stage.y + " " + stage.z + " 0 6");
                RadianceShots.yaw = 0.0f;
                RadianceShots.pitch = 6.0f;
            } else {
                if (stills) {
                    Minecraft.getInstance().options.fov().set(48);
                }
                watch(stills ? place(-4.4, 3.6) : place(-4.6, 2.4), place(0.0, stills ? 1.7 : 2.3).add(0.0, stills ? 1.2 : 1.1, 0.0));
                onServer(player -> {
                    if (player == StandIn.player()) {
                        StandIn.put(stage, 0.0f);
                    }
                });
            }
        });
        script.add(4, () -> commands("tick rate " + RATE));
        script.add(4, () -> roll(name));
        script.add(14, () -> onServer(player -> {
            if (own || player == StandIn.player()) {
                nearest(player, 6.0).ifPresent(mob -> {
                    mob.setHealth(3.0f);
                    mob.invulnerableTime = 0;
                    mob.hurt(player.damageSources().generic(), 1.0f);
                });
            }
        }));
        script.add(78, () -> {
            if (kind.equals("bow") || kind.equals("sickle")) {
                // It looks up, or walks on: that takes one with a mind of its own.
                commands("execute as @e[tag=still,distance=..6,sort=nearest,limit=1] run data merge entity @s {NoAI:0b}");
            }
            if (own) {
                Minecraft mc = Minecraft.getInstance();
                int aimed = ClientFinisher.aimedAt(mc.player, mc.level);
                script.log("    aimed at " + aimed);
                PacketDistributor.sendToServer(new FinishPayload(aimed));
            } else {
                onServer(player -> {
                    if (player == StandIn.player()) {
                        nearest(player, 6.0).ifPresent(mob -> script.log("    finishing: " + Finishers.tryFinish(player, mob.getId())));
                    }
                });
            }
        });
        script.add(6, () -> cut(name));
    }

    // --- the key ---

    private static void expect(String what, boolean so) {
        script.log("--- " + (so ? "ok   " : "FAIL ") + what);
    }

    private static void aimChecks() {
        Minecraft mc = Minecraft.getInstance();
        script.add(40, () -> {
            clear(true, false, "minecraft:diamond_sword", RunePath.VANGUARD);
            commands("tp @s " + stage.x + " " + stage.y + " " + stage.z + " 0 6");
            RadianceShots.yaw = 0.0f;
            RadianceShots.pitch = 12.0f;
        });
        script.add(12, () -> press(true));
        script.add(3, () -> expect("held with nobody there: the view is drawn back", mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK && ClientUltimate.isReady()));
        script.add(24, () -> press(false));
        script.add(3, () -> expect("let go with nobody there: nothing is spent and the view is back", mc.options.getCameraType() == CameraType.FIRST_PERSON && ClientUltimate.isReady()));
        script.add(20, () -> summon("minecraft:husk", 0.0, 7.0, 300.0f, true));
        script.add(14, () -> press(true));
        script.add(3, () -> KeyMapping.click(mc.options.keyUse.getKey()));
        script.add(16, () -> expect("a right click lets it be while the key is still down", ClientUltimate.isReady()));
        script.add(8, () -> press(false));
        script.add(3, () -> expect("and letting go afterwards does nothing", ClientUltimate.isReady() && mc.options.getCameraType() == CameraType.FIRST_PERSON));
        script.add(14, () -> press(true));
        script.add(14, () -> {
            mc.keyboardHandler.keyPress(mc.getWindow().getWindow(), GLFW.GLFW_KEY_ESCAPE, 1, GLFW.GLFW_PRESS, 0);
            expect("Escape opens no menu", mc.screen == null || !mc.isWindowActive());
        });
        script.add(4, () -> press(false));
        script.add(10, () -> expect("and spends nothing", ClientUltimate.isReady()));
        script.add(3, () -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        script.add(12, () -> press(true));
        script.add(6, () -> expect("from the front view it aims from behind", mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK));
        script.add(75, () -> press(false));
        script.add(3, () -> {
            expect("let go over somebody: used", !ClientUltimate.isReady());
            expect("and the view is the front one again", mc.options.getCameraType() == CameraType.THIRD_PERSON_FRONT);
            onServer(player -> nearest(player, 14.0).ifPresent(mob -> expect("it was hit (" + String.format(Locale.ROOT, "%.0f of %.0f", mob.getHealth(), mob.getMaxHealth()) + ")",
                    mob.getHealth() < mob.getMaxHealth())));
            onServer(player -> UltimateChecks.open(player, 1600, 0));
        });
        script.add(10, () -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        script.add(2, () -> press(true));
        script.add(80, () -> press(false));
        script.add(3, () -> expect("a short tap uses it at once", !ClientUltimate.isReady() && mc.options.getCameraType() == CameraType.FIRST_PERSON));
    }

    private static Optional<Mob> nearest(ServerPlayer player, double reach) {
        return player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(reach)).stream().min(java.util.Comparator.comparingDouble(player::distanceToSqr));
    }

    private static void commands(String... lines) {
        for (String line : lines) {
            GalleryShots.command(line);
        }
    }

    private static void onServer(Consumer<ServerPlayer> act) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        if (server != null) {
            server.execute(() -> List.copyOf(server.getPlayerList().getPlayers()).forEach(act));
        }
    }
}
