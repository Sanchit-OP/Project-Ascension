package com.ascension.worlds.client;

/**
 * The arithmetic that puts light on a planet's face, texel by texel, as plain numbers in and out (no Minecraft types, so
 * it is unit-tested). {@link LitTextures} turns the result into a texture.
 */
final class FaceLight {

    /** How much daylight drowns a body's own glow: on the full-lit face it keeps 15 %. */
    static final double EMISSIVE_DAY_DIMMING = 0.85;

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
     * Lights a face. Colours are packed with red in the low byte and alpha in the high one, as {@code NativeImage} holds
     * them, but only the channels' equality matters here: all three are treated alike.
     *
     * @param face     the unlit face, {@code faceSize} texels square
     * @param glow     the body's own light, {@code glowSize} square, or null: added where the sun is not
     * @param lit      where the result goes, {@code litSize} square, row by row from the top
     */
    static void light(int[] face, int faceSize, int[] glow, int glowSize, DiscLight light, int[] lit, int litSize) {
        for (int y = 0; y < litSize; y++) {
            float v = 1.0F - (y + 0.5F) * 2.0F / litSize;
            for (int x = 0; x < litSize; x++) {
                float u = (x + 0.5F) * 2.0F / litSize - 1.0F;
                double daylight = daylight(u, v, light);
                float bright = (float) (SkyBodyGeometry.NIGHT_SIDE + (1.0 - SkyBodyGeometry.NIGHT_SIDE) * daylight);
                int base = face[y * faceSize / litSize * faceSize + x * faceSize / litSize];
                float r = (base & 0xFF) * bright;
                float g = (base >> 8 & 0xFF) * bright;
                float b = (base >> 16 & 0xFF) * bright;
                if (glow != null) {
                    int own = glow[y * glowSize / litSize * glowSize + x * glowSize / litSize];
                    float strength = (own >>> 24) / 255.0F * (float) (1.0 - EMISSIVE_DAY_DIMMING * daylight);
                    r += (own & 0xFF) * strength;
                    g += (own >> 8 & 0xFF) * strength;
                    b += (own >> 16 & 0xFF) * strength;
                }
                lit[y * litSize + x] = base & 0xFF000000 | channel(b) << 16 | channel(g) << 8 | channel(r);
            }
        }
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

    /** The least alpha a texel may have and still be drawn: the game and shader packs alike drop those under a tenth. */
    static final int FAINTEST = 31;

    /**
     * A texel of a glow that is added onto the picture, made to survive that cut: a faint one gets the least alpha that is
     * drawn and a colour darker by as much, which adds the same light. Not an alpha of one: a pack mixes its haze into
     * whatever is drawn, and a solid black texel would add that haze as a faint square round the glow. An empty texel
     * stays empty.
     */
    static int glowTexel(int texel) {
        int alpha = texel >>> 24;
        if (alpha == 0 || alpha >= FAINTEST) {
            return texel;
        }
        float dim = (float) alpha / FAINTEST;
        return FAINTEST << 24 | channel((texel >> 16 & 0xFF) * dim) << 16 | channel((texel >> 8 & 0xFF) * dim) << 8
                | channel((texel & 0xFF) * dim);
    }

    private static int channel(float value) {
        return Math.min(255, Math.round(value));
    }
}
