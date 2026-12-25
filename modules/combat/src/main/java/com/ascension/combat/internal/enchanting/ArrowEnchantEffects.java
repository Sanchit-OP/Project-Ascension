package com.ascension.combat.internal.enchanting;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.Comparator;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * Two enchantments for bows and crossbows.
 *
 * <ul>
 *   <li><b>Ricochet</b>: an arrow shot at full strength jumps on to the nearest monster it can see and has not struck yet, once a level. Each jump does
 *       {@link #KEPT} of the one before. The jump is a new arrow of the same bow, so whatever the bow does on a hit it does again; nobody can pick it up.</li>
 *   <li><b>Gravity Shot</b>: where the arrow lands, the monsters round it are dragged into one heap. Bosses stay where they are, and the bow needs a few
 *       seconds before it can do it again.</li>
 * </ul>
 */
public final class ArrowEnchantEffects {

    static final ResourceKey<Enchantment> RICOCHET = OwnEnchantments.key("ricochet");
    static final ResourceKey<Enchantment> GRAVITY_SHOT = OwnEnchantments.key("gravity_shot");

    /** Placeholders to tune by playing. */
    static final float KEPT = 0.6f;
    private static final double JUMP_REACH = 10.0;
    private static final float JUMP_SPEED = 2.6f;
    private static final double PULL_RADIUS = 5.0;
    private static final double PULL_RADIUS_PER_LEVEL = 1.5;
    private static final long PULL_WAIT = 200L;
    private static final long PULL_WAIT_LESS_PER_LEVEL = 50L;

    /** Where an arrow that jumped has been. Kept on the arrow, never saved. */
    public static final class Jumps {
        int left = -1;
        float share = 1.0f;
        final IntSet struck = new IntOpenHashSet();
    }

    private ArrowEnchantEffects() {
    }

    static void register(IEventBus bus) {
        bus.addListener(ArrowEnchantEffects::onImpact);
        bus.addListener(EventPriority.LOWEST, ArrowEnchantEffects::onDamage); // last: the share is of the whole hit
        bus.addListener(ArrowEnchantEffects::onDealt);
    }

    private static int level(ServerPlayer player, AbstractArrow arrow, ResourceKey<Enchantment> enchantment) {
        return OwnEnchantments.level(player, arrow.getWeaponItem(), enchantment);
    }

    private static void onImpact(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof AbstractArrow arrow) || !(arrow.getOwner() instanceof ServerPlayer player)
                || event.getRayTraceResult().getType() == HitResult.Type.MISS) {
            return;
        }
        if (event.getRayTraceResult() instanceof EntityHitResult hit && arrow.hasData(EnchantingAttachments.JUMPS.get())
                && arrow.getData(EnchantingAttachments.JUMPS.get()).struck.contains(hit.getEntity().getId())) {
            event.setCanceled(true); // it flies out of the one it came from
            return;
        }
        int gravity = level(player, arrow, GRAVITY_SHOT);
        if (gravity > 0) {
            pull(player, event.getRayTraceResult().getLocation(), gravity);
        }
    }

    private static void pull(ServerPlayer player, Vec3 to, int level) {
        long now = player.level().getGameTime();
        if (now < player.getData(EnchantingAttachments.GRAVITY_READY_AT.get())) {
            return;
        }
        ServerLevel world = player.serverLevel();
        boolean any = false;
        for (LivingEntity near : world.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(to, 0, 0, 0).inflate(PULL_RADIUS + PULL_RADIUS_PER_LEVEL * level),
                one -> OwnEnchantments.isMonster(one) && !OwnEnchantments.isBoss(one))) {
            Vec3 way = to.subtract(near.position());
            near.setDeltaMovement(way.x * 0.22, Math.min(0.5, 0.25 + Math.max(0.0, way.y) * 0.1), way.z * 0.22);
            near.hurtMarked = true;
            any = true;
        }
        if (any) {
            player.setData(EnchantingAttachments.GRAVITY_READY_AT.get(), now + PULL_WAIT - PULL_WAIT_LESS_PER_LEVEL * level);
            world.sendParticles(ParticleTypes.REVERSE_PORTAL, to.x, to.y + 0.5, to.z, 70, 0.2, 0.2, 0.2, 0.25);
            world.playSound(null, to.x, to.y, to.z, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.PLAYERS, 0.7f, 1.5f);
        }
    }

    private static void onDamage(LivingDamageEvent.Pre event) {
        if (event.getSource().getDirectEntity() instanceof AbstractArrow arrow && arrow.hasData(EnchantingAttachments.JUMPS.get())) {
            event.setNewDamage(event.getNewDamage() * arrow.getData(EnchantingAttachments.JUMPS.get()).share);
        }
    }

    private static void onDealt(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0.0f || !(event.getSource().getDirectEntity() instanceof AbstractArrow arrow)
                || !(event.getSource().getEntity() instanceof ServerPlayer player) || !arrow.isCritArrow()) {
            return;
        }
        int level = level(player, arrow, RICOCHET);
        if (level <= 0) {
            return;
        }
        Jumps jumps = arrow.getData(EnchantingAttachments.JUMPS.get());
        int left = jumps.left < 0 ? level : jumps.left;
        LivingEntity struck = event.getEntity();
        jumps.struck.add(struck.getId());
        if (left > 0) {
            jump(player, arrow, struck, jumps, left - 1);
        }
    }

    private static void jump(ServerPlayer player, AbstractArrow from, LivingEntity struck, Jumps before, int left) {
        ServerLevel world = player.serverLevel();
        Vec3 start = struck.getBoundingBox().getCenter();
        LivingEntity next = world.getEntitiesOfClass(LivingEntity.class, struck.getBoundingBox().inflate(JUMP_REACH),
                        one -> OwnEnchantments.isMonster(one) && !before.struck.contains(one.getId()))
                .stream().sorted(Comparator.comparingDouble(one -> one.distanceToSqr(start)))
                .filter(one -> world.clip(new ClipContext(start, one.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, struck))
                        .getType() == HitResult.Type.MISS)
                .findFirst().orElse(null);
        if (next == null) {
            return;
        }
        ItemStack bow = from.getWeaponItem();
        Arrow arrow = new Arrow(world, start.x, start.y, start.z, new ItemStack(Items.ARROW), bow == null ? null : bow.copy());
        arrow.setOwner(player);
        arrow.setPos(start);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        arrow.setBaseDamage(from.getBaseDamage());
        arrow.setCritArrow(true);
        if (from.isOnFire()) {
            arrow.igniteForSeconds(5.0f);
        }
        Jumps jumps = arrow.getData(EnchantingAttachments.JUMPS.get());
        jumps.left = left;
        jumps.share = before.share * KEPT;
        jumps.struck.addAll(before.struck);
        Vec3 way = next.getBoundingBox().getCenter().subtract(start);
        arrow.shoot(way.x, way.y + way.horizontalDistance() * 0.03, way.z, JUMP_SPEED, 0.0f);
        world.addFreshEntity(arrow);
        world.playSound(null, start.x, start.y, start.z, SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.5f, 1.8f);
    }
}
