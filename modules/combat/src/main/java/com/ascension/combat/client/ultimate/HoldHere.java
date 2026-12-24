package com.ascension.combat.client.ultimate;

import com.ascension.combat.client.spectacle.SpectacleClient;
import com.ascension.combat.client.weapon.WeaponShape;
import com.ascension.combat.internal.spectacle.SpectacleContent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Bulwark: copies of the weapon plant themselves in a ring, one after another, and a low wall of light joins them. After five seconds the ring closes on what is inside. */
final class HoldHere extends Show {

    private static final int COPIES = 8;
    /** The ring closes in this tick, and the server's blow falls. */
    private static final int CLOSE = 100;
    private static final int GATHER = 88;
    private static final int LENGTH = 120;
    private static final float RING = 5.0f;
    private static final float LONG = 3.2f;
    private static final int STEEL = 0x4C86D6;
    private static final int PALE = 0xD4E8FF;

    private Ground ground;
    private Slabs slabs;

    HoldHere(int caster, int target, boolean mine, float amount, WeaponShape shape, Vec3 from, Vec3 centre, Vec3 look) {
        super(caster, target, mine, amount, shape, from, centre, look);
    }

    @Override
    int length() {
        return LENGTH;
    }

    private static float planted(int copy) {
        return 4.0f + copy * 1.5f;
    }

    private Vec3 foot(int copy, float radius) {
        double turn = 2.0 * Math.PI * (copy + 0.5) / COPIES + Math.atan2(way.z, way.x);
        double x = centre.x + Math.cos(turn) * radius;
        double z = centre.z + Math.sin(turn) * radius;
        return new Vec3(x, ground.at(x, z), z);
    }

    @Override
    void tick(ClientLevel level) {
        if (ground == null) {
            ground = new Ground(level, centre, RING + 2.5);
        }
        if (age == 1) {
            SpectacleClient.play(level, centre, SpectacleContent.HOLD_HERE_RISE.get(), 1.4f, 1.0f);
        }
        for (int copy = 0; copy < COPIES; copy++) {
            if (age == Mth.ceil(planted(copy))) {
                Vec3 foot = foot(copy, RING);
                Slabs.crumbs(level, new Ground(level, foot, 1.0), 0.1f, 0.6f, count(7), 0.14, random);
                for (int i = 0; i < count(5); i++) {
                    sparks.add(foot.add(0.0, 0.1, 0.0), new Vec3(random.nextGaussian() * 0.1, 0.12 + 0.12 * random.nextDouble(), random.nextGaussian() * 0.1), 7 + random.nextInt(6), 0.03f,
                            STEEL, 0.03f);
                }
            }
        }
        if (age == GATHER) {
            SpectacleClient.play(level, centre, SpectacleContent.HOLD_HERE_CLOSE.get(), 1.6f, 1.0f);
        }
        if (age == CLOSE) {
            slabs = new Slabs(level, ground, 16, 1.4f, RING + 0.6f, 1.0f, random);
            Slabs.crumbs(level, ground, 0.5f, RING + 1.0f, count(60), 0.22, random);
            for (int i = 0; i < count(50); i++) {
                double turn = random.nextDouble() * 2.0 * Math.PI;
                double out = 0.2 + 0.35 * random.nextDouble();
                sparks.add(centre.add(Math.cos(turn), 0.25, Math.sin(turn)), new Vec3(Math.cos(turn) * out, 0.08 + 0.2 * random.nextDouble(), Math.sin(turn) * out),
                        10 + random.nextInt(8), 0.045f, STEEL, 0.02f);
            }
        }
    }

    @Override
    void draw(Frame f) {
        if (ground == null) {
            return;
        }
        float age = f.age();
        Vec3 eye = f.eye();
        float shut = ramp(age, GATHER, CLOSE);
        float radius = Mth.lerp(shut * shut * shut, RING, 0.9f);
        float after = age - CLOSE;
        if (after < 0.0f) {
            float seen = smooth(ramp(age, 2, 16));
            // Once a second the ring breathes, so that whoever is inside sees that it still holds.
            float breath = Mth.clamp(1.0f - (age % 20.0f) / 14.0f, 0.0f, 1.0f);
            ground.lay(f.buffers(), f.pose(), eye, Lights.PLATE_MARK, radius * 1.04f, age * 0.006f, Lights.faint(STEEL, seen * (0.65f + 0.35f * breath + 0.4f * shut)));
            Lights.curtain(f.buffers(), f.pose(), new Vec3(centre.x, ground.middle.y, centre.z).subtract(eye), radius, 0.9f + 0.5f * breath, age * 0.004f,
                    Lights.faint(STEEL, seen * (0.26f + 0.16f * breath + 0.3f * shut)));
        } else {
            float fade = 1.0f - ramp(after, 1, 10);
            ground.lay(f.buffers(), f.pose(), eye, Lights.SHOCK, 1.0f + 6.4f * smooth(ramp(after, 0, 9)), 0.0f, Lights.faint(PALE, fade));
            Lights.curtain(f.buffers(), f.pose(), new Vec3(centre.x, ground.middle.y, centre.z).subtract(eye), 1.0f + 5.6f * smooth(ramp(after, 0, 9)), 1.7f * fade, 0.0f,
                    Lights.faint(STEEL, fade));
            if (slabs != null) {
                slabs.draw(f.buffers(), f.pose(), eye, after, ramp(after, 10, 18));
            }
        }
        float gone = smooth(ramp(after, 1, 12));
        for (int copy = 0; copy < COPIES && gone < 0.99f; copy++) {
            float down = ramp(age, planted(copy) - 4.0f, planted(copy));
            if (down <= 0.0f) {
                continue;
            }
            Vec3 foot = foot(copy, radius);
            Vec3 inward = new Vec3(centre.x - foot.x, 0.0, centre.z - foot.z).normalize();
            double lean = 0.10 + 0.55 * shut * shut;
            // Its butt leans outwards as it is dragged in, tip first.
            Vec3 along = inward.scale(Math.sin(lean)).add(0.0, -Math.cos(lean), 0.0);
            Vec3 tip = foot.add(0.0, 3.4 * (1.0 - down * down) - 0.55, 0.0);
            float hot = age < planted(copy) + 10.0f ? 0.8f * (1.0f - ramp(age, planted(copy), planted(copy) + 10.0f)) : 0.0f;
            hot = Math.max(hot, 0.7f * shut);
            Vec3 side = new Vec3(-inward.z, 0.0, inward.x);
            shape.draw(f.buffers(), f.pose(), tip.subtract(eye), along, side, LONG,
                    new WeaponShape.Look(light(f.level(), foot.add(0.0, 1.0, 0.0), 0.35f), gone, 0xFFC4D4E8, STEEL, 0.03f + hot * 0.3f, 0.14f + 0.55f * hot, gone > 0.0f ? 0.9f : 0.0f));
        }
        sparks.draw(f.buffers(), f.pose(), eye, f.partial());
    }

    @Override
    float kick(float now) {
        float after = now - CLOSE;
        if (after < 0.0f || after > 9.0f) {
            return 0.0f;
        }
        float left = 1.0f - after / 9.0f;
        return 1.3f * left * left * Mth.cos(after * 1.8f);
    }
}
