package com.ascension.combat.api.lingering;

import com.ascension.combat.internal.lingering.Lingering;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.LivingEntity;

import org.jetbrains.annotations.Nullable;

/**
 * Damage over time, for any rune, item, enchantment or mob (docs/technical/lingering-damage.md). The kinds are data ({@link LingeringKind}); a caller
 * only says who sets which kind on whom, and the rest is one piece: the beats, the defence, what a second hit does, and how it looks.
 *
 * <p>Server side only; every call does nothing on a client. What runs is kept with the world as ids and numbers. It ends when its time is over, when
 * the target dies, leaves the world or is unloaded, and it is not saved.
 */
public final class LingeringDamage {

    private LingeringDamage() {
    }

    /**
     * Sets a kind on a target, or makes it last longer.
     *
     * @param by who set it: their stats and penetration count and the kill is theirs. Null for nobody
     * @return false when nothing came of it: a client, a dead target, an unknown kind, or a stronger one already there
     */
    public static boolean set(LivingEntity target, @Nullable LivingEntity by, ResourceKey<LingeringKind> kind) {
        return Lingering.set(target, by, kind, 1.0f, 0.0f);
    }

    /** The same with the kind's own amount multiplied. */
    public static boolean set(LivingEntity target, @Nullable LivingEntity by, ResourceKey<LingeringKind> kind, float times) {
        return Lingering.set(target, by, kind, times, 0.0f);
    }

    /** Sets a kind with an amount the caller has worked out, over its whole length and before the target's defence, in place of the kind's own. */
    public static boolean setAmount(LivingEntity target, @Nullable LivingEntity by, ResourceKey<LingeringKind> kind, float amount) {
        return Lingering.set(target, by, kind, 0.0f, amount);
    }

    /** What this kind has still to deal to the target, before its defence. */
    public static float left(LivingEntity target, ResourceKey<LingeringKind> kind) {
        return Lingering.left(target, kind);
    }

    /** Takes this share, 0 to 1, off what is still to come. Returns how much that was. */
    public static float ease(LivingEntity target, ResourceKey<LingeringKind> kind, float share) {
        return Lingering.ease(target, kind, share);
    }

    public static void end(LivingEntity target, ResourceKey<LingeringKind> kind) {
        Lingering.end(target, kind);
    }

    /**
     * Whether the damage being dealt at this moment is a beat of this. A beat is no hit: whatever answers a hit (a weapon's effect, a rune, a shield that
     * takes one blow) should ask this first and leave it alone.
     */
    public static boolean isBeat() {
        return Lingering.isBeat();
    }
}
