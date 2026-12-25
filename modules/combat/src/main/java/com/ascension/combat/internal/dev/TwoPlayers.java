package com.ascension.combat.internal.dev;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.api.rune.RunePath;
import com.ascension.combat.internal.CombatAttachments;
import com.ascension.combat.internal.finisher.FinisherChecks;
import com.ascension.combat.internal.finisher.Finishers;
import com.ascension.combat.internal.rune.RuneConfig;
import com.ascension.combat.internal.rune.RunePage;
import com.ascension.combat.internal.ultimate.UltimateChecks;
import com.ascension.combat.internal.ultimate.Ultimates;
import com.ascension.core.api.TeamRegistry;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Two real clients on one dedicated server (docs/progression/combat-spectacle.md section 14): one acts, the other stands by, and the server says when. Dormant
 * unless {@code two-players.txt} is in the server's folder; its words choose the parts, none means all of them. Waits for the players {@code Caster} and
 * {@code Watcher}, whose clients listen by themselves ({@code client.dev.TwoPlayersClient}), tells them over the chat what to do, asks them what they see, prints
 * {@code PASS} and {@code FAIL} lines tagged {@code [two-players]}, and stops the server.
 *
 * <p>The world should be a flat one whose ground is above the bottom of the Nether: a move broken off by a gate is looked for at the same place over there.
 */
public final class TwoPlayers {

    private static final String TRIGGER = "two-players.txt";
    /** What a line to a client begins with. */
    public static final String TELLS = "two: ";
    /** The command with which a client answers. */
    public static final String SAW = "two-saw";
    private static final int SLOW = 8;
    private static final UUID PARTY = new UUID(7L, 7L);
    private static final double X = 0.5;
    private static final double Z = 0.5;

    private record Step(Runnable act, BooleanSupplier till, int after) {
    }

    private static final Deque<Step> STEPS = new ArrayDeque<>();
    private static final Map<String, Map<String, String>> ANSWERS = new HashMap<>();
    private static MinecraftServer server;
    private static BooleanSupplier holding;
    private static int held;
    private static int wait;
    private static boolean together = true;
    private static int target;
    private static int longestDead;
    private static float before;
    private static int checks;
    private static int failures;

    private TwoPlayers() {
    }

    public static void register(IEventBus gameBus) {
        Path trigger = FMLPaths.GAMEDIR.get().resolve(TRIGGER);
        if (!Files.exists(trigger)) {
            return;
        }
        Set<String> words;
        try {
            words = Set.of(Files.readString(trigger).strip().split("\\s+"));
            Files.delete(trigger);
        } catch (IOException e) {
            return;
        }
        TeamRegistry.register(player -> Optional.of(together ? PARTY : player));
        gameBus.addListener((ServerStartedEvent event) -> server = event.getServer());
        gameBus.addListener((ServerTickEvent.Post event) -> tick());
        gameBus.addListener((RegisterCommandsEvent event) -> event.getDispatcher().register(Commands.literal(SAW).then(Commands.argument("what", StringArgumentType.greedyString())
                .executes(context -> {
                    Map<String, String> seen = ANSWERS.computeIfAbsent(context.getSource().getPlayerOrException().getScoreboardName(), name -> new HashMap<>());
                    for (String word : StringArgumentType.getString(context, "what").split(" ")) {
                        int is = word.indexOf('=');
                        seen.put(word.substring(0, is), word.substring(is + 1));
                    }
                    return 1;
                }))));
        script(words);
    }

    // --- the script ---

