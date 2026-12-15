package com.ascension.worlds.client;

/**
 * The arithmetic of the pilot's chart ({@link SpaceChartElement}), apart from anything drawn so a test can decide it.
 *
 * <p>The chart is a small radar in the corner of the screen while a player is in space: the player at its centre, the way they
 * are looking at the top, each world at its bearing and a distance that zooms in as the nearest world is approached. Numbers in,
 * numbers out; nothing here holds a level, a player or a registry (ADR-0007).
 */
final class SpaceChartMath {

    /** The least distance, in blocks, the chart's rim stands for, so a ship about to arrive is not drawn at a pixel. */
    static final float MIN_RANGE = 400.0F;

    /** How far the nearest world sits from the centre, as a share of the rim: a third of the chart is left beyond it. */
    private static final float NEAREST_AT = 0.66F;

    private SpaceChartMath() {
    }

    /**
     * How far, in blocks, the chart's rim stands for when the nearest world's centre is {@code nearestDistance} away, chosen so that
     * world is drawn about two thirds of the way out.
     */
    static float range(double nearestDistance) {
        return (float) Math.max(MIN_RANGE, nearestDistance / NEAREST_AT);
    }

    /**
     * Where a body {@code (dx, dz)} blocks from the player is drawn, with the way the player looks at the top of the chart.
     *
     * <p>Minecraft's yaw 0 faces +Z, and a quarter turn to the right is -X. Anything further than {@code range} is put on the rim
     * in the same direction and reported as clamped, so a world out of reach still says which way it lies.
     *
     * @param yawDegrees the player's yaw
     * @param range      what the rim stands for, in blocks
     * @param radius     the rim's radius, in pixels
     * @param out        {@code out[0]} is the pixels to the right of the centre, {@code out[1]} the pixels below it, {@code out[2]} is 1 if clamped, else 0
     */
    static void place(double dx, double dz, float yawDegrees, float range, float radius, float[] out) {
        double yaw = Math.toRadians(yawDegrees);
        double sin = Math.sin(yaw);
        double cos = Math.cos(yaw);
        double right = -dx * cos - dz * sin;
        double ahead = -dx * sin + dz * cos;
        double distance = Math.sqrt(right * right + ahead * ahead);
        double reach = range;
        float scale = (float) (radius / reach);
        float x = (float) (right * scale);
        float y = (float) (-ahead * scale);
        float clamped = 0.0F;
        if (distance > reach) {
            x = (float) (right / distance * radius);
            y = (float) (-ahead / distance * radius);
            clamped = 1.0F;
        }
        out[0] = x;
        out[1] = y;
        out[2] = clamped;
    }

    /** The distance, in blocks, from a point to the edge of a body's approach shell: how far a ship still has to fly before it descends. Never below 0. */
    static double edgeDistance(double dx, double dz, double approachRadius) {
        return Math.max(0.0, Math.sqrt(dx * dx + dz * dz) - approachRadius);
    }

    /** The index of the body whose approach shell is nearest, or -1 for none. */
    static int nearest(double[] x, double[] z, double[] approach, int count, double playerX, double playerZ) {
        int best = -1;
        double bestDistance = Double.MAX_VALUE;
        for (int i = 0; i < count; i++) {
            double d = edgeDistance(x[i] - playerX, z[i] - playerZ, approach[i]);
            if (d < bestDistance) {
                bestDistance = d;
                best = i;
            }
        }
        return best;
    }

    /** The north mark's place on the rim, in pixels from the centre, for a chart whose top is the way a player facing {@code yawDegrees} looks. */
    static void north(float yawDegrees, float radius, float[] out) {
        place(0.0, -1.0, yawDegrees, 1.0F, radius, out);
    }
}
