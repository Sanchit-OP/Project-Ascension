package com.ascension.compat.sable.internal;

import com.ascension.worlds.api.SpaceTravel;
import net.minecraft.world.level.Level;

/**
 * Who makes the flames and smoke of Create Propulsion's thrusters, and how long a puff keeps the ship's speed (ADR-0039).
 *
 * <p>The mod makes every puff on the server, at the place the ship has <em>there</em>. A client draws a ship some ticks late, so that it
 * moves smoothly, and the puffs therefore stood ahead of it: about four blocks above the tail of a ship climbing at 36 blocks a second,
 * and jumping whenever the server and the client did not keep the same pace. The client knows everything a puff needs, so it makes them.
 */
public final class ThrusterPlumes {

    /** What a puff keeps of the ship's speed from one tick to the next where there is air: half is gone after seven ticks. */
    private static final double KEPT_IN_AIR = 0.9;

    /** The step a puff takes away from its nozzle in its first tick, as a part of its launch speed; the mod's own number. */
    public static final double FIRST_STEP = 0.144;

    private static volatile boolean onClient = true;

    private ThrusterPlumes() {
    }

    public static boolean onClient() {
        return onClient;
    }

    /** For the ship lab only, to film the old plumes beside the new. */
    public static void setOnClient(boolean value) {
        onClient = value;
    }

    /** Smoke stays behind in the air. In space nothing slows it, so it drifts along with the ship as before. */
    public static double speedKept(Level level) {
        return level.dimension() == SpaceTravel.SPACE ? 1.0 : KEPT_IN_AIR;
    }
}
