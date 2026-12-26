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

    /**
     * Points for a book too many: twice what a grindstone counts for its enchantment, which is the enchanting power it needs. That is about a
     * third of what a book costs at a full enchanting table, and at every table less than the book costs ({@code EnchantChecks} rolls them),
     * so nobody makes experience by enchanting books.
     */
    public static int ofBook(int power) {
        return 2 * Math.max(0, power);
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

    /** The points of somebody who comes to this level with the bar as full as it was: never so full that it is the next level. */
    private static long pointsAfter(int level, float filled) {
        return pointsAt(level) + Math.min(Math.round(filled * toNext(level)), toNext(level) - 1);
    }

    /** What it takes from somebody to go down this many levels with the bar as full as it is, as the game's own prices do. 0 levels, or more than there are: everything. */
    public static long putIn(int level, float filled, int levels) {
        long has = pointsOf(level, filled);
        return levels <= 0 || levels > level ? has : has - pointsAfter(level - levels, filled);
    }

    /** What it takes to lift somebody this many levels with the bar as full as it is, but never more than is kept. 0 levels: everything that is kept. */
    public static long takeOut(int level, float filled, int levels, long kept) {
        return levels <= 0 ? kept : Math.min(kept, pointsAfter(level + levels, filled) - pointsOf(level, filled));
    }
}
