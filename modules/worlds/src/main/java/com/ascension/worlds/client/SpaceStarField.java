package com.ascension.worlds.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.RandomSource;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The stars in space: a calm field over the whole sphere, there to say how fast one turns and to leave the worlds alone (Sanchit,
 * 2026-12-24: "stars are not interactive, our planets are"). Few, most of them faint and small, a handful bright, and none beside a world.
 *
 * <p>Each star is a small square facing the eye, placed as {@code LevelRenderer.drawStars} places its own. Its light is in its colour with an
 * alpha of one, the same at all four corners, because a shader pack may drop a faint texel and may take one corner's colour for all
 * ({@link LitSphere}).
 *
 * <p>One buffer on the graphics card, filled again only when a world has moved enough across the sky to need other stars out of its way:
 * about once a second in flight, a tenth of a millisecond each time.
 */
final class SpaceStarField {

    private static final int STARS = 1100;
    private static final float FIELD_RADIUS = 100.0F;
    /** Half a star's width at that radius: a little over one pixel at 1080p for a faint one, so that none flickers between pixels. */
    private static final float SMALLEST = 0.085F;
    private static final float LARGEST = 0.16F;
    private static final float FAINTEST = 0.32F;
    /** The higher, the fewer bright ones: at 7 one star in six is brighter than half, one in twenty nearly full. */
    private static final int RARITY = 7;
    private static final int[] TINTS = {0xFFFFFF, 0xC4DAFF, 0xFFE4C2};

    /** Four numbers a world: its direction and its half-width in radians. */
    static final int SPOT = 4;
    /** The stars are laid out again when a world has moved by this much (its cosine), or grown or shrunk by a twentieth. */
    private static final float MOVED = (float) Math.cos(Math.toRadians(0.3));

    private static VertexBuffer buffer;
    private static float[] builtFor = new float[0];
    private static int builtCount = -1;

    private SpaceStarField() {
    }

    /** @param worlds {@link #SPOT} numbers for each of {@code count} worlds */
    static void render(Matrix4f modelViewMatrix, Matrix4f projectionMatrix, float[] worlds, int count) {
        if (buffer == null) {
            buffer = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
        }
        buffer.bind();
        if (outOfDate(worlds, count)) {
            buffer.upload(mesh(worlds, count));
            builtFor = worlds.clone();
            builtCount = count;
        }
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.depthMask(false);
        buffer.drawWithShader(modelViewMatrix, projectionMatrix, GameRenderer.getPositionColorShader());
        VertexBuffer.unbind();
        RenderSystem.depthMask(true);
    }

    private static boolean outOfDate(float[] worlds, int count) {
        if (count != builtCount) {
            return true;
        }
        for (int i = 0; i < count * SPOT; i += SPOT) {
            float cosine = worlds[i] * builtFor[i] + worlds[i + 1] * builtFor[i + 1] + worlds[i + 2] * builtFor[i + 2];
            if (cosine < MOVED || Math.abs(worlds[i + 3] - builtFor[i + 3]) > 0.05F * builtFor[i + 3]) {
                return true;
            }
        }
        return false;
    }

    /** The same stars every time (one seed), less those the worlds need gone. */
    private static MeshData mesh(float[] worlds, int count) {
        RandomSource random = RandomSource.create(10842L);
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        Vector3f direction = new Vector3f();
        Vector3f corner = new Vector3f();
        Quaternionf rotation = new Quaternionf();
        for (int i = 0; i < STARS; i++) {
            do {
                direction.set(random.nextFloat() * 2.0F - 1.0F, random.nextFloat() * 2.0F - 1.0F, random.nextFloat() * 2.0F - 1.0F);
            } while (direction.lengthSquared() < 0.01F || direction.lengthSquared() > 1.0F);
            direction.normalize();
            float bright = (float) Math.pow(random.nextFloat(), RARITY);
            int tint = TINTS[random.nextInt(TINTS.length)];
            float roll = random.nextFloat() * (float) (Math.PI * 2.0);

            float light = FAINTEST + (1.0F - FAINTEST) * bright;
            for (int w = 0; w < count * SPOT; w += SPOT) {
                double angle = Math.acos(Math.clamp(direction.x * worlds[w] + direction.y * worlds[w + 1] + direction.z * worlds[w + 2], -1.0F, 1.0F));
                light *= SpaceView.starlight(angle, worlds[w + 3]);
            }
            if (light < 0.03F) {
                continue;
            }
            float half = SMALLEST + (LARGEST - SMALLEST) * bright;
            rotation.identity().rotateTo(0.0F, 0.0F, -1.0F, direction.x, direction.y, direction.z).rotateZ(roll);
            for (int c = 0; c < 4; c++) {
                corner.set(c == 0 || c == 1 ? half : -half, c == 1 || c == 2 ? half : -half, 0.0F).rotate(rotation).add(
                        direction.x * FIELD_RADIUS, direction.y * FIELD_RADIUS, direction.z * FIELD_RADIUS);
                builder.addVertex(corner.x, corner.y, corner.z).setColor((tint >> 16 & 0xFF) / 255.0F * light, (tint >> 8 & 0xFF) / 255.0F * light,
                        (tint & 0xFF) / 255.0F * light, 1.0F);
            }
        }
        return builder.buildOrThrow();
    }
}
