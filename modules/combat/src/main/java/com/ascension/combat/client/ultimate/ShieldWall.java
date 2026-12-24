package com.ascension.combat.client.ultimate;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.client.AddedLight;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** A ring of great steel shields that stand up out of the ground, take blows, and fall outward all at once. Solid and lit by the world, not light. */
final class ShieldWall {

    static final int SHIELDS = 12;
    static final float TALL = 3.7f;
    private static final ResourceLocation PICTURE = picture("shield");
    private static final ResourceLocation GROOVES = picture("shield_grooves");
    private static final float HALF = 1.10f;
    private static final float THICK = 0.15f;
    /** How far its middle stands out before its sides. */
    private static final float BOW = 0.30f;
    /** So much of it stays in the ground. */
    private static final float ROOT = 0.45f;
    private static final int STRIPS = 6;

    /** One of them now. {@code up} 0 to 1: out of the ground. {@code lean}: outward, in radians. {@code sunk}: blocks. {@code hot}: how its grooves burn. */
    record Stand(Vec3 foot, Vec3 out, float up, float lean, float sunk, float hot) {
    }

    private ShieldWall() {
    }

    private static ResourceLocation picture(String name) {
        return ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "textures/effect/ultimate/" + name + ".png");
    }

    static void draw(Show.Frame f, Stand[] shields, int glow) {
        VertexConsumer solid = f.buffers().getBuffer(RenderType.entityCutoutNoCull(PICTURE));
        for (Stand shield : shields) {
            if (shield.up > 0.0f) {
                one(solid, f, shield, false, -1);
            }
        }
        VertexConsumer light = f.buffers().getBuffer(AddedLight.of(GROOVES));
        for (Stand shield : shields) {
            if (shield.up > 0.0f && shield.hot > 0.02f) {
                one(light, f, shield, true, Lights.faint(glow, shield.hot));
            }
        }
    }

    private static void one(VertexConsumer to, Show.Frame f, Stand s, boolean light, int colour) {
        Vec3 side = new Vec3(-s.out.z, 0.0, s.out.x);
        Vec3 up = s.out.scale(Mth.sin(s.lean)).add(0.0, Mth.cos(s.lean), 0.0);
        Vec3 out = s.out.scale(Mth.cos(s.lean)).add(0.0, -Mth.sin(s.lean), 0.0);
        double low = -ROOT - (TALL + ROOT) * (1.0 - s.up);
        Vec3 foot = s.foot.subtract(f.eye()).add(0.0, -s.sunk, 0.0);
        int lit = Show.light(f.level(), s.foot.add(s.out.scale(0.4)).add(0.0, 1.2, 0.0), 0.12f);
        double lift = light ? 0.012 : 0.0;
        Vec3[][] at = new Vec3[STRIPS + 1][4]; // front low, front high, back low, back high
        for (int i = 0; i <= STRIPS; i++) {
            double x = 2.0 * i / STRIPS - 1.0;
            Vec3 across = side.scale(x * HALF * (1.0 - 0.06 * x * x)).add(out.scale(BOW * (1.0 - x * x)));
            double top = low + ROOT + TALL - 0.42 * Math.abs(x) * Math.abs(x);
            for (int back = 0; back < 2; back++) {
                Vec3 thick = out.scale(back == 0 ? THICK / 2.0 + lift : -THICK / 2.0 - lift);
                at[i][back * 2] = foot.add(across).add(thick).add(up.scale(low));
                at[i][back * 2 + 1] = foot.add(across).add(thick).add(up.scale(top));
            }
        }
        for (int i = 0; i < STRIPS; i++) {
            float u0 = 0.5f * i / STRIPS;
            float u1 = 0.5f * (i + 1) / STRIPS;
            Vec3 normal = at[i + 1][0].subtract(at[i][0]).cross(up).normalize();
            normal = normal.dot(out) < 0.0 ? normal.scale(-1.0) : normal;
            quad(to, f, at[i][0], at[i + 1][0], at[i + 1][1], at[i][1], u0, 1.0f, u1, 0.0f, normal, colour, lit);
            quad(to, f, at[i + 1][2], at[i][2], at[i][3], at[i + 1][3], 0.5f + u1, 1.0f, 0.5f + u0, 0.0f, normal.scale(-1.0), colour, lit);
            if (!light) {
                quad(to, f, at[i][1], at[i + 1][1], at[i + 1][3], at[i][3], u0, 0.012f, u1, 0.0f, up, colour, lit);
            }
        }
        if (!light) {
            quad(to, f, at[0][2], at[0][0], at[0][1], at[0][3], 0.0f, 1.0f, 0.010f, 0.0f, side.scale(-1.0), colour, lit);
            quad(to, f, at[STRIPS][0], at[STRIPS][2], at[STRIPS][3], at[STRIPS][1], 0.488f, 1.0f, 0.498f, 0.0f, side, colour, lit);
        }
    }

    private static void quad(VertexConsumer to, Show.Frame f, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float u0, float v0, float u1, float v1, Vec3 normal, int colour, int light) {
        Vector3f n = f.pose().normal().transform(normal.toVector3f());
        corners(to, f, a, b, c, d, u0, v0, u1, v1, n, colour, light);
        // Light is only drawn on faces turned to the viewer, so it lies there both ways round.
        corners(to, f, d, c, b, a, u0, v1, u1, v0, n, colour, light);
    }

    private static void corners(VertexConsumer to, Show.Frame f, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float u0, float v0, float u1, float v1, Vector3f n, int colour, int light) {
        corner(to, f, a, u0, v0, n, colour, light);
        corner(to, f, b, u1, v0, n, colour, light);
        corner(to, f, c, u1, v1, n, colour, light);
        corner(to, f, d, u0, v1, n, colour, light);
    }

    private static void corner(VertexConsumer to, Show.Frame f, Vec3 at, float u, float v, Vector3f n, int colour, int light) {
        Vector3f p = f.pose().pose().transformPosition(at.toVector3f());
        to.addVertex(p.x(), p.y(), p.z(), colour, u, v, OverlayTexture.NO_OVERLAY, light, n.x(), n.y(), n.z());
    }
}
