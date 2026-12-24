package com.ascension.firstwindow;

/**
 * Lets a test launch break our window at a chosen point, to see that the game still starts:
 * {@code -Dascension.firstwindow.break=<point>}. Does nothing without it.
 *
 * <p>Points: {@code start}, {@code shader}, {@code draw} (after two seconds of drawing), {@code handover},
 * {@code late} (drawing, once Minecraft holds the window), {@code overlay} (preparing the second part of loading) and
 * {@code kill} (the process dies while the window opens, as in a driver crash).
 */
public final class BreakOnPurpose {
    private static final String POINT = System.getProperty("ascension.firstwindow.break", "");

    private BreakOnPurpose() {
    }

    public static void at(String point) {
        if (POINT.equals(point)) {
            if (point.equals("kill")) {
                Runtime.getRuntime().halt(1);
            }
            throw new IllegalStateException("Broken on purpose at '" + point + "'");
        }
    }
}
