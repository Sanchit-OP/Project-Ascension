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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Grapple (fishing rods): the hook flies far and straight, bites into whatever block it touches and stays there, and reeling it in throws the angler to where
 * it bit, whatever the gravity ({@link GrapplePull}); where they were falling from is forgotten.
 *
 * <p>The hook flies and is held by the same events on both sides, or the thrower would see it slide down the wall. In water it fishes as ever.
 */
public final class GrappleEffects {

    static final ResourceKey<Enchantment> GRAPPLE = OwnEnchantments.key("grapple");

    /** How far the hook flies from the eyes: 20 and 32 blocks (Sanchit, 2026-12-26: "around 32 blocks"). */
    private static final double REACH = 8.0;
    private static final double REACH_PER_LEVEL = 12.0;
    /** Blocks a tick, straight to where the thrower looks: the far end is reached in three quarters of a second. */
    private static final double SPEED = 2.2;
    /** What the game does to a hook in the air each tick, taken back here so that it flies straight. */
    private static final double KEPT_BY_THE_GAME = 0.92;
    private static final double ITS_FALL = 0.03;
    /** The game takes back every hook 32 blocks from the feet, so from here on this class moves it. */
    private static final double OURS_FROM = 30.0;
    /** A line in a wall holds until its thrower is this far away. */
    private static final double LINE = 48.0;
    /** The feet come this far above the bite, so that a hook just under a ledge still brings its thrower up on it. */
    private static final double ABOVE_THE_BITE = 1.6;
    private static final int WAIT_TICKS = 20;
    /** Ticks a slow connection has to say that the feet have left the ground. */
    private static final long OWED_FOR = 15L;
    private static final int WEAR = 2;

    /** The rest of a long pull: where to, and until when it still counts. */
    record Owed(Vec3 to, long until) {
    }

    private GrappleEffects() {
    }

    static void register(IEventBus bus) {
        bus.addListener(GrappleEffects::onImpact);
        bus.addListener(GrappleEffects::beforeTick);
        bus.addListener(GrappleEffects::afterTick);
        bus.addListener(GrappleEffects::onReel);
        bus.addListener(GrappleEffects::afterPlayer);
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

    /** A hook that has bitten, and one near the end of a long throw, is not the game's to move: it would take both back. */
    private static void beforeTick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof FishingHook hook)) {
            return;
        }
        Player owner = hook.getPlayerOwner();
        if (hook.hasData(EnchantingAttachments.BITTEN_AT.get())) {
            event.setCanceled(true);
            if (owner == null || !hook.level().isClientSide && (owner.isRemoved() || !owner.isAlive() || level(owner) <= 0 || hook.distanceTo(owner) > LINE)) {
                hook.discard();
                return;
            }
            hook.setPos(hook.getData(EnchantingAttachments.BITTEN_AT.get()));
            hook.setDeltaMovement(Vec3.ZERO);
        } else if (owner != null && hook.distanceTo(owner) > OURS_FROM && flies(hook, owner)) {
            event.setCanceled(true);
            Vec3 from = hook.position();
            Vec3 to = from.add(hook.getDeltaMovement().subtract(0.0, ITS_FALL, 0.0));
            BlockHitResult hit = hook.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, hook));
            hook.setPos(hit.getLocation());
            if (hit.getType() == HitResult.Type.BLOCK) {
                bite(hook, hit.getLocation());
            }
        }
    }

    private static boolean flies(FishingHook hook, Player owner) {
        int level = hook.isInWater() || hook.getHookedIn() != null ? 0 : level(owner);
        return level > 0 && hook.position().distanceTo(owner.getEyePosition()) < REACH + REACH_PER_LEVEL * level;
    }

    private static void afterTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof FishingHook hook) || hook.hasData(EnchantingAttachments.BITTEN_AT.get())) {
            return;
        }
        Player owner = hook.getPlayerOwner();
        if (owner == null || !flies(hook, owner)) {
            return;
        }
        if (hook.horizontalCollision || hook.verticalCollision) {
            bite(hook, hook.position()); // it brushed a block that its middle missed; the angler's own game may see only this
        } else {
            Vec3 way = hook.tickCount <= 1 ? owner.getLookAngle().scale(SPEED) : hook.getDeltaMovement().scale(1.0 / KEPT_BY_THE_GAME);
            hook.setDeltaMovement(way.add(0.0, ITS_FALL, 0.0));
        }
    }

    /** Throws the player there; false when that is faster than their client can be told, and they only get as much as it can. */
    private static boolean pull(ServerPlayer player, Vec3 to, boolean onGround) {
        Vec3 speed = GrapplePull.velocity(to.subtract(player.position()), Math.max(0.005, player.getGravity()), onGround);
        player.setDeltaMovement(GrapplePull.asFastAsCanBeSent(speed));
        player.hurtMarked = true; // tells their own client, which is the one that moves them
        player.resetFallDistance();
        return GrapplePull.canBeSent(speed);
    }

    /** The second half of a long pull: once the ground no longer holds the feet back, the right speed can be told. */
    private static void afterPlayer(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.hasData(EnchantingAttachments.OWED_PULL.get())) {
            return;
        }
        Owed owed = player.getData(EnchantingAttachments.OWED_PULL.get());
        boolean late = player.level().getGameTime() > owed.until();
        if (late || !player.onGround()) {
            player.removeData(EnchantingAttachments.OWED_PULL.get());
            if (!late) {
                pull(player, owed.to(), false);
            }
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
        Vec3 to = hook.getData(EnchantingAttachments.BITTEN_AT.get()).add(0.0, ABOVE_THE_BITE, 0.0);
        if (!pull(player, to, player.onGround())) {
            player.setData(EnchantingAttachments.OWED_PULL.get(), new Owed(to, player.level().getGameTime() + OWED_FOR));
        }
        player.getCooldowns().addCooldown(event.getItemStack().getItem(), WAIT_TICKS);
        event.getItemStack().hurtAndBreak(WEAR, player, LivingEntity.getSlotForHand(event.getHand()));
        player.serverLevel().sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.2, player.getZ(), 8, 0.2, 0.1, 0.2, 0.05);
        // The game then reels the hook in as it always does.
    }
}
