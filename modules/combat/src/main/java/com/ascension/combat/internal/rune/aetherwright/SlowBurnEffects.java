package com.ascension.combat.internal.rune.aetherwright;

import com.ascension.combat.api.lingering.LingeringDamage;
import com.ascension.combat.api.lingering.LingeringKind;
import com.ascension.combat.internal.mechanics.CombatStackState;
import com.ascension.combat.internal.mechanics.MagicDamage;
import com.ascension.combat.internal.rune.RuneAttachments;
import com.ascension.combat.internal.rune.RuneDefinition;
import com.ascension.combat.internal.rune.RuneHits;
import com.ascension.combat.internal.rune.Runes;
import com.ascension.core.api.CombatStateRegistry;

import java.util.Optional;

import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Aetherwright's Slow Burn keystone (docs/technical/rune-system.md section 4.3): an enemy you hit burns away, a share of its full health as magic damage,
 * and your magic grows stronger for every second the fight goes on.
 *
 * <p>The burn is damage over time of the kind {@code ascension_combat:slow_burn}, whose file holds its share, what Magic Power adds, its most and its
 * length; the rune's file repeats them for its card, and a test holds the two together. One on an enemy, whoever set it, and its beats are no hits. The
 * growth is the rune's: {@code growth} a second up to {@code growth_most}, for magic damage only.
 */
public final class SlowBurnEffects {

    public static final ResourceLocation ID = Runes.id("slow_burn");
    public static final ResourceKey<LingeringKind> BURN = ResourceKey.create(LingeringKind.REGISTRY, ID);

    private SlowBurnEffects() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(SlowBurnEffects::onHit);
        bus.addListener(SlowBurnEffects::onPlayerTick);
        MagicDamage.addBooster(SlowBurnEffects::boost);
    }

    private static void onHit(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0.0f || LingeringDamage.isBeat() || !(event.getSource().getEntity() instanceof ServerPlayer player)
                || event.getEntity() == player || !RuneHits.weaponHit(event.getSource()) || Runes.active(player, ID).isEmpty()) {
            return;
        }
        LingeringDamage.set(event.getEntity(), player, BURN);
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        CombatStackState state = player.getData(RuneAttachments.SLOW_BURN);
        Optional<RuneDefinition> rune = Runes.active(player, ID);
        if (rune.isEmpty() || !CombatStateRegistry.isInCombat(player)) {
            state.clear();
            return;
        }
        state.tryGainStack(player.level().getGameTime(), steps(rune.get()), 20L);
    }

    /** Seconds of fighting until the growth is at its most. */
    public static int steps(RuneDefinition rune) {
        return (int) Math.ceil(rune.value("growth_most", 0.1) / Math.max(1.0e-6, rune.value("growth", 0.02)) - 1.0e-6);
    }

    private static float boost(LivingEntity attacker, LivingEntity target) {
        if (!(attacker instanceof Player player)) {
            return 1.0f;
        }
        return Runes.active(player, ID).map(rune -> 1.0f + (float) Math.min(rune.value("growth_most", 0.1),
                player.getData(RuneAttachments.SLOW_BURN).stacks() * rune.value("growth", 0.02))).orElse(1.0f);
    }
}
