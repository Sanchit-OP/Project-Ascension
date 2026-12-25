package com.ascension.combat.internal.mechanics;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.internal.CombatAttachments;
import com.ascension.combat.internal.armor.GuardianWingEffects;
import com.ascension.combat.internal.net.SpectaclePayload;
import com.ascension.combat.internal.net.StasisSyncPayload;
import com.ascension.combat.internal.spectacle.SpectacleCue;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingSwapItemsEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Untargetable, immobile, camera forced to third person (docs/technical/combat-api.md section 5). Guardian's Wing and Zonia's Hourglass are both this
 * exact shape &mdash; enter, hold, exit &mdash; with different triggers and durations, so the mechanics live here once.
 *
 * <p>"Untargetable" is invulnerable ({@link net.minecraft.world.entity.Entity#setInvulnerable}): mobs keep their target and cannot hurt it. Immobile is
 * no move speed, no jump and no gravity, so whoever is caught in the air hangs there. The camera is the player's own, so it is told by {@link StasisSyncPayload}.
 *
 * <p>Whoever is in it can do nothing at all (Sanchit, 2026-12-23): no attack, no drawing, using or eating, no breaking or placing, no ability, no swapping
 * hands, no dropping. All of that is refused here, on the server; the client only stops asking, so that nothing flickers ({@code StasisView}).
 *
 * <p>What it looks like is the clients' business (docs/progression/combat-spectacle.md): the server says once that it began and for how long, and once
 * that it ended. Until 2026-12-23 it was the totem's sound and particles, the glowing outline, and a two-block hop into the air; a statue stays in the
 * pose and the place it was caught in.
 *
 * <p>{@link #enter} and {@link #exit} are called once each; {@link #tick} every tick between, which only asserts the lock again. Callers own their
 * duration (a {@link DurationState}).
 */
public final class Stasis {

    private static final ResourceLocation IMMOBILE_ID = ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "stasis_immobile");

    private Stasis() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(Stasis::onStartTracking);
        bus.addListener(Stasis::onLoggedOut);
        bus.addListener(Stasis::onLoggedIn);
        bus.addListener(Stasis::onRespawn);
        // First of all listeners, so that no other effect counts a blow or a use that is not going to happen.
        bus.addListener(EventPriority.HIGHEST, (AttackEntityEvent event) -> refuse(event, event.getEntity()));
        bus.addListener(EventPriority.HIGHEST, (PlayerInteractEvent.EntityInteract event) -> refuse(event, event.getEntity(), event::setCancellationResult));
        bus.addListener(EventPriority.HIGHEST, (PlayerInteractEvent.EntityInteractSpecific event) -> refuse(event, event.getEntity(), event::setCancellationResult));
        bus.addListener(EventPriority.HIGHEST, (PlayerInteractEvent.RightClickBlock event) -> refuse(event, event.getEntity(), event::setCancellationResult));
        bus.addListener(EventPriority.HIGHEST, (PlayerInteractEvent.RightClickItem event) -> refuse(event, event.getEntity(), event::setCancellationResult));
        bus.addListener(EventPriority.HIGHEST, (PlayerInteractEvent.LeftClickBlock event) -> refuse(event, event.getEntity()));
        bus.addListener(EventPriority.HIGHEST, (LivingEntityUseItemEvent.Start event) -> refuse(event, event.getEntity()));
        bus.addListener(EventPriority.HIGHEST, (LivingSwapItemsEvent.Hands event) -> refuse(event, event.getEntity()));
        bus.addListener(EventPriority.HIGHEST, (BlockEvent.BreakEvent event) -> refuse(event, event.getPlayer()));
        bus.addListener(EventPriority.HIGHEST, (BlockEvent.EntityPlaceEvent event) -> refuse(event, event.getEntity()));
        bus.addListener(EventPriority.HIGHEST, Stasis::onToss);
    }

    /** Whether this player is in stasis now, by the server's clock. Always no on a client. */
    public static boolean holds(Entity entity) {
        return entity instanceof ServerPlayer player && ticksLeft(player) > 0;
    }

    private static void refuse(ICancellableEvent event, Entity by) {
        if (holds(by)) {
            event.setCanceled(true);
        }
    }

    private static void refuse(ICancellableEvent event, Entity by, java.util.function.Consumer<InteractionResult> answer) {
        if (holds(by)) {
            event.setCanceled(true);
            answer.accept(InteractionResult.FAIL);
        }
    }

    /**
     * Something thrown: it goes back where it came from. By the time this event comes it has already left the inventory, and cancelling alone would destroy
     * it. Only what the player threw themself has a thrower; a gift that found no room ({@code /give}, a quest's reward) has none, and falls as ever.
     */
    private static void onToss(ItemTossEvent event) {
        if (!holds(event.getPlayer()) || event.getEntity().getOwner() == null) {
            return;
        }
        Inventory pockets = event.getPlayer().getInventory();
        ItemStack thrown = event.getEntity().getItem().copy();
        if (pockets.getSelected().isEmpty()) {
            pockets.setItem(pockets.selected, thrown);
            event.setCanceled(true);
        } else if (pockets.add(thrown)) {
            event.setCanceled(true);
        } else {
            event.getEntity().setItem(thrown); // no room for all of it: what is left falls
        }
    }

    /** The moment it begins, for this many ticks. {@code look} is {@link SpectacleCue#STASIS_BEGIN} or {@link SpectacleCue#SECOND_LIFE_BEGIN}. */
    public static void enter(ServerPlayer player, SpectacleCue look, long ticks) {
        applyLock(player, true);
        player.setNoGravity(true);
        player.setDeltaMovement(Vec3.ZERO);
        player.stopUsingItem();                   // a drawn bow is let down and does not fire
        player.hurtMarked = true;                 // tells their own client, which is the one that moves them
        cue(player, look, 1.0f, (int) ticks).sendAround(player);
    }

    /** Every tick while it lasts: holds the lock, and nothing stays open. */
    public static void tick(ServerPlayer player) {
        applyLock(player, true);
        if (player.containerMenu != player.inventoryMenu) {
            player.closeContainer();              // a chest that was open, or one another mod opened by its own key
        }
    }

    /** The moment it ends. */
    public static void exit(ServerPlayer player) {
        release(player);
        cue(player, SpectacleCue.STASIS_END, 1.0f, 0).sendAround(player);
    }

    private static void release(ServerPlayer player) {
        applyLock(player, false);
        player.setNoGravity(false);
        player.setGlowingTag(false);              // from before 2026-12-23, when the flag was part of this and was saved with the player
    }

    /** Somebody who walks up half way through sees a statue too. */
    private static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer held && event.getEntity() instanceof ServerPlayer viewer) {
            long left = ticksLeft(held);
            if (left > 0) {
                boolean wings = held.getData(CombatAttachments.GUARDIAN_WING_STASIS).isActive(held.level().getGameTime());
                PacketDistributor.sendToPlayer(viewer,
                        cue(held, wings ? SpectacleCue.SECOND_LIFE_BEGIN : SpectacleCue.STASIS_BEGIN, 0.0f, (int) left));
            }
        }
    }

    /**
     * The lock is saved with the player and the time it ends is not, so whoever quit in stasis came back invulnerable for good. It ends when they
     * leave; the event comes before the save.
     */
    private static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && ticksLeft(player) > 0) {
            release(player);
            if (player.getData(CombatAttachments.GUARDIAN_WING_STASIS).isActive(player.level().getGameTime())) {
                GuardianWingEffects.revive(player);
            }
            player.getData(CombatAttachments.ZONIAS_HOURGLASS_STASIS).clear();
            player.getData(CombatAttachments.GUARDIAN_WING_STASIS).clear();
        }
    }

    /** Frees anybody saved in stasis by an autosave before a crash, or before the line above existed. Only stasis sets both flags on a player. */
    private static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.isInvulnerable() && player.isNoGravity() && ticksLeft(player) <= 0) {
            release(player);
        }
    }

    /**
     * The void and {@code /kill} go through stasis, and the player who comes back is a new one that never was in it, so nothing here would end it for their
     * own client, which holds their keys down until it is told: they could not move until they joined again. A client that is not in stasis ignores this.
     */
    private static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncToClient(player, false);
        }
    }

    private static long ticksLeft(ServerPlayer player) {
        long now = player.level().getGameTime();
        return Math.max(player.getData(CombatAttachments.ZONIAS_HOURGLASS_STASIS).expiresAtGameTime(),
                player.getData(CombatAttachments.GUARDIAN_WING_STASIS).expiresAtGameTime()) - now;
    }

    private static SpectaclePayload cue(ServerPlayer player, SpectacleCue cue, float strength, int ticks) {
        return new SpectaclePayload(cue, player.getId(), -1, player.position(), Vec3.ZERO, strength, ticks);
    }

    private static void applyLock(ServerPlayer player, boolean active) {
        player.setInvulnerable(active);
        still(player.getAttribute(Attributes.MOVEMENT_SPEED), active);
        still(player.getAttribute(Attributes.JUMP_STRENGTH), active); // with no gravity one jump would go up and not come down
    }

    private static void still(AttributeInstance attribute, boolean active) {
        if (attribute == null) {
            return;
        }
        // Asked every tick while it lasts: only a change is written, since every write goes out to everybody who sees the player.
        if (active && !attribute.hasModifier(IMMOBILE_ID)) {
            attribute.addTransientModifier(new AttributeModifier(IMMOBILE_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        } else if (!active) {
            attribute.removeModifier(IMMOBILE_ID);
        }
    }

    public static void syncToClient(ServerPlayer player, boolean active) {
        PacketDistributor.sendToPlayer(player, new StasisSyncPayload(active));
    }
}
