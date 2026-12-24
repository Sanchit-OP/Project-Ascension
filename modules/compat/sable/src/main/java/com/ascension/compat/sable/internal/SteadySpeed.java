package com.ascension.compat.sable.internal;

import java.util.Arrays;
import net.minecraft.world.phys.Vec3;

/**
 * A ship's speed as one sees it, without the hiccups of a late packet: the middle one of its last five values, each direction for itself.
 * A mean would carry every hiccup on for five ticks; the middle value follows a ship that speeds up two ticks late and never shows one.
 */
public final class SteadySpeed {

    private static final int KEPT = 5;

    private final double[][] last = new double[3][KEPT];
    private int count;

    public Vec3 next(Vec3 now) {
        int at = count++ % KEPT;
        last[0][at] = now.x;
        last[1][at] = now.y;
        last[2][at] = now.z;
        return new Vec3(middle(last[0]), middle(last[1]), middle(last[2]));
    }

    public void clear() {
        count = 0;
    }

    private double middle(double[] values) {
        double[] sorted = Arrays.copyOf(values, Math.min(count, KEPT));
        Arrays.sort(sorted);
        return sorted[sorted.length / 2];
    }
}
