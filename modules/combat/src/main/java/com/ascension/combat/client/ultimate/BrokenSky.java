package com.ascension.combat.client.ultimate;

import com.ascension.combat.client.AddedLight;
import com.ascension.combat.client.spectacle.Radiance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A pane of sky that is broken like a window: it cracks from one point, the pieces come loose and hang with the day still on them, and behind it there is
 * another sky, deep, that moves behind the hole as one walks past it. All of it is worked out once; nothing here asks the world for anything.
 */
final class BrokenSky {

    /** The long pieces, with their point towards the middle: these are what falls on somebody. */
    static final int SPLINTERS = 8;
    private static final int SPOKES = 12;
    private static final float THICK = 0.13f;
    private static final int LINE = 0xF6F0FF;
    private static final int DEEP = 0x07040F;
    /** How far beyond the hole the great wheel is. */
    private static final double WHEEL = 34.0;

    /** Where a piece is: its middle, how it is turned, how large. */
    record Pose(Vec3 at, Quaternionf turned, float size) {
    }

    /** One piece. Its corners are flat, from its own middle: across the pane, and up it. */
    private static final class Piece {
        private final float[] u;
        private final float[] v;
        /** Its middle on the pane. */
        private final float mu;
        private final float mv;
        /** Which splinter it is, or -1. */
        private final int splinter;
        /** From its middle to its point: for a splinter the way to the middle of the pane, for others whatever is longest. */
        private final Vector3f point;
        private final float late;
        private final float hang;
        private final float yaw;
        private final Quaternionf loose;

        private Piece(List<float[]> corners, int splinter, RandomSource random) {
            float su = 0.0f;
            float sv = 0.0f;
            for (float[] c : corners) {
                su += c[0] / corners.size();
                sv += c[1] / corners.size();
            }
            mu = su;
            mv = sv;
            u = new float[corners.size()];
            v = new float[corners.size()];
            int far = 0;
            for (int i = 0; i < u.length; i++) {
                u[i] = corners.get(i)[0] - su;
                v[i] = corners.get(i)[1] - sv;
                far = splinter < 0 ? u[i] * u[i] + v[i] * v[i] > u[far] * u[far] + v[far] * v[far] ? i : far
                        : Math.hypot(corners.get(i)[0], corners.get(i)[1]) < Math.hypot(corners.get(far)[0], corners.get(far)[1]) ? i : far;
            }
            this.splinter = splinter;
            point = new Vector3f(u[far], v[far], 0.0f);
            late = 1.2f * (float) Math.hypot(su, sv) / 4.0f + 1.0f * random.nextFloat();
            hang = splinter < 0 ? 0.5f + 3.6f * random.nextFloat() : 1.7f + 1.5f * random.nextFloat();
            yaw = random.nextFloat() * Mth.TWO_PI;
            loose = new Quaternionf().rotationXYZ(1.5f * (random.nextFloat() - 0.5f), 2.0f * (random.nextFloat() - 0.5f), 1.5f * (random.nextFloat() - 0.5f));
        }
    }

    private final Vec3 at;
    private final float wide;
    /** Across it, up it, and out of it into the sky. */
    private final Vec3 right;
    private final Vec3 over;
    private final Vec3 out;
    /** Where the great wheel of stars is. */
    private final Vec3 wheel;
    private final List<Piece> pieces = new ArrayList<>();
    private final Piece[] splinters = new Piece[SPLINTERS];
    private final List<float[]> rim = new ArrayList<>();
    /** Each a line of points (across, up, how far along it goes when it gets there, 0 to 1). */
    private final List<List<float[]>> cracks = new ArrayList<>();

    /**
     * @param wide how far it is from the middle to the rim
     * @param seenFrom from where the great wheel of stars stands in the middle of the hole
     * @param lean how far its far edge hangs down towards whoever looks along {@code way}, in degrees: the sky is a dome, and flat it would be seen from its edge
     */
    BrokenSky(Vec3 at, float wide, Vec3 way, float lean, Vec3 seenFrom, RandomSource random) {
        this.at = at;
        this.wide = wide;
        double a = Math.toRadians(lean);
        right = new Vec3(-way.z, 0.0, way.x);
        over = way.scale(Math.cos(a)).add(0.0, -Math.sin(a), 0.0);
        out = way.scale(Math.sin(a)).add(0.0, Math.cos(a), 0.0);
        Vec3 look = at.subtract(seenFrom);
        wheel = at.add(look.scale(WHEEL / Math.max(2.0, look.dot(out))));
        shatter(random);
    }

