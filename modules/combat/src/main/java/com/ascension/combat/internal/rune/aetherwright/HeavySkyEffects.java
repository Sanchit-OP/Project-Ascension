package com.ascension.combat.internal.rune.aetherwright;

import com.ascension.combat.api.lingering.LingeringDamage;
import com.ascension.combat.internal.mechanics.TimedModifiers;
import com.ascension.combat.internal.rune.Runes;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Aetherwright's Heavy Sky minor (docs/technical/rune-system.md section 4.3): enemies your magic hits are slower for a moment, so they are still there
 * when the star lands. A change of the attribute and no potion effect, because bosses refuse those. Its numbers: {@code slow}, a fraction, and
 * {@code seconds}.
 */
public final class HeavySkyEffects {

    public static final ResourceLocation ID = Runes.id("heavy_sky");
    private static final ResourceLocation MODIFIER_ID = Runes.id("rune/heavy_sky");

    private HeavySkyEffects() {
    }

    /** A {@link com.ascension.combat.internal.mechanics.MagicDamage.Observer}. */
    public static void onMagicDealt(LivingEntity attacker, LivingEntity target, float amount) {
        if (LingeringDamage.isBeat() || target == attacker || !target.isAlive()) {
            return;
        }
        Runes.active(attacker, ID).ifPresent(rune -> {
            double slower = -Math.clamp(rune.value("slow", 0.3), 0.0, 0.9);
            long ticks = rune.ticks("seconds", 1.5);
            TimedModifiers.set(target, Attributes.MOVEMENT_SPEED, MODIFIER_ID, slower, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, ticks);
            TimedModifiers.set(target, Attributes.FLYING_SPEED, MODIFIER_ID, slower, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, ticks);
        });
    }
}
