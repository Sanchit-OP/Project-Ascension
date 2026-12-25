package com.ascension.combat.client.dev;

import com.ascension.combat.client.spectacle.HeartwoodDraw;
import com.ascension.combat.internal.CombatAttachments;
import com.ascension.combat.internal.CombatContent;
import com.ascension.combat.internal.net.AbilitySlot;
import com.ascension.combat.internal.net.ActivateAbilityPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Pictures of gold light and of what is worn, taken by the game itself: dormant unless one of its trigger files is in the game directory.
 * {@code glow-shots.txt} takes dropped legendaries in every look and stasis from outside and from inside, by day, by night and in a cave, with shaders
 * off, with Complementary and with our own pack if it is there; {@code worn-shots.txt} takes the player in every worn legendary, front and back. Each
 * word in a trigger file leaves the others out: {@code drops}, {@code stasis}, {@code wing}, {@code lifeline}, {@code shaders}, {@code cost}; and for
 * {@code worn-shots.txt} {@code holding} (Sterak's gauntlet with things in its hand), {@code sounds} ({@link BowSounds}) and {@code film} ({@link Film}: the
 * dash and a whole stasis; {@code filmdash} for the dash alone).
 *
 * <p>Stasis is real: the ability's own packet starts it, and Guardian's Wing is woken by a killing blow. Files: {@code screenshots/glow-<pack>-*.png}.
 */
public final class RadianceShots {

    private static final DevScript SCRIPT = new DevScript("radiance-shots");
    private static final int FLOOR = 180;
    private static final Vec3 PLAYER = new Vec3(0.5, FLOOR + 1, 0.5);
    private static final Vec3 DROP = new Vec3(0.5, FLOOR + 1, 9.5);
    /** The middle of the cave's floor. */
    private static final Vec3 CAVE = new Vec3(48.5, FLOOR + 1, 8.5);
    private static final String COMPLEMENTARY = "ComplementaryReimagined_r5.9.3.zip";
    private static final String[] SETS = {"protean_mask gargoyle_stoneplate collectors_pants mercury_treads", "edge_of_night guardian_wing unending_despair berserkers_greaves"};
    private static final List<String> WORN = List.of("protean_mask", "edge_of_night", "gargoyle_stoneplate", "guardian_wing", "rocketbelt", "collectors_pants",
            "unending_despair", "mercury_treads", "ninja_tabi", "swifty", "berserkers_greaves", "wizards_agony", "tasted_blood", "zonias_hourglass", "steraks_harness");

    private static final String[] ICONS = ("heartwood_of_pallas galeforce mortal_reminder divine_sunderer ragefang endless_hunger wraithblade darken_blade veigos_blade "
            + "darius_axe spear_of_shojin protean_mask edge_of_night gargoyle_stoneplate guardian_wing rocketbelt collectors_pants unending_despair "
            + "mercury_treads ninja_tabi swifty berserkers_greaves wizards_agony tasted_blood zonias_hourglass steraks_harness").split(" ");

    private static String mode = "off";
    static float yaw;
    static float pitch = 4.0f;
    private static final it.unimi.dsi.fastutil.longs.LongArrayList FRAMES = new it.unimi.dsi.fastutil.longs.LongArrayList();
    private static long lastFrame;

    private RadianceShots() {
    }