    private void shatter(RandomSource random) {
        float[] turn = new float[SPOKES + 1];
        float[] inner = new float[SPOKES + 1];
        float[] outer = new float[SPOKES + 1];
        for (int i = 0; i < SPOKES; i++) {
            turn[i] = Mth.TWO_PI * (i + 0.62f * (random.nextFloat() - 0.5f)) / SPOKES;
            inner[i] = wide * (0.13f + 0.13f * random.nextFloat());
            outer[i] = wide * (0.84f + 0.32f * random.nextFloat());
        }
        turn[SPOKES] = turn[0] + Mth.TWO_PI;
        inner[SPOKES] = inner[0];
        outer[SPOKES] = outer[0];
        int made = 0;
        for (int i = 0; i < SPOKES; i++) {
            float[] a = polar(turn[i], inner[i]);
            float[] b = polar(turn[i + 1], inner[i + 1]);
            float[] c = polar(turn[i + 1], outer[i + 1]);
            float[] d = polar(turn[i], outer[i]);
            // The rim is not a circle: between two spokes it juts in or out.
            float mid = 0.35f + 0.3f * random.nextFloat();
            float[] e = polar(Mth.lerp(mid, turn[i], turn[i + 1]), Mth.lerp(mid, outer[i], outer[i + 1]) * (random.nextBoolean() ? 0.86f + 0.06f * random.nextFloat() : 1.03f + 0.08f * random.nextFloat()));
            rim.add(d);
            rim.add(e);
            boolean whole = i % 3 != 2; // eight of the twelve
            if (whole) {
                // Its point is at the middle, nearer one spoke than the other.
                float[] tip = polar(Mth.lerp(0.3f + 0.4f * random.nextFloat(), turn[i], turn[i + 1]), Math.min(inner[i], inner[i + 1]) * 0.75f);
                splinters[made] = new Piece(List.of(tip, polar(turn[i + 1], inner[i + 1] * 1.9f), c, e, d, polar(turn[i], inner[i] * 1.9f)), made, random);
                pieces.add(splinters[made++]);
                pieces.add(new Piece(List.of(new float[] {0.0f, 0.0f}, tip, polar(turn[i], inner[i] * 1.9f)), -1, random));
                pieces.add(new Piece(List.of(new float[] {0.0f, 0.0f}, polar(turn[i + 1], inner[i + 1] * 1.9f), tip), -1, random));
            } else {
                float[] f = polar(turn[i], outer[i] * (0.50f + 0.14f * random.nextFloat()));
                float[] g = polar(turn[i + 1], outer[i + 1] * (0.46f + 0.18f * random.nextFloat()));
                pieces.add(new Piece(List.of(new float[] {0.0f, 0.0f}, b, a), -1, random));
                pieces.add(new Piece(List.of(a, b, g, f), -1, random));
                pieces.add(new Piece(List.of(f, g, e), -1, random));
                pieces.add(new Piece(List.of(f, e, d), -1, random));
                pieces.add(new Piece(List.of(g, c, e), -1, random));
            }
            spoke(turn[i], outer[i], random);
        }
        // Between the spokes, inside and outside the rim.
        for (float far : new float[] {0.30f, 0.60f, 1.0f, 1.42f}) {
            for (int i = 0; i < SPOKES; i++) {
                if (far != 1.0f && random.nextFloat() < 0.60f) {
                    continue;
                }
                float from = far == 1.0f ? outer[i] : wide * far * (0.65f + 0.7f * random.nextFloat());
                float to = far == 1.0f ? outer[i + 1] : wide * far * (0.65f + 0.7f * random.nextFloat());
                float[] p = polar(turn[i], from);
                float[] q = far == 1.0f ? rim.get(2 * i + 1) : polar((turn[i] + turn[i + 1]) / 2.0f, (from + to) / 2.0f * (0.94f + 0.12f * random.nextFloat()));
                float[] r = polar(turn[i + 1], to);
                float when = Math.min(0.96f, 0.25f + 0.5f * far);
                cracks.add(List.of(new float[] {p[0], p[1], when}, new float[] {q[0], q[1], when + 0.02f}, new float[] {r[0], r[1], when + 0.04f}));
            }
        }
    }

