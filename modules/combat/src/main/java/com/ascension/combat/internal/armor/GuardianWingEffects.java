package com.ascension.combat.internal.armor;

import com.ascension.combat.internal.CombatAttachments;
import com.ascension.combat.internal.CombatContent;
import com.ascension.combat.internal.mechanics.DurationState;
import com.ascension.combat.internal.mechanics.PausableCooldown;
import com.ascension.combat.internal.mechanics.Stasis;
import com.ascension.combat.internal.spectacle.SpectacleCue;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Guardian's Wing's identity (docs/technical/combat-api.md section 6): on death, while off
 * cooldown, stasis ({@link Stasis}, section 5) instead of dying, then revive at half HP.
 *
 * <p>Reuses {@link DurationState} for the stasis window, same shape as every other "active until
 * this game tick" state in this catalog. {@link DurationState#hasExpired}, added for this item, is
 * what lets {@link #onPlayerTick} do the revive exactly once, on the tick stasis lapses, rather
 * than on every tick after.
 *
 * <p>Preventing the actual death is a cancelled {@link LivingDeathEvent} plus an immediate {@code
 * setHealth(1)}, the same shape most "prevent death" effects use across the ecosystem &mdash; the
 * event's own contract is that a cancelled death simply doesn't happen, so nothing else needs to
 * be undone.
 *
 * <p><b>Cooldown, reworked 2026-09-20.</b> Used to track cooldown via vanilla {@code
 * ItemCooldowns}, which ticks down unconditionally once started regardless of whether the
 * chestplate is even worn &mdash; Sanchit's own call was that carrying it unequipped shouldn't
 * quietly recharge it. Now {@link CombatAttachments#GUARDIAN_WING_COOLDOWN} ({@link
 * PausableCooldown}), which only progresses on ticks where {@link #onPlayerTick} finds it actually
 * worn.
 */
public final class GuardianWingEffects {

    /** Placeholder -- combat-api.md section 3: Sanchit tunes by playing, not by spec. */
    private static final long STASIS_DURATION_TICKS = 80L;

    private static final float REVIVE_HEALTH_PERCENT = 0.5f;
    private static final int COOLDOWN_TICKS = 6000;

    private GuardianWingEffects() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(GuardianWingEffects::onLivingDeath);
        bus.addListener(GuardianWingEffects::onPlayerTick);
    }

    private static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        if (!player.getItemBySlot(EquipmentSlot.CHEST).is(CombatContent.GUARDIAN_WING.get())) {
            return;
        }

        PausableCooldown cooldown = player.getData(CombatAttachments.GUARDIAN_WING_COOLDOWN);
        if (!cooldown.isReady()) {
            return;
        }

        event.setCanceled(true);
        player.setHealth(1.0f);
        cooldown.start(COOLDOWN_TICKS);

        long now = player.level().getGameTime();
        player.getData(CombatAttachments.GUARDIAN_WING_STASIS).activateUntil(now + STASIS_DURATION_TICKS);
        Stasis.enter(player, SpectacleCue.SECOND_LIFE_BEGIN, STASIS_DURATION_TICKS);
        Stasis.syncToClient(player, true);
    }

    /** The health they rise with. */
    public static void revive(ServerPlayer player) {
        player.setHealth(player.getMaxHealth() * REVIVE_HEALTH_PERCENT);
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        boolean wearing = player.getItemBySlot(EquipmentSlot.CHEST).is(CombatContent.GUARDIAN_WING.get());
        player.getData(CombatAttachments.GUARDIAN_WING_COOLDOWN).tick(wearing);

        DurationState stasis = player.getData(CombatAttachments.GUARDIAN_WING_STASIS);
        long now = player.level().getGameTime();

        if (stasis.isActive(now)) {
            Stasis.tick(player);
            return;
        }

        if (stasis.hasExpired(now)) {
            stasis.clear();
            Stasis.exit(player);
            revive(player);
            Stasis.syncToClient(player, false);
        }
    }
}
