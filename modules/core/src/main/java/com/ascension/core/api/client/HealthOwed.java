package com.ascension.core.api.client;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.DoubleSupplier;

/**
 * Health the local player still has and is about to lose: a debt, a wound that bleeds. Whoever deals such damage registers how much is left of it, and
 * a HUD host draws that part of the health bar differently. Neither needs to know the other (ADR-0011, ADR-0024).
 *
 * <p>Register during client setup. A source is asked every frame, so it answers from a number it already has, and gives 0 when there is nothing.
 *
 * <p><strong>Client only.</strong>
 */
public final class HealthOwed {

    private static final List<DoubleSupplier> SOURCES = new CopyOnWriteArrayList<>();

    private HealthOwed() {
    }

    public static void register(DoubleSupplier healthPoints) {
        SOURCES.add(healthPoints);
    }

    /** All of it together, in health points. */
    public static double total() {
        double total = 0.0;
        for (DoubleSupplier source : SOURCES) {
            total += Math.max(0.0, source.getAsDouble());
        }
        return total;
    }
}