    /** One long crack from the middle to well beyond the rim, a little crooked, with branches out there. */
    private void spoke(float turn, float rim, RandomSource random) {
        List<float[]> line = new ArrayList<>();
        float end = wide * (1.35f + 1.05f * random.nextFloat());
        line.add(new float[] {0.0f, 0.0f, 0.0f});
        // Never quite straight: glass gives a little here and a little there.
        for (float part = 0.12f + 0.12f * random.nextFloat(); part < 0.9f; part += 0.14f + 0.16f * random.nextFloat()) {
            float[] bend = polar(turn + 0.16f * (random.nextFloat() - 0.5f) * (1.1f - part), rim * part);
            line.add(new float[] {bend[0], bend[1], 0.62f * part});
        }
        float[] knee = polar(turn, rim);
        line.add(new float[] {knee[0], knee[1], 0.62f});
        float bent = turn;
        int bits = 4;
        for (int i = 1; i <= bits; i++) {
            float far = Mth.lerp((float) i / bits, rim, end);
            bent += 0.09f * (random.nextFloat() - 0.5f);
            float[] p = polar(bent, far);
            float when = 0.62f + 0.38f * i / bits;
            line.add(new float[] {p[0], p[1], when});
            if (i < bits && random.nextFloat() < 0.5f) {
                float[] q = polar(bent + (random.nextBoolean() ? 0.16f : -0.16f) * (0.7f + random.nextFloat()), far + wide * (0.16f + 0.25f * random.nextFloat()));
                cracks.add(List.of(new float[] {p[0], p[1], when}, new float[] {q[0], q[1], Math.min(1.0f, when + 0.12f)}));
            }
        }
        cracks.add(line);
    }

    private static float[] polar(float turn, float far) {
        return new float[] {Mth.cos(turn) * far, Mth.sin(turn) * far};
    }

    Vec3 middle() {
        return at;
    }

    private Vec3 place(float u, float v) {
        return at.add(right.scale(u)).add(over.scale(v));
    }

    // --- its pieces ---

    /** How long a splinter is from its middle to its point. */
    float pointOf(int splinter) {
        return splinters[splinter].point.length();
    }

    /** The middle of a splinter that hangs still. */
    Vec3 hanging(int splinter) {
        return hung(splinters[splinter], 1.0f, 1.0f).at;
    }

    /** With its point straight down but for a little, as it hangs. */
    Quaternionf down(int splinter, Vec3 to) {
        Piece piece = splinters[splinter];
        Vector3f own = right.toVector3f().mul(piece.point.x).add(over.toVector3f().mul(piece.point.y)).normalize();
        Vector3f down = to.toVector3f().normalize();
        return new Quaternionf().rotationAxis(piece.yaw, down).mul(new Quaternionf().rotationTo(own, down));
    }

    /** {@code t}: 0 in the pane, 1 as low as it hangs. */
    private Pose hung(Piece piece, float t, float size) {
        Vec3 from = place(piece.mu, piece.mv);
        float sunk = 1.0f - (1.0f - t) * (1.0f - t);
        Vec3 to = place(piece.mu * (piece.splinter < 0 ? 1.06f : 0.80f), piece.mv * (piece.splinter < 0 ? 1.06f : 0.80f)).add(0.0, -piece.hang * (wide / 4.6), 0.0);
        Quaternionf turned = new Quaternionf().slerp(piece.splinter < 0 ? piece.loose : down(piece.splinter, new Vec3(0.12 * Math.cos(piece.yaw), -1.0, 0.12 * Math.sin(piece.yaw))),
                Show.smooth(t));
        return new Pose(from.lerp(to, sunk), turned, size);
    }

    /** Where a piece of the pane is, given how it falls; null when it is not there any more. */
    interface Falling {
        Pose splinter(int which, Pose hung);
    }

