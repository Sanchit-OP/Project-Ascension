package com.ascension.compat.sable.internal.client;

import dev.ryanhcode.sable.Sable;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * How far a thruster's nozzle went with its ship in this tick, as the ship is drawn. Every puff that came out of the nozzle asks each tick;
 * it is worked out once. It knows only a place aboard, so a puff that outlives its ship keeps nothing of it, and gets nothing for it.
 */
public final class NozzleStep {

    /** A longer step is a ship that was put somewhere else, not one that flies: 200 blocks a second. */
    private static final double LONGEST = 10.0;

    private static NozzleStep burning;

    private final Vec3 nozzle;
    private int tick = -1;
    private double moment;
    private Vec3 step = Vec3.ZERO;

    public NozzleStep(Vec3 nozzle) {
        this.nozzle = nozzle;
    }

    /** The nozzle whose puffs are being made at this moment, or null for a puff from anything else. */
    public static NozzleStep burning() {
        return burning;
    }

    /** Runs what makes this nozzle's puffs. Particles are made and moved on the client's own thread only. */
    public void burn(Runnable puffs) {
        burning = this;
        try {
            puffs.run();
        } finally {
            burning = null;
        }
    }

    public boolean isAt(Vec3 place) {
        return nozzle.equals(place);
    }

    /**
     * How long before the end of the tick the next puff came out, 0 to 1. A tick's puffs all made at its end hang together, and behind a
     * fast ship each tick's bunch showed as a bead on a string. Steps of the golden section spread any number of them evenly.
     */
    public double nextMoment() {
        moment = (moment + 0.6180339887498949) % 1.0;
        return moment;
    }

    public Vec3 now(Level level) {
        int ticks = Minecraft.getInstance().levelRenderer.getTicks();
        if (ticks != tick) {
            tick = ticks;
            Vec3 moved = Sable.HELPER.getVelocity(level, nozzle).scale(0.05);
            step = moved.lengthSqr() > LONGEST * LONGEST ? Vec3.ZERO : moved;
        }
        return step;
    }
}
