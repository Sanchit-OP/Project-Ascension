package com.ascension.combat.internal.enchanting;

import com.ascension.combat.internal.mechanics.AbilityScaling;
import com.ascension.combat.internal.mechanics.MagicDamage;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Frostbite (melee weapons): blows chill a monster, a few in a row freeze it solid for two seconds, and the next blow or arrow breaks the ice, which
 * hurts it and everything near it.
 *
 * <p><b>Frozen is really still.</b> The mob's own tick is left out, so it neither walks, falls, bites, shoots nor swells; nothing about it is changed that
 * could be left behind. It is remembered on the mob and never saved, so a world that is closed in the middle opens with it thawed. A thawed mob cannot be
 * chilled again for a while, or a fast sword would hold it for ever. Bosses are only slowed, and what cannot freeze (strays, snow golems) is left alone.
 */
public final class FrostbiteEffects {

    static final ResourceKey<Enchantment> FROSTBITE = OwnEnchantments.key("frostbite");

    /** Placeholders to tune by playing. Blows needed: 6, 5, 4 by level. */
    static final int BLOWS = 7;
    static final int FROZEN_TICKS = 40;
    private static final long CHILL_LASTS = 80L;
    private static final long WARM_AFTER = 100L;
    private static final float SHATTER_PER_LEVEL = 4.0f;
    private static final float SHATTER_PER_AD = 0.4f;
    private static final double SHATTER_RADIUS = 3.0;
    /** What else the blow that froze it sets off (a sweep, lightning) comes within this and must not break the ice at once. */
    private static final long SETS = 3L;

    /** How cold one mob is. Kept on the mob, never saved. */
    public static final class Frost {
        int blows;
        long chilledAt;
        /** 0 while it is not frozen. */
        long frozenUntil;
        long warmUntil;
        float shatter;
    }

    private FrostbiteEffects() {
    }

    static void register(IEventBus bus) {
        bus.addListener(FrostbiteEffects::onDealt);
        bus.addListener(FrostbiteEffects::beforeTick);
    }

    static boolean isFrozen(LivingEntity entity) {
        return entity.hasData(EnchantingAttachments.FROST.get()) && entity.getData(EnchantingAttachments.FROST.get()).frozenUntil > entity.level().getGameTime();
    }

    private static void onDealt(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0.0f || !(event.getSource().getEntity() instanceof ServerPlayer player) || !(event.getEntity() instanceof Mob mob)) {
            return;
        }
        boolean blow = event.getSource().is(DamageTypes.PLAYER_ATTACK);
        if (!blow && !(event.getSource().getDirectEntity() instanceof AbstractArrow)) {
            return;
        }
        long now = mob.level().getGameTime();
        if (isFrozen(mob)) {
            Frost frost = mob.getData(EnchantingAttachments.FROST.get());
            if (now >= frost.frozenUntil - FROZEN_TICKS + SETS) {
                thaw(mob, frost, now);
                shatter(player, mob, frost.shatter);
            }
            return;
        }
        int level = blow ? OwnEnchantments.level(player, player.getMainHandItem(), FROSTBITE) : 0;
        if (level > 0 && mob.isAlive() && !mob.getType().is(EntityTypeTags.FREEZE_IMMUNE_ENTITY_TYPES)) {
            chill(player, mob, level, now);
        }
    }

    private static void chill(ServerPlayer player, Mob mob, int level, long now) {
        if (OwnEnchantments.isBoss(mob)) {
            mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40 + 20 * level, level - 1), player);
            return;
        }
        Frost frost = mob.getData(EnchantingAttachments.FROST.get());
        if (now < frost.warmUntil) {
            return;
        }
        frost.blows = now - frost.chilledAt > CHILL_LASTS ? 1 : frost.blows + 1;
        frost.chilledAt = now;
        ServerLevel world = player.serverLevel();
        world.sendParticles(ParticleTypes.SNOWFLAKE, mob.getX(), mob.getY(0.6), mob.getZ(), 2 + 2 * frost.blows, 0.25, 0.4, 0.25, 0.01);
        if (frost.blows < BLOWS - level) {
            return;
        }
        frost.blows = 0;
        frost.frozenUntil = now + FROZEN_TICKS;
        frost.shatter = SHATTER_PER_LEVEL * level + SHATTER_PER_AD * AbilityScaling.attackDamage(player);
        mob.setDeltaMovement(Vec3.ZERO);
        mob.setTicksFrozen(mob.getTicksRequiredToFreeze() + 1); // the game's own way of showing it
        world.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 0.8f, 0.7f);
        world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), mob.getX(), mob.getY(0.5), mob.getZ(), 24,
                mob.getBbWidth() * 0.4, mob.getBbHeight() * 0.3, mob.getBbWidth() * 0.4, 0.0);
    }

    private static void beforeTick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof Mob mob) || !mob.hasData(EnchantingAttachments.FROST.get()) || mob.level().isClientSide) {
            return;
        }
        Frost frost = mob.getData(EnchantingAttachments.FROST.get());
        if (frost.frozenUntil == 0L) {
            return;
        }
        long now = mob.level().getGameTime();
        if (now >= frost.frozenUntil || !mob.isAlive()) {
            thaw(mob, frost, now);
        } else {
            mob.invulnerableTime = 0; // it is counted down in the tick that is left out, and the next blow must land
            event.setCanceled(true);
        }
    }

    private static void thaw(Mob mob, Frost frost, long now) {
        frost.frozenUntil = 0L;
        frost.warmUntil = now + WARM_AFTER;
        mob.setTicksFrozen(0);
    }

    private static void shatter(ServerPlayer player, Mob ice, float damage) {
        ServerLevel world = player.serverLevel();
        world.playSound(null, ice.getX(), ice.getY(), ice.getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.0f, 0.8f);
        world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLUE_ICE.defaultBlockState()), ice.getX(), ice.getY(0.5), ice.getZ(), 60,
                ice.getBbWidth() * 0.5, ice.getBbHeight() * 0.35, ice.getBbWidth() * 0.5, 0.15);
        for (LivingEntity near : world.getEntitiesOfClass(LivingEntity.class, ice.getBoundingBox().inflate(SHATTER_RADIUS),
                one -> one == ice || OwnEnchantments.isMonster(one))) {
            if (near.isAlive()) {
                MagicDamage.applyStrike(near, world.damageSources().indirectMagic(player, player), damage);
            }
        }
    }
}
