package com.ascension.combat.internal.enchanting.library;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * What an Enchantment Library holds: for each enchantment (by id), the best level stored, and how far it is on the way to the next.
 * Pure arithmetic, no Minecraft types, so it can be tested without a server.
 *
 * <p>Every book counts. Two of one level make the next one up, the way an anvil joins two Sharpness III books into a IV, and so do
 * four of the level below: a level is worth twice the one under it, counted in books of level I ({@link #worth}). What goes past the
 * enchantment's own maximum is handed back to be turned into experience. Taking out costs the library nothing: it is a collection,
 * not a stock, so one stored Sharpness V can be put on a book any number of times (the price is paid in experience and in blank
 * books, see {@link #cost}). That is why a book taken out of a library only teaches another one ({@link #learn}) and never counts
 * as one more.
 */
public final class LibraryStore {

    /** Levels above this are made by commands; they are kept as they are and not counted. */
    static final int COUNTED = 30;

    private final Map<String, Integer> levels = new TreeMap<>();
    /** What is there beyond the stored level, in books of level I; nothing for most. */
    private final Map<String, Integer> spares = new TreeMap<>();

    /** @param level the level now stored
     *  @param left what went past the highest level, in books of level I ({@link #books} says which books that is) */
    public record Joined(int level, int left) {
    }

    public int level(String id) {
        return levels.getOrDefault(id, 0);
    }

    public Map<String, Integer> view() {
        return java.util.Collections.unmodifiableMap(levels);
    }

    /** Books of level I that a book of this level is worth. */
    static int worth(int level) {
        return level <= 0 ? 0 : 1 << Math.min(level, COUNTED) - 1;
    }

    /** The fewest books that are worth so much, by their levels, the lowest first. */
    public static List<Integer> books(int worth) {
        List<Integer> books = new ArrayList<>();
        for (int level = 1; level <= COUNTED + 1; level++) {
            if ((worth >> level - 1 & 1) != 0) {
                books.add(level);
            }
        }
        return books;
    }

    /** What is there beyond the stored level, in books of level I. */
    public int spare(String id) {
        return spares.getOrDefault(id, 0);
    }

    public void setSpare(String id, int spare) {
        int most = level(id) > COUNTED ? 0 : worth(level(id)) - 1;
        if (Math.min(spare, most) > 0) {
            spares.put(id, Math.min(spare, most));
        } else {
            spares.remove(id);
        }
    }

    /** How far this one is on the way to its next level, in thousandths. */
    public int share(String id) {
        return level(id) == 0 ? 0 : (int) (spare(id) * 1000L / worth(level(id)));
    }

    /** The books this enchantment is worth, by their levels: what comes out when the library is broken. */
    public List<Integer> booksOf(String id) {
        return level(id) > COUNTED ? List.of(level(id)) : books(worth(level(id)) + spare(id));
    }

    /** Sets the level, with nothing beyond it. */
    public void set(String id, int level) {
        spares.remove(id);
        if (level > 0) {
            levels.put(id, level);
        } else {
            levels.remove(id);
        }
    }

    public boolean isEmpty() {
        return levels.isEmpty();
    }

    /** Joins a book's enchantment into the library. A book above the enchantment's own maximum is kept as it is, and none is made. */
    public Joined absorb(String id, int level, int maxLevel) {
        int stored = level(id);
        int top = Math.max(maxLevel, Math.max(stored, level));
        if (top > COUNTED) {
            learn(id, level);
            return new Joined(level(id), 0);
        }
        int all = worth(stored) + spare(id) + worth(level);
        int left = Math.max(0, all - worth(top));
        all -= left;
        set(id, 32 - Integer.numberOfLeadingZeros(all));
        setSpare(id, all - worth(level(id)));
        return new Joined(level(id), left);
    }

    /**
     * A book that was taken out of a library: it can teach this one a higher level, and counts for nothing else.
     *
     * @return whether this library learned something
     */
    public boolean learn(String id, int level) {
        if (level <= level(id)) {
            return false;
        }
        set(id, level);
        return true;
    }

    /** Experience levels to put a combination on a book: the sum of its levels, at least one. */
    public static int cost(Iterable<Integer> levelsTaken) {
        int total = 0;
        for (int level : levelsTaken) {
            total += level;
        }
        return Math.max(1, total);
    }
}
