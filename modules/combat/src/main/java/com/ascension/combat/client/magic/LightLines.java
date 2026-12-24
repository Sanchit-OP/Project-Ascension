package com.ascension.combat.client.magic;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.client.AddedLight;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

/**
 * Lines and dots of light, all in one picture and so in one drawing: each is a soft violet edge with a nearly white core in it. The edge is laid over what is
 * behind it and not added to it, so a line is seen on snow and in a bright sky as well.
 *
 * <p>Places are given from {@code from}, a point near everything drawn, so that far from the middle of the world a float still knows a hundredth of a block.
 */
final class LightLines {

    static final int EDGE = 0x6E45DC;
    static final int CORE = 0xF3ECFF;

    private static final ResourceLocation PICTURE = ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "textures/effect/magic/light.png");

    private final VertexConsumer out;
    private final PoseStack.Pose pose;
    private final float ox;
    private final float oy;
    private final float oz;
    private final Vector3f left;
    private final Vector3f up;

    LightLines(MultiBufferSource buffers, PoseStack pose, Camera camera, Vec3 from) {
        this.out = buffers.getBuffer(AddedLight.shade(PICTURE));
        this.pose = pose.last();
        Vec3 eye = camera.getPosition();
        this.ox = (float) (from.x - eye.x);
        this.oy = (float) (from.y - eye.y);
        this.oz = (float) (from.z - eye.z);
        this.left = camera.getLeftVector();
        this.up = camera.getUpVector();
    }

    /** How far this place is from the eye. */
    float away(float x, float y, float z) {
        float dx = x + ox;
        float dy = y + oy;
        float dz = z + oz;
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** A line that lies on the ground, seen from above. */
    void flat(float x0, float y0, float z0, float x1, float y1, float z1, float half, int color, float alpha) {
        float dx = x1 - x0;
        float dz = z1 - z0;
        float long_ = (float) Math.sqrt(dx * dx + dz * dz);
        if (long_ < 1.0e-5f) {
            return;
        }
        // Along it, crossed with straight up.
        float ax = -dz / long_ * half;
        float az = dx / long_ * half;
        strip(x0, y0, z0, x1, y1, z1, ax, 0.0f, az, ax, 0.0f, az, color, alpha, alpha);
    }

    /** A line in the air that turns its flat side to the eye, as wide and as strong at each end as asked. */
    void line(float x0, float y0, float z0, float x1, float y1, float z1, float half0, float half1, int color, float alpha0, float alpha1) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float dz = z1 - z0;
        float cx = -(x0 + ox);
        float cy = -(y0 + oy);
        float cz = -(z0 + oz);
        float ax = dy * cz - dz * cy;
        float ay = dz * cx - dx * cz;
        float az = dx * cy - dy * cx;
        float size = (float) Math.sqrt(ax * ax + ay * ay + az * az);
        if (size < 1.0e-6f) {
            return;
        }
        ax /= size;
        ay /= size;
        az /= size;
        strip(x0, y0, z0, x1, y1, z1, ax * half0, ay * half0, az * half0, ax * half1, ay * half1, az * half1, color, alpha0, alpha1);
    }

    private void strip(float x0, float y0, float z0, float x1, float y1, float z1, float ax, float ay, float az, float bx, float by, float bz, int color,
            float alpha0, float alpha1) {
        int near = argb(color, alpha0);
        int far = argb(color, alpha1);
        if ((near | far) >>> 24 == 0) {
            return;
        }
        vertex(x0 - ax, y0 - ay, z0 - az, 0.25f, 0.0f, near);
        vertex(x0 + ax, y0 + ay, z0 + az, 0.25f, 1.0f, near);
        vertex(x1 + bx, y1 + by, z1 + bz, 0.25f, 1.0f, far);
        vertex(x1 - bx, y1 - by, z1 - bz, 0.25f, 0.0f, far);
    }

    /** A round light that faces the eye. */
    void dot(float x, float y, float z, float half, int color, float alpha) {
        int tone = argb(color, alpha);
        for (int corner = 0; corner < 4; corner++) {
            float s = corner == 0 || corner == 3 ? half : -half;
            float t = corner < 2 ? -half : half;
            vertex(x + left.x * s + up.x * t, y + left.y * s + up.y * t, z + left.z * s + up.z * t, s > 0.0f ? 1.0f : 0.5f, t > 0.0f ? 1.0f : 0.0f, tone);
        }
    }

    /** A round light that lies on the ground. */
    void flatDot(float x, float y, float z, float half, int color, float alpha) {
        int tone = argb(color, alpha);
        vertex(x - half, y, z - half, 0.5f, 0.0f, tone);
        vertex(x - half, y, z + half, 0.5f, 1.0f, tone);
        vertex(x + half, y, z + half, 1.0f, 1.0f, tone);
        vertex(x + half, y, z - half, 1.0f, 0.0f, tone);
    }

    private static int argb(int color, float alpha) {
        return (int) (255.0f * Math.clamp(alpha, 0.0f, 1.0f)) << 24 | color;
    }

    private void vertex(float x, float y, float z, float u, float v, int color) {
        out.addVertex(pose, x + ox, y + oy, z + oz).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0.0f, 1.0f, 0.0f);
    }
}
