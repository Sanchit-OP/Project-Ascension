package com.ascension.combat.internal.enchanting;

import com.ascension.combat.internal.mechanics.AbilityScaling;
import com.ascension.combat.internal.mechanics.Dash;
import com.ascension.combat.internal.net.DashPayload;
import com.ascension.combat.api.stat.CombatStats;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Two enchantments for shields. The table does not take a shield, so they come as books and go on at an anvil.
 *
 * <ul>
 *   <li><b>Mirror</b>: an arrow, fireball or skull that the shield blocks flies back to where its bearer looks, and is theirs from then on. Only what
 *       the shield would have blocked: from the front, with the shield already up, and not a piercing arrow.</li>
 *   <li><b>Shield Rush</b>: raising the shield in the middle of a sprint carries its bearer forward ({@link Dash}), and monsters in the way are struck and
 *       thrown aside, each once.</li>
 * </ul>
 */
public final class ShieldEnchantEffects {

    static final ResourceKey<Enchantment> MIRROR = OwnEnchantments.key("mirror");
    static final ResourceKey<Enchantment> SHIELD_RUSH = OwnEnchantments.key("shield_rush");

    /** Placeholders to tune by playing. */
    private static final double LEAST_SPEED = 1.5;
    private static final double RUSH_BLOCKS = 5.0;
    private static final double RUSH_BLOCKS_PER_LEVEL = 1.0;
    private static final long RUSH_WAIT = 140L;
    private static final long RUSH_WAIT_LESS_PER_LEVEL = 20L;
    private static final float RUSH_DAMAGE_PER_LEVEL = 4.0f;
    private static final float RUSH_DAMAGE_PER_ARMOR = 0.1f;
    private static final float RUSH_HUNGER = 2.0f;

    /** One rush: until when it strikes, when the next may come, and whom it has struck. Kept on the player, never saved. */
    public static final class Rush {
        long until;
        long readyAt;
        final IntSet struck = new IntOpenHashSet();
    }

    private ShieldEnchantEffects() {
    }

    static void register(IEventBus bus) {
        bus.addListener(ShieldEnchantEffects::onImpact);
        bus.addListener(ShieldEnchantEffects::onRaise);
        bus.addListener(ShieldEnchantEffects::onPlayerTick);
    }

    private static void onImpact(ProjectileImpactEvent event) {
        Projectile projectile = event.getProjectile();
        if (!(event.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof ServerPlayer player) || projectile.getOwner() == player
                || !(projectile instanceof AbstractArrow || projectile instanceof AbstractHurtingProjectile)
                || OwnEnchantments.level(player, player.getUseItem(), MIRROR) <= 0) {
            return;
        }
        DamageSource blow = projectile instanceof AbstractArrow arrow ? player.damageSources().arrow(arrow, arrow.getOwner())
                : player.damageSources().mobProjectile(projectile, projectile.getOwner() instanceof LivingEntity shooter ? shooter : null);
        if (!player.isDamageSourceBlocked(blow)) {
            return;
        }
        event.setCanceled(true);
        double speed = Math.max(LEAST_SPEED, projectile.getDeltaMovement().length());
        projectile.deflect(ProjectileDeflection.AIM_DEFLECT, player, player, true);
        Vec3 look = player.getLookAngle();
        projectile.setPos(player.getEyePosition().add(look.scale(0.6)));
        projectile.setDeltaMovement(look.scale(speed));
        projectile.hurtMarked = true;
        player.getUseItem().hurtAndBreak(1, player, LivingEntity.getSlotForHand(player.getUsedItemHand()));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0f, 1.5f);
        player.serverLevel().sendParticles(ParticleTypes.CRIT, projectile.getX(), projectile.getY(), projectile.getZ(), 8, 0.1, 0.1, 0.1, 0.2);
    }

    private static void onRaise(LivingEntityUseItemEvent.Start event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isSprinting() || !event.getItem().canPerformAction(ItemAbilities.SHIELD_BLOCK)) {
            return;
        }
        int level = OwnEnchantments.level(player, event.getItem(), SHIELD_RUSH);
        long now = player.level().getGameTime();
        if (level <= 0 || !Dash.possible(player) || player.isFallFlying() || player.getFoodData().getFoodLevel() <= 6
                || now < player.getData(EnchantingAttachments.RUSH.get()).readyAt) {
            return;
        }
        Rush rush = player.getData(EnchantingAttachments.RUSH.get());
        rush.struck.clear();
        rush.until = now + Dash.TICKS + 4; // where they are comes from their own client, a little late
        rush.readyAt = now + RUSH_WAIT - RUSH_WAIT_LESS_PER_LEVEL * level;
        Dash.forward(player, RUSH_BLOCKS + RUSH_BLOCKS_PER_LEVEL * level, DashPayload.Trail.WIND);
        player.causeFoodExhaustion(RUSH_HUNGER);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.RAVAGER_ATTACK, SoundSource.PLAYERS, 0.6f, 1.4f);
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.hasData(EnchantingAttachments.RUSH.get())) {
            return;
        }
        Rush rush = player.getData(EnchantingAttachments.RUSH.get());
        if (player.level().getGameTime() >= rush.until) {
            return;
        }
        int level = OwnEnchantments.level(player, player.getUseItem(), SHIELD_RUSH);
        if (level <= 0) {
            rush.until = 0L; // let the shield down in the middle of it
            return;
        }
        ServerLevel world = player.serverLevel();
        Vec3 way = Vec3.directionFromRotation(0.0f, player.getYRot());
        for (LivingEntity near : world.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().move(way.scale(0.8)).inflate(0.7, 0.2, 0.7),
                OwnEnchantments::isMonster)) {
            if (rush.struck.add(near.getId())) {
                near.hurt(world.damageSources().mobAttack(player),
                        RUSH_DAMAGE_PER_LEVEL * level + RUSH_DAMAGE_PER_ARMOR * AbilityScaling.stat(player, CombatStats.ARMOR));
                near.knockback(1.0 + 0.4 * level, -way.x, -way.z);
                world.playSound(null, near.getX(), near.getY(), near.getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0f, 0.6f);
            }
        }
    }
}