    /**
     * @param sky  the colour the pieces keep: that of the sky they were broken out of
     * @param now  the age, for how far they have come loose
     * @param from when the first comes loose
     * @param till when they all hang still
     * @param let  ticks since they were let go: those that hit nobody simply fall
     */
    void pieces(Show.Frame f, int sky, float now, float from, float till, float let, Falling falling) {
        if (now < from) {
            return;
        }
        record Drawn(Piece piece, Pose pose, float solid, double far) {
        }
        List<Drawn> all = new ArrayList<>(pieces.size());
        for (Piece piece : pieces) {
            float t = Show.ramp(now, from + piece.late, till);
            Pose pose = hung(piece, t, 1.0f);
            float solid = 1.0f;
            if (piece.splinter >= 0) {
                pose = falling.splinter(piece.splinter, pose);
            } else if (let > 0.0f) {
                float after = Math.max(0.0f, let - 1.5f * piece.late);
                pose = new Pose(pose.at.add(0.0, -0.045 * after * after, 0.0), new Quaternionf().rotationAxis(0.10f * after, piece.loose.x, piece.loose.y, 0.6f).mul(pose.turned), 1.0f);
                solid = 1.0f - Show.ramp(after, 7.0f, 15.0f);
            }
            if (pose != null && solid > 0.02f) {
                all.add(new Drawn(piece, pose, solid, pose.at.distanceToSqr(f.eye())));
            }
        }
        all.sort(Comparator.comparingDouble((Drawn drawn) -> -drawn.far));
        VertexConsumer to = f.buffers().getBuffer(AddedLight.shade(Lights.WHITE));
        for (Drawn drawn : all) {
            piece(to, f, drawn.piece, drawn.pose, sky, drawn.solid);
        }
        flush(f);
    }

