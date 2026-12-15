package com.ascension.compat.sable.internal;

/**
 * When the crew of a ship that has crossed follows it: only once the ship has been seen standing in
 * the new level for a little while, or, if it never is, after a few seconds, so nobody is left
 * hanging in the old sky for long.
 *
 * <p>Pure numbers in and a verdict out, so the rule can be tested without a world (ADR-0008).
 * Sanchit, 2026-12-15: "first get the ship loaded, and only then the player; it can look a little
 * janky as it feels slow, but the error rate will be reduced."
 */
final class CrewFollow {

    /** The ship must be in the new level this many ticks in a row (half a second) before its crew comes. */
    static final int CONFIRM_TICKS = 10;

    /** If the ship has not been confirmed by now (three seconds) the crew goes anyway. */
    static final int GIVE_UP_TICKS = 60;

    enum Verdict {
        /** Not yet. */
        WAIT,
        /** The ship has held for {@link #CONFIRM_TICKS}: bring them. */
        BRING,
        /** The ship never held, and {@link #GIVE_UP_TICKS} are up: bring them anyway, and say so. */
        BRING_UNCONFIRMED
    }

    private CrewFollow() {
    }

    /** How many ticks in a row the ship has now been seen: one more if it is there, none if it is not. */
    static int seen(int before, boolean shipPresent) {
        return shipPresent ? before + 1 : 0;
    }

    /** What to do with the crew, given how long the ship has held and how long they have waited. */
    static Verdict decide(int seenTicks, int waitedTicks) {
        if (seenTicks >= CONFIRM_TICKS) {
            return Verdict.BRING;
        }
        return waitedTicks >= GIVE_UP_TICKS ? Verdict.BRING_UNCONFIRMED : Verdict.WAIT;
    }
}
