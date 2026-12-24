package com.ascension.combat.internal.rune.aetherwright;

import com.ascension.combat.api.lingering.LingeringDamage;
import com.ascension.combat.api.stat.CombatStats;
import com.ascension.combat.internal.mechanics.TimedModifiers;
import com.ascension.combat.internal.rune.Runes;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/**
 * Aetherwright's Unweave minor (docs/technical/rune-system.md section 4.3): each magic hit takes Magic Resist off the enemy for a while, for everyone who
 * fights it. One amount on an enemy, whoever took it, never more than {@code resist_most}. Its other numbers: {@code resist_per_hit} and {@code seconds}.
 */
public final class UnweaveEffects {

    public static final ResourceLocation ID = Runes.id("unweave");
    private static final ResourceLocation MODIFIER_ID = Runes.id("rune/unweave");

    private UnweaveEffects() {
    }

    /** A {@link com.ascension.combat.internal.mechanics.MagicDamage.Observer}: told after the hit, so the first one meets the whole of it. */
    public static void onMagicDealt(LivingEntity attacker, LivingEntity target, float amount) {
        if (LingeringDamage.isBeat() || target == attacker) {
            return;
        }
        Runes.active(attacker, ID).ifPresent(rune -> {
            double taken = -TimedModifiers.amount(target, CombatStats.MAGIC_RESIST.attribute(), MODIFIER_ID) + rune.value("resist_per_hit", 3.0);
            TimedModifiers.set(target, CombatStats.MAGIC_RESIST.attribute(), MODIFIER_ID, -Math.min(rune.value("resist_most", 30.0), taken),
                    AttributeModifier.Operation.ADD_VALUE, rune.ticks("seconds", 5.0));
        });
    }
}