    private static void script(Set<String> words) {
        until(() -> { }, () -> server.getPlayerList().getPlayerCount() == 2, 100);
        add(40, () -> {
            RuneConfig.INSTANCE.unlocks.set(RuneConfig.Unlocks.ALL);
            for (String rule : new String[] {"doMobSpawning false", "doDaylightCycle false", "doWeatherCycle false", "doImmediateRespawn true", "keepInventory true", "naturalRegeneration false",
                    "fallDamage false", "sendCommandFeedback false", "showDeathMessages false", "spawnRadius 0"}) {
                command("gamerule " + rule);
            }
            command("weather clear");
            command("setworldspawn 0 " + (int) ground(X, Z) + " -6");
            command("time set 3200");
        });
        part(words, "films", () -> {
            for (String move : new String[] {"lastword", "nobodysaw", "fallingsky", "holdhere", "sword", "axe", "mace", "bow", "spear", "sickle", "unmake"}) {
                film(move, move, 2);
            }
        });
        part(words, "breaks", () -> {
            late(60);
            String[][] breaks = {{"leave", "lastword", "22"}, {"leave", "holdhere", "40"}, {"leave", "axe", "12"}, {"leave", "axe", "40"}, {"die", "nobodysaw", "20"}, {"die", "fallingsky", "46"},
                    {"die", "spear", "14"}, {"world", "fallingsky", "30"}, {"world", "nobodysaw", "20"}, {"world", "sword", "12"}, {"world", "holdhere", "40"}, {"world", "bow", "45"}};
            for (String[] one : breaks) {
                broken(one[0], one[1], Integer.parseInt(one[2]));
            }
        });
        part(words, "shared", () -> {
            late(60);
            for (String move : new String[] {"sword", "axe", "bow", "sickle"}) {
                shared(move, false);
                shared(move, true);
            }
            both();
        });
        part(words, "teams", () -> {
            for (String move : new String[] {"lastword", "nobodysaw", "fallingsky", "holdhere"}) {
                friend(move, true);
                friend(move, false);
            }
            add(1, () -> together = true);
        });
        part(words, "slope", () -> {
            add(20, () -> slope(true));
            film("holdhere", "slope-holdhere", 2);
            film("axe", "slope-axe", 2);
            add(20, () -> slope(false));
        });
        part(words, "night", () -> {
            add(200, () -> {
                both("film on");
                command("time set 15000");
            });
            film("fallingsky", "night-fallingsky", 2);
            film("mace", "night-mace", 2);
            add(60, () -> {
                both("film off");
                command("time set 6000");
            });
        });
        part(words, "boss", TwoPlayers::boss); // last: it leaves lava behind
        add(20, () -> both("bye"));
        add(40, () -> {
            log("RESULT: " + checks + " checks, " + failures + " failures");
            server.halt(false);
        });
    }

    /** One word of the file, or all of them when it is empty. A part that was asked for and looked at nothing has failed. */
    private static void part(Set<String> words, String name, Runnable steps) {
        if (!words.contains("") && !words.contains(name)) {
            return;
        }
        int[] until = new int[1];
        add(1, () -> until[0] = checks);
        steps.run();
        add(1, () -> check(name + ": " + (checks - until[0]) + " checks were made", checks > until[0]));
    }

    private static void add(int after, Runnable act) {
        STEPS.add(new Step(act, null, after));
    }

    private static void until(Runnable act, BooleanSupplier till, int after) {
        STEPS.add(new Step(act, till, after));
    }

    private static void tick() {
        if (server == null) {
            return;
        }
        if (target > 0 && server.overworld().getEntity(target) instanceof LivingEntity mob) {
            longestDead = Math.max(longestDead, mob.deathTime);
        }
        if (holding != null) {
            if (!holding.getAsBoolean()) {
                if (++held > 6000) {
                    log("FAIL nobody came, or the wait never ended; stopping");
                    server.halt(false);
                }
                return;
            }
            holding = null;
            held = 0;
        }
        if (wait > 0) {
            wait--;
            return;
        }
        Step step = STEPS.poll();
        if (step != null) {
            try {
                step.act.run();
            } catch (RuntimeException e) {
                check("a step of the script went through: " + e, false);
            }
            holding = step.till;
            wait = step.after;
        }
    }

    private static void late(int milliseconds) {
        add(5, () -> both("late " + milliseconds));
    }

    // --- one move ---

    private static boolean isUltimate(String move) {
        return switch (move) {
            case "lastword", "nobodysaw", "fallingsky", "holdhere" -> true;
            default -> false;
        };
    }

    /** From the key to where nothing of it is left on anybody's screen. */
    private static int lasts(String move) {
        return switch (move) {
            case "lastword", "fallingsky" -> 100;
            case "nobodysaw" -> 80;
            case "holdhere" -> 116;
            default -> 84;
        };
    }

