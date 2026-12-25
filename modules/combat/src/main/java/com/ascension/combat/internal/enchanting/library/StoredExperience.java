package com.ascension.combat.internal.enchanting.library;

/**
 * Experience as points and as levels: the game's own sums, without a player. A level costs more the higher it is, so what a library holds is kept in
 * points and only shown as levels. Pure arithmetic, tested without a server.
 */
public final class StoredExperience {

    /** What two data slots of 15 bits carry to the screen. More than eleven thousand levels. */
    public static final int MOST = (1 << 30) - 1;

    private StoredExperience() {
    }

    /** Points between this level and the next. */
    public static int toNext(int level) {
        return level >= 30 ? 112 + (level - 30) * 9 : level >= 15 ? 37 + (level - 15) * 5 : 7 + level * 2;
    }

    /** All points it takes to stand exactly at this level. */
    public static long pointsAt(int level) {
        long l = level;
        return l <= 16 ? l * l + 6 * l : l <= 31 ? (5 * l * l - 81 * l + 720) / 2 : (9 * l * l - 325 * l + 4440) / 2;
    }

    /** The level somebody with this many points and nothing else stands at. */
    public static int levelOf(long points) {
        int low = 0;
        int high = 20_000;
        while (low < high) {
            int middle = (low + high + 1) / 2;
            if (pointsAt(middle) <= points) {
                low = middle;
            } else {
                high = middle - 1;
            }
        }
        return low;
    }

    /** All points of somebody at this level with this part (0 to 1) of the bar filled. The game's own running total is not kept true by it, so it is not asked. */
    public static long pointsOf(int level, float filled) {
        return pointsAt(level) + Math.round(filled * toNext(level));
    }
}
