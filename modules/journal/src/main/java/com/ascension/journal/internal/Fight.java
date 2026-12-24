package com.ascension.journal.internal;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One boss being fought: how long, by whom, and how it ended. Names and numbers only; the boss itself is known by its uuid, which
 * stays in memory and is never written.
 */
final class Fight {

    /** A boss nobody has hurt for this long is no longer being fought. */
    static final double OVER_AFTER = 120;

    private final String boss;
    private final String world;
    private final long x;
    private final long z;
    private final float maxHealth;
    private final double began;
    private double last;
    private float healthLeft;
    private int hits;
    private double damage;
    private final Map<String, Double> by = new LinkedHashMap<>();
    private int deaths;

    Fight(String boss, String world, long x, long z, float maxHealth, double now) {
        this.boss = boss;
        this.world = world;
        this.x = x;
        this.z = z;
        this.maxHealth = maxHealth;
        this.healthLeft = maxHealth;
        this.began = now;
        this.last = now;
    }

    void hit(String who, double amount, float left, double now) {
        hits++;
        // The last blow does more than there was left to take away.
        double counted = left <= 0 ? Math.min(amount, healthLeft) : amount;
        damage += counted;
        by.merge(who, counted, Double::sum);
        healthLeft = Math.max(0, left);
        last = now;
    }

    void playerDied(String inWorld) {
        if (inWorld.equals(world)) {
            deaths++;
        }
    }

    boolean isOver(double now) {
        return now - last > OVER_AFTER;
    }

    Map<String, Object> toMap(boolean won) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("boss", boss);
        map.put("won", won);
        map.put("s", Round.one(last - began));
        map.put("world", world);
        map.put("x", x);
        map.put("z", z);
        map.put("health", Math.round(maxHealth));
        map.put("damage", Math.round(damage));
        map.put("hits", hits);
        if (!won) {
            map.put("left", maxHealth <= 0 ? 0 : Round.two(healthLeft / maxHealth));
        }
        Map<String, Object> shares = new LinkedHashMap<>();
        by.forEach((who, amount) -> shares.put(who, Math.round(amount)));
        map.put("by", shares);
        map.put("deaths", deaths);
        return map;
    }
}
