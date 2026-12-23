package com.ascension.firstwindow;

import java.nio.ByteBuffer;

/** The window's icon: a dark world with the light coming round its edge, as in the O of our name. */
final class Icon {
    static final int SIZE = 32;

    private Icon() {
    }

    static void paint(ByteBuffer rgba) {
        double middle = SIZE / 2.0;
        double radius = middle - 2.5;
        for (int row = 0; row < SIZE; row++) {
            for (int column = 0; column < SIZE; column++) {
                double dx = column + 0.5 - middle;
                double dy = row + 0.5 - middle;
                double fromEdge = Math.hypot(dx, dy) - radius;
                double dawn = Math.max(0, (dx * 0.86 - dy * 0.5) / radius);
                double ring = clamp(1.0 + dawn * 1.6 - Math.abs(fromEdge));
                double inside = clamp(0.5 - fromEdge);
                double warm = Math.min(1, dawn * 1.6);
                double alpha = Math.max(ring, inside);
                int at = (row * SIZE + column) * 4;
                rgba.put(at, channel(10, 246 + 9 * warm, ring));
                rgba.put(at + 1, channel(14, 244 - 54 * warm, ring));
                rgba.put(at + 2, channel(26, 238 - 126 * warm, ring));
                rgba.put(at + 3, (byte) Math.round(alpha * 255));
            }
        }
    }

    private static byte channel(double dark, double light, double share) {
        return (byte) Math.round(dark + (light - dark) * share);
    }

    private static double clamp(double value) {
        return Math.max(0, Math.min(1, value));
    }
}
