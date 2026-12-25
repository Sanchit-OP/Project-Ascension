package com.ascension.worlds.client;

import org.joml.Matrix4f;

/**
 * What makes the worlds easy to find in space, as plain numbers in and out (Sanchit, 2026-12-24: "stars are not interactive, our planets
 * are"): how large a far world is shown, how the stars make room for it, and when its name appears.
 */
final class SpaceView {

    /** The least a world is ever shown as, half its width in radians: 2.4 degrees across, some 37 pixels at 1080p. */
    static final double SMALLEST_HALF_ANGLE = Math.toRadians(1.2);

    /** The empty sky round a world: no star nearer to its edge than this, and every star back at its full light further out. */
    private static final double CLEAR = Math.toRadians(1.0);
    private static final double CLEARING = Math.toRadians(5.0);

    /** A name shows while one looks at the world itself or this close to it, and fades over as much again. */
    private static final double NAME_MARGIN = Math.toRadians(2.0);
    /** How far a name stays from the edge of its world, and from the top of the screen. */
    private static final int NAME_GAP = 5;

    private SpaceView() {
    }

    /**
     * From how far away a world is drawn: nearer than it is, for a small one. Its half-width and the smallest one are added as the sides
     * of a right angle are, so a world never jumps to its real size, a nearer one always looks larger than the same one further off, and
     * close by the difference is gone (0.4 % at a planet's approach shell). Apparent size stays the navigation: worlds-api.md section 3.
     */
    static double shownDistance(double radius, double distance) {
        double real = radius / distance;
        return radius / Math.sqrt(real * real + SMALLEST_HALF_ANGLE * SMALLEST_HALF_ANGLE);
    }

    /**
     * Whether any of a world can be on the screen: its middle at most half the screen's diagonal and its own half-width away from where one
     * looks. A little generous, for its rim and for the view's bob.
     */
    static boolean inView(double angle, double halfAngle, Matrix4f projection) {
        return angle < Math.atan(Math.hypot(1.0 / projection.m00(), 1.0 / projection.m11())) + 1.25 * halfAngle + 0.1;
    }

    /** How much of a star's light is left so far from the middle of a world that is so wide, both in radians: none beside it. */
    static float starlight(double angle, double halfAngle) {
        return (float) smooth((angle - halfAngle - CLEAR) / CLEARING);
    }

    /** How clearly a world's name shows when one looks that far past its middle. */
    static float nameStrength(double angle, double halfAngle) {
        return 1.0F - (float) smooth((angle - halfAngle - NAME_MARGIN) / NAME_MARGIN);
    }

    /**
     * Where a world's name goes, from the top of the screen: just under the world; over it when the HUD is in the way there; and when the
     * world fills the view, as low as the HUD leaves room for. Never on the crosshair, but over it.
     *
     * @param lower the world's lower edge on the screen, {@code upper} its upper one
     * @param high  how high the words are
     * @param floor where the HUD begins
     * @param eye   the crosshair's middle, and {@code clear} how far to stay from it; below 0 when the words are beside it
     */
    static int nameTop(int lower, int upper, int high, int floor, int eye, int clear) {
        int top = lower + NAME_GAP;
        if (top + high > floor) {
            int over = upper - NAME_GAP - high;
            top = over >= NAME_GAP ? over : floor - high;
        }
        return clear >= 0 && top < eye + clear && top + high > eye - clear ? eye - clear - high : top;
    }

    /** A colour as bright as its hue allows, for a rim of light: the burning world's own is too dark to be seen by. */
    static int bright(int rgb) {
        int red = rgb >> 16 & 0xFF;
        int green = rgb >> 8 & 0xFF;
        int blue = rgb & 0xFF;
        int most = Math.max(1, Math.max(red, Math.max(green, blue)));
        return red * 255 / most << 16 | green * 255 / most << 8 | blue * 255 / most;
    }

    /** The same projection with other clipping planes. Its near and far stand in the third row alone, whatever else (a bob) is multiplied in. */
    static Matrix4f withFarPlane(Matrix4f projection, float near, float far) {
        float scale = (far + near) / (far - near);
        return new Matrix4f(projection)
                .m02(scale * projection.m03())
                .m12(scale * projection.m13())
                .m22(scale * projection.m23())
                .m32(scale * projection.m33() - 2.0F * far * near / (far - near));
    }

    private static double smooth(double t) {
        double x = Math.clamp(t, 0.0, 1.0);
        return x * x * (3.0 - 2.0 * x);
    }
}
