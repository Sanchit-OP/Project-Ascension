package com.ascension.worlds.client;

/**
 * The arithmetic that puts light on a planet's face, texel by texel, as plain numbers in and out (no Minecraft types, so
 * it is unit-tested). {@link LitTextures} turns the result into a texture.
 *
 * <p>Light is added up as light, not as colour values (a picture's 128 is a fifth of its 255 in light, not half), the way First Light's
 * planets are drawn (tools/start_screens/kit.py, {@code planet}): a soft edge between day and night, air that glows along the rim and
 * reddens where the sun sets, and a world's own lamps where it is dark.
 */
final class FaceLight {

    /** What the night side still gets, as a part of full daylight. Not nothing: a black disc reads as a hole in the sky. */
    static final float NIGHT = 0.012F;
    /** No air: no rim, no sunset. */
    static final int NO_AIR = -1;

    private static final float SUN = 1.2F;
    private static final float RIM_LIGHT = 0.95F;
    private static final float RIM_DIMMING = 0.6F;
    /** A sunset is red where one looks along the air, at the ends of the line between day and night, and only a breath across the middle. */
    private static final float SUNSET = 0.16F;
    private static final float SUNSET_IN_THE_MIDDLE = 0.08F;
    private static final int SUNSET_COLOUR = 0xFF7434;

    private static final int STEPS = 1024;
    /** By how far a spot is turned to the sun, from -1 (midnight) to 1 (noon). */
    private static final float[] DAY = new float[STEPS + 1];
    private static final float[] AIR_DAY = new float[STEPS + 1];
    private static final float[] DUSK = new float[STEPS + 1];
    private static final float[] DARK = new float[STEPS + 1];
    /** By how far a spot is turned to the viewer, 0 on the rim: the air one looks through. */
    private static final float[] RIM = new float[STEPS + 1];
    /** A picture's value as light, and light's square root as a picture's value. */
    private static final float[] LIGHT = new float[256];
    private static final int[] VALUE = new int[STEPS + 1];

    static {
        for (int i = 0; i <= STEPS; i++) {
            double turned = i * 2.0 / STEPS - 1.0;
            DAY[i] = NIGHT + SUN * (float) (smooth(-0.06, 0.55, turned) * Math.clamp(turned * 1.15 + 0.12, 0.0, 1.0));
            AIR_DAY[i] = RIM_LIGHT * (float) smooth(-0.12, 0.5, turned);
            DUSK[i] = SUNSET * (float) Math.exp(-Math.pow((turned - 0.02) / 0.075, 2));
            DARK[i] = 1.0F - (float) smooth(-0.12, 0.10, turned);
            RIM[i] = (float) Math.pow(1.0 - (double) i / STEPS, 3.2);
            VALUE[i] = (int) Math.round(255.0 * Math.pow((double) i / STEPS, 2.0 / 2.2));
        }
        for (int i = 0; i < 256; i++) {
            LIGHT[i] = (float) Math.pow(i / 255.0, 2.2);
        }
    }

    /**
     * The light as the disc sees it: along its right, along its up, and toward the viewer. A face looks the same for the
     * same three numbers wherever the body is, so they say when it must be lit afresh.
     */
    record DiscLight(float right, float up, float toward) {

        static DiscLight of(double[] direction, double[] right, double[] up, double[] light) {
            return new DiscLight((float) SkyBodyGeometry.dot(light, right), (float) SkyBodyGeometry.dot(light, up),
                    (float) -SkyBodyGeometry.dot(light, direction));
        }

        /** Whether the two would light a face the same to the eye: about half a degree apart. */
        boolean near(DiscLight other) {
            float dr = right - other.right;
            float du = up - other.up;
            float dt = toward - other.toward;
            return dr * dr + du * du + dt * dt < 1.0e-4F;
        }
    }

    private FaceLight() {
    }

