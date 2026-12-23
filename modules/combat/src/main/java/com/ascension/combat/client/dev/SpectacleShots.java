package com.ascension.combat.client.dev;

import com.ascension.combat.client.ClientAbilityCooldowns;
import com.ascension.combat.client.spectacle.HeartwoodDraw;
import com.ascension.combat.client.spectacle.SpectacleClient;
import com.ascension.combat.internal.CombatAttachments;
import com.ascension.combat.internal.net.AbilityKey;
import com.ascension.combat.internal.net.SpectaclePayload;
import com.ascension.combat.internal.spectacle.SpectacleCue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.lwjgl.glfw.GLFW;

/**
 * Pictures of Heartwood of Pallas in every stage, taken by the game itself: dormant unless {@code spectacle-shots.txt} is in the game directory.
 * It holds the real use key and shoots real arrows at a real mob on a platform in the sky, once with shaders off and once with them on. The only
 * things it fakes are the last line-up, which is shown its stacks without being shot, and the Hunt's rest, which it skips. Files:
 * {@code screenshots/spectacle-<off|on>-<stage>.png}.
 */
public final class SpectacleShots {

    private static final DevScript SCRIPT = new DevScript("spectacle-shots");
    private static final int FLOOR = 180;
    /** Where the shooter stands, and the target ten blocks south of them. */
    private static final Vec3 SHOOTER = new Vec3(0.5, FLOOR + 1, 0.5);
    private static final Vec3 TARGET = new Vec3(0.5, FLOOR + 1, 10.5);

    private static boolean holding;
    private static float pitch = 2.0f;
    private static String mode = "off";
    private static boolean menuWanted;
    private static int usualFov;
    private static int frames;
    private static long framesSince;

    private SpectacleShots() {
    }

