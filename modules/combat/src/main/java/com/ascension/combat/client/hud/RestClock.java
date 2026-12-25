package com.ascension.combat.client.hud;

/**
 * How many seconds an item still rests. Vanilla tells a client only what share of the rest is left, not how long it is, so the length
 * is worked out from how fast that share falls. Numbers only, no Minecraft, so a unit test decides it.
 */
final class RestClock {

    private float first;
    private int firstTick;
    private float last;
    private float length;

    /**
     * Told once a tick.
     *
     * @param share what is left of the rest, 1 to 0
     * @return the seconds that are left, rounded up; 0 when it does not rest or, for its first tick, when that is not known yet
     */
    int seconds(float share, int tick) {
        if (share <= 0) {
            last = 0;
            length = 0;
            return 0;
        }
        if (share > last || tick < firstTick) {                                        // a rest that has just begun
            first = share;
            firstTick = tick;
            length = 0;
        } else if (share < first && tick > firstTick) {
            length = (tick - firstTick) / (first - share);
        }
        last = share;
        return length <= 0 ? 0 : (int) Math.ceil(share * length / 20 - 0.01f);
    }
}
