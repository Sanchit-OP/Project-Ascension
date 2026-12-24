package com.ascension.compat.sable.internal;

/** The arithmetic of the {@link GravitySensorBlock}. */
final class GravitySignal {

    private GravitySignal() {
    }

    /**
     * What {@code incoming} becomes where gravity is {@code gravity} of Earth's. Any signal at all stays at least 1 where anything pulls, and never
     * goes below {@code floor}; no signal stays none.
     */
    static int scaled(int incoming, double gravity, int floor) {
        if (incoming <= 0) {
            return 0;
        }
        int least = gravity > 0.0 ? Math.max(1, floor) : floor;
        return Math.min(15, Math.max(least, (int) Math.round(incoming * gravity)));
    }
}
