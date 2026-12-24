package com.ascension.combat.client.ultimate;

import com.ascension.combat.client.spectacle.SpectacleClient;
import com.ascension.combat.client.weapon.WeaponShape;
import com.ascension.combat.internal.spectacle.SpectacleContent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Aetherwright: points of light come out overhead and join into the shape of the weapon, like the figures on the rune screen. Then it comes down, a star at a time. */
final class FallingSky extends Show {

    /** The server's blows: the first in this tick, then one every four, eight in all. */
    private static final int FIRST = 18;
    private static final int EVERY = 4;
    private static final int STARS = 8;
    private static final float DROP = 7.0f;
    private static final int LENGTH = 74;
    private static final float REACH = 4.0f;
    private static final float LONG = 9.0f;
    private static final int POINTS = 24;
    private static final int VIOLET = 0xA87CF0;
    private static final int PALE = 0xEAD8FF;

    private final float[][] points;
    /** Where each star comes down, from the centre, and how it lies in the air. */
    private final double[][] landing = new double[STARS][];
    private final Vec3[] landed = new Vec3[STARS];
    private Ground ground;

    FallingSky(int caster, int target, boolean mine, float amount, WeaponShape shape, Vec3 from, Vec3 centre, Vec3 look) {
        super(caster, target, mine, amount, shape, from, centre, look);
        points = shape.points(POINTS, random);
        for (int i = 0; i < STARS; i++) {
            double turn = 2.4 * i + random.nextDouble() * 0.6;
            double out = i == 0 ? 0.0 : 0.5 + 2.4 * random.nextDouble();
            landing[i] = new double[] {Math.cos(turn) * out, Math.sin(turn) * out, random.nextDouble() * 3.0};
        }
    }

    @Override
    int length() {
        return LENGTH;
    }

    private static int lands(int star) {
        return FIRST + EVERY * star;
    }

    @Override
    void tick(ClientLevel level) {
        if (age <= lands(STARS - 1)) {
            follow(level);
        } else {
            before = centre;
        }
        if (ground == null || age < lands(STARS - 1) && age % 3 == 0 && ground.middle.distanceToSqr(centre) > 0.05) {
            ground = new Ground(level, centre, REACH + 1.0);
        }
        if (age == 1) {
            SpectacleClient.play(level, centre.add(0.0, 5.0, 0.0), SpectacleContent.FALLING_SKY_JOIN.get(), 1.4f, 1.0f);
        }
        for (int i = 0; i < STARS; i++) {
            if (age != lands(i)) {
                continue;
            }
            Vec3 at = new Vec3(centre.x + landing[i][0], ground.at(centre.x + landing[i][0], centre.z + landing[i][1]), centre.z + landing[i][1]);
            landed[i] = at;
            // Struck glass, each a step lower, the last one lowest.
            SpectacleClient.play(level, at, SpectacleContent.FALLING_SKY_STAR.get(), i == STARS - 1 ? 1.5f : 1.1f, i == STARS - 1 ? 0.70f : 1.16f - 0.05f * i);
            Slabs.crumbs(level, new Ground(level, at, 1.0), 0.1f, 0.8f, count(8), 0.18, random);
            for (int s = 0; s < count(12); s++) {
                double way = random.nextDouble() * 2.0 * Math.PI;
                sparks.add(at.add(0.0, 0.2, 0.0), new Vec3(Math.cos(way) * (0.08 + 0.2 * random.nextDouble()), 0.12 + 0.3 * random.nextDouble(), Math.sin(way) * (0.08 + 0.2 * random.nextDouble())),
                        9 + random.nextInt(8), 0.04f, VIOLET, 0.03f);
            }
        }
    }

    // --- the figure ---

    private Vec3 along() {
        return across.scale(0.94).add(0.0, -0.30, 0.0).normalize();
    }

    /** The figure's tip: it hangs behind the target, across the caster's view. */
    private Vec3 tip(Vec3 middle, float age) {
        double high = (ground == null ? middle.y : ground.at(middle.x, middle.z)) + 6.6 + 0.25 * Mth.sin(age * 0.09f);
        return new Vec3(middle.x, high, middle.z).add(way.scale(1.8)).add(along().scale(LONG * 0.5));
    }

