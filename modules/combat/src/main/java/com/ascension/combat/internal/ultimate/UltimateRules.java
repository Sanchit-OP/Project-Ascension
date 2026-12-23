package com.ascension.combat.internal.ultimate;

/** The numbers of an ultimate, and the sums done with them (docs/progression/combat-spectacle.md section 4). Nothing here needs a game to run. */
final class UltimateRules {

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

    static final float OF_A_BOSS = 0.08f;
    static final float OF_A_PLAYER = 0.30f;
    static final double TIMES_ATTACK = 5.0;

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

    /** The whole of an ultimate against one target, before its Magic Resist. */
    static float damage(boolean boss, float maxHealth, double attackDamage, float strength) {
        return strength * (boss ? OF_A_BOSS * maxHealth : (float) (TIMES_ATTACK * Math.max(0.0, attackDamage)));
    }

    /** Against another player, never more than this much of their health. {@code part} is how much of the ultimate this one blow is. */
    static float againstPlayer(float damage, float maxHealth, float part) {
        return Math.min(damage, OF_A_PLAYER * maxHealth * part);
    }
}
