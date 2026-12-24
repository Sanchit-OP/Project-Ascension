package com.ascension.combat.client.weapon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Sends the faces of something worn to be drawn. Its shape is measured in the pixels of the body part it hangs on, for the left side of the body; the
 * right side gets the mirror image. Works the corners out itself, as {@link WeaponRenderer} does, because one player in a full set has some five thousand faces,
 * and leaves out those that turn away ({@link Facing}).
 */
final class WornMesh {

    /** Past this many blocks the simpler mesh is drawn. */
    private static final float FAR = 7.0f;
    private static final Vector3f NORMAL = new Vector3f();      // only the render thread draws

    private WornMesh() {
    }

    /** The model, or its simpler shape when it stands far enough from the eye. */
    static WeaponModel seenFrom(WeaponModel model, PoseStack.Pose pose) {
        Matrix4f at = pose.pose();
        boolean far = at.m30() * at.m30() + at.m31() * at.m31() + at.m32() * at.m32() > FAR * FAR;
        return far && model.far() != null ? model.far() : model;
    }

    static void send(WeaponModel model, PoseStack.Pose pose, VertexConsumer out, int light, boolean left, float middle, int colour, boolean onlyLit) {
        float[] q = model.quads();
        Matrix4f at = pose.pose();
        float side = left ? 1.0f : -1.0f;
        Facing.look();
        for (int quad = 0, i = 0; i < q.length; quad++, i += WeaponModel.QUAD_FLOATS) {
            if (onlyLit && model.isUnlit(quad)) {
                continue;
            }
            Vector3f normal = pose.normal().transform(NORMAL.set(side * q[i + 20], q[i + 21], q[i + 22])).normalize();
            float x0 = side * (q[i] + middle) / 16.0f;
            float y0 = q[i + 1] / 16.0f;
            float z0 = q[i + 2] / 16.0f;
            int shade = colour;
            if (Facing.isAway(at.m00() * x0 + at.m10() * y0 + at.m20() * z0 + at.m30(), at.m01() * x0 + at.m11() * y0 + at.m21() * z0 + at.m31(),
                    at.m02() * x0 + at.m12() * y0 + at.m22() * z0 + at.m32(), normal.x(), normal.y(), normal.z())) {
                if (!Facing.marked() || onlyLit) {
                    continue;
                }
                shade = 0xFFFF00FF;
            }
            for (int v = 0; v < 4; v++) {
                int o = i + (left ? v : 3 - v) * 5;     // a mirror image turns its faces inside out, unless they are walked the other way round
                float x = side * (q[o] + middle) / 16.0f;
                float y = q[o + 1] / 16.0f;
                float z = q[o + 2] / 16.0f;
                out.addVertex(at.m00() * x + at.m10() * y + at.m20() * z + at.m30(), at.m01() * x + at.m11() * y + at.m21() * z + at.m31(),
                        at.m02() * x + at.m12() * y + at.m22() * z + at.m32(), shade, q[o + 3], q[o + 4], OverlayTexture.NO_OVERLAY, light,
                        normal.x(), normal.y(), normal.z());
            }
        }
    }
}
