package com.ascension.combat.client.ultimate;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.client.AddedLight;
import com.ascension.combat.client.spectacle.Radiance;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** White pictures of light, drawn in any colour and added to what is there (made by {@code tools/generate-ultimate-art.py}). */
final class Lights {

    static final ResourceLocation HALO = picture("halo");
    static final ResourceLocation STREAK = picture("streak");
    static final ResourceLocation STAR = picture("star");
    static final ResourceLocation RING = picture("ring");
    static final ResourceLocation SHOCK = picture("shock");
    static final ResourceLocation CRACKS = picture("cracks");
    static final ResourceLocation SLASH = picture("slash");
    static final ResourceLocation FORGE_MARK = picture("forge_mark");
    static final ResourceLocation CHART_MARK = picture("chart_mark");
    static final ResourceLocation PLATE_MARK = picture("plate_mark");
    static final ResourceLocation CURTAIN = picture("curtain");
    /** The shapes that go under a light, dark: as see-through as they are faint. */
    static final ResourceLocation STREAK_SHADE = picture("streak_shade");
    static final ResourceLocation SLASH_SHADE = picture("slash_shade");
    static final ResourceLocation NIGHT = picture("night");
    static final ResourceLocation RIFT = picture("rift");
    /** A long cut torn open: its burning lips, and the dark between them. */
    static final ResourceLocation GASH = picture("gash");
    static final ResourceLocation GASH_SHADE = picture("gash_shade");
    static final ResourceLocation WHITE = picture("white");
    /** The sky turned aside (dark), the hole in it, what falls through the hole, and a crack that runs along the ground. */
    static final ResourceLocation CLOUD = picture("cloud");
    static final ResourceLocation HOLE = picture("hole");
    static final ResourceLocation SHAFT = picture("shaft");
    static final ResourceLocation SEAM = picture("seam");
    /** What is behind a sky that has broken: one great wheel of stars, and a field of them that joins on to itself. */
    static final ResourceLocation GALAXY = picture("galaxy");
    static final ResourceLocation STARS = picture("stars");
    static final ResourceLocation RIFT_SHADE = picture("rift_shade");
    static final ResourceLocation MARK_SHADE = picture("mark_shade");

    private Lights() {
    }

