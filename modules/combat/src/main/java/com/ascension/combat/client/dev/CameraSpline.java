package com.ascension.combat.client.dev;

import java.util.List;

/**
 * The curve {@link CameraPath} flies: key frames at times in seconds, each a position, a yaw, a pitch and an optional field
 * of view, joined by a Catmull-Rom curve (a cubic Hermite curve whose slope at a key points from the key before it to the
 * key after it, scaled by their time apart, so keys at uneven times still give an even speed). Pure numbers, no game.
 *
 * <ul>
 *   <li>The first and last keys take the slope of their one neighbour, so two keys make a straight move at a steady speed;
 *       {@code ease} instead starts and ends at rest.</li>
 *   <li>A value that a key shares with the key before or after it (on that channel alone) gets a flat slope there, so a
 *       repeated key holds the camera still with no drift, and the move eases into and out of the hold.</li>
 *   <li>Yaw takes the short way round between neighbouring keys; to turn more than 180 degrees, add a key on the way.</li>
 *   <li>A key with no field of view takes the one before it (or, for the first keys, the first one given).</li>
 * </ul>
 */
final class CameraSpline {

    static final int X = 0;
    static final int Y = 1;
    static final int Z = 2;
    static final int YAW = 3;
    static final int PITCH = 4;
    static final int FOV = 5;
    private static final int CHANNELS = 6;

    /** One key frame; {@code fov} is {@code NaN} when the key does not set one. */
    record Key(double time, double x, double y, double z, double yaw, double pitch, double fov) {
    }

    private final double[] times;
    private final double[][] values;
    private final double[][] slopes;
    private final boolean hasFov;

    /** @throws IllegalArgumentException with no keys, or when the times do not rise strictly */
    CameraSpline(List<Key> keys, boolean ease) {
        if (keys.isEmpty()) {
            throw new IllegalArgumentException("a path needs at least one key");
        }

        int n = keys.size();
        this.times = new double[n];
        this.values = new double[CHANNELS][n];
        this.slopes = new double[CHANNELS][n];

        double firstFov = Double.NaN;
        for (Key key : keys) {
            if (!Double.isNaN(key.fov())) {
                firstFov = key.fov();
                break;
            }
        }
        this.hasFov = !Double.isNaN(firstFov);

        double fov = firstFov;
        for (int i = 0; i < n; i++) {
            Key key = keys.get(i);
            if (i > 0 && key.time() <= this.times[i - 1]) {
                throw new IllegalArgumentException("key " + (i + 1) + " at " + key.time() + " s is not after the key before it");
            }
            this.times[i] = key.time();
            this.values[X][i] = key.x();
            this.values[Y][i] = key.y();
            this.values[Z][i] = key.z();
            // Unwrap: each yaw is moved by whole turns to lie within 180 degrees of the one before.
            this.values[YAW][i] = i == 0 ? key.yaw() : this.values[YAW][i - 1] + wrapDegrees(key.yaw() - this.values[YAW][i - 1]);
            this.values[PITCH][i] = key.pitch();
            if (!Double.isNaN(key.fov())) {
                fov = key.fov();
            }
            this.values[FOV][i] = this.hasFov ? fov : 0;
        }

        for (int c = 0; c < CHANNELS; c++) {
            double[] v = this.values[c];
            for (int i = 0; i < n; i++) {
                if (n == 1 || (ease && (i == 0 || i == n - 1))
                        || (i > 0 && v[i] == v[i - 1]) || (i < n - 1 && v[i] == v[i + 1])) {
                    this.slopes[c][i] = 0;
                } else {
                    int a = Math.max(0, i - 1);
                    int b = Math.min(n - 1, i + 1);
                    this.slopes[c][i] = (v[b] - v[a]) / (this.times[b] - this.times[a]);
                }
            }
        }
    }

    /** Seconds from the first key to the last. */
    double duration() {
        return this.times[this.times.length - 1] - this.times[0];
    }

    boolean hasFov() {
        return this.hasFov;
    }

    /**
     * The camera {@code elapsed} seconds after the first key (held at the ends outside the path): x, y, z, yaw, pitch
     * (clamped to -90..90) and the field of view (0 when no key sets one), indexed by {@link #X} and the rest.
     */
    double[] sample(double elapsed) {
        double t = this.times[0] + Math.max(0, Math.min(elapsed, duration()));
        int n = this.times.length;
        double[] out = new double[CHANNELS];
        if (n == 1) {
            for (int c = 0; c < CHANNELS; c++) {
                out[c] = this.values[c][0];
            }
            return clamp(out);
        }

        int i = 0;
        while (i < n - 2 && t >= this.times[i + 1]) {
            i++;
        }
        double h = this.times[i + 1] - this.times[i];
        double s = (t - this.times[i]) / h;
        double s2 = s * s;
        double s3 = s2 * s;
        double h00 = 2 * s3 - 3 * s2 + 1;
        double h10 = s3 - 2 * s2 + s;
        double h01 = -2 * s3 + 3 * s2;
        double h11 = s3 - s2;
        for (int c = 0; c < CHANNELS; c++) {
            out[c] = h00 * this.values[c][i] + h10 * h * this.slopes[c][i]
                    + h01 * this.values[c][i + 1] + h11 * h * this.slopes[c][i + 1];
        }
        return clamp(out);
    }

    private static double[] clamp(double[] out) {
        out[PITCH] = Math.max(-90, Math.min(90, out[PITCH]));
        return out;
    }

    /** {@code degrees} brought into -180..180. */
    static double wrapDegrees(double degrees) {
        double d = degrees % 360;
        if (d >= 180) {
            d -= 360;
        } else if (d < -180) {
            d += 360;
        }
        return d;
    }
}
