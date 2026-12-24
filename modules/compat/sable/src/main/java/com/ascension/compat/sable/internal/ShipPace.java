package com.ascension.compat.sable.internal;

/**
 * The clock by which a client draws ships (ADR-0041). Sable shows a ship as it was a moment ago; its clock may run between one and a half
 * ticks behind the newest news of ships and one and a half ahead of it, and guesses the server's pace a little too fast, so it creeps to the
 * front end. There a packet that comes late makes every ship stand still until it is there. This keeps the clock a little behind the newest news, where
 * a late packet has two ticks to arrive in, by a pull too weak to be seen.
 */
public final class ShipPace {

    /** How much of the way back it goes each tick, and to where, in ticks after the newest news. Both from playing through four kinds of connection. */
    private static final double PULL = 0.15;
    private static final double REST = -0.7;

    private static volatile boolean held = true;

    private ShipPace() {
    }

    /** Where the clock goes, given where Sable would put it and the newest tick heard of. */
    public static double held(double clock, double newest) {
        return held ? clock + PULL * (newest + REST - clock) : clock;
    }

    /** For the ship lab only, to measure Sable's own clock beside this one. */
    public static void setHeld(boolean value) {
        held = value;
    }
}
