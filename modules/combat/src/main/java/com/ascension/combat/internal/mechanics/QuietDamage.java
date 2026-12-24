package com.ascension.combat.internal.mechanics;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;

/**
 * Damage that takes health and shows nothing of it: no red flash, no cry, no push. The game has this itself, for a hit that lands inside the half
 * second after another and is only counted for what it adds. A beat of damage over time is put into that half second on purpose, and the target's own
 * is given back as it was, so the next real hit finds everything as if nothing had happened.
 *
 * <p>All else is an ordinary hurt: every event is fired, defences and totems count, and a death is a death.
 */
public final class QuietDamage {

    private static final int INSIDE_THE_HALF_SECOND = 20;

    private QuietDamage() {
    }

    public static void hurt(LivingEntity target, DamageSource source, float amount) {
        int frames = target.invulnerableTime;
        float last = target.lastHurt;
        target.invulnerableTime = INSIDE_THE_HALF_SECOND;
        target.lastHurt = 0.0f;
        try {
            hurtWhole(target, source, amount);
        } finally {
            target.invulnerableTime = frames;
            target.lastHurt = last;
        }
    }

    /** The dragon takes a quarter of what does not strike its head. Something that struck no part of it is not a blow at its body either. */
    static void hurtWhole(LivingEntity target, DamageSource source, float amount) {
        if (target instanceof EnderDragon dragon) {
            dragon.hurt(dragon.head, source, amount);
        } else {
            target.hurt(source, amount);
        }
    }
}