    /**
     * Lights one row of a face. Colours are packed with red in the low byte and alpha in the high one, as {@code NativeImage} holds
     * them.
     *
     * @param face      the unlit face, {@code faceSize} texels square
     * @param glow      the body's own light on black ({@link #glowTexel}), {@code glowSize} square, or null
     * @param glowByDay how much of that light still shows at noon, 0 to 1
     * @param air       the colour of its air ({@code 0xRRGGBB}), or {@link #NO_AIR}
     * @param y         which row, of {@code row.length} from the top
     */
    static void lightRow(int[] face, int faceSize, int[] glow, int glowSize, float glowByDay, int air, DiscLight light, int y, int[] row) {
        int size = row.length;
        float airRed = air == NO_AIR ? 0.0F : LIGHT[air >> 16 & 0xFF];
        float airGreen = air == NO_AIR ? 0.0F : LIGHT[air >> 8 & 0xFF];
        float airBlue = air == NO_AIR ? 0.0F : LIGHT[air & 0xFF];
        float v = 1.0F - (y + 0.5F) * 2.0F / size;
        for (int x = 0; x < size; x++) {
            float u = (x + 0.5F) * 2.0F / size - 1.0F;
            float away = u * u + v * v;
            float toward = away < 1.0F ? (float) Math.sqrt(1.0F - away) : 0.0F;
            float edge = away > 1.0F ? 1.0F / (float) Math.sqrt(away) : 1.0F;
            int turned = step((u * light.right + v * light.up) * edge + toward * light.toward);
            int base = face[y * faceSize / size * faceSize + x * faceSize / size];
            float day = DAY[turned];
            float rim = 0.0F;
            if (air != NO_AIR) {
                rim = RIM[(int) (toward * STEPS)];
                day *= 1.0F - RIM_DIMMING * rim;
            }
            float red = LIGHT[base & 0xFF] * day;
            float green = LIGHT[base >> 8 & 0xFF] * day;
            float blue = LIGHT[base >> 16 & 0xFF] * day;
            if (air != NO_AIR) {
                float lit = rim * AIR_DAY[turned];
                float dusk = DUSK[turned] * (SUNSET_IN_THE_MIDDLE + rim);
                red += airRed * lit + LIGHT[SUNSET_COLOUR >> 16 & 0xFF] * dusk;
                green += airGreen * lit + LIGHT[SUNSET_COLOUR >> 8 & 0xFF] * dusk;
                blue += airBlue * lit + LIGHT[SUNSET_COLOUR & 0xFF] * dusk;
            }
            if (glow != null) {
                int own = glow[y * glowSize / size * glowSize + x * glowSize / size];
                float strength = glowByDay + (1.0F - glowByDay) * DARK[turned];
                red += LIGHT[own & 0xFF] * strength;
                green += LIGHT[own >> 8 & 0xFF] * strength;
                blue += LIGHT[own >> 16 & 0xFF] * strength;
            }
            row[x] = base & 0xFF000000 | value(blue) << 16 | value(green) << 8 | value(red);
        }
    }

    /** A picture made smaller, each texel the light of those it stands for: a lamp fades with distance instead of blinking out. */
    static int[] smaller(int[] picture, int from, int to) {
        if (to >= from) {
            return picture;
        }
        int[] out = new int[to * to];
        for (int y = 0; y < to; y++) {
            for (int x = 0; x < to; x++) {
                float red = 0.0F;
                float green = 0.0F;
                float blue = 0.0F;
                int count = 0;
                for (int fromY = y * from / to; fromY < (y + 1) * from / to; fromY++) {
                    for (int fromX = x * from / to; fromX < (x + 1) * from / to; fromX++) {
                        int texel = picture[fromY * from + fromX];
                        red += LIGHT[texel & 0xFF];
                        green += LIGHT[texel >> 8 & 0xFF];
                        blue += LIGHT[texel >> 16 & 0xFF];
                        count++;
                    }
                }
                out[y * to + x] = 0xFF000000 | value(blue / count) << 16 | value(green / count) << 8 | value(red / count);
            }
        }
        return out;
    }

    private static int step(float turned) {
        return Math.clamp((int) ((turned + 1.0F) * (STEPS / 2) + 0.5F), 0, STEPS);
    }

    private static int value(float light) {
        return light >= 1.0F ? 255 : VALUE[(int) ((float) Math.sqrt(light) * STEPS + 0.5F)];
    }

    private static double smooth(double from, double to, double x) {
        double t = Math.clamp((x - from) / (to - from), 0.0, 1.0);
        return t * t * (3.0 - 2.0 * t);
    }

    /**
     * {@link SkyBodyGeometry#daylight} for a light already in the disc's frame. Past the rim, where a texel's corner can
     * lie, the sphere's edge is carried outward.
     */
    static double daylight(double u, double v, DiscLight light) {
        double r2 = u * u + v * v;
        if (r2 > 1.0) {
            double scale = 1.0 / Math.sqrt(r2);
            return Math.max(0.0, (u * light.right + v * light.up) * scale);
        }
        return Math.max(0.0, u * light.right + v * light.up + Math.sqrt(1.0 - r2) * light.toward);
    }

    /**
     * A texel of a glow that is added onto the picture, as every shader will show it: its strength moved from its alpha into
     * its colour, which adds the same light, and an alpha of one. A faint alpha is not safe: the game drops it under a
     * tenth, and Complementary takes a half-clear picture for campfire smoke and halves it. A texel with no light to add is
     * left empty, since a pack mixes its haze into whatever is drawn and would show it as a square round the glow.
     */
    static int glowTexel(int texel) {
        float strength = (texel >>> 24) / 255.0F;
        int light = channel((texel >> 16 & 0xFF) * strength) << 16 | channel((texel >> 8 & 0xFF) * strength) << 8
                | channel((texel & 0xFF) * strength);
        return light == 0 ? 0 : 0xFF000000 | light;
    }

    private static int channel(float value) {
        return Math.min(255, Math.round(value));
    }
}
