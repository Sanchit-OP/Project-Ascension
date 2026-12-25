package com.ascension.combat.internal.ultimate;

import com.ascension.combat.api.stat.CombatStats;
import com.ascension.combat.api.stat.StatReader;
import net.minecraft.world.entity.LivingEntity;

/**
 * The numbers of an ultimate, and the sums done with them (docs/progression/combat-spectacle.md section 6). An ultimate is worth one number, worked out from
 * the player's own stats and the same whoever it falls on (Sanchit, 2026-12-25): true damage to a boss, magic to everybody else. The rune screen shows the
 * same number from the same sums.
 */
public final class UltimateRules {

    /** 80 seconds of fighting fill it. */
    static final int FULL = 80 * 20;
    /** Then it rests for five minutes, in which fighting fills nothing. */
    static final int REST = 5 * 60 * 20;
    /** It opens after the rune page's last slot, which is the fourth. */
    static final int MILESTONE = 5;
    /** A fight goes on for this long after the last blow either way. */
    static final int FIGHT_WINDOW = 100;
    /** Another ultimate on the same boss within this long is a weaker one. */
    static final int CROWDED = 20 * 20;

    /** Last Word, the hardest single blow. */
    public static final double LAST_WORD_OF_ATTACK = 12.0;
    /** Nobody Saw, to each of the up to five it cuts. */
    public static final double NOBODY_SAW_OF_ATTACK = 8.0;
    public static final double NOBODY_SAW_OF_LETHALITY = 3.0;
    /** Falling Sky, for all its splinters together. */
    public static final double FALLING_SKY_ITSELF = 50.0;
    public static final double FALLING_SKY_OF_MAGIC = 9.0;
    /** Hold Here: less than the others, because it also protects. */
    public static final double HOLD_HERE_OF_HEALTH = 1.5;
    public static final double HOLD_HERE_OF_ARMOR = 1.0;

    static final float OF_A_PLAYER = 0.30f;

    /** What an ultimate is worked out from. */
    public record Stats(double attackDamage, double lethality, double magicPower, double maxHealth, double armor) {

        public static Stats of(LivingEntity player) {
            return new Stats(StatReader.value(player, CombatStats.ATTACK_DAMAGE), StatReader.value(player, CombatStats.LETHALITY),
                    StatReader.value(player, CombatStats.MAGIC_POWER), StatReader.value(player, CombatStats.HEALTH), StatReader.value(player, CombatStats.ARMOR));
        }
    }

    private UltimateRules() {
    }

    static int filled(int charge, int rest, boolean fighting) {
        return fighting && rest <= 0 ? Math.min(FULL, charge + 1) : charge;
    }

    /** Dying takes half of what was gathered. The rest does not start again, and does not end either. */
    static int afterDeath(int charge) {
        return charge / 2;
    }

    /** What is left of an ultimate on a boss that has just taken {@code before} others: all, half, a quarter. */
    static float share(int before) {
        return 1.0f / (1 << Math.min(Math.max(before, 0), 10));
    }

    /** The whole of an ultimate against one target. A boss loses all of it; from anybody else's, their Magic Resist still takes its part. */
    public static float damage(UltimateMove move, Stats of) {
        return (float) switch (move) {
            case LAST_WORD -> LAST_WORD_OF_ATTACK * of.attackDamage;
            case NOBODY_SAW -> NOBODY_SAW_OF_ATTACK * of.attackDamage + NOBODY_SAW_OF_LETHALITY * of.lethality;
            case FALLING_SKY -> FALLING_SKY_ITSELF + FALLING_SKY_OF_MAGIC * of.magicPower;
            case HOLD_HERE -> HOLD_HERE_OF_HEALTH * of.maxHealth + HOLD_HERE_OF_ARMOR * of.armor;
        };
    }

    /** Against another player, never more than this much of their health. {@code part} is how much of the ultimate this one blow is. */
    static float againstPlayer(float damage, float maxHealth, float part) {
        return Math.min(damage, OF_A_PLAYER * maxHealth * part);
    }
}
