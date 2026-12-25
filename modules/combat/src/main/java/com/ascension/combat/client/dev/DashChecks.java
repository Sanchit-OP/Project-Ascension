package com.ascension.combat.client.dev;

import com.ascension.combat.client.ClientAbilityCooldowns;
import com.ascension.combat.internal.net.AbilityKey;
import com.ascension.combat.internal.net.AbilitySlot;
import com.ascension.combat.internal.net.ActivateAbilityPayload;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The dash, tried by a real client: into a wall, up a slab, over an edge, falling, gliding, from a boat. Armed by {@code dash-checks.txt} in the game
 * folder, which may name a server and a delay in milliseconds each way ("localhost 100"); the player must be an operator there. Prints one line for each
 * check, and closes the game.
 */
public final class DashChecks {

    private static final DevScript SCRIPT = new DevScript("dash-checks");
    /** The part of a connection that holds everything back a while. */
    static final String LATE = "ascension_dev_delay";
    private static final int FLOOR = 180;
    private static final double X = 300.5;
    private static final double Z = 0.5;
    private static final int COOLDOWN = 175;

    private static final List<Vec3> PATH = new ArrayList<>();
    private static boolean recording;
    private static float yaw;
    private static int failures;
    private static int checks;
    private static float control;
    private static double speedBefore;

    private DashChecks() {
    }

