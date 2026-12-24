package com.ascension.combat.internal.mobs;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.api.stat.CombatStat;
import com.ascension.combat.api.stat.CombatStats;
import com.ascension.combat.api.stat.StatSources;
import com.ascension.combat.internal.stat.StatDataMaps;
import com.ascension.combat.internal.stat.StatMap;
import com.ascension.combat.internal.ultimate.Ultimates;
import com.ascension.core.api.journal.Journal;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.core.Holder;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * Gives mobs their place in the stat model (docs/technical/combat-api.md section 3a) from data:
 * {@code data_maps/entity_type/mob_stats.json}, by mob type or by tier tag
 * (docs/technical/item-stats.md section 9, Sanchit 2026-10-15).
 *
 * <p>The tiers are entity tags, {@code #ascension_combat:tier/swarm} to {@code tier/boss}, and the
 * numbers are data: a new mod's boss joins a tier with one tag line, and any mod's boss in
 * NeoForge's {@code #c:bosses} is a boss here with no line at all. Until 2026-10-16 the tiers were
 * Java ({@code MobStatTier}), set once at startup through {@code EntityAttributeModificationEvent},
 * which runs before any datapack loads and so could never read data.
 *
 * <p>A mob's stats are applied as it enters a world, spawned or loaded, as one modifier per stat
 * ({@code ascension_combat:mob_stats/<stat>}) on top of its own attributes. Modifiers rather than
 * base values: they never fight a mod that scales a mob by setting its base values. They are written
 * again every time the mob comes back, so the data is always the truth. A {@code /reload} re-applies
 * them to every loaded mob, once.
 *
 * <p>Only what changes Max Health is also saved with the mob ({@link #put}). The game reads a mob's
 * health back before we get to see the mob, and cuts it to the maximum it has at that moment: until
 * 2026-12-24 the Ender Dragon came back from an unloaded chunk with 200 of its 4,550 Health.
 *
 * <p>HP and Attack Damage are left to vanilla: those already vary per mob (a Zombie's 20 HP versus a
 * Ravager's 100), unlike Armor and Magic Resist. The data could set them too.
 */
public final class MobStats {

    private static final String ID_PATH_PREFIX = "mob_stats/";
    private static final ResourceLocation DIFFICULTY_HEALTH =
            ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, ID_PATH_PREFIX + "difficulty_health");
    private static final ResourceLocation DIFFICULTY_ATTACK_DAMAGE =
            ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, ID_PATH_PREFIX + "difficulty_attack_damage");

    private MobStats() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(MobStats::onJoinLevel);
        gameBus.addListener(MobStats::onDatapackSync);
        gameBus.addListener((AddReloadListenerEvent event) -> event.addListener(DifficultyScaling.INSTANCE));
        StatSources.register(ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, ID_PATH_PREFIX),
                Component.translatable("stat_source.ascension_combat.mob_type"));
    }

    private static void onJoinLevel(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof LivingEntity living) {
            applyKeepingHealth(living, !event.loadedFromDisk() && !hasHealthShare(living));
        }
    }

    /**
     * Brings the stats in line and the health with them, when the maximum changes. A mob new to the world starts full, and
     * so does one that was full at its old maximum: a boss its structure was built with, a mob from a world saved before its share was saved
     * with it, or one the difficulty was raised under. A hurt mob keeps the health it has.
     */
    private static void applyKeepingHealth(LivingEntity living, boolean newToTheWorld) {
        float mostBefore = living.getMaxHealth();
        boolean full = living.getHealth() >= mostBefore;
        apply(living);
        if (living instanceof Mob && living.isAlive() && living.getMaxHealth() != mostBefore) {
            living.setHealth(full || newToTheWorld ? living.getMaxHealth() : living.getHealth());
            if (full && !newToTheWorld && living.getType().is(Ultimates.BOSSES)) {
                Journal.entry(Journal.Mark.GUARD, "boss_health_mended").at(living.level().dimension(), living.position())
                        .put("boss", EntityType.getKey(living.getType())).put("from", Math.round(mostBefore)).put("to", Math.round(living.getMaxHealth())).write();
            }
        }
    }

    private static boolean hasHealthShare(LivingEntity living) {
        AttributeInstance health = living.getAttribute(Attributes.MAX_HEALTH);
        return health != null && health.getModifier(DIFFICULTY_HEALTH) != null;
    }

    private static void onDatapackSync(OnDatapackSyncEvent event) {
        // A player joining fires this too; only a reload changes the data under live mobs.
        if (event.getPlayer() != null) {
            return;
        }
        for (ServerLevel level : event.getPlayerList().getServer().getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof LivingEntity living) {
                    applyKeepingHealth(living, false);
                }
            }
        }
    }

    /** Brings one mob's type stats in line with the data: added or updated, or removed if gone. */
    private static void apply(LivingEntity living) {
        applyDifficulty(living);
        StatMap data = BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(living.getType()).getData(StatDataMaps.MOB_STATS);
        for (CombatStat stat : CombatStats.all()) {
            AttributeInstance instance = living.getAttribute(stat.attribute());
            if (instance == null) {
                continue;
            }

            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, ID_PATH_PREFIX + stat.name());
            Double written = data == null ? null : data.stats().get(stat);
            if (written == null || written == 0.0) {
                instance.removeModifier(id);
            } else {
                put(living, instance, stat.modifier(id, written));
            }
        }
    }

    /** Adds or updates one modifier. One on a mob's Max Health is saved with the mob, so that its saved health still fits when it is read back. */
    private static void put(LivingEntity living, AttributeInstance instance, AttributeModifier modifier) {
        if (living instanceof Mob && instance.getAttribute().is(Attributes.MAX_HEALTH)) {
            instance.addOrReplacePermanentModifier(modifier);
        } else {
            instance.addOrUpdateTransientModifier(modifier);
        }
    }

    /**
     * The world difficulty's share (docs/progression/balance.md section 2): percent of the mob's own
     * base health and attack damage, as one modifier each. A mob keeps the difficulty it
     * entered or was last reloaded under; changing difficulty reaches it on the next reload or rejoin.
     */
    private static void applyDifficulty(LivingEntity living) {
        if (!(living instanceof Mob)) {
            return;
        }
        DifficultyScaling.Scale scale = DifficultyScaling.INSTANCE.scaleFor(living.getType(), living.level().getDifficulty());
        if (scale.hasHealthTotal()) {
            setTotalHealth(living, scale.healthTotal());
        } else {
            setPercent(living, Attributes.MAX_HEALTH, DIFFICULTY_HEALTH, scale.healthPercent());
        }
        setPercent(living, Attributes.ATTACK_DAMAGE, DIFFICULTY_ATTACK_DAMAGE, scale.attackDamagePercent());
    }

    /**
     * Makes the mob's maximum health exactly {@code total}, whatever else it has.
     *
     * <p>Measured with this mod's own modifier taken off, so it is the mob's base and everything other mods have added
     * (Cataclysm's Ender Golem and Ender Guardian each carry an {@code animation_health} modifier of +150% of their
     * base, which an earlier version of this method, working from the base alone, added on top of the total).
     * The modifier is a flat addition, so it is sized to land the final figure on {@code total} even when something
     * else multiplies health. Applying it again gives the same answer. Health another mod changes after this runs is
     * not followed until the next reload or rejoin.
     */
    private static void setTotalHealth(LivingEntity living, double total) {
        AttributeInstance instance = living.getAttribute(Attributes.MAX_HEALTH);
        if (instance == null) {
            return;
        }
        instance.removeModifier(DIFFICULTY_HEALTH);
        double without = instance.getValue();
        double flat = instance.getBaseValue();
        for (AttributeModifier modifier : instance.getModifiers()) {
            if (modifier.operation() == AttributeModifier.Operation.ADD_VALUE) {
                flat += modifier.amount();
            }
        }
        // value = flat * multiplier, so the flat part has to become total / multiplier, and the multiplier is without / flat.
        double amount = flat > 0.0 && without > 0.0 ? flat * (total / without - 1.0) : total - without;
        put(living, instance, new AttributeModifier(DIFFICULTY_HEALTH, amount, AttributeModifier.Operation.ADD_VALUE));
    }

    private static void setPercent(LivingEntity living, Holder<Attribute> attribute, ResourceLocation id, double percent) {
        AttributeInstance instance = living.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        if (percent == 0.0) {
            instance.removeModifier(id);
        } else {
            put(living, instance, new AttributeModifier(id, percent / 100.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
    }
}
