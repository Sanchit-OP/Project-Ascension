package com.ascension.combat.client.spectacle;

import com.ascension.combat.AscensionCombat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

/**
 * The one shape everything here is made of: a tapering four-sided thorn that follows a line of points. It is drawn twice, once as dark bark that
 * takes the world's light, and once more as only the light in its cracks. A shader pack may lose the second; the first must still read alone.
 */
final class ThornMesh {

    static final ResourceLocation BARK = texture("bark");
    static final ResourceLocation BARK_GLOW = texture("bark_glow");
    static final ResourceLocation BOLT_GLOW = texture("bolt_glow");
    static final ResourceLocation DEAD = texture("dead");

    /** Texture pixels to a block, so a thorn's pixels are the size of the game's own. */
    private static final float SIDE_U = 3.0f / 16.0f;

    /** One of the two drawings: where it goes, its light, and how bright it is. */
    record Pass(VertexConsumer consumer, int light, float brightness, boolean glow) {

        static Pass bark(VertexConsumer consumer, int light, float brightness) {
            return new Pass(consumer, light, brightness, false);
        }

        static Pass glow(VertexConsumer consumer, float brightness) {
            return new Pass(consumer, LightTexture.FULL_BRIGHT, brightness, true);
        }
    }

    private ThornMesh() {
    }

    static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "textures/effect/heartwood/" + name + ".png");
    }

    /** A thorn along {@code points} (x, y, z in turn), as thick at each as {@code radii} says; the last radius is normally 0, a tip. */
    static void draw(PoseStack.Pose pose, Pass pass, float[] points, float[] radii) {
        int last = radii.length - 1;
        Vector3f along = new Vector3f(points[last * 3] - points[0], points[last * 3 + 1] - points[1], points[last * 3 + 2] - points[2]);
        if (along.lengthSquared() < 1.0e-6f || pass.brightness() <= 0.01f) {
            return;
        }
        along.normalize();
        Vector3f across = Math.abs(along.y) > 0.9f ? new Vector3f(1.0f, 0.0f, 0.0f) : new Vector3f(0.0f, 1.0f, 0.0f);
        Vector3f side = along.cross(across, new Vector3f()).normalize();
        Vector3f up = side.cross(along, new Vector3f()).normalize();

        float v = 0.0f;
        for (int i = 0; i < last; i++) {
            float dx = points[i * 3 + 3] - points[i * 3];
            float dy = points[i * 3 + 4] - points[i * 3 + 1];
            float dz = points[i * 3 + 5] - points[i * 3 + 2];
            float vNext = v + (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            for (int s = 0; s < 4; s++) {
                face(pose, pass, points, radii, i, s, side, up, v, vNext);
            }
            v = vNext;
        }
    }

    private static void face(PoseStack.Pose pose, Pass pass, float[] points, float[] radii, int i, int s, Vector3f side, Vector3f up,
            float v, float vNext) {
        // The four corners run round the line; a face joins corner s to corner s + 1.
        float a0 = corner(s, true);
        float b0 = corner(s, false);
        float a1 = corner(s + 1, true);
        float b1 = corner(s + 1, false);
        float nx = side.x * (a0 + a1) + up.x * (b0 + b1);
        float ny = side.y * (a0 + a1) + up.y * (b0 + b1);
        float nz = side.z * (a0 + a1) + up.z * (b0 + b1);
        float u = s * SIDE_U;
        vertex(pose, pass, points, radii, i, a0, b0, side, up, u, v, nx, ny, nz);
        vertex(pose, pass, points, radii, i, a1, b1, side, up, u + SIDE_U, v, nx, ny, nz);
        vertex(pose, pass, points, radii, i + 1, a1, b1, side, up, u + SIDE_U, vNext, nx, ny, nz);
        vertex(pose, pass, points, radii, i + 1, a0, b0, side, up, u, vNext, nx, ny, nz);
        if (pass.glow()) {
            // The glow's render type hides back faces and the bark's does not, so the glow is given both sides.
            vertex(pose, pass, points, radii, i + 1, a0, b0, side, up, u, vNext, nx, ny, nz);
            vertex(pose, pass, points, radii, i + 1, a1, b1, side, up, u + SIDE_U, vNext, nx, ny, nz);
            vertex(pose, pass, points, radii, i, a1, b1, side, up, u + SIDE_U, v, nx, ny, nz);
            vertex(pose, pass, points, radii, i, a0, b0, side, up, u, v, nx, ny, nz);
        }
    }

    private static float corner(int s, boolean first) {
        return switch (s & 3) {
            case 0 -> first ? 1.0f : 0.0f;
            case 1 -> first ? 0.0f : 1.0f;
            case 2 -> first ? -1.0f : 0.0f;
            default -> first ? 0.0f : -1.0f;
        };
    }

    private static void vertex(PoseStack.Pose pose, Pass pass, float[] points, float[] radii, int i, float a, float b, Vector3f side, Vector3f up,
            float u, float v, float nx, float ny, float nz) {
        float r = radii[i];
        float shade = pass.brightness();
        pass.consumer()
                .addVertex(pose, points[i * 3] + (side.x * a + up.x * b) * r, points[i * 3 + 1] + (side.y * a + up.y * b) * r,
                        points[i * 3 + 2] + (side.z * a + up.z * b) * r)
                .setColor(shade, shade, shade, 1.0f)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(pass.light())
                .setNormal(pose, nx, ny, nz);
    }
}
