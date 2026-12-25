package com.ascension.combat.internal.mechanics;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.jetbrains.annotations.Nullable;

/**
 * A blow that is worth one number, whoever it falls on and from however far away: neither Armor nor Magic Resist takes from it, no rune adds to it, and what
 * the target's own kind makes of a hit does not count either (some bosses halve or refuse one from more than a dozen blocks off, the Ender Dragon quarters
 * one that misses her head).
 *
 * <p>Such a rule stands in the target's own {@code hurt}, before the game tells anybody of the hit. So the number is put back when it does, and once more when
 * everything has been taken off or added.
 *
 * <p>From far enough such a boss refuses the hit before the game hears of it. It asks who dealt it and how far off they stand, so what was refused falls once
 * more from nobody, and says whose it is as soon as the game asks: the kill, the loot and the anger are the player's. Who cannot be hurt at all just then (a
 * Wither that is still growing) is not hurt by the second one either.
 */
public final class TrueDamage {

    /** The one blow being dealt now, on the server's thread only: set and cleared inside one call. */
    private static DamageSource blow;
    private static float whole;
    private static boolean arrived;

    private TrueDamage() {
    }

    static void register(IEventBus bus) {
        bus.addListener(EventPriority.HIGHEST, (LivingIncomingDamageEvent event) -> {
            if (event.getSource() == blow) {
                arrived = true;
                if (event.getSource() instanceof FromNobody source) {
                    source.told = true;
                }
                event.setAmount(whole);
            }
        });
        bus.addListener(EventPriority.LOWEST, (LivingDamageEvent.Pre event) -> {
            if (event.getSource() == blow) {
                event.setNewDamage(whole);
            }
        });
    }

    /** Falls beside the attacker's own hits: the target's half second after a hit neither swallows it nor is changed by it. */
    public static void strike(LivingEntity target, DamageSource source, float amount) {
        DamageSource before = blow;
        float wholeBefore = whole;
        boolean arrivedBefore = arrived;
        int frames = target.invulnerableTime;
        float last = target.lastHurt;
        whole = amount;
        target.invulnerableTime = 0;
        try {
            if (!reaches(target, source)) {
                reaches(target, new FromNobody(source));
            }
        } finally {
            target.invulnerableTime = frames;
            target.lastHurt = last;
            blow = before;
            whole = wholeBefore;
            arrived = arrivedBefore;
        }
    }

    /** Whether the game heard of the blow at all; what it made of it is another matter. */
    private static boolean reaches(LivingEntity target, DamageSource source) {
        blow = source;
        arrived = false;
        MagicDamage.hurtSettled(target, source, whole);
        return arrived;
    }

    /** Whose it is, it says only once the game has been told of it. */
    private static final class FromNobody extends DamageSource {

        private boolean told;

        FromNobody(DamageSource source) {
            super(source.typeHolder(), null, source.getEntity(), source.getSourcePosition());
        }

        @Override
        public @Nullable Entity getEntity() {
            return told ? super.getEntity() : null;
        }
    }
}
