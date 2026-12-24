package com.ascension.combat.internal.rune.vanguard;

import com.ascension.combat.api.stat.CombatStats;
import com.ascension.combat.internal.mechanics.NoHit;
import com.ascension.combat.internal.mechanics.StackingChargeState;
import com.ascension.combat.internal.mechanics.TimedModifiers;
import com.ascension.combat.internal.rune.RuneAttachments;
import com.ascension.combat.internal.rune.RuneDefinition;
import com.ascension.combat.internal.rune.Runes;

import java.util.Optional;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * Vanguard's Momentum minor (docs/technical/rune-system.md section 4.1): hits in quick succession make you faster, and at the most of it nothing can
 * push you. It keeps you on your target. It healed until 2026-12-24, as Blooded beside it does.
 *
 * <p>Its numbers: {@code max_stacks}, {@code speed_per_stack} (a fraction) and {@code chain_seconds}, how soon the next hit must land.
 */
public final class MomentumEffects {

    public static final ResourceLocation ID = Runes.id("momentum");
    private static final ResourceLocation MODIFIER_ID = Runes.id("rune/momentum");

    private MomentumEffects() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(MomentumEffects::onDamagePost);
    }

    private static void onDamagePost(LivingDamageEvent.Post event) {
        if (NoHit.now() || event.getNewDamage() <= 0.0f || !(event.getSource().getEntity() instanceof ServerPlayer attacker)
                || !(attacker.level() instanceof ServerLevel level) || event.getEntity() == attacker) {
            return;
        }
        Optional<RuneDefinition> rune = Runes.active(attacker, ID);
        if (rune.isEmpty()) {
            return;
        }
        StackingChargeState state = attacker.getData(RuneAttachments.MOMENTUM);
        long now = level.getGameTime();
        if (state.expiresAtGameTime() <= now) {
            state.clear();
        }
        int most = rune.get().count("max_stacks", 5);
        long lasts = rune.get().ticks("chain_seconds", 2.0);
        state.refresh(most, now + lasts);
        AttributeModifier faster = CombatStats.MOVE_SPEED.modifier(MODIFIER_ID, 100.0 * rune.get().value("speed_per_stack", 0.03) * state.stacks());
        TimedModifiers.set(attacker, CombatStats.MOVE_SPEED.attribute(), MODIFIER_ID, faster.amount(), faster.operation(), lasts);
        if (state.stacks() >= most) {
            TimedModifiers.set(attacker, Attributes.KNOCKBACK_RESISTANCE, MODIFIER_ID, 1.0, AttributeModifier.Operation.ADD_VALUE, lasts);
            TimedModifiers.set(attacker, Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, MODIFIER_ID, 1.0, AttributeModifier.Operation.ADD_VALUE, lasts);
        }
    }
}
