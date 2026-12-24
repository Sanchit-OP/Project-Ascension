package com.ascension.combat.client.spectacle;

import com.ascension.combat.client.AddedLight;
import com.ascension.combat.AscensionCombat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Gold light as pictures that are added to the screen: a halo, rays, a ring on the floor, a low curtain round it, and a star for far away.
 *
 * <p>A shader pack may give a whole triangle one corner's colour and throws away faint texels (docs/technical/shaders.md), so the fading is all in
 * the pictures and every quad here has one shade. {@code eyes} is the game's own way to draw light, and every pack knows it.
 */
public final class Radiance {

    static final ResourceLocation HALO = texture("halo");
    static final ResourceLocation RAYS = texture("rays");
    static final ResourceLocation RAYS_FINE = texture("rays_fine");
    static final ResourceLocation DIAL = texture("dial");
    static final ResourceLocation RING = texture("ring");
    static final ResourceLocation CURTAIN = texture("curtain");
    static final ResourceLocation GLINT = texture("glint");
    static final ResourceLocation SHEEN = texture("sheen");
    static final ResourceLocation EDGE = texture("gold_edge");
    /** White, for a colour of its own. */
    static final ResourceLocation STREAK = texture("streak");

    /** What gold light does to the colour of whatever it falls on. */
    static final float RED = 1.0f;
    static final float GREEN = 0.76f;
    static final float BLUE = 0.34f;

    private static final int CURTAIN_SIDES = 24;

    private Radiance() {
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "textures/effect/radiance/" + name + ".png");
    }

    /** Light in the shape of a picture that has holes in it: added to the screen, and nothing where the picture is empty. */
    static RenderType added(ResourceLocation texture) {
        return AddedLight.withHoles(texture);
    }

    static int shade(float strength) {
        int value = Math.round(SpectacleMath.clamp(strength) * 255.0f);
        return FastColor.ARGB32.color(255, value, value, value);
    }

    /** A picture that always faces the viewer. {@code at} is relative to the camera; {@code behind} pushes it away from them, so a body stands in front. */
    static void facing(MultiBufferSource buffers, PoseStack.Pose pose, Camera camera, ResourceLocation picture, Vec3 at, float radius, float roll,
            float strength, float behind) {
        if (strength > 0.004f) {
            facing(buffers, pose, camera, picture, at, radius, roll, shade(strength), behind);
        }
    }

    /** The same in a colour of its own, which takes away from the picture's gold. */
    static void facing(MultiBufferSource buffers, PoseStack.Pose pose, Camera camera, ResourceLocation picture, Vec3 at, float radius, float roll,
            int colour, float behind) {
        if (radius <= 0.0f || (colour & 0xFFFFFF) == 0) {
            return;
        }
        Vector3f left = camera.getLeftVector();
        Vector3f up = camera.getUpVector();
        float cos = (float) Math.cos(roll) * radius;
        float sin = (float) Math.sin(roll) * radius;
        // The viewer's right and up, turned by the roll.
        float rx = -left.x() * cos + up.x() * sin;
        float ry = -left.y() * cos + up.y() * sin;
        float rz = -left.z() * cos + up.z() * sin;
        float ux = left.x() * sin + up.x() * cos;
        float uy = left.y() * sin + up.y() * cos;
        float uz = left.z() * sin + up.z() * cos;
        double distance = Math.max(at.length(), 1.0e-3);
        double push = 1.0 + behind / distance;
        float x = (float) (at.x * push);
        float y = (float) (at.y * push);
        float z = (float) (at.z * push);
        VertexConsumer buffer = buffers.getBuffer(AddedLight.of(picture));
        vertex(buffer, pose, x - rx - ux, y - ry - uy, z - rz - uz, 0.0f, 1.0f, colour);
        vertex(buffer, pose, x + rx - ux, y + ry - uy, z + rz - uz, 1.0f, 1.0f, colour);
        vertex(buffer, pose, x + rx + ux, y + ry + uy, z + rz + uz, 1.0f, 0.0f, colour);
        vertex(buffer, pose, x - rx + ux, y - ry + uy, z - rz + uz, 0.0f, 0.0f, colour);
    }

    /** A picture lying on the floor, face up, and seen from below too. */
    static void floor(MultiBufferSource buffers, PoseStack.Pose pose, ResourceLocation picture, Vec3 at, float radius, float turn, float strength) {
        if (strength <= 0.004f) {
            return;
        }
        VertexConsumer buffer = buffers.getBuffer(AddedLight.of(picture));
        int shade = shade(strength);
        float[] x = new float[4];
        float[] z = new float[4];
        for (int corner = 0; corner < 4; corner++) {
            double angle = turn + Math.PI * (0.25 + 0.5 * corner);
            x[corner] = (float) (at.x + Math.cos(angle) * radius * Math.sqrt(2.0));
            z[corner] = (float) (at.z + Math.sin(angle) * radius * Math.sqrt(2.0));
        }
        float y = (float) at.y;
        for (int i = 0; i < 8; i++) {
            int corner = i < 4 ? 3 - i : i - 4;
            vertex(buffer, pose, x[corner], y, z[corner], corner == 0 || corner == 3 ? 1.0f : 0.0f, corner < 2 ? 1.0f : 0.0f, shade);
        }
    }

    /** A low wall of light round a place. {@code flare} leans it outwards. */
    static void curtain(MultiBufferSource buffers, PoseStack.Pose pose, Vec3 at, float radius, float height, float flare, float turn, float strength) {
        if (strength <= 0.004f || height <= 0.0f) {
            return;
        }
        VertexConsumer buffer = buffers.getBuffer(AddedLight.of(CURTAIN));
        int shade = shade(strength);
        float top = radius + flare;
        float low = (float) at.y;
        for (int side = 0; side < CURTAIN_SIDES; side++) {
            double from = turn + 2.0 * Math.PI * side / CURTAIN_SIDES;
            double to = turn + 2.0 * Math.PI * (side + 1) / CURTAIN_SIDES;
            float x0 = (float) Math.cos(from);
            float z0 = (float) Math.sin(from);
            float x1 = (float) Math.cos(to);
            float z1 = (float) Math.sin(to);
            float u0 = 2.0f * side / CURTAIN_SIDES;
            float u1 = 2.0f * (side + 1) / CURTAIN_SIDES;
            float ax = (float) at.x;
            float az = (float) at.z;
            for (int face = 0; face < 2; face++) {
                boolean out = face == 0;
                vertex(buffer, pose, ax + (out ? x1 : x0) * radius, low, az + (out ? z1 : z0) * radius, out ? u1 : u0, 1.0f, shade);
                vertex(buffer, pose, ax + (out ? x0 : x1) * radius, low, az + (out ? z0 : z1) * radius, out ? u0 : u1, 1.0f, shade);
                vertex(buffer, pose, ax + (out ? x0 : x1) * top, low + height, az + (out ? z0 : z1) * top, out ? u0 : u1, 0.0f, shade);
                vertex(buffer, pose, ax + (out ? x1 : x0) * top, low + height, az + (out ? z1 : z0) * top, out ? u1 : u0, 0.0f, shade);
            }
        }
    }

    public static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, float u, float v, int colour) {
        buffer.addVertex(pose, x, y, z).setColor(colour).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0.0f, 1.0f, 0.0f);
    }
}
