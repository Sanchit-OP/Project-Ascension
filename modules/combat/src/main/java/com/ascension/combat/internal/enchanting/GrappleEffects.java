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
 * Grapple (fishing rods): the hook flies far and straight, bites into whatever block it touches and stays there, and reeling it in throws the angler to where
 * it bit, whatever the gravity ({@link GrapplePull}); where they were falling from is forgotten.
 *
 * <p>The hook flies and is held by the same events on both sides, or the thrower would see it slide down the wall. In water it fishes as ever.
 */
public final class GrappleEffects {

    static final ResourceKey<Enchantment> GRAPPLE = OwnEnchantments.key("grapple");

    /** Placeholders to tune by playing. How far the hook flies: 16 and 26 blocks (the game itself takes back a hook 32 blocks away). */
    private static final double REACH = 6.0;
    private static final double REACH_PER_LEVEL = 10.0;
    /** The hook of a plain rod, thrown gently for water, drops after eight blocks. This one is thrown harder and does not slow down. */
    private static final double THROWN_HARDER = 1.5;
    private static final double KEPT_BY_THE_GAME = 0.92;
    private static final double MOST_OF_ITS_FALL = 0.022;
    /** The feet come this far above the bite, so that a hook just under a ledge still brings its thrower up on it. */
    private static final double ABOVE_THE_BITE = 1.6;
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
            bite(hook, hit.getLocation());
        }
    }

    private static void bite(FishingHook hook, Vec3 at) {
        hook.setData(EnchantingAttachments.BITTEN_AT.get(), at);
        if (!hook.level().isClientSide) {
            hook.level().playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.0f, 1.3f);
        }
    }

    private static void afterTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof FishingHook hook)) {
            return;
        }
        if (hook.hasData(EnchantingAttachments.BITTEN_AT.get())) {
            hook.setPos(hook.getData(EnchantingAttachments.BITTEN_AT.get()));
            hook.setDeltaMovement(Vec3.ZERO);
            return;
        }
        Player owner = hook.getPlayerOwner();
        int level = owner == null || hook.isInWater() || hook.getHookedIn() != null ? 0 : level(owner);
        if (level > 0 && (hook.horizontalCollision || hook.verticalCollision)) {
            bite(hook, hook.position()); // it brushed a block that its middle missed; the angler's own game may see only this
        } else if (level > 0 && hook.distanceTo(owner) < REACH + REACH_PER_LEVEL * level) {
            hook.setDeltaMovement(hook.getDeltaMovement().scale((hook.tickCount <= 1 ? THROWN_HARDER : 1.0) / KEPT_BY_THE_GAME).add(0.0, MOST_OF_ITS_FALL, 0.0));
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
        Vec3 way = hook.getData(EnchantingAttachments.BITTEN_AT.get()).add(0.0, ABOVE_THE_BITE, 0.0).subtract(player.position());
        player.setDeltaMovement(GrapplePull.velocity(way, Math.max(0.005, player.getGravity()), player.onGround()));
        player.hurtMarked = true; // tells their own client, which is the one that moves them
        player.resetFallDistance();
        player.getCooldowns().addCooldown(event.getItemStack().getItem(), WAIT_TICKS);
        event.getItemStack().hurtAndBreak(WEAR, player, LivingEntity.getSlotForHand(event.getHand()));
        player.serverLevel().sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.2, player.getZ(), 8, 0.2, 0.1, 0.2, 0.05);
        // The game then reels the hook in as it always does.
    }
}
