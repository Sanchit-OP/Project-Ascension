package com.ascension.combat.internal.enchanting;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Grapple (fishing rods): the hook bites into whatever block it strikes and stays there, and reeling it in pulls the angler to it instead. The pull is one
 * jerk, so it carries further where there is less weight, on the Moon above all; where they were falling from is forgotten.
 *
 * <p>The hook is held where it bit on both sides, by the same event, or the thrower would see it slide down the wall. In water it fishes as ever.
 */
public final class GrappleEffects {

    static final ResourceKey<Enchantment> GRAPPLE = OwnEnchantments.key("grapple");

    /** Placeholders to tune by playing. Blocks a tick. */
    private static final double LEAST_PULL = 0.5;
    private static final double PULL_PER_BLOCK = 0.09;
    private static final double MOST_PULL = 1.4;
    private static final double MOST_PULL_PER_LEVEL = 0.5;
    private static final double LIFT = 0.3;
    private static final int WAIT_TICKS = 20;
    private static final int WEAR = 2;

    private GrappleEffects() {
    }

    static void register(IEventBus bus) {
        bus.addListener(GrappleEffects::onImpact);
        bus.addListener(GrappleEffects::afterTick);
        bus.addListener(GrappleEffects::onReel);
    }

    private static int level(Player player) {
        ItemStack rod = player.getMainHandItem().canPerformAction(ItemAbilities.FISHING_ROD_CAST) ? player.getMainHandItem() : player.getOffhandItem();
        return rod.canPerformAction(ItemAbilities.FISHING_ROD_CAST) ? OwnEnchantments.level(player, rod, GRAPPLE) : 0;
    }

    private static void onImpact(ProjectileImpactEvent event) {
        if (event.getProjectile() instanceof FishingHook hook && event.getRayTraceResult() instanceof BlockHitResult hit
                && hit.getType() == HitResult.Type.BLOCK && !hook.hasData(EnchantingAttachments.BITTEN_AT.get())
                && hook.getPlayerOwner() != null && level(hook.getPlayerOwner()) > 0) {
            hook.setData(EnchantingAttachments.BITTEN_AT.get(), hit.getLocation());
            if (!hook.level().isClientSide) {
                hook.level().playSound(null, hook.getX(), hook.getY(), hook.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.8f, 1.3f);
            }
        }
    }

    private static void afterTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof FishingHook hook && hook.hasData(EnchantingAttachments.BITTEN_AT.get())) {
            hook.setPos(hook.getData(EnchantingAttachments.BITTEN_AT.get()));
            hook.setDeltaMovement(Vec3.ZERO);
        }
    }

    private static void onReel(PlayerInteractEvent.RightClickItem event) {
        FishingHook hook = event.getEntity().fishing;
        if (!(event.getEntity() instanceof ServerPlayer player) || hook == null || !hook.hasData(EnchantingAttachments.BITTEN_AT.get())
                || !event.getItemStack().canPerformAction(ItemAbilities.FISHING_ROD_CAST) || player.isPassenger()) {
            return;
        }
        int level = level(player);
        if (level <= 0) {
            return;
        }
        Vec3 way = hook.getData(EnchantingAttachments.BITTEN_AT.get()).subtract(player.getEyePosition());
        double far = way.length();
        double pull = Math.min(MOST_PULL + MOST_PULL_PER_LEVEL * level, LEAST_PULL + PULL_PER_BLOCK * far);
        player.setDeltaMovement(way.normalize().scale(pull).add(0.0, LIFT, 0.0));
        player.hurtMarked = true; // tells their own client, which is the one that moves them
        player.resetFallDistance();
        player.getCooldowns().addCooldown(event.getItemStack().getItem(), WAIT_TICKS);
        event.getItemStack().hurtAndBreak(WEAR, player, LivingEntity.getSlotForHand(event.getHand()));
        player.serverLevel().sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.2, player.getZ(), 8, 0.2, 0.1, 0.2, 0.05);
        // The game then reels the hook in as it always does.
    }
}
