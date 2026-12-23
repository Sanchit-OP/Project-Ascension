package com.ascension.combat.internal.mechanics;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.internal.CombatAttachments;
import com.ascension.combat.internal.armor.GuardianWingEffects;
import com.ascension.combat.internal.net.SpectaclePayload;
import com.ascension.combat.internal.net.StasisSyncPayload;
import com.ascension.combat.internal.spectacle.SpectacleCue;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Untargetable, immobile, camera forced to third person (docs/technical/combat-api.md section 5). Guardian's Wing and Zonia's Hourglass are both this
 * exact shape &mdash; enter, hold, exit &mdash; with different triggers and durations, so the mechanics live here once.
 *
 * <p>"Untargetable" is invulnerable ({@link net.minecraft.world.entity.Entity#setInvulnerable}): mobs keep their target and cannot hurt it. Immobile is
 * no move speed, no jump and no gravity, so whoever is caught in the air hangs there. The camera is the player's own, so it is told by {@link StasisSyncPayload}.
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
    }

    /** The moment it begins, for this many ticks. {@code look} is {@link SpectacleCue#STASIS_BEGIN} or {@link SpectacleCue#SECOND_LIFE_BEGIN}. */
    public static void enter(ServerPlayer player, SpectacleCue look, long ticks) {
        applyLock(player, true);
        player.setNoGravity(true);
        player.setDeltaMovement(Vec3.ZERO);
        player.hurtMarked = true;                 // tells their own client, which is the one that moves them
        cue(player, look, 1.0f, (int) ticks).sendAround(player);
    }

    /** Every tick while it lasts: holds the lock. */
    public static void tick(ServerPlayer player) {
        applyLock(player, true);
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
        attribute.removeModifier(IMMOBILE_ID);
        if (active) {
            attribute.addTransientModifier(new AttributeModifier(IMMOBILE_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    public static void syncToClient(ServerPlayer player, boolean active) {
        PacketDistributor.sendToPlayer(player, new StasisSyncPayload(active));
    }
}