    public static void register(IEventBus bus) {
        Path file = FMLPaths.GAMEDIR.get().resolve("dash-checks.txt");
        String[] words = {};
        try {
            words = Files.exists(file) ? Files.readString(file).strip().split("\\s+") : words;
        } catch (java.io.IOException e) {
            return;
        }
        if (!DevScript.armed("dash-checks.txt")) {
            return;
        }
        if (words.length > 0 && !words[0].isEmpty()) {
            SCRIPT.connectTo(words[0]);
        }
        int delay = words.length > 1 ? Integer.parseInt(words[1]) : 0;
        script(delay);
        bus.addListener((ClientTickEvent.Post event) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && !SCRIPT.idle()) {
                if (mc.screen != null) {
                    mc.setScreen(null);
                }
                mc.mouseHandler.releaseMouse();
                mc.player.setYRot(yaw);
                mc.player.setXRot(4.0f);
                if (recording) {
                    PATH.add(mc.player.position());
                }
            }
            SCRIPT.tick(mc);
        });
    }

    private static void script(int delay) {
        add(100, () -> {
            Minecraft.getInstance().options.pauseOnLostFocus = false;
            if (delay > 0) {
                slowDown(delay);
            }
            for (String line : new String[] {"gamerule doMobSpawning false", "gamerule keepInventory true", "gamerule naturalRegeneration false", "gamemode creative",
                "difficulty normal", "time set 2500", "weather clear", "clear @s", "tp @s " + X + " " + (FLOOR + 1) + " " + Z + " 0 0"}) {
                command(line);
            }
        });
        add(120, () -> { });
        add(60, () -> {
            command("fill 290 " + (FLOOR - 12) + " -6 311 " + (FLOOR + 6) + " 24 minecraft:air");
            command("fill 290 " + FLOOR + " -6 311 " + FLOOR + " 24 minecraft:stone");
            command("fill 290 " + (FLOOR - 12) + " -6 311 " + (FLOOR - 12) + " 24 minecraft:stone");
        });
        add(20, () -> {
            command("gamemode survival");
            command("item replace entity @s hotbar.0 with ascension_combat:galeforce");
            command("item replace entity @s hotbar.8 with minecraft:arrow 64");
            Minecraft.getInstance().player.getInventory().selected = 0;
        });

        run("flat ground", "", () -> { }, path -> {
            double far = far(path);
            check("goes about six blocks: " + round(far), far > 5.4 && far < 7.2);
            long steps = steps(path).stream().filter(step -> step > 0.4).count();
            check("over several ticks, seen on the way: " + round(steps(path)), steps >= 4 && steps(path).stream().allMatch(step -> step < 2.0));
            check("and is not pulled back by the server: ends where it was at " + round(path.get(path.size() - 1).z), Math.abs(path.get(path.size() - 1).z - max(path)) < 0.3);
        });
        run("a wall three blocks off", "fill 299 " + (FLOOR + 1) + " 4 302 " + (FLOOR + 3) + " 4 minecraft:stone", () -> { },
                path -> check("stops in front of it: " + round(far(path)), far(path) > 2.8 && far(path) < 3.3));
        run("a step one block high", "fill 299 " + (FLOOR + 1) + " 4 302 " + (FLOOR + 1) + " 4 minecraft:stone", () -> { },
                path -> check("stops in front of it: " + round(far(path)), far(path) > 2.8 && far(path) < 3.3));
        run("a slab", "fill 299 " + (FLOOR + 1) + " 4 302 " + (FLOOR + 1) + " 12 minecraft:stone_slab", () -> { },
                path -> check("walks up it and goes on: " + round(far(path)) + ", up " + round(last(path).y - path.get(0).y),
                        far(path) > 5.2 && Math.abs(last(path).y - path.get(0).y - 0.5) < 0.05));
        for (String[] shut : new String[][] {{"a fence", "oak_fence"}, {"a shut fence gate", "oak_fence_gate"}, {"a cobblestone wall", "cobblestone_wall"}}) {
            run(shut[0], "fill 299 " + (FLOOR + 1) + " 4 302 " + (FLOOR + 1) + " 4 minecraft:" + shut[1], () -> { },
                    path -> check("stops in front of it: " + round(far(path)), far(path) > 2.8 && far(path) < 3.7));
        }
        run("a shut door", "fill 299 " + (FLOOR + 1) + " 4 302 " + (FLOOR + 3) + " 4 minecraft:stone", () -> {
            command("setblock 300 " + (FLOOR + 1) + " 4 minecraft:oak_door[half=lower,facing=north]");
            command("setblock 300 " + (FLOOR + 2) + " 4 minecraft:oak_door[half=upper,facing=north]");
        }, path -> check("stops in front of it, unhurt, and it stays shut: " + round(far(path)), far(path) > 2.8 && far(path) < 4.2
                && player().getHealth() >= player().getMaxHealth()));
        run("water two blocks deep", "fill 298 " + (FLOOR - 2) + " 1 303 " + FLOOR + " 25 minecraft:stone", () -> command("fill 299 " + (FLOOR - 1) + " 2 302 " + FLOOR
                + " 24 minecraft:water"), path -> {
                    check("is not slowed by it: " + round(far(path)) + ", down " + round(path.get(0).y - last(path).y), far(path) > 5.0);
                    command("fill 298 " + (FLOOR - 2) + " 1 303 " + (FLOOR - 1) + " 25 minecraft:air");
                });
        run("a cobweb", "setblock 300 " + (FLOOR + 1) + " 3 minecraft:cobweb", () -> { }, path -> check("is caught in it: " + round(far(path)), far(path) > 1.5 && far(path) < 4.5));
        run("a zombie in the way", "", () -> command("summon minecraft:zombie " + X + " " + (FLOOR + 1) + " " + (Z + 3.0) + " {NoAI:1b,Silent:1b,PersistenceRequired:1b}"), path -> {
            check("goes through it, as a walk does: " + round(far(path)), far(path) > 5.0);
            command("kill @e[type=minecraft:zombie,distance=..30]");
        });
        // A wall across the way at an angle, built as a stair of blocks would catch at every one; so the player turns instead, and the wall is straight.
        for (int[] turn : new int[][] {{30, 1}, {75, 0}}) {
            run("a wall met at " + turn[0] + " degrees from straight along it", "fill 302 " + (FLOOR + 1) + " -6 302 " + (FLOOR + 3) + " 24 minecraft:stone", () -> yaw = -turn[0],
                    path -> {
                        yaw = 0.0f;
                        double along = last(path).z - path.get(0).z;
                        double most = 6.0 * Math.cos(Math.toRadians(turn[0]));
                        check((turn[1] == 1 ? "slides on along it: " : "stops at it: ") + round(along) + " of " + round(most) + " along the wall",
                                turn[1] == 1 ? along > most * 0.85 : along < most * 0.85);
                    });
        }
        run("sneaking, an edge two blocks off", "fill 290 " + FLOOR + " 3 311 " + FLOOR + " 24 minecraft:air",
                () -> Minecraft.getInstance().options.keyShift.setDown(true),
                path -> {
                    Minecraft.getInstance().options.keyShift.setDown(false);
                    check("stops at the edge as sneaking does: " + round(far(path)) + ", down " + round(path.get(0).y - last(path).y), Math.abs(path.get(0).y - last(path).y) < 0.05);
                });
        run("over an edge", "fill 290 " + FLOOR + " 3 311 " + FLOOR + " 24 minecraft:air", () -> { },
                path -> {
                    control = player().getMaxHealth() - player().getHealth();
                    check("falls the twelve blocks and is hurt by it: " + round(control), last(path).y < FLOOR - 9 && control > 0.0f);
                });

        // The same fall twice, with and without a dash in the middle of it.
        for (boolean dashing : new boolean[] {false, true}) {
            add(30, () -> {
                command("effect give @s minecraft:instant_health 1 10 true");
                command("fill 290 " + FLOOR + " -6 311 " + FLOOR + " 24 minecraft:stone");
                command("tp @s " + X + " " + (FLOOR + 1) + " " + Z);
            });
            add(12, () -> command("tp @s " + X + " " + (FLOOR + 14) + " " + Z));
            add(50 + (dashing ? COOLDOWN : 0), () -> {
                if (dashing) {
                    dash(AbilitySlot.HELD);
                }
            });
            add(0, () -> {
                float hurt = player().getMaxHealth() - player().getHealth();
                if (dashing) {
                    check("a dash in the middle of a fall saves nobody: " + round(hurt) + " against " + round(control), hurt > control - 1.1f && far() > 4.5);
                } else {
                    control = hurt;
                }
            });
        }

        // Gliding: carried forward, and no faster afterwards.
        add(30, () -> {
            command("effect give @s minecraft:instant_health 1 10 true");
            command("item replace entity @s armor.chest with minecraft:elytra");
            command("tp @s " + X + " " + (FLOOR + 60) + " " + (Z - 40));
        });
        add(24, () -> {
            player().tryToStartFallFlying();
            player().connection.send(new ServerboundPlayerCommandPacket(player(), ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
        });
        add(0, () -> {
            speedBefore = Math.hypot(player().getDeltaMovement().x, player().getDeltaMovement().z);
            check("is gliding", player().isFallFlying());
            start();
            dash(AbilitySlot.HELD);
        });
        add(16, () -> { });
        add(0, () -> {
            double after = Math.hypot(player().getDeltaMovement().x, player().getDeltaMovement().z);
            double top = steps(PATH).stream().mapToDouble(step -> step).max().orElse(0.0);
            check("gliding: carried forward, " + round(top) + " in the quickest tick; speed " + round(speedBefore) + " before and " + round(after) + " after",
                    player().isFallFlying() && top > speedBefore + 0.9 && after < speedBefore + 0.35);
            recording = false;
        });
        add(COOLDOWN, () -> {
            command("tp @s " + X + " " + (FLOOR + 1) + " " + Z);
            command("item replace entity @s armor.chest with minecraft:air");
        });

        // From a boat: nothing, and the cooldown is not spent.
        add(20, () -> command("summon minecraft:boat " + X + " " + (FLOOR + 1) + " " + Z));
        add(30, () -> command("ride @s mount @e[type=minecraft:boat,sort=nearest,limit=1]"));
        add(0, () -> {
            check("sits in a boat", player().isPassenger());
            start();
            dash(AbilitySlot.HELD);
        });
        add(25, () -> { });
        add(20, () -> {
            check("no dash from a boat, and no cooldown for it: " + round(far()),
                    far() < 0.2 && ClientAbilityCooldowns.fractionRemaining(AbilityKey.GALEFORCE, player().level().getGameTime()) <= 0.0f);
            recording = false;
            command("ride @s dismount");
            command("kill @e[type=minecraft:boat,distance=..20]");
        });

        // Rocketbelt, and a paraglider in the hand.
        add(10, () -> {
            command("item replace entity @s armor.legs with ascension_combat:rocketbelt");
            command("item replace entity @s hotbar.0 with paraglider:paraglider");
            command("tp @s " + X + " " + (FLOOR + 40) + " " + Z);
        });
        add(20, () -> { });
        add(0, () -> {
            start();
            dash(AbilitySlot.LEGS);
        });
        add(14, () -> { });
        add(0, () -> {
            double sunk = PATH.get(0).y - last(PATH).y;
            check("Rocketbelt under a paraglider: " + round(far()) + " forward, " + round(sunk) + " down", far() > 5.0 && sunk < 6.0);
            recording = false;
        });

        // What it looks like, from the side.
        for (AbilitySlot slot : new AbilitySlot[] {AbilitySlot.HELD, AbilitySlot.LEGS}) {
            add(20, () -> {
                command("item replace entity @s hotbar.0 with ascension_combat:galeforce");
                command("tp @s " + X + " " + (FLOOR + 1) + " " + Z);
            });
            add(slot == AbilitySlot.LEGS ? 300 : COOLDOWN, () -> { });
            add(6, () -> SpectacleShots.lookAt(new Vec3(X - 6.5, FLOOR + 3.4, Z + 3.0), new Vec3(X, FLOOR + 1.8, Z + 3.0)));
            add(0, () -> dash(slot));
            for (int i = 0; i < 16; i++) {
                String name = "dash-" + slot.id() + "-" + (i < 10 ? "0" : "") + i;
                add(0, () -> Screenshot.grab(Minecraft.getInstance().gameDirectory, name + ".png", Minecraft.getInstance().getMainRenderTarget(), message -> { }));
            }
            add(20, SpectacleShots::ownEyes);
        }
        add(20, () -> SCRIPT.log("RESULT: " + checks + " checks, " + failures + " failures"));
        add(20, () -> Minecraft.getInstance().stop());
    }

    /** One dash from the same spot, on ground laid anew, with one thing built in the way. */
    private static void run(String name, String built, Runnable first, Consumer<List<Vec3>> judge) {
        add(10, () -> {
            command("effect give @s minecraft:instant_health 1 10 true");
            command("fill 290 " + (FLOOR + 1) + " -6 311 " + (FLOOR + 6) + " 24 minecraft:air");
            command("fill 290 " + FLOOR + " -6 311 " + FLOOR + " 24 minecraft:stone");
            command("tp @s " + X + " " + (FLOOR + 1) + " " + Z);
            if (!built.isEmpty()) {
                command(built);
            }
        });
        add(30, first);
        add(0, () -> {
            start();
            dash(AbilitySlot.HELD);
        });
        add(55, () -> { });
        add(COOLDOWN - 55, () -> {
            recording = false;
            SCRIPT.log("--- " + name);
            judge.accept(PATH);
        });
    }

    private static void start() {
        PATH.clear();
        PATH.add(player().position());
        recording = true;
    }

    private static void dash(AbilitySlot slot) {
        if (!recording) {
            start();
        }
        PacketDistributor.sendToServer(new ActivateAbilityPayload(slot));
    }

    /** Everything to and from the server arrives {@code milliseconds} late, as it does for somebody far from it. */
    static void slowDown(int milliseconds) {
        Minecraft.getInstance().getConnection().getConnection().channel().pipeline().addBefore("packet_handler", LATE, new ChannelDuplexHandler() {
            @Override
            public void channelRead(ChannelHandlerContext context, Object message) {
                context.executor().schedule(() -> context.fireChannelRead(message), milliseconds, TimeUnit.MILLISECONDS);
            }

            @Override
            public void write(ChannelHandlerContext context, Object message, ChannelPromise promise) {
                context.executor().schedule(() -> context.writeAndFlush(message, promise), milliseconds, TimeUnit.MILLISECONDS);
            }
        });
        SCRIPT.log("everything " + milliseconds + " ms late each way");
    }

    private static LocalPlayer player() {
        return Minecraft.getInstance().player;
    }

    private static double far() {
        return far(PATH);
    }

    /** How far forward (towards +z) of the start, at the furthest. */
    private static double far(List<Vec3> path) {
        return max(path) - path.get(0).z;
    }

    private static double max(List<Vec3> path) {
        return path.stream().mapToDouble(at -> at.z).max().orElse(0.0);
    }

    private static Vec3 last(List<Vec3> path) {
        return path.get(path.size() - 1);
    }

    private static List<Double> steps(List<Vec3> path) {
        List<Double> steps = new ArrayList<>();
        for (int i = 1; i < path.size(); i++) {
            double step = path.get(i).z - path.get(i - 1).z;
            if (step > 0.02) {
                steps.add(step);
            }
        }
        return steps;
    }

    private static String round(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static String round(List<Double> values) {
        return values.stream().map(DashChecks::round).toList().toString();
    }

    private static void check(String what, boolean holds) {
        checks++;
        if (!holds) {
            failures++;
        }
        SCRIPT.log((holds ? "PASS " : "FAIL ") + what);
    }

    private static void command(String text) {
        GalleryShots.command(text);
    }

    private static void add(int waitAfter, Runnable action) {
        SCRIPT.add(waitAfter, action);
    }
}