    private static ResourceLocation picture(String name) {
        return ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "textures/effect/ultimate/" + name + ".png");
    }

    /**
     * A colour at this strength. Added light has no other way of being faint. The game does not look at its alpha, but shader packs do, and those that lay haze
     * upon everything would leave some even where the light has gone out: so the last of it goes out in the alpha too.
     */
    static int faint(int colour, float strength) {
        float s = Math.max(0.0f, Math.min(1.0f, strength));
        return Math.round(255.0f * Math.min(1.0f, 4.0f * s)) << 24 | Math.round((colour >> 16 & 255) * s) << 16 | Math.round((colour >> 8 & 255) * s) << 8 | Math.round((colour & 255) * s);
    }

    static boolean isDark(int colour) {
        return (colour & 0xFCFCFC) == 0;
    }

    /** Always facing the viewer; {@code at} is seen from the camera. */
    static void facing(MultiBufferSource buffers, PoseStack.Pose pose, Camera camera, ResourceLocation picture, Vec3 at, float radius, float roll, int colour) {
        if (isDark(colour) || radius <= 0.0f) {
            return;
        }
        Vector3f left = camera.getLeftVector();
        Vector3f up = camera.getUpVector();
        double cos = Math.cos(roll) * radius;
        double sin = Math.sin(roll) * radius;
        Vec3 right = new Vec3(-left.x() * cos + up.x() * sin, -left.y() * cos + up.y() * sin, -left.z() * cos + up.z() * sin);
        Vec3 over = new Vec3(left.x() * sin + up.x() * cos, left.y() * sin + up.y() * cos, left.z() * sin + up.z() * cos);
        sheet(buffers, pose, picture, at, right, over, colour);
    }

    /** A flat picture with its middle at {@code at}, reaching {@code right} and {@code over} from there, seen from both sides. */
    static void sheet(MultiBufferSource buffers, PoseStack.Pose pose, ResourceLocation picture, Vec3 at, Vec3 right, Vec3 over, int colour) {
        if (!isDark(colour)) {
            sheet(buffers.getBuffer(AddedLight.of(picture)), pose, at, right, over, colour);
        }
    }

    /**
     * The same, but it darkens what is behind it: {@code strength} is how much, 0 to 1. Put on the screen at once: Iris gathers what is drawn and sorts it by
     * its own rules, and the dark then came out on top of the light that belongs on it.
     */
    static void shade(MultiBufferSource buffers, PoseStack.Pose pose, ResourceLocation picture, Vec3 at, Vec3 right, Vec3 over, int colour, float strength) {
        if (strength > 0.02f) {
            sheet(buffers.getBuffer(AddedLight.shade(picture)), pose, at, right, over, Math.round(Math.min(1.0f, strength) * 255.0f) << 24 | colour & 0xFFFFFF);
            if (buffers instanceof MultiBufferSource.BufferSource kept) {
                kept.endBatch();
            }
        }
    }

    private static void sheet(VertexConsumer out, PoseStack.Pose pose, Vec3 at, Vec3 right, Vec3 over, int colour) {
        for (int face = 0; face < 2; face++) {
            for (int i = 0; i < 4; i++) {
                int corner = face == 0 ? i : 3 - i;
                double r = corner == 1 || corner == 2 ? 1.0 : -1.0;
                double o = corner >= 2 ? 1.0 : -1.0;
                Radiance.vertex(out, pose, (float) (at.x + right.x * r + over.x * o), (float) (at.y + right.y * r + over.y * o), (float) (at.z + right.z * r + over.z * o),
                        r > 0.0 ? 1.0f : 0.0f, o > 0.0 ? 0.0f : 1.0f, colour);
            }
        }
    }

    /** A line of light between two places, turned to the viewer: {@code width} is half of how thick it is. The picture runs from {@code a} to {@code b}. */
    static void line(MultiBufferSource buffers, PoseStack.Pose pose, ResourceLocation picture, Vec3 a, Vec3 b, double width, int colour) {
        Vec3 along = b.subtract(a);
        Vec3 across = along.cross(a);
        if (isDark(colour) || across.lengthSqr() < 1.0e-9) {
            return;
        }
        sheet(buffers, pose, picture, a.add(b).scale(0.5), along.scale(0.5), across.normalize().scale(width), colour);
    }

    /** The dark under a {@link #line}. */
    static void shadeLine(MultiBufferSource buffers, PoseStack.Pose pose, Vec3 a, Vec3 b, double width, int colour, float strength) {
        Vec3 along = b.subtract(a);
        Vec3 across = along.cross(a);
        if (across.lengthSqr() > 1.0e-9) {
            shade(buffers, pose, STREAK_SHADE, a.add(b).scale(0.5), along.scale(0.5), across.normalize().scale(width), colour, strength);
        }
    }

    /** A wall of light standing in a ring, brightest at the ground. */
    static void curtain(MultiBufferSource buffers, PoseStack.Pose pose, Vec3 at, float radius, float height, float turn, int colour) {
        if (isDark(colour) || radius <= 0.0f) {
            return;
        }
        int sides = 32;
        VertexConsumer out = buffers.getBuffer(AddedLight.of(CURTAIN));
        for (int side = 0; side < sides; side++) {
            double from = turn + 2.0 * Math.PI * side / sides;
            double to = turn + 2.0 * Math.PI * (side + 1) / sides;
            float u = 4.0f * side / sides;
            float next = 4.0f * (side + 1) / sides;
            for (int face = 0; face < 2; face++) {
                double one = face == 0 ? from : to;
                double other = face == 0 ? to : from;
                float a = face == 0 ? u : next;
                float b = face == 0 ? next : u;
                float low = (float) at.y;
                Radiance.vertex(out, pose, (float) (at.x + Math.cos(one) * radius), low, (float) (at.z + Math.sin(one) * radius), a, 1.0f, colour);
                Radiance.vertex(out, pose, (float) (at.x + Math.cos(other) * radius), low, (float) (at.z + Math.sin(other) * radius), b, 1.0f, colour);
                Radiance.vertex(out, pose, (float) (at.x + Math.cos(other) * radius), low + height, (float) (at.z + Math.sin(other) * radius), b, 0.0f, colour);
                Radiance.vertex(out, pose, (float) (at.x + Math.cos(one) * radius), low + height, (float) (at.z + Math.sin(one) * radius), a, 0.0f, colour);
            }
        }
    }
}