    public static void register(IEventBus gameBus) {
        if (DevScript.armed("spectacle-shots.txt")) {
            plan(false, null);
        } else if (DevScript.armed("spectacle-shots-brief.txt")) {
            plan(true, null);
        } else if (DevScript.armed("bow-pairs.txt")) {
            plan(true, SpectacleShots::bowPairs);
        } else if (DevScript.armed("swings.txt")) {
            plan(true, SpectacleShots::swings);
        } else {
            return;
        }
        gameBus.addListener((ClientTickEvent.Post event) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && !SCRIPT.idle()) {
                // The script plays, not whoever is at the desk: no menu over the pictures, and no mouse turning the shooter.
                if (mc.screen != null && !menuWanted) {
                    SCRIPT.log("closed " + mc.screen.getClass().getSimpleName());
                    mc.setScreen(null);
                }
                mc.mouseHandler.releaseMouse();
                turn(0.0f, pitch);
                mc.options.keyUse.setDown(holding);
            }
            SCRIPT.tick(mc);
        });
        gameBus.addListener((net.neoforged.neoforge.client.event.RenderFrameEvent.Post event) -> frames++);
    }

    /** Brief: only the bow in each of its states and one Hunt from each side, shaders off. Only: set the scene, then nothing but this. */
    private static void plan(boolean brief, Runnable only) {
        add(100, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.pauseOnLostFocus = false;
            GLFW.glfwSetWindowSize(mc.getWindow().getWindow(), 1600, 900);
            shaders(false);
            for (String line : new String[] {"gamemode creative", "gamerule doMobSpawning false", "gamerule doDaylightCycle false",
                    "gamerule doWeatherCycle false", "weather clear", "time set 2500", "difficulty normal",
                    "execute in minecraft:overworld run tp @s " + SHOOTER.x + " " + (SHOOTER.y + 1) + " " + SHOOTER.z + " 0 0"}) {
                GalleryShots.command(line);
            }
        });
        add(160, () -> { });
        add(100, () -> {
            GalleryShots.command("fill -16 " + FLOOR + " -10 16 " + FLOOR + " 26 minecraft:grass_block");
            GalleryShots.command("fill -16 " + (FLOOR + 1) + " -10 16 " + (FLOOR + 14) + " 26 minecraft:air");
            GalleryShots.command("fill -7 " + (FLOOR + 1) + " 20 7 " + (FLOOR + 7) + " 20 minecraft:stone_bricks");
            GalleryShots.command("clear @s");
            GalleryShots.command("give @s minecraft:arrow 64");
            GalleryShots.command("item replace entity @s hotbar.0 with ascension_combat:heartwood_of_pallas");
            Minecraft.getInstance().player.getInventory().selected = 0;
        });
        add(20, SpectacleShots::freshTarget);
        if (only != null) {
            only.run();
            return;
        }
        if (brief) {
            add(5, () -> shoot("0-bow-at-rest"));
            hunts();
            line();
            for (String bow : new String[] {"galeforce", "mortal_reminder"}) {
                add(30, () -> GalleryShots.command("item replace entity @s hotbar.0 with ascension_combat:" + bow));
                add(1, () -> shoot("0-" + bow + "-at-rest"));
                add(30, () -> holding = true);
                add(1, () -> shoot("0-" + bow + "-drawn"));
                add(20, () -> holding = false);
            }
            add(60, () -> Minecraft.getInstance().stop());
            return;
        }
        everyStage();

        // The same bow at night with no shaders: is the light in the thorns enough, and too much?
        add(20, () -> GalleryShots.command("time set 18000"));
        add(20, SpectacleShots::freshTarget);
        for (int i = 0; i < 5; i++) {
            shot(22, 9);
        }
        add(3, () -> look(3.2, 1.5, -3.4));
        add(2, () -> shoot("night-ring-5"));
        add(2, SpectacleShots::ownEyes);
        hunt("night-");
        add(20, () -> GalleryShots.command("time set 2500"));

        add(200, () -> {
            mode = "on";
            shaders(true);
        });
        add(20, SpectacleShots::freshTarget);
        everyStage();
        add(60, () -> {
            shaders(false);
            Minecraft.getInstance().stop();
        });
    }

    private static void everyStage() {
        // Build-up: thirteen ordinary shots, looked at from close by at each step of the veins.
        for (int i = 1; i <= 13; i++) {
            shot(22, 7);
            if (i == 1 || i == 4 || i == 8 || i == 13) {
                int stacks = i;
                add(2, () -> look(3.0, 1.5, -3.2));
                add(1, () -> shoot("2-buildup-" + stacks));
                add(1, SpectacleShots::ownEyes);
            }
        }
        add(1, () -> shoot("2-buildup-13-own-eyes"));
        add(70, () -> look(3.0, 1.5, -3.2));
        add(8, () -> shoot("3-wilting"));
        add(20, SpectacleShots::ownEyes);

        hunts();

        // A miss: at the wall behind, over the target's head.
        add(10, () -> {
            rest();
            pitch = -7.0f;
        });
        add(38, () -> holding = true);
        add(9, () -> holding = false);
        add(1, () -> lookAt(new Vec3(2.6, FLOOR + 3.4, 15.8), new Vec3(0.5, FLOOR + 3.6, 20.0)));
        add(6, () -> shoot("5-miss"));
        add(5, () -> {
            ownEyes();
            pitch = 2.0f;
        });

        // Other bodies, shown thirteen stacks without being shot: a big one, one with no legs to speak of, and one GeckoLib draws.
        add(30, () -> {
            GalleryShots.command("kill @e[type=!player,distance=..60]");
            summon("minecraft:ravager", -4.0, 9.0);
            summon("minecraft:spider", 0.5, 8.0);
            summon("minecraft:iron_golem", 4.0, 9.0);
            summon("endermanoverhaul:savanna_enderman", 7.5, 9.0);
        });
        add(12, SpectacleShots::markEverything);
        add(1, () -> lookAt(new Vec3(1.5, FLOOR + 4.0, 1.0), new Vec3(1.5, FLOOR + 1.6, 9.0)));
        add(2, () -> shoot("6-line-up"));
        add(2, SpectacleShots::ownEyes);
        add(20, SpectacleShots::freshTarget);
    }

    /** Three husks in a line, six stacks each, and one Hunt through them all. */
    private static void line() {
        add(30, () -> {
            freshTarget();
            summon("minecraft:husk", TARGET.x, TARGET.z - 3.5);
            summon("minecraft:husk", TARGET.x, TARGET.z + 3.5);
        });
        add(37, () -> holding = true);
        add(1, () -> {
            var server = Minecraft.getInstance().getSingleplayerServer();
            var dimension = Minecraft.getInstance().level.dimension();
            server.execute(() -> server.getLevel(dimension).getEntities(EntityType.HUSK, e -> true).forEach(husk -> {
                for (int i = 0; i < 6; i++) {
                    husk.getData(CombatAttachments.HEARTWOOD_CORRUPTION).refresh(Integer.MAX_VALUE, husk.level().getGameTime() + 100L);
                }
                husk.setHealth(husk.getMaxHealth() * 0.6f);
                new SpectaclePayload(SpectacleCue.CORRUPTION, husk.getId(), -1, husk.position(), Vec3.ZERO, 1.0f, 6).sendAround(husk);
            }));
        });
        add(4, () -> lookAt(TARGET.add(8.5, 3.2, -4.5), TARGET.add(0.0, 1.0, 0.0)));
        add(1, () -> holding = false);
        for (int i = 1; i <= 10; i++) {
            int tick = i;
            add(0, () -> shoot("7-line-" + (tick < 10 ? "0" : "") + tick));
        }
        add(20, SpectacleShots::ownEyes);
    }

    private static void hunts() {
        // A Hunt on eight stacks, seen from the shooter's eyes, then the same again from the side.
        for (int i = 0; i < 8; i++) {
            shot(22, 9);
        }
        hunt("");
        add(20, SpectacleShots::freshTarget);
        for (int i = 0; i < 8; i++) {
            shot(22, 9);
        }
        add(37, () -> holding = true);
        add(1, () -> look(-3.2, 1.0, -7.6));
        add(1, () -> shoot("1-ready-from-the-side"));
        add(1, () -> look(6.6, 1.9, -5.2));
        add(1, () -> holding = false);
        for (int i = 1; i <= 26; i++) {
            int tick = i;
            boolean wanted = i <= 9 || i % 4 == 0;
            add(0, () -> {
                if (wanted) {
                    shoot("4-side-" + (tick < 10 ? "0" : "") + tick);
                }
                if (tick == 4) {
                    look(3.6, 1.8, -2.2); // the flight is over: closer, for the hit
                }
            });
        }
        add(5, SpectacleShots::ownEyes);
    }

    /** One Hunt through the shooter's own eyes: the draw, ready, the kick, the hit and the crumble. */
    private static void hunt(String prefix) {
        add(12, () -> {
            rest();
            holding = true;
        });
        add(15, () -> shoot(prefix + "1-draw-early"));
        add(8, () -> shoot(prefix + "1-draw-late"));
        add(0, () -> shoot(prefix + "1-ready"));
        add(0, () -> holding = false);
        for (int i = 1; i <= 8; i++) {
            int tick = i;
            add(0, () -> shoot(prefix + "4-own-eyes-0" + tick));
        }
        add(12, () -> { });
        add(5, () -> shoot(prefix + "4-own-eyes-crumble"));
    }

    /** The weapons to compare this time. */
    private static final String[] COMPARED = {"veigos_blade", "darius_axe", "spear_of_shojin", "darken_blade"};
    /** Those whose swing to look at: long blades, and one of each other kind. */
    private static final String[] SWUNG = {"veigos_blade", "darius_axe", "spear_of_shojin", "darken_blade", "divine_sunderer", "ragefang"};
    /** Every legendary, in the order the inventory pictures show them: worn and off-hand first, then what is held. */
    private static final String[] ALL = {"mercury_treads", "ninja_tabi", "swifty", "berserkers_greaves", "wizards_agony", "tasted_blood", "zonias_hourglass",
        "guardian_wing", "gargoyle_stoneplate", "rocketbelt", "collectors_pants", "unending_despair", "protean_mask", "edge_of_night", "steraks_harness",
        "heartwood_of_pallas", "galeforce", "mortal_reminder", "divine_sunderer", "darken_blade", "wraithblade", "endless_hunger", "ragefang",
        "veigos_blade", "darius_axe", "spear_of_shojin"};
    private static final String ENCHANTED = "[minecraft:enchantments={levels:{\"minecraft:unbreaking\":3}}]";

    /** Each 16x16 item and the smooth one from the same spot, a tenth of a second apart; what forty of each cost to draw; and one with shaders. */
    private static void bowPairs() {
        for (String item : COMPARED) {
            compare(item);
        }
        stringHand();
        shimmer();
        add(20, () -> {
            var options = Minecraft.getInstance().options;
            options.enableVsync().set(false);
            options.framerateLimit().set(260);
        });
        crowd("nothing", null, false);
        for (String item : COMPARED) {
            crowd("old " + item, "ascension_combat:" + item, true);
            crowd("new " + item, "ascension_combat:" + item, false);
        }
        crowd("nothing", null, false);
        add(200, () -> {
            mode = "on";
            shaders(true);
        });
        clearGround();
        for (String item : COMPARED) {
            hand(item);
            add(5, SpectacleShots::beside);
            add(45, () -> holding = isBow(item));
            both(item + "-third-use");
            add(20, () -> holding = false);
        }
        add(60, () -> {
            shaders(false);
            Minecraft.getInstance().stop();
        });
    }

    /** The hand on Heartwood's string, in first person. */
    private static void stringHand() {
        hand("heartwood_of_pallas");
        add(20, SpectacleShots::freshTarget);
        add(12, () -> holding = true);
        add(38, () -> shoot("hand-heartwood-charging"));
        add(2, () -> shoot("hand-heartwood-ready"));
        add(30, () -> holding = false);
    }

    /** All 26 in the inventory, old and new, then enchanted; enchanted weapons in the hand and armour on the body. A vanilla sword shows what a shimmer is. */
    private static void shimmer() {
        fill("");
        inventory(() -> both("all-inventory"));
        fill(ENCHANTED);
        inventory(() -> add(0, () -> shoot("enchanted-inventory")));
        add(20, () -> GalleryShots.command("item replace entity @s armor.head with ascension_combat:protean_mask" + ENCHANTED));
        add(1, () -> GalleryShots.command("item replace entity @s armor.chest with ascension_combat:gargoyle_stoneplate" + ENCHANTED));
        add(1, () -> GalleryShots.command("item replace entity @s armor.legs with ascension_combat:collectors_pants" + ENCHANTED));
        add(1, () -> GalleryShots.command("item replace entity @s armor.feet with ascension_combat:mercury_treads" + ENCHANTED));
        for (String item : new String[] {"minecraft:diamond_sword", "ascension_combat:heartwood_of_pallas", "ascension_combat:divine_sunderer",
            "ascension_combat:veigos_blade", "ascension_combat:darken_blade"}) {
            String name = item.substring(item.indexOf(':') + 1);
            add(16, () -> GalleryShots.command("item replace entity @s hotbar.0 with " + item + ENCHANTED));
            add(4, () -> shoot("enchanted-" + name));       // its name still shows over the hotbar
            add(4, SpectacleShots::beside);
            add(1, () -> shoot("enchanted-" + name + "-third"));
            add(4, SpectacleShots::ownEyes);
        }
        add(20, () -> GalleryShots.command("clear @s"));
        add(5, () -> GalleryShots.command("give @s minecraft:arrow 64"));
    }

    private static void fill(String components) {
        add(20, () -> {
            for (int i = 0; i < ALL.length; i++) {
                GalleryShots.command("item replace entity @s inventory." + i + " with ascension_combat:" + ALL[i] + components);
            }
            GalleryShots.command("item replace entity @s inventory.26 with minecraft:diamond_sword" + components);
        });
    }

    private static void inventory(Runnable pictures) {
        add(20, () -> {
            menuWanted = true;
            GalleryShots.command("gamemode survival");
        });
        add(20, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
        });
        pictures.run();
        add(10, () -> {
            Minecraft.getInstance().setScreen(null);
            menuWanted = false;
            GalleryShots.command("gamemode creative");
        });
    }

    /**
     * The swings, and then what a click may hit. On 2026-12-23 a click from {@link #beside} got the player kicked ("Attempting to attack an invalid
     * entity"): the game aims from whatever holds the camera and leaves out only that, so from a stand-in's eyes, close by, the target was the player.
     * No mod in the pack hands the camera to anything but the player, so only a script like this one can do it. The last step here does it on purpose.
     */
    private static void swings() {
        // The control: whatever a vanilla sword does in this client is what ours should do.
        swing("minecraft:diamond_sword");
        for (String item : SWUNG) {
            swing(item);
        }
        hand("veigos_blade");
        aim("own eyes", SpectacleShots::ownEyes);
        aim("F5, from behind", () -> Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
        aim("F5, from the front", () -> Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
        aim("a stand-in out of reach", SpectacleShots::fromAfar);
        aim("a stand-in close by", SpectacleShots::beside);
        add(10, SpectacleShots::ownEyes);
        litter("ascension_combat:veigos_blade");
        litter("minecraft:diamond_sword");
        add(30, () -> GalleryShots.command("item replace entity @s hotbar.0 with minecraft:diamond_sword"));
        add(10, SpectacleShots::beside);
        add(60, () -> {
            SCRIPT.log("CLICK a vanilla sword, from a stand-in close by: expect to be kicked");
            click();
        });
        add(20, () -> SCRIPT.log("CLICK still connected, which was not expected"));
        add(20, () -> Minecraft.getInstance().stop());
    }

    /** What the crosshair is on in this view. No click. */
    private static void aim(String view, Runnable camera) {
        add(6, camera);
        add(1, () -> {
            Minecraft mc = Minecraft.getInstance();
            var hit = mc.hitResult;
            String on = hit instanceof net.minecraft.world.phys.EntityHitResult entity
                    ? entity.getEntity() == mc.player ? "THE PLAYER THEMSELF" : entity.getEntity().getName().getString()
                    : hit == null ? "nothing" : hit.getType().toString();
            SCRIPT.log("AIM " + view + ": the crosshair is on " + on);
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        });
    }

    /** Four ordinary clicks at a husk one hit from death, standing among dropped items, experience and arrows. */
    private static void litter(String item) {
        clearGround();
        add(20, () -> GalleryShots.command("item replace entity @s hotbar.0 with " + item));
        add(10, () -> pitch = 30.0f);
        for (int round = 0; round < 4; round++) {
            add(14, () -> {
                String at = SHOOTER.x + " " + SHOOTER.y + " " + (SHOOTER.z + 2.0);
                GalleryShots.command("summon minecraft:husk " + at + " {NoAI:1b,Health:1f,Rotation:[180f,0f]}");
                for (double side : new double[] {-0.8, 0.0, 0.8}) {
                    String near = (SHOOTER.x + side) + " " + (SHOOTER.y + 0.1) + " " + (SHOOTER.z + 1.6);
                    GalleryShots.command("summon minecraft:item " + near + " {Item:{id:\"minecraft:bone\",count:1},PickupDelay:32767s}");
                    GalleryShots.command("summon minecraft:arrow " + near + " {pickup:0b}");
                }
            });
            add(1, () -> GalleryShots.command("summon minecraft:experience_orb " + SHOOTER.x + " " + (SHOOTER.y + 0.1) + " " + (SHOOTER.z + 1.8) + " {Value:3s}"));
            add(3, SpectacleShots::click);
            add(20, () -> { });
        }
        add(1, () -> shoot("litter-" + item.substring(item.indexOf(':') + 1)));
        add(1, () -> SCRIPT.log("CLICK " + item + " at a husk among items, arrows and experience, four times: still connected"));
        add(5, () -> pitch = 2.0f);
        clearGround();
    }

    private static void click() {
        net.minecraft.client.KeyMapping.click(Minecraft.getInstance().options.keyAttack.getKey());
    }

    /** The side view, from beyond a player's reach and with a longer lens, so that the player is not under the crosshair. */
    private static void fromAfar() {
        var fov = Minecraft.getInstance().options.fov();
        if (usualFov == 0) {
            usualFov = fov.get();
        }
        fov.set(30);
        lookAt(SHOOTER.add(-6.67, 2.75, 3.1), SHOOTER.add(0.0, 1.15, 0.2));
    }

    /** A real attack, by its key, so whatever animates it in this client (Better Combat, if it is there) does. */
    private static void swing(String item) {
        hand(item);
        for (boolean own : new boolean[] {true, false}) {
            add(30, own ? SpectacleShots::ownEyes : SpectacleShots::fromAfar);
            add(1, SpectacleShots::click);
            for (int i = 0; i < 10; i++) {
                String name = "swing-" + item.substring(item.indexOf(':') + 1) + (own ? "-own-" : "-third-") + i;
                add(1, () -> {
                    shoot(name);
                    var player = Minecraft.getInstance().player;
                    SCRIPT.log("SWING " + name + " cooldown " + player.getAttackStrengthScale(0.0f) + " vanilla swing " + player.swinging);
                });
            }
        }
        add(10, SpectacleShots::ownEyes);
    }

    private static boolean isBow(String item) {
        return java.util.Set.of("heartwood_of_pallas", "galeforce", "mortal_reminder").contains(item);
    }

    private static void hand(String item) {
        add(30, () -> GalleryShots.command("item replace entity @s hotbar.0 with " + (item.contains(":") ? item : "ascension_combat:" + item)));
    }

    private static void beside() {
        lookAt(SHOOTER.add(-2.3, 1.7, 1.2), SHOOTER.add(0.0, 1.15, 0.2));
    }

    private static void compare(String item) {
        hand(item);
        add(20, SpectacleShots::freshTarget);
        both(item + "-rest");
        if (isBow(item)) {
            add(8, () -> holding = true);
            both(item + "-charging");
            add(36, () -> { });
            both(item + "-ready");
            add(4, SpectacleShots::beside);
            both(item + "-third-use");
            add(30, () -> holding = false);
        }
        add(6, SpectacleShots::beside);
        both(item + "-third-rest");
        add(10, SpectacleShots::ownEyes);
        clearGround();
        add(20, () -> GalleryShots.command("summon minecraft:item " + TARGET.x + " " + TARGET.y + " " + TARGET.z
                + " {Item:{id:\"ascension_combat:" + item + "\",count:1},PickupDelay:32767s,Age:-32768s}"));
        add(5, () -> {
            // it turns as it lies: look at its broad side
            for (Entity entity : Minecraft.getInstance().level.entitiesForRendering()) {
                if (entity instanceof net.minecraft.world.entity.item.ItemEntity lying) {
                    float spin = lying.getSpin(5.0f);
                    lookAt(TARGET.add(1.5 * Math.sin(spin), 1.0, 1.5 * Math.cos(spin)), TARGET.add(0.0, 0.35, 0.0));
                }
            }
        });
        both(item + "-ground");
        add(5, SpectacleShots::ownEyes);
    }

    /** The dead, what they dropped, and time for the smoke to go. */
    private static void clearGround() {
        add(30, () -> GalleryShots.command("kill @e[type=!player,distance=..60]"));
        add(60, () -> GalleryShots.command("kill @e[type=item,distance=..60]"));
    }

    /** Two pictures two ticks apart: the script reads the last frame drawn, so each switch gets a moment to show. */
    private static void both(String name) {
        add(2, () -> HeartwoodDraw.showClassic(true));
        add(0, () -> shoot("pair-" + name + "-old"));
        add(2, () -> HeartwoodDraw.showClassic(false));
        add(0, () -> shoot("pair-" + name + "-new"));
    }

    /** Forty husks in view, and the mean time of a frame over five seconds. */
    private static void crowd(String name, String item, boolean classic) {
        add(60, () -> {
            HeartwoodDraw.showClassic(classic);
            GalleryShots.command("kill @e[type=!player,distance=..60]");
            for (int i = 0; i < 40; i++) {
                GalleryShots.command("summon minecraft:husk " + (TARGET.x - 5.25 + 1.5 * (i % 8)) + " " + TARGET.y + " " + (TARGET.z - 4 + 2 * (i / 8))
                        + " {NoAI:1b,PersistenceRequired:1b,Rotation:[180f,0f]" + (item == null ? "" : ",HandItems:[{id:\"" + item + "\",count:1},{}]") + "}");
            }
        });
        add(100, () -> {
            frames = 0;
            framesSince = System.nanoTime();
        });
        add(0, () -> SCRIPT.log(String.format(java.util.Locale.ROOT, "FRAME forty husks, %s: %.3f ms over %d frames", name,
                (System.nanoTime() - framesSince) / 1.0e6 / frames, frames)));
        add(1, () -> shoot("crowd-" + name.replace(' ', '-')));
    }

    private static void shot(int draw, int after) {
        add(draw, () -> {
            holding = true;
        });
        add(after, () -> holding = false);
    }

    private static void add(int waitAfter, Runnable action) {
        SCRIPT.add(waitAfter, action);
    }

    private static void shoot(String name) {
        Minecraft mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, "spectacle-" + mode + "-" + name + ".png", mc.getMainRenderTarget(), message -> { });
        SCRIPT.log(mode + " " + name + " at " + mc.getFps() + " fps");
    }

    /** A husk that stands still, half dead with a lot of health, so that a Hunt has something to take. */
    private static void freshTarget() {
        rest();
        GalleryShots.command("kill @e[type=!player,distance=..60]");
        GalleryShots.command("summon minecraft:husk " + TARGET.x + " " + TARGET.y + " " + TARGET.z
                + " {NoAI:1b,PersistenceRequired:1b,Rotation:[180f,0f],Health:400f,attributes:[{id:\"minecraft:generic.max_health\",base:1000}]}");
        GalleryShots.command("tp @s " + SHOOTER.x + " " + SHOOTER.y + " " + SHOOTER.z + " 0 0");
    }

    private static void summon(String type, double x, double z) {
        GalleryShots.command("summon " + type + " " + x + " " + (FLOOR + 1) + " " + z + " {NoAI:1b,PersistenceRequired:1b,Rotation:[200f,0f]}");
    }

    private static void markEverything() {
        ClientLevel level = Minecraft.getInstance().level;
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof LivingEntity && entity.getType() != EntityType.PLAYER) {
                SpectacleClient.receive(new SpectaclePayload(SpectacleCue.CORRUPTION, entity.getId(), -1, entity.position(), Vec3.ZERO, 1.0f, 13));
            }
        }
    }

    /** The Hunt is ready again, on both sides, without waiting its fifteen seconds. */
    private static void rest() {
        Minecraft mc = Minecraft.getInstance();
        ClientAbilityCooldowns.update(AbilityKey.HEARTWOOD, 0L, 0);
        var server = mc.getSingleplayerServer();
        if (server != null) {
            server.execute(() -> server.getPlayerList().getPlayers().forEach(p -> p.removeData(CombatAttachments.HEARTWOOD_CHARGE_COOLDOWN)));
        }
    }

    private static void turn(float yaw, float down) {
        LocalPlayer player = Minecraft.getInstance().player;
        player.setYRot(yaw);
        player.setXRot(down);
    }

    /** The camera at an offset from the target, looking at its middle; the player goes on shooting. */
    private static void look(double x, double y, double z) {
        lookAt(TARGET.add(x, y, z), TARGET.add(0.0, 1.0, z < -4.0 ? -4.0 + (z < -7.0 ? -5.0 : 1.5) : 0.0));
    }

    private static void lookAt(Vec3 from, Vec3 at) {
        Minecraft mc = Minecraft.getInstance();
        ArmorStand eye = new ArmorStand(mc.level, from.x, from.y, from.z);
        eye.setPos(from.x, from.y - eye.getEyeHeight(), from.z);
        Vec3 way = at.subtract(from);
        float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        float down = (float) -Math.toDegrees(Math.atan2(way.y, Math.hypot(way.x, way.z)));
        eye.setYRot(yaw);
        eye.setXRot(down);
        eye.setYHeadRot(yaw);
        eye.setOldPosAndRot();
        eye.yHeadRotO = yaw;
        mc.setCameraEntity(eye);
        mc.options.hideGui = true;
    }

    private static void ownEyes() {
        Minecraft mc = Minecraft.getInstance();
        mc.setCameraEntity(mc.player);
        if (usualFov != 0) {
            mc.options.fov().set(usualFov);
        }
        mc.options.hideGui = false;
    }

    private static void shaders(boolean on) {
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object config = api.getMethod("getConfig").invoke(api.getMethod("getInstance").invoke(null));
            Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig").getMethod("setShadersEnabledAndApply", boolean.class).invoke(config, on);
            SCRIPT.log("shaders " + (on ? "on" : "off"));
        } catch (ReflectiveOperationException | LinkageError e) {
            SCRIPT.log("cannot switch shaders: " + e);
        }
    }
}