    /** Everybody in their place with what they need, and whom it is for. */
    private static void set(String move, Vec3 watcherAt, Vec3 looksAt, GameType watcherIs) {
        add(20, () -> {
            command("kill @e[type=!player]");
            command("tick rate 20");
            ServerPlayer caster = caster();
            ServerPlayer watcher = watcher();
            for (ServerPlayer player : List.of(caster, watcher)) {
                player.removeAllEffects();
                player.setHealth(player.getMaxHealth());
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            }
            caster.setGameMode(GameType.SURVIVAL);
            watcher.setGameMode(watcherIs);
            caster.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(switch (move) {
                case "lastword", "axe" -> "ascension_combat:darius_axe";
                case "nobodysaw" -> "ascension_combat:darken_blade";
                case "fallingsky" -> "ascension_combat:heartwood_of_pallas";
                case "holdhere" -> "ascension_combat:divine_sunderer";
                case "mace" -> "minecraft:mace";
                case "bow" -> "ascension_combat:mortal_reminder";
                case "spear" -> "ascension_combat:spear_of_shojin";
                case "sickle" -> "ascension_combat:endless_hunger";
                default -> "minecraft:netherite_sword";
            }))));
            RunePath path = switch (move) {
                case "nobodysaw" -> RunePath.REAVER;
                case "fallingsky", "unmake" -> RunePath.AETHERWRIGHT;
                case "holdhere" -> RunePath.BULWARK;
                default -> RunePath.VANGUARD;
            };
            caster.getData(CombatAttachments.RUNE_PAGE).set(new RunePage(Optional.of(path), Optional.empty(), List.of(), Optional.empty(), List.of(), List.of()));
            UltimateChecks.open(caster, 1600, 0);
            FinisherChecks.rested(caster);
            put(caster, place(0.0, 0.0), place(0.0, 4.0).add(0.0, 1.0, 0.0));
            put(watcher, watcherAt, looksAt);
        });
        add(24, () -> {
            double[][] spots = switch (move) {
                case "lastword", "fallingsky" -> new double[][] {{0.2, 9.0}, {-1.6, 9.9}, {1.8, 9.7}, {-0.6, 11.1}, {1.1, 11.6}};
                case "nobodysaw" -> new double[][] {{-1.9, 3.3}, {1.7, 3.9}, {-0.2, 5.2}, {-2.9, 6.4}, {2.6, 6.6}};
                case "holdhere" -> new double[][] {{-1.2, 2.4}, {3.4, 6.0}, {-0.4, 7.4}, {-5.8, 4.6}, {6.6, 2.2}};
                case "bow" -> new double[][] {{0.0, 4.6}, {3.2, 8.5}};
                default -> new double[][] {{0.0, 2.2}, {3.2, 8.5}};
            };
            for (int i = 0; i < spots.length; i++) {
                float health = !isUltimate(move) ? 30.0f : i == 1 ? 400.0f : 30.0f;
                summon(i == 2 ? "minecraft:husk" : "minecraft:zombie", place(spots[i][0], spots[i][1]), health, true);
            }
        });
        add(1, () -> {
            target = nearest(caster()).map(Mob::getId).orElse(-1);
            longestDead = 0;
            both("mark " + target);
        });
        if (!isUltimate(move)) {
            // Weak enough for the next swing: whoever stands near is told of it by the blow that made it so.
            add(8, () -> nearest(caster()).ifPresent(mob -> {
                mob.setHealth(3.0f);
                mob.invulnerableTime = 0;
                mob.hurt(server.overworld().damageSources().generic(), 1.0f);
            }));
        }
    }

    private static void go(String move) {
        if (isUltimate(move)) {
            command("execute as @e[type=!player] run data merge entity @s {NoAI:0b}");
            tell(caster(), "ultimate");
        } else {
            if (move.equals("bow") || move.equals("sickle")) {
                command("execute as @e[type=!player,x=0,y=" + (int) ground(X, Z) + ",z=2,distance=..7,sort=nearest,limit=1] run data merge entity @s {NoAI:0b}");
            }
            tell(caster(), "finish");
        }
    }

    /** What the one who stands by sees and hears of it, on film and in figures. */
    private static void film(String move, String name, int perTick) {
        boolean far = move.equals("lastword") || move.equals("fallingsky");
        Vec3[] from = new Vec3[2];
        set(move, new Vec3(isUltimate(move) ? -7.4 : -4.6, 0.0, isUltimate(move) ? move.equals("holdhere") ? -3.0 : -0.8 : 2.6), new Vec3(0.0, far ? 3.2 : 1.1, far ? 7.0 : isUltimate(move) ? 4.0 : 2.0),
                GameType.CREATIVE);
        add(2, () -> command("tick rate " + SLOW));
        add(2, () -> {
            both("roll " + name + " " + perTick);
            from[0] = watcher().position();
        });
        add(lasts(move), () -> go(move));
        add(4, () -> {
            both("cut");
            command("tick rate 20");
        });
        look(name, () -> {
            Map<String, String> watcher = seen("Watcher");
            Map<String, String> caster = seen("Caster");
            check(name + ": it was done (" + caster.get("moved") + " ticks of their own body)", number(caster, "moved") > 20 || move.equals("unmake"));
            check(name + ": the bystander saw their body move for " + watcher.get("moved") + " ticks", number(watcher, "moved") > 20 || move.equals("unmake"));
            check(name + ": and heard " + watcher.get("heard"), !watcher.getOrDefault("heard", "").isEmpty());
            check(name + ": the bystander's view stayed with their own eyes: " + watcher.get("away") + " blocks off, turned by " + watcher.get("turned") + " degrees, view " + watcher.get("view"),
                    number(watcher, "away") < 0.05 && watcher.get("view").equals("FIRST_PERSON"));
            check(name + ": nobody moved the bystander", watcher().position().distanceTo(from[0]) < 0.05);
            check(name + ": the caster's view is their own again: " + caster.get("view"), caster.get("view").equals("FIRST_PERSON"));
            nothingLeft(name);
        });
    }

    /** It is broken off in the middle: by leaving the game, by dying, or by going to another world. */
    private static void broken(String how, String move, int at) {
        String name = how + " in " + move + " at " + at;
        set(move, new Vec3(-5.0, 0.0, 1.0), new Vec3(0.0, 1.0, 4.0), GameType.CREATIVE);
        add(20, () -> {
            command("effect give @e[type=!player] minecraft:slowness 30 6 true"); // they stay where they are
            if (how.equals("world")) {
                prepareTheOther();
            }
        });
        add(1, () -> go(move));
        add(at + 1, () -> { });
        boolean[] was = new boolean[1];
        add(4, () -> {
            was[0] = Ultimates.isUsing(caster()) || Finishers.isFinishing(caster());
            switch (how) {
                case "leave" -> tell(caster(), "leave");
                case "die" -> caster().kill();
                default -> {
                    caster().teleportTo(server.getLevel(Level.NETHER), X, ground(X, Z), Z, 0.0f, 0.0f);
                }
            }
        });
        if (how.equals("leave")) {
            until(() -> { }, () -> server.getPlayerList().getPlayerCount() == 1, 6);
        } else {
            add(6, () -> { });
        }
        ask();
        add(1, () -> {
            check(name + ": they were in the middle of it", was[0]);
            check(name + ": a moment later nothing of it is left on the bystander's screen", seen("Watcher").get("showing").equals("false"));
            if (!how.equals("leave")) {
                check(name + ": and they are free again", !Ultimates.isUsing(caster()) && !Finishers.isFinishing(caster()));
            }
        });
        add(120, () -> { });
        if (how.equals("leave")) {
            until(() -> { }, () -> server.getPlayerList().getPlayerCount() == 2, 60);
            late(60);
        }
        add(1, () -> {
            if (how.equals("world")) {
                ServerLevel there = server.getLevel(Level.NETHER);
                List<? extends Mob> husks = there.getEntitiesOfClass(Mob.class, new AABB(caster().blockPosition()).inflate(16.0), mob -> mob.getTags().contains("there"));
                check(name + ": nobody over there was hit by it: " + healths(husks), husks.size() == 1 && husks.getFirst().getHealth() >= husks.getFirst().getMaxHealth());
                husks.forEach(Mob::discard);
                caster().teleportTo(server.overworld(), X, ground(X, Z), Z, 0.0f, 0.0f);
            }
        });
        add(how.equals("world") ? 60 : 1, () -> { }); // until their client has the mobs of this world again
        look(name, () -> {
            List<Mob> here = mobs();
            boolean done = !isUltimate(move) && at > 34;
            int splinters = move.equals("fallingsky") && at > 39 ? 1 : 0;
            check(name + ": those it was meant for are whole: " + healths(here), done || splinters > 0 || here.size() == (isUltimate(move) ? 5 : 2) && here.stream()
                    .allMatch(mob -> mob.getHealth() >= mob.getMaxHealth() || !isUltimate(move) && mob.getId() == target));
            check(name + ": the caster's view and body are their own again", seen("Caster").get("view").equals("FIRST_PERSON") && seen("Caster").get("hidden").equals("false"));
            nothingLeft(name);
        });
    }

    /** A floor in the other world at the same place, with somebody on it where the foes of this world stand. */
    private static void prepareTheOther() {
        int floor = (int) ground(X, Z) - 1;
        String in = "execute in minecraft:the_nether run ";
        String box = "fill -12 %d -8 12 %d 16 minecraft:%s";
        command(in + "forceload add -16 -16 16 32");
        command(in + String.format(Locale.ROOT, box, floor + 1, floor + 5, "air"));
        command(in + String.format(Locale.ROOT, box, floor, floor, "stone"));
        command(in + "summon minecraft:husk " + X + " " + (floor + 1) + " " + (Z + 4.0) + " {NoAI:1b,PersistenceRequired:1b,Tags:[\"there\"]}");
    }

    /** The bystander strikes the one that is being finished. */
    private static void shared(String move, boolean deadly) {
        String name = move + (deadly ? ", killed by the other meanwhile" : ", hit by the other meanwhile");
        set(move, new Vec3(-1.9, 0.0, move.equals("bow") ? 5.0 : 2.6), new Vec3(0.0, 1.2, move.equals("bow") ? 4.6 : 2.2), GameType.SURVIVAL);
        add(8, () -> {
            watcher().setItemInHand(InteractionHand.MAIN_HAND, deadly ? new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("minecraft:netherite_sword"))) : ItemStack.EMPTY);
            nearest(caster()).ifPresent(mob -> mob.setHealth(2.6f));
        });
        add(2, () -> both("roll shared-" + move + (deadly ? "-killed" : "-hit") + " 1"));
        add(10, () -> go(move));
        add(10, () -> {
            check(name + ": it is being finished", Finishers.isFinishing(caster()));
            tell(watcher(), "attack " + target);
        });
        add(1, () -> {
            float left = server.overworld().getEntity(target) instanceof Mob mob ? mob.getHealth() : 0.0f;
            check(name + ": the other's blow counted, " + left + " is left", deadly ? left <= 0.0f : left > 0.0f && left < 2.6f);
            if (deadly) {
                check(name + ": and the first one is let go", !Finishers.isFinishing(caster()));
            }
        });
        if (deadly) {
            ask();
            add(1, () -> check(name + ": neither screen shows it any longer", seen("Watcher").get("showing").equals("false") && seen("Caster").get("showing").equals("false")));
        }
        add(80, () -> { });
        add(4, () -> both("cut"));
        look(name, () -> {
            check(name + ": it is dead", server.overworld().getEntity(target) == null);
            check(name + ": the caster's view is their own again", seen("Caster").get("view").equals("FIRST_PERSON"));
            nothingLeft(name);
        });
    }

    /** Both want to finish the same one at the same moment. */
    private static void both() {
        set("axe", new Vec3(-1.9, 0.0, 2.6), new Vec3(0.0, 1.2, 2.2), GameType.SURVIVAL);
        add(4, () -> {
            watcher().setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("minecraft:netherite_sword"))));
            FinisherChecks.rested(watcher());
        });
        add(6, () -> nearest(caster()).ifPresent(mob -> {
            mob.invulnerableTime = 0;
            mob.setHealth(3.0f);
            mob.hurt(server.overworld().damageSources().generic(), 0.5f);
        }));
        add(10, () -> both("finish"));
        add(90, () -> check("two at once: one of them does it: " + Finishers.isFinishing(caster()) + ", " + Finishers.isFinishing(watcher()),
                Finishers.isFinishing(caster()) != Finishers.isFinishing(watcher())));
        look("two at once", () -> nothingLeft("two at once"));
    }

    /** The other player stands in the middle of it. */
    private static void friend(String move, boolean ofOneTeam) {
        String name = move + (ofOneTeam ? " on a friend of the same team" : " on a player of no team of theirs");
        boolean far = move.equals("lastword") || move.equals("fallingsky");
        add(1, () -> together = ofOneTeam);
        set(move, new Vec3(0.9, 0.0, far ? 9.4 : 3.2), new Vec3(0.0, 1.2, 0.0), GameType.SURVIVAL);
        add(2, () -> {
            command("effect give @e[type=zombie] minecraft:weakness 30 20 true"); // only what the move does counts
            command("effect give @e[type=husk] minecraft:weakness 30 20 true");
            before = watcher().getHealth();
        });
        add(lasts(move), () -> go(move));
        look(name, () -> {
            float lost = before - watcher().getHealth();
            check(name + ": costs them " + String.format(Locale.ROOT, "%.1f of %.1f", lost, watcher().getMaxHealth()), ofOneTeam ? lost <= 0.0f : lost > 0.0f);
            check(name + ": and hits those it is meant for: " + healths(mobs()), mobs().stream().anyMatch(mob -> mob.getHealth() < mob.getMaxHealth()) || mobs().size() < 5);
            nothingLeft(name);
        });
    }

    /** A real boss has an end of its own, whoever deals the last blow. A finisher never does: bosses cannot be finished. */
    private static void boss() {
        String name = "a boss killed by Last Word";
        set("lastword", new Vec3(-9.0, 0.0, 1.0), new Vec3(0.0, 2.4, 9.0), GameType.CREATIVE);
        add(20, () -> {
            command("kill @e[type=!player]");
            summon("cataclysm:netherite_monstrosity", place(0.0, 9.5), 0.0f, true); // still until the move begins, or its first blow throws them off their feet
            summon("minecraft:zombie", place(3.2, 8.2), 30.0f, true);
        });
        add(10, () -> {
            Mob boss = mobs().stream().max(java.util.Comparator.comparingDouble(Mob::getMaxHealth)).orElseThrow();
            boss.setHealth(6.0f);
            target = boss.getId();
            longestDead = 0;
            check(name + ": it cannot be finished", !Finishers.tryFinish(caster(), target));
            both("mark " + target);
        });
        add(2, () -> command("tick rate 10"));
        add(2, () -> both("roll boss 1"));
        add(1, () -> {
            before = 0.0f;
            go("lastword");
        });
        until(() -> { }, () -> {
            if (server.overworld().getEntity(target) instanceof LivingEntity boss) {
                if (before % 10 == 0 && before <= 80) {
                    log("    " + name + ": tick " + (int) before + ", " + boss.getHealth() + " of " + boss.getMaxHealth() + ", dying for " + boss.deathTime);
                }
                if (boss.isAlive() && before < 60) {
                    boss.setHealth(6.0f); // it heals itself while it fights nobody
                }
            }
            return server.overworld().getEntity(target) == null || ++before > 400.0f;
        }, 10);
        add(4, () -> {
            both("cut");
            command("tick rate 20");
        });
        look(name, () -> {
            check(name + ": it is dead", server.overworld().getEntity(target) == null);
            int here = number(seen("Watcher"), "dead");
            check(name + ": its own end is " + longestDead + " ticks long, and the bystander saw " + here + " of them, the caster " + seen("Caster").get("dead"),
                    longestDead > 0 && here >= longestDead - 4 && number(seen("Caster"), "dead") >= longestDead - 4);
            nothingLeft(name);
        });
    }

    // --- what is left ---

    private static void ask() {
        add(5, () -> {
            ANSWERS.clear();
            both("say");
        });
    }

    private static void look(String name, Runnable then) {
        ask();
        add(4, () -> {
            log("    " + name + ": caster " + seen("Caster"));
            log("    " + name + ": watcher " + seen("Watcher"));
            then.run();
        });
    }

    /** Neither on the server nor on either screen. */
    private static void nothingLeft(String name) {
        for (String who : new String[] {"Caster", "Watcher"}) {
            check(name + ": nothing of it is left on the " + who.toLowerCase(Locale.ROOT) + "'s screen", seen(who).get("showing").equals("false"));
            String missing = "";
            for (Mob mob : mobs()) {
                if (mob.isAlive() && !("," + seen(who).get("sees") + ",").contains("," + mob.getId() + ",")) {
                    missing += " " + mob;
                }
            }
            check(name + ": the " + who.toLowerCase(Locale.ROOT) + " sees every mob that is there" + missing, missing.isEmpty());
        }
        for (LivingEntity one : allOfThem()) {
            for (var what : List.of(Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH)) {
                var value = one.getAttribute(what);
                if (value != null) {
                    value.getModifiers().stream().filter(by -> by.id().getNamespace().equals(AscensionCombat.MOD_ID) && by.amount() <= -0.99)
                            .forEach(by -> check(name + ": " + one.getScoreboardName() + " can move again (" + by.id() + ")", false));
                }
            }
        }
    }

    private static List<LivingEntity> allOfThem() {
        List<LivingEntity> all = new ArrayList<>(mobs());
        all.addAll(server.getPlayerList().getPlayers());
        return all;
    }

    private static Map<String, String> seen(String who) {
        return ANSWERS.getOrDefault(who, Map.of("showing", "no answer", "view", "no answer", "sees", "", "hidden", "no answer"));
    }

    private static int number(Map<String, String> seen, String what) {
        return (int) Math.ceil(Double.parseDouble(seen.getOrDefault(what, "0")));
    }

    private static String healths(List<? extends Mob> mobs) {
        StringBuilder all = new StringBuilder();
        mobs.forEach(mob -> all.append(String.format(Locale.ROOT, " %.0f/%.0f", mob.getHealth(), mob.getMaxHealth())));
        return all.toString().strip();
    }

    // --- the place ---

    private static double ground(double x, double z) {
        return server.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
    }

    private static Vec3 place(double aside, double on) {
        return new Vec3(X + aside, ground(X + aside, Z + on), Z + on);
    }

    /** {@code at} and {@code looks} from the stage's middle, both as far over the ground as they say. */
    private static void put(ServerPlayer player, Vec3 at, Vec3 looks) {
        Vec3 feet = at.y > 1.0 ? at : place(at.x, at.z);
        Vec3 way = (looks.y > 20.0 ? looks : place(looks.x, looks.z).add(0.0, looks.y, 0.0)).subtract(feet.add(0.0, 1.62, 0.0));
        player.teleportTo(server.overworld(), feet.x, feet.y, feet.z, (float) Math.toDegrees(Math.atan2(-way.x, way.z)), (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
    }

    /** A hillside, a block up for every two on; the stage is a little way up it. */
    private static void slope(boolean there) {
        int floor = 81;
        for (int i = 0; i < 10; i++) {
            command("fill -18 " + (floor + i) + " " + (-6 + 2 * i) + " 18 " + (floor + i) + " 30 minecraft:" + (there ? "grass_block" : "air"));
        }
    }

    private static void summon(String type, Vec3 at, float health, boolean still) {
        command("summon " + type + " " + at.x + " " + at.y + " " + at.z + " {PersistenceRequired:1b," + (still ? "NoAI:1b," : "") + "Rotation:[180f,0f],DeathLootTable:\"minecraft:empty\""
                + (still ? ",ArmorItems:[{},{},{},{id:\"minecraft:leather_helmet\",count:1}]" : "")
                + (health > 0.0f ? ",Health:" + health + "f,attributes:[{id:\"minecraft:generic.max_health\",base:" + health + "d}]" : "") + "}");
    }

    private static List<Mob> mobs() {
        return server.overworld().getEntitiesOfClass(Mob.class, AABB.ofSize(place(0.0, 4.0), 90.0, 90.0, 90.0));
    }

    private static Optional<Mob> nearest(ServerPlayer player) {
        return mobs().stream().min(java.util.Comparator.comparingDouble(player::distanceToSqr));
    }

    // --- the two of them ---

    private static ServerPlayer caster() {
        return server.getPlayerList().getPlayerByName("Caster");
    }

    private static ServerPlayer watcher() {
        return server.getPlayerList().getPlayerByName("Watcher");
    }

    private static void tell(ServerPlayer player, String what) {
        if (player != null) {
            player.sendSystemMessage(Component.literal(TELLS + what));
        }
    }

    private static void both(String what) {
        tell(caster(), what);
        tell(watcher(), what);
    }

    private static void command(String line) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), line);
    }

    private static void check(String what, boolean holds) {
        checks++;
        if (!holds) {
            failures++;
        }
        log((holds ? "PASS " : "FAIL ") + what);
    }

    private static void log(String line) {
        System.out.println("[two-players] " + line);
    }
}