    public static void register(IEventBus bus) {
        java.nio.file.Path folder = net.neoforged.fml.loading.FMLPaths.GAMEDIR.get();
        Set<String> glow = words(folder.resolve("glow-shots.txt"));
        Set<String> worn = words(folder.resolve("worn-shots.txt"));
        boolean glowing = DevScript.armed("glow-shots.txt");
        boolean wearing = DevScript.armed("worn-shots.txt");
        if (!glowing && !wearing) {
            return;
        }
        stage();
        if (glowing) {
            glow(glow);
        }
        if (wearing) {
            boolean asked = false;
            if (worn.contains("sounds")) {
                BowSounds.steps(SCRIPT, bus);
                asked = true;
            }
            if (worn.contains("holding")) {
                holding();
                asked = true;
            }
            if (worn.contains("dashfilm")) {
                add(5, () -> filmSize(worn.contains("stills")));
                DashFilm.steps(SCRIPT, bus, worn.contains("dashfilm-short"));
                asked = true;
            }
            if (worn.contains("film-on")) {
                // The films after this word are taken through our own shader pack.
                add(300, () -> pack("Ascension"));
            }
            if (worn.contains("lingerfilm") || worn.contains("lingerboss")) {
                add(5, () -> filmSize(worn.contains("stills")));
                LingeringFilm.steps(SCRIPT, worn.contains("lingerboss"));
                asked = true;
            }
            if (worn.stream().anyMatch(word -> word.startsWith("enchantfilm"))) {
                add(5, () -> filmSize(worn.contains("stills")));
                EnchantFilm.steps(SCRIPT, worn);
                asked = true;
            }
            if (worn.contains("runefilm")) {
                add(5, () -> filmSize(worn.contains("stills")));
                RuneFilm.steps(SCRIPT);
                asked = true;
            }
            if (worn.stream().anyMatch(word -> word.startsWith("act-") || word.equals("aimchecks"))) {
                add(5, () -> filmSize(worn.contains("stills")));
                ActFilm.steps(SCRIPT, worn);
                asked = true;
            }
            if (worn.stream().anyMatch(word -> word.startsWith("ultimate"))) {
                add(5, () -> filmSize(worn.contains("stills")));
                UltimateFilm.steps(SCRIPT, worn);
                asked = true;
            }
            if (worn.contains("finisherfilm") || worn.stream().anyMatch(word -> word.startsWith("personafilm"))) {
                add(5, () -> filmSize(worn.contains("stills")));
                PersonaFilm.steps(SCRIPT, worn);
                asked = true;
            }
            bus.addListener((net.neoforged.neoforge.client.event.sound.PlaySoundEvent event) -> {
                String heard = Film.heard(event);
                if (heard != null) {
                    SCRIPT.log(heard);
                }
            });
            if (worn.contains("film") || worn.contains("filmdash")) {
                film(worn.contains("filmdash"));
                asked = true;
            }
            if (!asked) {
                worn(worn.contains("pairs"), worn.contains("relics"));
            }
        }
        add(40, () -> {
            HeartwoodDraw.showClassic(false);
            pack("off");
            if (!worn.contains("stay")) {
                Minecraft.getInstance().stop();
            }
        });
        if (worn.contains("hidden")) {
            // The game draws just the same with its window hidden, and is in nobody's way.
            bus.addListener((net.neoforged.neoforge.client.event.ScreenEvent.Opening event) -> GLFW.glfwHideWindow(Minecraft.getInstance().getWindow().getWindow()));
        }
        bus.addListener((ClientTickEvent.Post event) -> {
            Minecraft mc = Minecraft.getInstance();
            Film.tick();
            if (mc.player != null && !SCRIPT.idle()) {
                if (mc.screen != null) {
                    mc.setScreen(null);
                }
                mc.mouseHandler.releaseMouse();
                ActFilm.drive();
                mc.player.setYRot(yaw);
                mc.player.setXRot(pitch);
                if (mc.getCameraEntity() != mc.player) {
                    mc.options.setCameraType(CameraType.FIRST_PERSON); // the stand-in is the camera; stasis would step back from it
                }
            }
            SCRIPT.tick(mc);
        });
        bus.addListener((RenderFrameEvent.Post event) -> {
            long now = System.nanoTime();
            FRAMES.add(now - lastFrame);
            lastFrame = now;
            Film.frame();
        });
    }

    /** Whether films are still to be taken, for a script that waits for them. */
    static boolean busy() {
        return !SCRIPT.idle();
    }

    /** With the word {@code stills} the films are as large as the pictures on the pack's page, one of which is then picked out of them. */
    private static void filmSize(boolean stills) {
        ActFilm.stills = stills;
        GLFW.glfwSetWindowSize(Minecraft.getInstance().getWindow().getWindow(), stills ? 1920 : 1280, stills ? 1080 : 720);
    }

    private static Set<String> words(java.nio.file.Path file) {
        try {
            return Set.of(java.nio.file.Files.readString(file).strip().split("\\s+"));
        } catch (java.io.IOException | IllegalArgumentException e) {
            return Set.of();
        }
    }

