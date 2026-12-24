package com.ascension.worlds.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/**
 * Draws a planet or a moon as a lit sphere on a flat disc: in a world's sky ({@link SkyBodyRenderer}) and in space
 * ({@link SpaceSkyRenderer}).
 *
 * <p>A round fan facing the viewer, textured with the body's face with the light already on it ({@link LitTextures},
 * {@link FaceLight}: the sphere's normal at each texel against the light). That puts the terminator where the light says,
 * so the body goes through phases with no phase textures. An atmosphere's halo is a thin ring outside the disc, brightest
 * on the lit limb.
 *
 * <p><strong>The light is in the texture, never in the vertex colours.</strong> Every corner of a draw has the same colour
 * and every texel that shows has an alpha of one, because a shader pack may use one corner's colour for a whole triangle
 * and drop faint texels: Complementary does both, and the spheres had toothed edges and pinwheel faces under it until
 * 2026-12-22 (docs/technical/shaders.md).
 *
 * <p>Callers set depth writes, culling and blending around a batch of bodies; this sets the shader,
 * texture, colour and blend function each draw needs.
 */
final class LitSphere {

    private static final int SEGMENTS = 96;
    /** How wide the air's glow is outside the edge, as a part of the radius; most of its light is in the first quarter. */
    static final float GLOW_WIDTH = 0.12F;
    private static final float GLOW_STRENGTH = 0.8F;
    private static final double RIM_SAMPLE = 0.9;

    /** Each segment's direction on the disc, the last one the first again: every body draws every one of them every frame. */
    private static final float[] COS = new float[SEGMENTS + 1];
    private static final float[] SIN = new float[SEGMENTS + 1];

    static {
        for (int segment = 0; segment <= SEGMENTS; segment++) {
            double angle = segment % SEGMENTS * (Math.PI * 2.0) / SEGMENTS;
            COS[segment] = (float) Math.cos(angle);
            SIN[segment] = (float) Math.sin(angle);
        }
    }

    private LitSphere() {
    }

    /**
     * One body's disc for this frame: where its centre is, which way it faces (the unit
     * {@code direction} from the viewer toward it, with the disc's own {@code right} and
     * {@code up}), the light on it, and its half-width. {@code (u, v)} below is a point on the
     * disc, each -1 to 1 across it. Vertices go through {@code pose}.
     */
    record Disc(Matrix4f pose, float[] centre, double[] direction, double[] right, double[] up,
                double[] light, float halfSize) {

        VertexConsumer vertex(BufferBuilder buffer, float u, float v) {
            return buffer.addVertex(pose,
                    centre[0] + (float) (right[0] * u + up[0] * v) * halfSize,
                    centre[1] + (float) (right[1] * u + up[1] * v) * halfSize,
                    centre[2] + (float) (right[2] * u + up[2] * v) * halfSize);
        }

        double daylight(double u, double v) {
            return SkyBodyGeometry.daylight(u, v, direction, right, up, light);
        }
    }

    /**
     * The face: the look's texture, its inscribed circle on the disc, shaded into a phase when {@code lit}, with the body's own
     * light (a burning world's lava seas) showing where the sun is not. {@code additive} adds its light
     * to what is behind it, the way vanilla draws its sun and moon; otherwise it covers what is behind it.
     */
    static void drawFace(Disc disc, LitTextures.Look look, boolean lit, boolean additive, float visibility) {
        ResourceLocation face = lit
                ? LitTextures.face(look, FaceLight.DiscLight.of(disc.direction, disc.right, disc.up, disc.light), pixelsAcross(disc))
                : look.texture();
        if (face == null) {
            return;
        }
        if (additive) {
            additiveBlend(visibility);
        } else {
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, visibility);
        }
        fan(disc, face);
        if (!lit && look.glow().isPresent()) {
            additiveBlend(visibility);
            fan(disc, LitTextures.glow(look.glow().get()));
        }
    }

    /** How many pixels wide the disc is on the screen, under whatever projection is set. */
    static float pixelsAcross(Disc disc) {
        float distance = (float) Math.sqrt(disc.centre[0] * disc.centre[0] + disc.centre[1] * disc.centre[1] + disc.centre[2] * disc.centre[2]);
        return disc.halfSize / distance * RenderSystem.getProjectionMatrix().m11() * Minecraft.getInstance().getWindow().getHeight();
    }

    /** The disc as a triangle fan, showing {@code texture} as it is. */
    private static void fan(Disc disc, ResourceLocation texture) {
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, texture);
        BufferBuilder face = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_TEX_COLOR);
        facePoint(face, disc, 0.0F, 0.0F);
        for (int segment = 0; segment <= SEGMENTS; segment++) {
            facePoint(face, disc, COS[segment], SIN[segment]);
        }
        BufferUploader.drawWithShader(face.buildOrThrow());
    }

    /**
     * A thin additive ring just outside the disc, brightest on the lit limb and gone on the dark
     * one: the atmosphere catching sunlight. Its strength at each point is the daylight just inside
     * the rim, so the halo follows the phase, but never less than {@code least}: in space a world shows its edge even at night.
     *
     * @param width how far it reaches, as a part of the radius; {@link #GLOW_WIDTH} is an atmosphere's
     */
    static void drawGlow(Disc disc, boolean lit, int colour, float visibility, float width, float least) {
        float[] rgb = SkyBodyGeometry.rgb(colour);
        float red = rgb[0] * GLOW_STRENGTH;
        float green = rgb[1] * GLOW_STRENGTH;
        float blue = rgb[2] * GLOW_STRENGTH;

        additiveBlend(visibility);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, LitTextures.halo());
        BufferBuilder ring = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_TEX_COLOR);
        float outer = 1.0F + width;
        float near = LitTextures.haloV(0.0F);
        float far = LitTextures.haloV(1.0F);
        for (int segment = 0; segment <= SEGMENTS; segment++) {
            float cos = COS[segment];
            float sin = SIN[segment];
            float daylight = LitTextures.haloU(lit ? Math.max(least, rimDaylight(disc, cos, sin)) : 1.0F);
            disc.vertex(ring, cos, sin).setUv(daylight, near).setColor(red, green, blue, 1.0F);
            disc.vertex(ring, outer * cos, outer * sin).setUv(daylight, far).setColor(red, green, blue, 1.0F);
        }
        BufferUploader.drawWithShader(ring.buildOrThrow());
    }

    /**
     * Light added to the sky, alpha untouched: the blend vanilla uses for its sun and moon. How much of it shows goes in
     * the colour, not the alpha, so that a faint one is dim rather than dropped.
     */
    static void additiveBlend(float visibility) {
        RenderSystem.blendFuncSeparate(
                GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        RenderSystem.setShaderColor(visibility, visibility, visibility, 1.0F);
    }

    /** Ordinary alpha blending. */
    static void defaultBlend() {
        RenderSystem.defaultBlendFunc();
    }

    private static void facePoint(BufferBuilder buffer, Disc disc, float u, float v) {
        disc.vertex(buffer, u, v)
                .setUv(0.5F + 0.5F * u, 0.5F - 0.5F * v)
                .setColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /**
     * Sampled just inside the rim, not on it: exactly on the rim the sphere's normal lies in the
     * disc's plane, which would leave a full Earth (sun behind the viewer) with no halo.
     */
    private static float rimDaylight(Disc disc, float cos, float sin) {
        return (float) disc.daylight(RIM_SAMPLE * cos, RIM_SAMPLE * sin);
    }
}