    private void piece(VertexConsumer to, Show.Frame f, Piece piece, Pose pose, int sky, float solid) {
        int n = piece.u.length;
        Vec3 middle = pose.at.subtract(f.eye());
        Vector3f normal = pose.turned.transform(out.toVector3f());
        boolean top = normal.x * middle.x + normal.y * middle.y + normal.z * middle.z < 0.0;
        Vec3[] near = new Vec3[n];
        Vec3[] back = new Vec3[n];
        for (int i = 0; i < n; i++) {
            Vector3f flat = right.toVector3f().mul(piece.u[i]).add(over.toVector3f().mul(piece.v[i]));
            Vector3f a = pose.turned.transform(flat).mul(pose.size);
            float half = 0.5f * THICK * pose.size * (top ? 1.0f : -1.0f);
            near[i] = middle.add(a.x + normal.x * half, a.y + normal.y * half, a.z + normal.z * half);
            back[i] = middle.add(a.x - normal.x * half, a.y - normal.y * half, a.z - normal.z * half);
        }
        int alpha = Math.round(255.0f * solid) << 24;
        // The broken edge first, then the face over it: what is hidden by its own face is behind it.
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            quad(to, f, near[i], near[j], back[j], back[i], alpha | 0xD9CCF6, alpha | 0xD9CCF6, alpha | 0x8E7AC8, alpha | 0x8E7AC8);
        }
        // A pane catches the light as it turns.
        float lit = 0.80f + 0.20f * Math.abs(normal.y) + 0.55f * (float) Math.pow(Math.abs(normal.x * 0.36f + normal.y * 0.48f + normal.z * 0.80f), 14.0);
        int[] colour = new int[n];
        for (int i = 0; i < n; i++) {
            colour[i] = alpha | bright(sky, lit * (0.93f + 0.16f * (float) i / n));
        }
        for (int i = 1; i + 1 < n; i += 2) {
            int last = Math.min(i + 2, n - 1);
            quad(to, f, near[0], near[i], near[i + 1], near[last], colour[0], colour[i], colour[i + 1], colour[last]);
        }
        double thin = 0.016 * pose.size * Mth.clamp(middle.length() / 9.0, 0.6, 2.2);
        for (int i = 0; i < n; i++) {
            line(to, f, near[i], near[(i + 1) % n], thin, alpha | LINE);
        }
    }

    // --- the hole ---

    /** The cracks, from the middle out: {@code reach} is how far they have got, 0 to 1. {@code pane}: what is left of the pane they run through, 0 once it is a hole. */
    void cracks(Show.Frame f, float reach, float solid, float pane) {
        if (reach <= 0.0f || solid <= 0.02f) {
            return;
        }
        VertexConsumer to = f.buffers().getBuffer(AddedLight.shade(Lights.WHITE));
        Vec3 up = out.scale(-0.03);
        for (int pass = 0; pass < 2; pass++) {
            for (List<float[]> crack : cracks) {
                for (int i = 0; i + 1 < crack.size(); i++) {
                    float[] a = crack.get(i);
                    float[] b = crack.get(i + 1);
                    if (a[2] >= reach) {
                        break;
                    }
                    float part = b[2] <= a[2] ? 1.0f : Math.min(1.0f, (reach - a[2]) / (b[2] - a[2]));
                    Vec3 p = place(a[0], a[1]).add(up).subtract(f.eye());
                    Vec3 q = place(Mth.lerp(part, a[0], b[0]), Mth.lerp(part, a[1], b[1])).add(up).subtract(f.eye());
                    // Finer and fainter the further out.
                    float out = (float) Math.hypot(a[0], a[1]) / wide;
                    float left = out < 0.93f ? solid * pane : solid;
                    if (left <= 0.02f) {
                        continue;
                    }
                    float far = Mth.clamp((out - 0.9f) / 1.3f, 0.0f, 1.0f);
                    double thick = (0.030 + 0.022 * Math.max(0.0f, 1.0f - 1.6f * out) - 0.016 * far) * Mth.clamp(p.length() / 12.0, 0.7, 2.2) * wide / 4.6;
                    int alpha = Math.round(255.0f * left * (1.0f - 0.55f * far));
                    if (pass == 0) {
                        line(to, f, p, q, thick * 2.4, Math.round(alpha * 0.75f) << 24 | 0x140C26);
                    } else {
                        line(to, f, p, q, thick, alpha << 24 | LINE);
                    }
                }
            }
        }
        flush(f);
    }

    /** What is behind the sky: it lies far beyond the hole, one layer behind another, and each moves by itself as one goes past. */
    void deep(Show.Frame f, float age, float open) {
        double high = at.subtract(f.eye()).dot(out);
        if (open <= 0.02f || high < 0.8) {
            return;
        }
        Vec3 middle = at.subtract(f.eye());
        VertexConsumer to = f.buffers().getBuffer(AddedLight.shade(Lights.WHITE));
        layer(to, f, high, 0.0, 1.0, 0.0f, 0.0f, Math.round(255.0f * open) << 24 | DEEP);
        flush(f);
        // A great wheel of stars, far off, turning too slowly to be seen turning.
        double size = 11.0 * wide;
        Vec3 there = wheel.subtract(f.eye());
        layer(f.buffers().getBuffer(AddedLight.of(Lights.GALAXY)), f, high, WHEEL, size, (float) (0.5 - there.dot(right) / size), (float) (0.5 - there.dot(over) / size),
                Lights.faint(0xD6C4FF, 0.95f * open));
        layer(f.buffers().getBuffer(AddedLight.of(Lights.STARS)), f, high, 60.0, 30.0, 0.13f, 0.57f, Lights.faint(0xCFC2FF, 0.75f * open));
        layer(f.buffers().getBuffer(AddedLight.of(Lights.STARS)), f, high, 22.0, 19.0, 0.31f + 0.0004f * age, 0.21f, Lights.faint(0xEDE4FF, 0.85f * open));
        layer(f.buffers().getBuffer(AddedLight.of(Lights.STARS)), f, high, 7.0, 11.0, 0.77f + 0.0009f * age, 0.44f, Lights.faint(0xFFFFFF, 0.90f * open));
        // The pane is as thick as a wall is: its broken side is seen beyond the hole.
        VertexConsumer side = f.buffers().getBuffer(AddedLight.shade(Lights.WHITE));
        int near = Math.round(255.0f * open) << 24;
        for (int i = 0; i < rim.size(); i++) {
            float[] a = rim.get(i);
            float[] b = rim.get((i + 1) % rim.size());
            Vec3 p = place(a[0], a[1]).subtract(f.eye());
            Vec3 q = place(b[0], b[1]).subtract(f.eye());
            Vec3 thick = out.scale(0.10 * wide);
            // Only the side that is turned to us; the other is behind the pane.
            Vec3 inward = over.scale(-(a[0] - b[0])).add(right.scale(a[1] - b[1])); // across the edge, in the pane
            inward = inward.dot(place(0.0f, 0.0f).subtract(place(a[0], a[1]))) < 0.0 ? inward.scale(-1.0) : inward;
            if (inward.dot(p) < 0.0) {
                quad(side, f, p, q, q.add(thick), p.add(thick), near | 0xE4D8FF, near | 0xE4D8FF, near | 0x4A3888, near | 0x4A3888);
            }
        }
        flush(f);
    }

    /** The hole filled with a picture that lies {@code deep} behind it. How far to go on a flat thing beyond a flat hole is in proportion: so its corners are enough. */
    private void layer(VertexConsumer to, Show.Frame f, double high, double deep, double size, float du, float dv, int colour) {
        double further = (high + deep) / high;
        Vec3 middle = at.subtract(f.eye());
        // Where the eye is counts too, or the stars would go along with whoever looks; the wheel's own place has it in it already.
        double eyeU = deep == WHEEL ? 0.0 : Mth.positiveModulo(f.eye().dot(right), size) / size;
        double eyeV = deep == WHEEL ? 0.0 : Mth.positiveModulo(f.eye().dot(over), size) / size;
        int n = rim.size();
        for (int i = 0; i < n; i++) {
            Vec3 p = place(rim.get(i)[0], rim.get(i)[1]).subtract(f.eye());
            Vec3 q = place(rim.get((i + 1) % n)[0], rim.get((i + 1) % n)[1]).subtract(f.eye());
            for (int face = 0; face < 2; face++) {
                Vec3 a = face == 0 ? p : q;
                Vec3 b = face == 0 ? q : p;
                deepCorner(to, f, middle, further, size, du + eyeU, dv + eyeV, colour);
                deepCorner(to, f, a, further, size, du + eyeU, dv + eyeV, colour);
                deepCorner(to, f, b, further, size, du + eyeU, dv + eyeV, colour);
                deepCorner(to, f, b, further, size, du + eyeU, dv + eyeV, colour);
            }
        }
    }

    private void deepCorner(VertexConsumer to, Show.Frame f, Vec3 p, double further, double size, double du, double dv, int colour) {
        Radiance.vertex(to, f.pose(), (float) p.x, (float) p.y, (float) p.z, (float) (p.dot(right) * further / size + du), (float) (p.dot(over) * further / size + dv), colour);
    }

    // --- drawing ---

    private static int bright(int colour, float lit) {
        return Math.min(255, Math.round((colour >> 16 & 255) * lit)) << 16 | Math.min(255, Math.round((colour >> 8 & 255) * lit)) << 8 | Math.min(255, Math.round((colour & 255) * lit));
    }

    /** Turned to the viewer, as thick as {@code half} on each side. */
    private static void line(VertexConsumer to, Show.Frame f, Vec3 a, Vec3 b, double half, int colour) {
        Vec3 across = b.subtract(a).cross(a);
        if (across.lengthSqr() > 1.0e-9) {
            Vec3 aside = across.normalize().scale(half);
            quad(to, f, a.subtract(aside), b.subtract(aside), b.add(aside), a.add(aside), colour, colour, colour, colour);
        }
    }

    private static void quad(VertexConsumer to, Show.Frame f, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int ca, int cb, int cc, int cd) {
        for (int face = 0; face < 2; face++) {
            corner(to, f, face == 0 ? a : d, face == 0 ? ca : cd);
            corner(to, f, face == 0 ? b : c, face == 0 ? cb : cc);
            corner(to, f, face == 0 ? c : b, face == 0 ? cc : cb);
            corner(to, f, face == 0 ? d : a, face == 0 ? cd : ca);
        }
    }

    private static void corner(VertexConsumer to, Show.Frame f, Vec3 at, int colour) {
        Radiance.vertex(to, f.pose(), (float) at.x, (float) at.y, (float) at.z, 0.5f, 0.5f, colour);
    }

    /** At once, as {@link Lights#shade} does and for the same reason. */
    private static void flush(Show.Frame f) {
        if (f.buffers() instanceof MultiBufferSource.BufferSource kept) {
            kept.endBatch();
        }
    }
}
