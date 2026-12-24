package com.ascension.compat.sable.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class SteadySpeedTest {

    @Test
    void aLatePacketDoesNotShow() {
        SteadySpeed speed = new SteadySpeed();
        double[] climb = {2.0, 2.0, 2.0, 0.0, 4.0, 2.0, 2.0, 0.0, 0.0, 6.0, 2.0, 2.0, 2.0};
        for (int i = 0; i < climb.length; i++) {
            double shown = speed.next(new Vec3(0.0, climb[i], 0.0)).y;
            assertEquals(2.0, shown, "tick " + i);
        }
    }

    @Test
    void followsAShipThatSpeedsUp() {
        SteadySpeed speed = new SteadySpeed();
        for (int tick = 0; tick < 40; tick++) {
            double shown = speed.next(new Vec3(0.1 * tick, 0.0, -0.1 * tick)).x;
            assertEquals(0.1 * tick, shown, 0.2001);
        }
    }

    @Test
    void startsAfreshWhenTheThrusterDoes() {
        SteadySpeed speed = new SteadySpeed();
        speed.next(new Vec3(3.0, 0.0, 0.0));
        speed.next(new Vec3(3.0, 0.0, 0.0));
        speed.clear();
        assertEquals(new Vec3(0.0, 1.0, 0.0), speed.next(new Vec3(0.0, 1.0, 0.0)));
    }
}