    @Override
    void draw(Frame f) {
        if (ground == null) {
            return;
        }
        float age = f.age();
        Vec3 eye = f.eye();
        Vec3 middle = centre(f.partial());
        Vec3 along = along();
        Vec3 flat = way.scale(0.35).add(0.0, 0.94, 0.0).normalize();
        Vec3 tip = tip(middle, age);

        float seen = ramp(age, 0, 6) * (1.0f - ramp(age, lands(STARS - 1), LENGTH - 6));
        ground.lay(f.buffers(), f.pose(), eye, Lights.CHART_MARK, REACH, 0.0f, Lights.faint(VIOLET, 0.75f * seen));
        // A piece of night to draw it on, or a bright sky would swallow the violet.
        float night = smooth(ramp(age, 0, 8)) * (1.0f - ramp(age, lands(STARS - 1) - 6, lands(STARS - 1) + 6));
        Vec3 heart = tip.subtract(along.scale(LONG * 0.5)).add(way.scale(0.5)).subtract(eye);
        Lights.shade(f.buffers(), f.pose(), Lights.NIGHT, heart, along.scale(LONG * 0.72), flat.scale(LONG * 0.40), 0xFFFFFF, 0.93f * night);
        // The share of the figure that has already come down, from its tip.
        float down = ramp(age, FIRST - DROP, lands(STARS - 1) - DROP);
        float left = 1.0f - down;
        if (left > 0.0f) {
            Vec3 last = null;
            for (int i = 0; i < points.length; i++) {
                float out = smooth(ramp(age, i * 0.35f, i * 0.35f + 4.0f));
                if (points[i][1] > left || out <= 0.0f) {
                    last = null;
                    continue;
                }
                Vec3 at = WeaponShape.place(points[i], tip, along, flat, LONG).subtract(eye);
                Lights.facing(f.buffers(), f.pose(), f.camera(), Lights.STAR, at, 0.26f + 0.16f * out + 0.05f * Mth.sin(age * 0.5f + i), 0.0f, Lights.faint(PALE, out));
                if (last != null) {
                    Lights.line(f.buffers(), f.pose(), Lights.STREAK, last, last.lerp(at, out), 0.035, Lights.faint(VIOLET, 0.8f * out));
                }
                last = at;
            }
            float body = 0.38f * smooth(ramp(age, 7, 15));
            if (body > 0.01f) {
                // Its tip has gone first, so it is drawn the other way round: what lies nearer the tip than this is not there.
                shape.draw(f.buffers(), f.pose(), tip.subtract(eye), along, flat, LONG, new WeaponShape.Look(0, 0.0f, 0, VIOLET, body, body * left * left, 0.0f));
            }
        }
        for (int i = 0; i < STARS; i++) {
            star(f, i, age - lands(i), middle, tip, along);
        }
        sparks.draw(f.buffers(), f.pose(), eye, f.partial());
    }

    private void star(Frame f, int i, float at, Vec3 middle, Vec3 tip, Vec3 along) {
        Vec3 eye = f.eye();
        if (at >= -DROP && at < 0.0f) {
            Vec3 foot = new Vec3(middle.x + landing[i][0], ground.at(middle.x + landing[i][0], middle.z + landing[i][1]), middle.z + landing[i][1]);
            Vec3 high = tip.subtract(along.scale(LONG * i / (STARS - 1.0f)));
            float t = 1.0f + at / DROP;
            Vec3 here = high.lerp(foot, t * t);
            Vec3 going = foot.subtract(high).normalize();
            Vec3 seen = here.subtract(eye);
            Lights.shadeLine(f.buffers(), f.pose(), seen.subtract(going.scale(0.4 + 5.0 * t)), seen.add(going.scale(0.5)), 0.55, 0x160A2C, 0.9f);
            Lights.line(f.buffers(), f.pose(), Lights.STREAK, seen.subtract(going.scale(0.4 + 4.6 * t)), seen.add(going.scale(0.4)), 0.34, Lights.faint(VIOLET, 0.6f + 0.3f * t));
            Lights.line(f.buffers(), f.pose(), Lights.STREAK, seen.subtract(going.scale(0.3 + 2.6 * t)), seen.add(going.scale(0.4)), 0.10, Lights.faint(PALE, 0.9f));
            Stones.draw(f, here, 0.52f, (float) landing[i][2] + at * 0.35f, VIOLET, 1.0f);
        } else if (at >= 0.0f && landed[i] != null) {
            Vec3 seen = landed[i].subtract(eye);
            float fade = 1.0f - ramp(at, 1.0f, 9.0f);
            Vec3 lift = seen.add(0.0, 0.06, 0.0);
            float wide = 0.4f + 1.5f * smooth(ramp(at, 0.0f, 7.0f));
            Lights.sheet(f.buffers(), f.pose(), Lights.SHOCK, lift, new Vec3(wide, 0.0, 0.0), new Vec3(0.0, 0.0, wide), Lights.faint(VIOLET, fade));
            // It stays stuck in the ground, dark, its cracks going out.
            float sink = ramp(at, 22.0f, 32.0f);
            if (sink < 1.0f) {
                Stones.draw(f, landed[i].add(0.0, 0.26 - 1.0 * sink, 0.0), 0.60f, (float) landing[i][2], VIOLET, 1.0f - 0.75f * ramp(at, 0.0f, 14.0f));
            }
        }
    }
}
