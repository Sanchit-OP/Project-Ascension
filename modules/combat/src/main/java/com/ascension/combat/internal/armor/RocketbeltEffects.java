package com.ascension.combat.internal.armor;

import com.ascension.combat.internal.mechanics.AbilityScaling;
import com.ascension.combat.internal.net.DashPayload;
import net.minecraft.core.particles.ParticleTypes;
import com.ascension.combat.internal.mechanics.Presence;
import com.ascension.combat.internal.CombatAttachments;
import com.ascension.combat.internal.mechanics.ItemAbilities;
import com.ascension.combat.internal.CombatContent;
import com.ascension.combat.internal.mechanics.Dash;
import com.ascension.combat.internal.mechanics.DurationState;
import com.ascension.combat.internal.spectacle.SpectacleContent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Rocketbelt's identity (docs/technical/combat-api.md section 6): a short dash into an area burst
 * of damage on landing.
 *
 * <p>Triggered by {@link com.ascension.combat.internal.net.ActivateAbilityPayload} (the legs key). The chest key fires
 * {@link GargoyleStoneplateEffects} and never this.
 *
 * <p><b>The dash is real movement</b> ({@link Dash}) since 2026-12-24; before that it was a teleport, because the first dash never moved anybody.
 *
 * <p>"On landing" doesn't need actual ground-contact detection: the burst fires a short, fixed
 * delay after activation ({@link #BURST_DELAY_TICKS}), wherever the wearer has ended up by then.
 * Reuses {@link DurationState#hasExpired} for that delay &mdash; the same one-shot-after-a-window
 * shape {@link GuardianWingEffects} uses for its revive, just with a much shorter window and a
 * different payoff.
 */
public final class RocketbeltEffects {

    /** Blocks, if nothing is in the way: the same as Galeforce's. */
    private static final double DASH_DISTANCE = 6.0;

    /** The dash takes half of it; the rest is for the news of where they got to, which comes from their own client. */
    private static final long BURST_DELAY_TICKS = 10L;
    private static final double BURST_RADIUS = 4.0;
    private static final float BURST_DAMAGE = 6.0f;
    private static final int COOLDOWN_TICKS = 300;

    private RocketbeltEffects() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(RocketbeltEffects::onPlayerTick);
    }

    public static void tryActivate(ServerPlayer player) {
        if (!player.getItemBySlot(EquipmentSlot.LEGS).is(CombatContent.ROCKETBELT.get())) {
            return;
        }

        if (player.getCooldowns().isOnCooldown(CombatContent.ROCKETBELT.get()) || !Dash.possible(player)) {
            return;
        }

        Presence.dash(player, SpectacleContent.ROCKETBELT_DASH.get(), ParticleTypes.FLAME, 25, 0.4);
        Dash.forward(player, DASH_DISTANCE, DashPayload.Trail.FIRE);

        long now = player.level().getGameTime();
        player.getData(CombatAttachments.ROCKETBELT_BURST).activateUntil(now + BURST_DELAY_TICKS);
        player.getCooldowns().addCooldown(CombatContent.ROCKETBELT.get(), ItemAbilities.cooldown(player, COOLDOWN_TICKS));
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        DurationState burst = player.getData(CombatAttachments.ROCKETBELT_BURST);
        long now = player.level().getGameTime();
        if (!burst.hasExpired(now)) {
            return;
        }

        burst.clear();
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }

        Presence.carried(player, SpectacleContent.ROCKETBELT_VENT.get());
        for (LivingEntity target
                : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(BURST_RADIUS))) {
            if (target == player || !target.isAlive()) {
                continue;
            }
            target.hurt(player.damageSources().playerAttack(player),
                    BURST_DAMAGE + AbilityScaling.ROCKETBELT_BURST_PER_AD * AbilityScaling.attackDamage(player));
        }
    }
}
