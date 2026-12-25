package com.ascension.combat.internal.dev;

import com.ascension.combat.api.rune.RunePath;
import com.ascension.combat.api.stat.CombatStat;
import com.ascension.combat.api.stat.CombatStats;
import com.ascension.combat.internal.CombatAttachments;
import com.ascension.combat.internal.rune.RuneModifiers;
import com.ascension.combat.internal.rune.RunePage;
import com.ascension.combat.internal.rune.Runes;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * A development aid, dormant unless a file named {@code setup-checks.json} sits in the game directory: on a dedicated server a stand-in player in a whole
 * setup (weapon, armour, runes, the stats of its skill points) fights real bosses, one after the other, and the log says how long it took and what it took and
 * healed. A fight's {@code mode} is {@code kill} (the boss stands still), {@code awake} (it strikes back as it likes) or {@code row} (the player does nothing
 * and takes the boss's own clean blows, one after the other, until dead). {@code tools/setups.py --server <file>} writes the file, so the calculation there can be held against the game.
 */
public final class SetupChecks {

    private static final String TRIGGER = "setup-checks.json";
    private static final int SETTLE = 90;       // a player who just joined cannot be hurt for sixty ticks
    private static final int LIMIT = 20 * 240;
    private static final int LIMIT_AWAKE = 20 * 120;
    private static final int FLOOR = 24;
    private static final Map<String, CombatStat> STATS = Map.of("health", CombatStats.HEALTH, "attack_damage", CombatStats.ATTACK_DAMAGE, "attack_speed", CombatStats.ATTACK_SPEED,
            "armor", CombatStats.ARMOR, "magic_resist", CombatStats.MAGIC_RESIST, "omnivamp", CombatStats.OMNIVAMP, "lethality", CombatStats.LETHALITY, "magic_power", CombatStats.MAGIC_POWER,
            "armor_penetration", CombatStats.ARMOR_PENETRATION, "magic_penetration", CombatStats.MAGIC_PENETRATION);

    private static JsonArray fights;
    private static ServerPlayer standIn;
    private static LivingEntity boss;
    private static int next;
    private static int clock;
    private static int swings;
    private static int blows;
    private static float dealt;
    private static float bitten;
    private static float healed;
    private static float taken;
    private static float lowest;
    private static boolean died;
    private static float biggest;
    private static float first;
    private static boolean friend;
    private static int nextShot;
    private static int draw;
    private static int lastHunt;

    private SetupChecks() {
    }

    public static void register(IEventBus bus) {
        Path file = FMLPaths.GAMEDIR.get().resolve(TRIGGER);
        if (!Files.exists(file)) {
            return;
        }
        try {
            fights = JsonParser.parseString(Files.readString(file)).getAsJsonArray();
            Files.delete(file);
        } catch (IOException e) {
            log("cannot read " + file + ": " + e);
            return;
        }
        bus.addListener(SetupChecks::onTick);
        bus.addListener(EventPriority.LOWEST, SetupChecks::onDamage);
        bus.addListener(EventPriority.LOWEST, SetupChecks::onHeal);
        bus.addListener(EventPriority.HIGHEST, SetupChecks::onDeath);
    }

