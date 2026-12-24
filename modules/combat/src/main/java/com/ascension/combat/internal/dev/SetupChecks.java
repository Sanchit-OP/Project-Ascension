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
 * healed. {@code tools/setups.py --server <file>} writes the file, so the calculation there can be held against the game.
 */
public final class SetupChecks {

    private static final String TRIGGER = "setup-checks.json";
    private static final int SETTLE = 60;
    private static final int LIMIT = 20 * 240;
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
            join(server, level);
            clock = -100;
        }
        standIn.doTick();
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
            dress(fights.get(next).getAsJsonObject());
        } else if (clock == SETTLE) {
            begin(level, fights.get(next).getAsJsonObject());
        } else if (clock > SETTLE) {
            fight(level, fights.get(next).getAsJsonObject());
        }
    }

    private static void join(MinecraftServer server, ServerLevel level) {
        GameProfile profile = new GameProfile(UUID.nameUUIDFromBytes("OfflinePlayer:SetupChecks".getBytes(java.nio.charset.StandardCharsets.UTF_8)), "SetupChecks");
        standIn = new ServerPlayer(server, level, profile, ClientInformation.createDefault());
        server.getPlayerList().placeNewPlayer(new FakeConnection(), standIn, CommonListenerCookie.createInitial(profile, false));
        standIn.setGameMode(GameType.SURVIVAL);
        standIn.setInvulnerable(false);
        server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
        for (BlockPos pos : BlockPos.betweenClosed(-12, 199, -12, 12, 199, 12)) {
            level.setBlockAndUpdate(pos, Blocks.BEDROCK.defaultBlockState());
        }
        standIn.teleportTo(level, 0.5, 200.0, 0.5, 0.0f, 0.0f);
        server.tickRateManager().requestGameToSprint(20 * 3600);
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
        boss.moveTo(0.5, 200.0, 3.5, 180.0f, 0.0f);
        ((Mob) boss).setPersistenceRequired();
        ((Mob) boss).setNoAi(!fight.get("fights_back").getAsBoolean());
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
        if (boss instanceof Warden warden && ticks % 20 == 1) {
            warden.increaseAngerAt(standIn, 150, false);
        }
        level.getEntitiesOfClass(Wolf.class, standIn.getBoundingBox().inflate(32.0)).forEach(wolf -> wolf.setTarget(boss));
        boolean over = boss.isDeadOrDying() || boss.isRemoved();
        if (!over && !died && standIn.distanceTo(boss) < 5.0f + boss.getBbWidth() / 2.0f && standIn.getAttackStrengthScale(0.5f) >= 1.0f) {
            boss.invulnerableTime = 0;      // Better Combat lets a fast weapon's next blow through; between a player's blows the pause stands, for the wolves too
            standIn.attack(boss);
            swings++;
        }
        lowest = Math.min(lowest, standIn.getHealth() / standIn.getMaxHealth());
        if (over || died || ticks >= LIMIT) {
            float seconds = ticks / 20.0f;
            log(fight.get("name").getAsString() + (over ? ": KILLED it in " : died ? ": DIED after " : ": NOT DONE after ") + seconds + " s; " + swings + " swings, " + dealt / seconds
                    + " damage a second (wolves " + bitten / seconds + "), healed " + healed / seconds + " a second, " + blows + " blows of " + (blows == 0 ? 0 : taken / blows) + ", lowest health "
                    + Math.round(lowest * 100) + "%, boss left with " + Math.round(boss.getHealth()));
            boss.discard();
            next++;
            clock = -20;
        }
    }

    private static void onDamage(LivingDamageEvent.Post event) {
        if (event.getEntity() == boss && !died) {
            dealt += event.getNewDamage();
            if (event.getSource().getEntity() instanceof Wolf) {
                bitten += event.getNewDamage();
            }
        } else if (event.getEntity() == standIn && event.getSource().getEntity() == boss && boss != null) {
            blows++;
            taken += event.getNewDamage();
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