    private static void stage() {
        add(100, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.pauseOnLostFocus = false;
            GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 1600, 900);
            pack("off");
            for (String line : new String[] {"gamemode creative", "gamerule doMobSpawning false", "gamerule doDaylightCycle false", "gamerule doWeatherCycle false",
                "gamerule keepInventory true", "weather clear", "time set 2500", "difficulty normal", "effect clear @s"}) {
                GalleryShots.command(line);
            }
            GalleryShots.command("execute in minecraft:overworld run tp @s " + PLAYER.x + " " + (PLAYER.y + 1) + " " + PLAYER.z + " 0 0");
        });
        add(160, () -> { });
        add(60, () -> {
            GalleryShots.command("fill -16 " + FLOOR + " -14 16 " + FLOOR + " 30 minecraft:grass_block");
            GalleryShots.command("fill -16 " + (FLOOR + 1) + " -14 16 " + (FLOOR + 12) + " 30 minecraft:air");
            // Something for the light to fall on: a ruin's corner, a log, a step, a flower.
            GalleryShots.command("fill -3 " + (FLOOR + 1) + " 12 -1 " + (FLOOR + 2) + " 12 minecraft:stone_bricks");
            GalleryShots.command("fill 3 " + (FLOOR + 1) + " 10 3 " + (FLOOR + 3) + " 10 minecraft:oak_log");
            GalleryShots.command("setblock 2 " + (FLOOR + 1) + " 11 minecraft:mossy_cobblestone");
            GalleryShots.command("setblock -1 " + (FLOOR + 1) + " 11 minecraft:stone_brick_stairs[facing=south]");
            GalleryShots.command("setblock -2 " + (FLOOR + 1) + " 9 minecraft:poppy");
            GalleryShots.command("setblock 2 " + (FLOOR + 1) + " 8 minecraft:short_grass");
            // The cave: closed on every side, uneven inside.
            GalleryShots.command("fill 40 " + FLOOR + " -2 57 " + (FLOOR + 8) + " 18 minecraft:deepslate hollow");
            GalleryShots.command("fill 41 " + (FLOOR + 7) + " -1 56 " + (FLOOR + 7) + " 17 minecraft:stone");
            GalleryShots.command("fill 46 " + (FLOOR + 1) + " 12 47 " + (FLOOR + 3) + " 13 minecraft:deepslate");
            GalleryShots.command("fill 51 " + (FLOOR + 1) + " 9 51 " + (FLOOR + 6) + " 9 minecraft:stone");
            GalleryShots.command("setblock 50 " + (FLOOR + 1) + " 11 minecraft:tuff");
            GalleryShots.command("fill 41 " + (FLOOR + 1) + " 4 42 " + (FLOOR + 2) + " 9 minecraft:gravel");
            strip();
            GalleryShots.command("kill @e[type=!player,distance=..90]");
            Minecraft.getInstance().player.getInventory().selected = 0;
        });
        add(60, () -> GalleryShots.command("kill @e[type=item,distance=..90]"));
    }

    // --- gold light ---

    private static void glow(Set<String> only) {
        boolean all = !only.contains("drops") && !only.contains("stasis") && !only.contains("wing") && !only.contains("cost") && !only.contains("lifeline") && !only.contains("shaders");
        if (all || only.contains("drops")) {
            drops(true);
        }
        if (all || only.contains("stasis")) {
            stasis(true);
        }
        if (all || only.contains("wing")) {
            wing("day");
        }
        if (all || only.contains("lifeline")) {
            lifeline();
        }
        if (all || only.contains("cost")) {
            cost(only.contains("dropcost"));
        }
        if (all || only.contains("shaders")) {
            for (String[] pack : new String[][] {{"complementary", COMPLEMENTARY}, {"ours", "Ascension"}}) {
                add(240, () -> {
                    mode = pack[0];
                    pack(pack[1]);
                });
                drops(false);
                stasis(false);
                wing("night");
            }
        }
    }

    private static void drops(boolean everything) {
        add(1, () -> lookAt(DROP.add(1.3, 1.9, -4.3), DROP.add(0.0, 0.5, 0.0)));
        lay(DROP);
        for (String time : new String[] {"day", "night"}) {
            add(30, () -> GalleryShots.command("time set " + (time.equals("day") ? 2500 : 18000)));
            looks("drop-" + time, everything);
            if (everything || time.equals("night")) {
                add(20, () -> lookAt(DROP.add(1.5, 2.6, -29.8), DROP.add(0.0, 1.0, 0.0)));
                looks("drop-" + time + "-30-blocks", everything);
                add(20, () -> lookAt(DROP.add(1.3, 1.9, -4.3), DROP.add(0.0, 0.5, 0.0)));
            }
        }
        lay(CAVE);
        add(30, () -> lookAt(CAVE.add(1.3, 1.9, -4.3), CAVE.add(0.0, 0.5, 0.0)));
        looks("drop-cave", everything);
        add(10, RadianceShots::clear);
        add(10, SpectacleShots::ownEyes);
        add(20, () -> GalleryShots.command("time set 2500"));
    }

    private static void looks(String name, boolean everything) {
        add(50, () -> HeartwoodDraw.showClassic(false));
        add(1, () -> shoot(name));
        if (everything) {
            add(10, () -> HeartwoodDraw.showClassic(true));
            add(1, () -> shoot(name + "-old"));
            add(1, () -> HeartwoodDraw.showClassic(false));
        }
    }

    /** Three legendaries with a plain sword among them. */
    private static void lay(Vec3 at) {
        clear();
        add(30, () -> {
            drop("ascension_combat:veigos_blade", at);
            drop("ascension_combat:heartwood_of_pallas", at.add(-3.2, 0.0, 1.0));
            drop("ascension_combat:gargoyle_stoneplate", at.add(3.0, 0.0, -0.6));
            drop("minecraft:diamond_sword", at.add(-1.3, 0.0, -1.2));
        });
    }

    private static void drop(String item, Vec3 at) {
        GalleryShots.command("summon minecraft:item " + at.x + " " + at.y + " " + at.z + " {Item:{id:\"" + item + "\",count:1},PickupDelay:32767s,Age:-32768s}");
    }

    private static void clear() {
        add(5, () -> GalleryShots.command("kill @e[type=item,distance=..90]"));
    }

    private static void stasis(boolean everything) {
        add(10, () -> {
            GalleryShots.command("gamemode survival");
            dress(SETS[0]);
            relic("zonias_hourglass");
            GalleryShots.command("item replace entity @s hotbar.0 with ascension_combat:veigos_blade");
        });
        for (String time : everything ? new String[] {"day", "night"} : new String[] {"night", "day"}) {
            add(30, () -> GalleryShots.command("time set " + (time.equals("day") ? 2500 : 18000)));
            stand(PLAYER);
            fromOutside("stasis-" + time, everything && time.equals("day") ? new int[] {1, 2, 4, 7, 12, 30, 58, 60, 61, 62, 63, 64, 65, 66, 67, 68, 70} : new int[] {2, 30, 62, 64, 66});
        }
        fromInside("stasis-own", everything ? new int[] {1, 2, 3, 4, 5, 6, 8, 11, 16, 40, 55, 57, 59, 61, 63, 66} : new int[] {2, 5, 30});
        if (everything) {
            stand(CAVE);
            add(5, () -> GalleryShots.command("kill @e[type=item,distance=..30]"));
            add(10, RadianceShots::rested);
            add(4, () -> lookAt(at().add(-2.4, 1.7, -3.6), at().add(0.0, 1.0, 0.0))); // the cave's open side
            begin("stasis-cave", new int[] {5, 30});
            stand(PLAYER);
            // As it was: a hop of two blocks and an outline are the server's and are gone; the outline is lent back by the game's own effect.
            add(5, () -> {
                HeartwoodDraw.showClassic(true);
                GalleryShots.command("time set 2500");
                GalleryShots.command("effect give @s minecraft:glowing 6 0 true");
            });
            fromOutside("stasis-day-old", new int[] {4, 30});
            fromInside("stasis-own-old", new int[] {4, 30});
            add(5, () -> {
                HeartwoodDraw.showClassic(false);
                GalleryShots.command("effect clear @s");
            });
        }
        add(10, SpectacleShots::ownEyes);
        add(20, () -> GalleryShots.command("time set 2500"));
    }

    private static void fromOutside(String name, int[] ticks) {
        add(10, RadianceShots::rested);
        add(4, () -> lookAt(at().add(-2.6, 1.9, 3.9), at().add(0.0, 1.0, 0.0)));
        begin(name, ticks);
    }

    private static void fromInside(String name, int[] ticks) {
        add(10, RadianceShots::rested);
        add(4, () -> {
            SpectacleShots.ownEyes();
            Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON);
        });
        begin(name, ticks);
    }

    /** Caught in the middle of a blow: the attack key, then the hourglass. */
    private static void begin(String name, int[] ticks) {
        add(4, () -> KeyMapping.click(Minecraft.getInstance().options.keyAttack.getKey()));
        add(0, () -> PacketDistributor.sendToServer(new ActivateAbilityPayload(AbilitySlot.OFF_HAND)));
        pictures(name, ticks);
    }

    private static void pictures(String name, int[] ticks) {
        // The step before this one ran at tick nought, and a step that waits n runs the next one n + 1 ticks later.
        if (ticks[0] > 1) {
            add(ticks[0] - 2, () -> { });
        }
        for (int i = 0; i < ticks.length; i++) {
            int tick = ticks[i];
            add(i + 1 < ticks.length ? ticks[i + 1] - tick - 1 : 0, () -> shoot(name + "-" + (tick < 10 ? "0" : "") + tick));
        }
        add(30, () -> { });
    }

    /** A killing blow while Guardian's Wing is worn. */
    private static void wing(String time) {
        add(10, () -> {
            GalleryShots.command("gamemode survival");
            GalleryShots.command("time set " + (time.equals("day") ? 2500 : 18000));
            strip();
            relic("steraks_harness");
            dress("protean_mask guardian_wing unending_despair berserkers_greaves"); // Edge of Night would stop the killing blow
            GalleryShots.command("item replace entity @s hotbar.0 with ascension_combat:darius_axe");
        });
        stand(PLAYER);
        for (int view = 0; view < 2; view++) {
            int side = view;
            add(10, RadianceShots::rested);
            add(4, () -> lookAt(at().add(side == 0 ? -2.4 : 2.9, 2.1, side == 0 ? 4.3 : -4.2), at().add(0.0, 1.15, 0.0)));
            add(0, () -> GalleryShots.command("damage @s 100000 minecraft:generic"));
            pictures("second-life-" + time + (side == 0 ? "-front" : "-back"), new int[] {3, 5, 8, 14, 45, 83, 85, 88, 92, 96});
        }
        add(10, () -> GalleryShots.command("effect give @s minecraft:instant_health 1 10 true"));
    }

    /** A blow that takes the wearer of Sterak's Harness under half: from outside by day and by night, and through their own eyes. */
    private static void lifeline() {
        add(20, () -> {
            GalleryShots.command("gamemode survival");
            strip();
            GalleryShots.command("item replace entity @s hotbar.0 with ascension_combat:darius_axe");
            relic("steraks_harness");
        });
        stand(PLAYER);
        for (String view : new String[] {"day", "night", "own"}) {
            add(30, () -> {
                GalleryShots.command("time set " + (view.equals("day") ? 2500 : 18000));
                rested();
                onServer(player -> player.setAbsorptionAmount(0.0f));
            });
            add(6, () -> {
                if (view.equals("own")) {
                    SpectacleShots.ownEyes();
                    Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON);
                } else {
                    lookAt(at().add(2.1, 1.5, 2.3), at().add(0.15, 0.95, 0.0));
                }
            });
            add(0, () -> shoot("lifeline-" + view + "-00"));
            add(0, () -> onServer(player -> {
                player.setHealth(player.getMaxHealth() * 0.6f);
                player.invulnerableTime = 0;
                player.hurt(player.damageSources().generic(), player.getMaxHealth() * 0.2f);
            }));
            pictures("lifeline-" + view, new int[] {2, 4, 6, 9, 13, 20, 24, 30, 38});
        }
        add(20, () -> {
            onServer(player -> player.setAbsorptionAmount(0.0f));
            GalleryShots.command("time set 2500");
            strip();
        });
    }

    /** What each thing we draw costs a frame, beside the same scene without it or with its old look. */
    private static void cost(boolean onlyDrops) {
        add(20, () -> {
            var options = Minecraft.getInstance().options;
            options.enableVsync().set(false);
            options.framerateLimit().set(260);
            GalleryShots.command("time set 2500");
            GalleryShots.command("gamemode survival");
            strip();
            SpectacleShots.ownEyes();
        });
        measure("empty hands", 80);
        add(10, () -> {
            icons(ItemDisplayContext.FIXED); // once for the machine to get warm
            icons(ItemDisplayContext.GUI);
            SCRIPT.log(String.format(java.util.Locale.ROOT, "FRAME one icon with its rim, as in a frame on a wall: %.4f ms", icons(ItemDisplayContext.FIXED)));
            SCRIPT.log(String.format(java.util.Locale.ROOT, "FRAME one icon in a menu or the hotbar: %.4f ms", icons(ItemDisplayContext.GUI)));
        });
        add(40, () -> {
            String[] kinds = {"veigos_blade", "heartwood_of_pallas", "gargoyle_stoneplate", "steraks_harness"};
            for (int i = 0; i < 12; i++) {
                drop("ascension_combat:" + kinds[i % 4], DROP.add(-5.0 + 3.3 * (i % 4), 0.0, -3.0 + 3.0 * (i / 4)));
            }
        });
        for (int turn = 0; turn < 2; turn++) {
            both("twelve legendaries on the ground", 80);
        }
        clear();
        if (onlyDrops) {
            return;
        }
        measure("empty hands", 80);
        for (String weapon : new String[] {"veigos_blade", "heartwood_of_pallas", "darius_axe"}) {
            add(20, () -> GalleryShots.command("item replace entity @s hotbar.0 with ascension_combat:" + weapon));
            both(weapon + " in the own hand", 60);
        }
        add(20, () -> {
            strip();
            relic("steraks_harness");
        });
        both("Sterak's gauntlet on the own hand", 60);
        stand(PLAYER);
        add(20, () -> {
            strip();
            lookAt(at().add(-2.6, 1.9, 3.9), at().add(0.0, 1.0, 0.0));
        });
        measure("a bare player, from outside", 60);
        for (int i = 0; i < SETS.length; i++) {
            String set = SETS[i];
            add(20, () -> {
                strip();
                dress(set);
            });
            both("a full set, " + (i + 1), 60);
        }
        add(20, () -> {
            strip();
            dress(SETS[0]);
            relic("zonias_hourglass");
            rested();
        });
        add(14, () -> PacketDistributor.sendToServer(new ActivateAbilityPayload(AbilitySlot.OFF_HAND)));
        measure("the golden statue in set 1", 40);
        add(60, () -> {
            strip();
            dress("protean_mask guardian_wing unending_despair berserkers_greaves");
            rested();
        });
        measure("a full set with Guardian's Wing", 40);
        add(14, () -> GalleryShots.command("damage @s 100000 minecraft:generic"));
        measure("the statue with wings", 50);
        add(40, () -> {
            strip();
            SpectacleShots.ownEyes();
        });
        measure("empty hands", 80);
    }

    /** Milliseconds for one legendary's picture: all that have a sharp one, five hundred times over, sent nine at a time as a hotbar would. */
    private static double icons(ItemDisplayContext context) {
        Minecraft mc = Minecraft.getInstance();
        List<ItemStack> stacks = WORN.stream().map(name -> new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("ascension_combat", name)))).toList();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        int drawn = 0;
        long since = System.nanoTime();
        for (int round = 0; round < 500; round++) {
            for (ItemStack stack : stacks) {
                mc.getItemRenderer().renderStatic(stack, context, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, new PoseStack(), buffers, mc.level, 0);
                if (++drawn % 9 == 0) {
                    buffers.endBatch();
                }
            }
        }
        buffers.endBatch();
        return (System.nanoTime() - since) / 1.0e6 / drawn;
    }

    private static void both(String name, int ticks) {
        add(10, () -> HeartwoodDraw.showClassic(true));
        measure(name + ", old look", ticks);
        add(10, () -> HeartwoodDraw.showClassic(false));
        measure(name + ", new look", ticks);
    }

    private static void measure(String name, int ticks) {
        add(ticks, () -> {
            FRAMES.clear();
            lastFrame = System.nanoTime();
            Meter.measure(true);
        });
        add(0, () -> {
            SCRIPT.log(String.format(java.util.Locale.ROOT, "FRAME %s: %.3f ms, the middle one of %d frames", name, Meter.middle(FRAMES), FRAMES.size()));
            Meter.report().forEach(line -> SCRIPT.log("FRAME   of it " + line));
            Meter.measure(false);
        });
    }

    // --- what is worn ---

    private static void worn(boolean pairs, boolean onlyRelics) {
        add(60, () -> {
            mode = "off";
            pack("off");
        });
        add(10, () -> {
            GalleryShots.command("gamemode creative");
            strip();
            GalleryShots.command("time set 2500");
        });
        stand(PLAYER);
        for (String item : onlyRelics ? List.of("steraks_harness", "zonias_hourglass") : WORN) {
            add(12, () -> {
                strip();
                put(item);
            });
            around("worn-" + item, pairs);
        }
        for (int i = 0; i < SETS.length; i++) {
            String set = SETS[i];
            int number = i + 1;
            add(12, () -> {
                strip();
                dress(set);
                GalleryShots.command("item replace entity @s hotbar.0 with ascension_combat:" + (number == 1 ? "veigos_blade" : "darius_axe"));
                relic(number == 1 ? "zonias_hourglass" : "steraks_harness");
            });
            around("worn-set" + number, pairs);
        }
        add(16, () -> {
            strip();
            put("zonias_hourglass");
        });
        add(20, SpectacleShots::ownEyes);
        each("worn-zonias_hourglass-own", pairs);
        // Sterak's Harness as its wearer sees it, alone and beside a weapon.
        for (String weapon : new String[] {"minecraft:air", "ascension_combat:darius_axe", "ascension_combat:heartwood_of_pallas"}) {
            add(16, () -> {
                strip();
                GalleryShots.command("item replace entity @s hotbar.0 with " + weapon);
                relic("steraks_harness");
            });
            add(20, SpectacleShots::ownEyes);
            each("worn-steraks_harness-own-" + weapon.substring(weapon.indexOf(':') + 1), pairs);
        }
    }

    /** Sterak's gauntlet with something else in that hand: through the wearer's own eyes, and from in front. */
    private static void holding() {
        add(20, () -> {
            GalleryShots.command("gamemode survival");
            GalleryShots.command("time set 2500");
        });
        stand(PLAYER);
        for (String[] hands : new String[][] {{"shield", "minecraft:iron_sword", "minecraft:shield"}, {"torch", "minecraft:iron_sword", "minecraft:torch"},
            {"torch-and-bow", "ascension_combat:heartwood_of_pallas", "minecraft:torch"}, {"stone", "minecraft:air", "minecraft:stone"},
            {"pickaxe", "minecraft:air", "minecraft:iron_pickaxe"}, {"apple", "minecraft:air", "minecraft:apple"}, {"shield-without", "minecraft:iron_sword", "minecraft:shield"}}) {
            add(16, () -> {
                strip();
                if (!hands[0].endsWith("without")) {
                    relic("steraks_harness");
                }
                GalleryShots.command("item replace entity @s hotbar.0 with " + hands[1]);
                GalleryShots.command("item replace entity @s weapon.offhand with " + hands[2]);
                SpectacleShots.ownEyes();
            });
            add(6, () -> {
                Minecraft.getInstance().gui.getChat().clearMessages(false);
                Minecraft.getInstance().getToasts().clear();
            });
            add(2, () -> shoot("holding-" + hands[0] + "-own"));
            if (hands[0].startsWith("shield")) {
                add(12, () -> Minecraft.getInstance().options.keyUse.setDown(true));
                add(2, () -> shoot("holding-" + hands[0] + "-own-raised"));
                add(6, () -> Minecraft.getInstance().options.keyUse.setDown(false));
            }
            add(3, () -> lookAt(at().add(-0.9, 1.5, 2.4), at().add(0.0, 0.98, 0.0)));
            add(0, () -> shoot("holding-" + hands[0] + "-front"));
            add(3, () -> lookAt(at().add(2.4, 1.5, 1.0), at().add(0.0, 0.98, 0.0)));
            add(0, () -> shoot("holding-" + hands[0] + "-side"));
        }
        for (int page = 0; page < 3; page++) {
            int first = page * 9;
            add(16, () -> {
                strip();
                SpectacleShots.ownEyes();
                for (int i = 0; i < 9 && first + i < ICONS.length; i++) {
                    GalleryShots.command("item replace entity @s hotbar." + i + " with ascension_combat:" + ICONS[first + i]);
                }
            });
            add(4, () -> Minecraft.getInstance().gui.getChat().clearMessages(false));
            String name = "hotbar-" + (page + 1);
            add(2, () -> shoot(name));
        }
        add(10, SpectacleShots::ownEyes);
    }

    /** The dash of Galeforce and of Rocketbelt, and one whole stasis: from outside, and through the player's own eyes. */
    private static void film(boolean onlyDashes) {
        add(20, () -> {
            GLFW.glfwSetWindowSize(Minecraft.getInstance().getWindow().getWindow(), 1280, 720);
            GalleryShots.command("gamemode survival");
            GalleryShots.command("time set 2500");
            strip();
            dress("rocketbelt mercury_treads");
            GalleryShots.command("item replace entity @s hotbar.0 with ascension_combat:galeforce");
            GalleryShots.command("item replace entity @s hotbar.8 with minecraft:arrow 9"); // it dashes only with something to shoot
            GalleryShots.command("kill @e[type=!player,distance=..90]");
        });
        for (AbilitySlot slot : new AbilitySlot[] {AbilitySlot.HELD, AbilitySlot.LEGS}) {
            for (boolean outside : new boolean[] {true, false}) {
                stand(PLAYER);
                add(slot == AbilitySlot.LEGS ? 320 : 190, RadianceShots::rested);
                scene("dash-" + (slot == AbilitySlot.HELD ? "galeforce" : "rocketbelt"), outside, PLAYER.add(-4.6, 1.7, 3.1), PLAYER.add(0.0, 0.8, 3.1), 3);
                add(16, () -> PacketDistributor.sendToServer(new ActivateAbilityPayload(slot)));
                cut();
            }
        }
        if (onlyDashes) {
            return;
        }
        add(20, () -> {
            strip();
            dress(SETS[0]);
            relic("zonias_hourglass");
            GalleryShots.command("item replace entity @s hotbar.0 with ascension_combat:veigos_blade");
        });
        for (boolean outside : new boolean[] {true, false}) {
            stand(PLAYER);
            add(10, RadianceShots::rested);
            scene("stasis", outside, PLAYER.add(-2.6, 1.9, 3.9), PLAYER.add(0.0, 1.0, 0.0), 2);
            add(3, () -> KeyMapping.click(Minecraft.getInstance().options.keyAttack.getKey()));
            add(86, () -> PacketDistributor.sendToServer(new ActivateAbilityPayload(AbilitySlot.OFF_HAND)));
            cut();
        }
    }

    private static void scene(String name, boolean outside, Vec3 from, Vec3 at, int perTick) {
        add(6, () -> {
            if (outside) {
                lookAt(from, at);
            } else {
                SpectacleShots.ownEyes();
                Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON);
            }
            Minecraft.getInstance().gui.getChat().clearMessages(false);
            Minecraft.getInstance().getToasts().clear();
        });
        add(3, () -> GalleryShots.command("tick rate " + 20.0f / Film.SLOW));
        add(1, () -> Minecraft.getInstance().gui.getChat().clearMessages(false));
        add(6, () -> Film.roll(name + (outside ? "" : "-own"), perTick));
    }

    private static void cut() {
        add(5, () -> {
            Film.cut();
            GalleryShots.command("tick rate 20");
            SpectacleShots.ownEyes();
        });
    }

    private static void around(String name, boolean pairs) {
        BiConsumer<String, Vec3> view = (side, from) -> {
            add(4, () -> lookAt(at().add(from.x, from.y, from.z), at().add(0.0, 0.98, 0.0)));
            each(name + "-" + side, pairs);
        };
        view.accept("front", new Vec3(-0.9, 1.5, 2.4));
        view.accept("back", new Vec3(0.9, 1.5, -2.4));
    }

    private static void each(String name, boolean pairs) {
        if (pairs) {
            add(3, () -> HeartwoodDraw.showClassic(true));
            add(0, () -> shoot(name + "-old"));
            add(3, () -> HeartwoodDraw.showClassic(false));
        }
        add(0, () -> shoot(pairs ? name + "-new" : name));
    }

    private static void dress(String set) {
        for (String item : set.split(" ")) {
            put(item);
        }
    }

    /**
     * In the relic slot, and in the off hand for a client without that slot. Better Combat empties the off hand while a two-handed weapon is held, so
     * beside one of those only the slot counts.
     */
    private static void relic(String item) {
        if (net.neoforged.fml.ModList.get().isLoaded("ascension_compat_curios")) {
            GalleryShots.command("curios replace ascension_relic 0 @s with ascension_combat:" + item);
        } else {
            put(item);
        }
    }

    private static void strip() {
        GalleryShots.command("clear @s");
        if (net.neoforged.fml.ModList.get().isLoaded("ascension_compat_curios")) {
            GalleryShots.command("curios clear @s");
        }
    }

    private static void put(String item) {
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("ascension_combat", item)));
        EquipmentSlot slot = Minecraft.getInstance().player.getEquipmentSlotForItem(stack);
        String where = slot.isArmor() ? "armor." + slot.getName() : "weapon.offhand";
        GalleryShots.command("item replace entity @s " + where + " with ascension_combat:" + item);
    }

    // --- shared ---

    private static Vec3 at() {
        return Minecraft.getInstance().player.position();
    }

    private static void stand(Vec3 at) {
        add(20, () -> GalleryShots.command("tp @s " + at.x + " " + at.y + " " + at.z + " 0 0"));
    }

    /** Both items ready again, and nothing left of the last time. */
    private static void rested() {
        onServer(player -> {
            player.getCooldowns().removeCooldown(CombatContent.ZONIAS_HOURGLASS.get());
            player.getCooldowns().removeCooldown(CombatContent.STERAKS_HARNESS.get());
            player.removeData(CombatAttachments.GUARDIAN_WING_COOLDOWN);
            player.setHealth(player.getMaxHealth());
        });
    }

    private static void onServer(java.util.function.Consumer<ServerPlayer> act) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        if (server != null) {
            server.execute(() -> server.getPlayerList().getPlayers().forEach(act));
        }
    }

    private static void lookAt(Vec3 from, Vec3 at) {
        SpectacleShots.lookAt(from, at);
    }

    private static void add(int waitAfter, Runnable action) {
        SCRIPT.add(waitAfter, action);
    }

    private static void shoot(String name) {
        Minecraft mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, "glow-" + mode + "-" + name + ".png", mc.getMainRenderTarget(), message -> { });
        SCRIPT.log(mode + " " + name + " at " + mc.getFps() + " fps");
    }

    /** Chooses Iris's shader pack by its name in the shaderpacks folder, or "off". */
    static void pack(String name) {
        try {
            Class<?> iris = Class.forName("net.irisshaders.iris.Iris");
            Object config = iris.getMethod("getIrisConfig").invoke(null);
            boolean on = !name.equals("off");
            config.getClass().getMethod("setShadersEnabled", boolean.class).invoke(config, on);
            if (on) {
                config.getClass().getMethod("setShaderPackName", String.class).invoke(config, name);
            }
            config.getClass().getMethod("save").invoke(config);
            iris.getMethod("reload").invoke(null);
            SCRIPT.log("pack " + name + ", now " + iris.getMethod("getCurrentPackName").invoke(null));
        } catch (ReflectiveOperationException | LinkageError e) {
            SCRIPT.log("cannot switch shaders: " + e);
        }
    }
}