    private static void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel level = server.overworld();
        if (standIn == null) {
            clear(level);
            server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
            server.tickRateManager().requestGameToSprint(20 * 7200);
            join(server, level);
            clock = -100;
        }
        standIn.doTick();
        if (clock < SETTLE && !level.isPositionEntityTicking(new BlockPos(0, 200, 0))) {
            return;     // the ground there is still loading
        }
        clock++;
        if (clock < 0) {
            return;
        }
        if (clock == 0) {
            if (next >= fights.size()) {
                log("RESULT: " + fights.size() + " fights");
                standIn = null;
                clock = Integer.MIN_VALUE;
                server.halt(false);
                return;
            }
            server.getPlayerList().remove(standIn);
            join(server, level);        // a new one for each fight: no cooldown of the last fight is left
            dress(fights.get(next).getAsJsonObject());
        } else if (clock == SETTLE) {
            begin(level, fights.get(next).getAsJsonObject());
        } else if (clock > SETTLE) {
            fight(level, fights.get(next).getAsJsonObject());
        }
    }

    private static void join(MinecraftServer server, ServerLevel level) {
        GameProfile profile = new GameProfile(UUID.nameUUIDFromBytes(("OfflinePlayer:Setup" + next).getBytes(java.nio.charset.StandardCharsets.UTF_8)), "Setup" + next);
        standIn = new ServerPlayer(server, level, profile, ClientInformation.createDefault());
        server.getPlayerList().placeNewPlayer(new FakeConnection(), standIn, CommonListenerCookie.createInitial(profile, false));
        standIn.setGameMode(GameType.SURVIVAL);
        standIn.setInvulnerable(false);
        standIn.teleportTo(level, 0.5, 200.0, 0.5, 0.0f, 0.0f);
    }

    private static void clear(ServerLevel level) {
        for (BlockPos pos : BlockPos.betweenClosed(-FLOOR, 199, -FLOOR, FLOOR, 199, FLOOR)) {
            level.setBlockAndUpdate(pos, Blocks.BEDROCK.defaultBlockState());
        }
        // Only the chunks around the world's spawn tick by themselves, and that may be far from here: a boss would stand frozen, and nobody could hurt the player.
        for (int x = -3; x <= 2; x++) {
            for (int z = -3; z <= 2; z++) {
                level.setChunkForced(x, z, true);
            }
        }
    }

    private static ItemStack item(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
    }

    private static void dress(JsonObject fight) {
        standIn.getInventory().clearContent();
        standIn.removeAllEffects();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            String name = slot.getName();
            if (fight.has(name)) {
                standIn.setItemSlot(slot, item(fight.get(name).getAsString()));
            }
        }
        List<ResourceLocation> small = new java.util.ArrayList<>();
        fight.getAsJsonArray("minors").forEach(rune -> small.add(Runes.id(rune.getAsString())));
        standIn.getData(CombatAttachments.RUNE_PAGE).set(new RunePage(Optional.of(RunePath.valueOf(fight.get("path").getAsString().toUpperCase(java.util.Locale.ROOT))),
                Optional.of(Runes.id(fight.get("keystone").getAsString())), small, Optional.empty(), List.of(), List.of()));
        RuneModifiers.refresh(standIn);
        JsonObject extra = fight.getAsJsonObject("extra");
        STATS.forEach((name, stat) -> RuneModifiers.setStat(standIn, stat, Runes.id("setup_check/" + name), extra.has(name) ? extra.get(name).getAsDouble() : 0.0));
        clock = 0;
    }

    private static void begin(ServerLevel level, JsonObject fight) {
        level.getEntitiesOfClass(Mob.class, standIn.getBoundingBox().inflate(64.0)).forEach(mob -> mob.discard());
        standIn.teleportTo(0.5, 200.0, 0.5);
        standIn.setHealth(standIn.getMaxHealth());
        standIn.setAbsorptionAmount(0.0f);
        standIn.getFoodData().setFoodLevel(17);     // food heals nobody below eighteen
        standIn.getFoodData().setSaturation(0.0f);
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(fight.get("boss").getAsString()));
        boss = (LivingEntity) type.create(level);
        boss.moveTo(0.5, 200.0, fight.has("blocks") ? 0.5 + fight.get("blocks").getAsDouble() : 3.5, 180.0f, 0.0f);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(com.ascension.combat.internal.mechanics.ArrowsOnBosses.class);
        if (!fight.has("held") || !fight.get("held").getAsBoolean()) {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(com.ascension.combat.internal.mechanics.ArrowsOnBosses.class);
        }
        if (standIn.getMainHandItem().is(net.minecraft.world.item.Items.CROSSBOW)) {
            var all = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
            standIn.getMainHandItem().enchant(all.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.MULTISHOT), 1);
            standIn.getMainHandItem().enchant(all.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.QUICK_CHARGE), 3);
        }
        ((Mob) boss).setPersistenceRequired();
        ((Mob) boss).setNoAi(!mode(fight).equals("awake"));
        level.addFreshEntity(boss);
        boss.setHealth(boss.getMaxHealth());
        for (int i = 0; i < fight.get("wolves").getAsInt(); i++) {
            Wolf wolf = EntityType.WOLF.create(level);
            wolf.moveTo(-1.5 + i, 200.0, 1.0, 0.0f, 0.0f);
            wolf.tame(standIn);
            wolf.setHealth(wolf.getMaxHealth());
            level.addFreshEntity(wolf);
        }
        swings = blows = 0;
        dealt = bitten = healed = taken = 0.0f;
        lowest = 1.0f;
        biggest = 0.0f;
        died = false;
        log(fight.get("name").getAsString() + ": health " + standIn.getMaxHealth() + ", Armor " + stat(CombatStats.ARMOR) + ", Magic Resist " + stat(CombatStats.MAGIC_RESIST) + ", Attack Damage "
                + stat(CombatStats.ATTACK_DAMAGE) + ", swings a second " + 20.0f / standIn.getCurrentItemAttackStrengthDelay() + ", Omnivamp " + stat(CombatStats.OMNIVAMP) + ", Magic Power "
                + stat(CombatStats.MAGIC_POWER) + ", Lethality " + stat(CombatStats.LETHALITY) + "; the boss has " + boss.getMaxHealth());
    }

    private static double stat(CombatStat stat) {
        return Math.round(10.0 * com.ascension.combat.api.stat.StatReader.value(standIn, stat)) / 10.0;
    }

    private static void fight(ServerLevel level, JsonObject fight) {
        int ticks = clock - SETTLE;
        if (!mode(fight).equals("awake") && standIn.distanceToSqr(0.5, 200.0, 0.5) > 1.0) {
            log("pushed to " + standIn.position() + ", put back");
            standIn.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            standIn.moveTo(0.5, 200.0, 0.5);
        }
        if (mode(fight).equals("row")) {
            row(level, fight, ticks);
            return;
        }
        if (mode(fight).equals("bow")) {
            bow(level, fight, ticks);
            return;
        }
        if (mode(fight).equals("awake")) {
            ((Mob) boss).setTarget(standIn);
            follow();
        }
        if (boss instanceof Warden warden && ticks % 20 == 1) {
            warden.increaseAngerAt(standIn, 150, false);
        }
        level.getEntitiesOfClass(Wolf.class, standIn.getBoundingBox().inflate(32.0)).forEach(wolf -> wolf.setTarget(boss));
        boolean over = boss.isDeadOrDying() || boss.isRemoved() || boss.getHealth() <= 1.0f;      // the Dragon stops at 1 and dies in her own time
        if (!over && !died && standIn.distanceTo(boss) < 5.0f + boss.getBbWidth() / 2.0f && standIn.getAttackStrengthScale(0.5f) >= 1.0f) {
            boss.invulnerableTime = 0;      // Better Combat lets a fast weapon's next blow through; between a player's blows the pause stands, for the wolves too
            standIn.attack(boss instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon ? dragon.head : boss);
            swings++;
        }
        lowest = Math.min(lowest, standIn.getHealth() / standIn.getMaxHealth());
        if (over || died || ticks >= (mode(fight).equals("awake") ? LIMIT_AWAKE : LIMIT)) {
            float seconds = ticks / 20.0f;
            log(fight.get("name").getAsString() + (over ? ": KILLED it in " : died ? ": DIED after " : ": NOT DONE after ") + seconds + " s; " + swings + " swings, " + dealt / seconds
                    + " damage a second (wolves " + bitten / seconds + "), healed " + healed / seconds + " a second, " + blows + " blows of " + (blows == 0 ? 0 : taken / blows) + ", the biggest " + biggest + ", lowest health "
                    + Math.round(lowest * 100) + "%, boss left with " + Math.round(boss.getHealth())
                    + (boss instanceof Warden warden ? "; the Warden is " + warden.getAngerLevel() + ", " + warden.getPose() + ", doing " + warden.getBrain().getActiveActivities() + ", after " + warden.getTarget() : ""));
            boss.discard();
            next++;
            clock = -20;
        }
    }

    /** Walks after a boss that left, at a sprinter's pace, as far as the floor goes; never out of a blow's way. */
    /**
     * Shots at a boss that stands still, with real arrows, alone or beside a friend whose sword lands every so many ticks; with the rule that an arrow counts whole
     * on a boss ({@code ArrowsOnBosses}) or without. The friend's blows take no health: only what the archer does is counted.
     */
    private static void bow(ServerLevel level, JsonObject fight, int ticks) {
        int gap = fight.get("friend").getAsInt();
        if (gap > 0 && ticks % gap == 0 && boss.getHealth() > 200.0f) {
            float before = boss.getHealth();
            friend = true;
            boss.invulnerableTime = 0;      // as Better Combat does before every blow
            boss.hurt(level.damageSources().generic(), 80.0f);
            friend = false;
            boss.setHealth(before);
        }
        ItemStack weapon = standIn.getMainHandItem();
        if (ticks == 1) {
            nextShot = 20;
            draw = 20;
            lastHunt = -200;
        }
        if (ticks >= nextShot && boss.isAlive()) {
            standIn.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, boss.getBoundingBox().getCenter().add(0.0, 0.003 * standIn.distanceToSqr(boss), 0.0));
            standIn.getInventory().setItem(9, new ItemStack(net.minecraft.world.item.Items.ARROW, 64));
            if (weapon.getItem() instanceof net.minecraft.world.item.CrossbowItem crossbow) {
                ItemStack arrow = new ItemStack(net.minecraft.world.item.Items.ARROW);
                weapon.set(net.minecraft.core.component.DataComponents.CHARGED_PROJECTILES,
                        net.minecraft.world.item.component.ChargedProjectiles.of(List.of(arrow, arrow.copy(), arrow.copy())));
                crossbow.performShooting(level, standIn, net.minecraft.world.InteractionHand.MAIN_HAND, weapon, 3.15f, 1.0f, null);
                nextShot = ticks + 12;      // Quick Charge III loads in ten ticks; and two for the finger
            } else {
                weapon.releaseUsing(level, standIn, weapon.getUseDuration(standIn) - draw);
                lastHunt = draw > 20 ? ticks : lastHunt;
                draw = weapon.is(com.ascension.combat.internal.CombatContent.HEARTWOOD_OF_PALLAS.get()) && ticks - lastHunt >= 300 ? 36 : 20;
                nextShot = ticks + draw;
            }
            swings++;
        }
        if (ticks % 5 == 0) {
            com.ascension.combat.internal.weapons.GaleforceEffects.tryActivate(standIn);        // asks for itself whether it is the weapon and is ready
        }
        boolean over = boss.isDeadOrDying() || boss.isRemoved() || boss instanceof net.minecraft.world.entity.boss.wither.WitherBoss && boss.getHealth() <= boss.getMaxHealth() / 2.0f;
        if (over || ticks >= 20 * 40) {
            float seconds = (ticks - 20) / 20.0f;
            log(fight.get("name").getAsString() + ": SHOT " + swings + " times in " + seconds + " s, " + blows + " arrows counted, " + dealt / seconds + " damage a second, boss left with "
                    + Math.round(boss.getHealth()));
            level.getEntitiesOfClass(net.minecraft.world.entity.projectile.AbstractArrow.class, standIn.getBoundingBox().inflate(64.0)).forEach(net.minecraft.world.entity.Entity::discard);
            boss.discard();
            next++;
            clock = -20;
        }
    }

    private static void follow() {
        net.minecraft.world.phys.Vec3 way = new net.minecraft.world.phys.Vec3(boss.getX() - standIn.getX(), 0.0, boss.getZ() - standIn.getZ());
        if (way.length() > 2.5 + boss.getBbWidth() / 2.0) {
            net.minecraft.world.phys.Vec3 to = standIn.position().add(way.normalize().scale(0.28));
            standIn.moveTo(net.minecraft.util.Mth.clamp(to.x, -FLOOR, FLOOR), 200.0, net.minecraft.util.Mth.clamp(to.z, -FLOOR, FLOOR));
        }
        standIn.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, boss.getBoundingBox().getCenter());
    }

    private static String mode(JsonObject fight) {
        return fight.get("mode").getAsString();
    }

    /** The boss's own clean blows, as strong as it deals them: a fist by its Attack Damage, a skull or a dragon's head by the game's fixed number. */
    private static void row(ServerLevel level, JsonObject fight, int ticks) {
        if (!died && blows < 60 && ticks < LIMIT) {
            if (ticks % Math.max(1, Math.round(20.0f * fight.get("gap").getAsFloat())) == 1) {
                float fixed = fight.get("damage").getAsFloat();
                float damage = (fixed > 0.0f ? fixed : (float) boss.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) * fight.get("times").getAsFloat())
                        + fight.get("share").getAsFloat() * standIn.getMaxHealth();
                standIn.invulnerableTime = 0;
                standIn.hurt(fight.get("skull").getAsBoolean() ? level.damageSources().witherSkull(new net.minecraft.world.entity.projectile.WitherSkull(level, boss,
                        net.minecraft.world.phys.Vec3.ZERO), boss) : level.damageSources().mobAttack(boss), damage);
            }
            return;
        }
        log(fight.get("name").getAsString() + ": SURVIVED " + (died ? blows - 1 : blows) + " in a row; the first took " + Math.round(first) + ", the biggest "
                + Math.round(biggest) + " of " + Math.round(standIn.getMaxHealth()) + " health");
        boss.discard();
        next++;
        clock = -20;
    }

    private static void onDamage(LivingDamageEvent.Post event) {
        if (event.getEntity() == boss && !died && !friend) {
            dealt += event.getNewDamage();
            blows += mode(fights.get(next).getAsJsonObject()).equals("bow") && event.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow ? 1 : 0;
            if (event.getSource().getEntity() instanceof Wolf) {
                bitten += event.getNewDamage();
            }
        } else if (event.getEntity() == standIn && event.getSource().getEntity() == boss && boss != null) {
            float whole = event.getNewDamage() + event.getReduction(net.neoforged.neoforge.common.damagesource.DamageContainer.Reduction.ABSORPTION);
            taken += whole;
            if (com.ascension.combat.internal.lingering.Lingering.isBeat()) {
                return;     // Not Yet paying off an earlier blow: it hurts, but it is no blow
            }
            first = blows == 0 ? whole : first;
            blows++;
            biggest = Math.max(biggest, whole);
        }
    }

    private static void onHeal(LivingHealEvent event) {
        if (event.getEntity() == standIn) {
            healed += event.getAmount();
        }
    }

    private static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() == standIn && standIn != null) {
            died = true;
            event.setCanceled(true);
            standIn.setHealth(1.0f);
        }
    }

    private static void log(String line) {
        System.out.println("[setup-checks] " + line);
    }
}
