package com.ascension.combat.client.ultimate;

import com.ascension.combat.client.body.Bodies;
import com.ascension.combat.client.spectacle.SpectacleClient;
import com.ascension.combat.client.weapon.WeaponShape;
import com.ascension.combat.internal.rune.RuneTargets;
import com.ascension.combat.internal.spectacle.SpectacleContent;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Bulwark. They set their weapon into the ground, and a wall of steel shields stands up round them and whoever is with them. Nobody gets in. What strikes it
 * breaks on it. Then they lift the weapon, everything is still for a breath, and as it comes down the whole wall falls outward, upon all who stood before it.
 */
final class HoldHere extends Show {

    private static final ResourceLocation MOTION = Bodies.Act.named("hold_here");
    private static final int PLANT = 12;
    private static final int STANDS = 20;
    /** The second stroke, and when the shields meet the ground. The server's blow is a tick later ({@code Ultimates.WALL_FALLS}). */
    private static final int AGAIN = 67;
    private static final int SLAM = 71;
    /** For so long nothing moves. */
    private static final int LOOSE = 73;
    /** Free again. */
    private static final int DONE = 82;
    private static final int LENGTH = 108;
    private static final float RING = 5.0f;
    /** Where the shields stand. */
    private static final float WALL = 4.5f;
    private static final int STEEL = 0x4C86D6;
    private static final int PALE = 0xD4E8FF;
    private static final int NIGHT = 0x05080E;

    private final Dust dust = new Dust();
    /** When something last struck each of them. */
    private final float[] struck = new float[ShieldWall.SHIELDS];
    private Ground ground;
    private Slabs risen;
    private Slabs broken;
    private Vec3 aboard;
    private Vec3 carried = Vec3.ZERO;
    private Vec3 carriedBefore = Vec3.ZERO;

    HoldHere(int caster, int target, boolean mine, float amount, WeaponShape shape, Vec3 from, Vec3 centre, Vec3 look) {
        super(caster, target, mine, amount, shape, from, centre, look);
        Arrays.fill(struck, -100.0f);
    }

    @Override
    int length() {
        return LENGTH;
    }

    @Override
    ResourceLocation motion() {
        return MOTION;
    }

    @Override
    boolean holds() {
        return age < DONE;
    }

    @Override
    boolean hasShot() {
        return age < DONE - 5;
    }

    // --- the wall ---

    /** Level, from the middle to this shield; the first two stand before the caster, one on each side. */
    private Vec3 out(int shield) {
        double turn = 2.0 * Math.PI * (shield + 0.5) / ShieldWall.SHIELDS;
        return way.scale(Math.cos(turn)).add(across.scale(Math.sin(turn)));
    }

    private Vec3 foot(int shield) {
        Vec3 at = centre.add(out(shield).scale(WALL));
        return new Vec3(at.x, ground.at(at.x, at.z), at.z);
    }

    /** They stand up from the front round to the back, both ways at once. */
    private static float rises(int shield) {
        return PLANT + 0.6f + 0.95f * Math.min(shield, ShieldWall.SHIELDS - 1 - shield);
    }

    private ShieldWall.Stand[] shields(float age) {
        ShieldWall.Stand[] all = new ShieldWall.Stand[ShieldWall.SHIELDS];
        for (int i = 0; i < all.length; i++) {
            float t = ramp(age, rises(i), rises(i) + 2.6f);
            float up = 1.0f - (1.0f - t) * (1.0f - t) * (1.0f - t);
            float hit = age - struck[i];
            float shaken = hit < 0.0f || hit > 7.0f ? 0.0f : -0.075f * (1.0f - hit / 7.0f) * Mth.cos(hit * 1.7f);
            // Drawn in a hand's breadth as the weapon is lifted, and then over.
            float drawn = -0.09f * smooth(ramp(age, 58, 63));
            float over = (float) Math.pow(ramp(age, AGAIN, SLAM), 2.3) * (Mth.HALF_PI + 0.03f - drawn);
            float bounce = age < LOOSE ? 0.0f : 0.06f * (1.0f - ramp(age, LOOSE, LOOSE + 5)) * Math.abs(Mth.sin((age - LOOSE) * 1.3f));
            float hot = 0.95f * (1.0f - ramp(age, rises(i) + 2, rises(i) + 14)) * t + 0.34f * t + 0.8f * (hit < 0.0f ? 0.0f : 1.0f - ramp(hit, 0, 6)) + 0.85f * smooth(ramp(age, 57, 66));
            all[i] = new ShieldWall.Stand(foot(i), out(i), up, 0.06f + shaken + drawn + over - bounce, 0.5f * smooth(ramp(age, LENGTH - 18, LENGTH - 2)),
                    Math.min(1.0f, hot) * (1.0f - ramp(age, SLAM + 4, SLAM + 20)));
        }
        return all;
    }

    // --- what happens ---

    @Override
    void tick(ClientLevel level) {
        before = centre;
        Entity by = level.getEntity(caster);
        if (ground == null) {
            ground = new Ground(level, centre, RING + 4.5);
            aboard = by == null ? centre : by.position();
        }
        carriedBefore = carried;
        if (by != null && ground.isDeck() && age <= DONE) {
            carried = by.position().subtract(aboard);
        }
        if (mine) {
            face(level);
        }
        Vec3 here = centre.add(carried);
        if (age == PLANT) {
            plant(level, here);
        }
        for (int i = 0; i < ShieldWall.SHIELDS; i++) {
            if (age == Mth.ceil(rises(i))) {
                Vec3 foot = foot(i).add(carried);
                Slabs.crumbs(level, new Ground(level, foot, 1.5), 0.1f, 1.0f, count(8), 0.17, random);
                int earth = Dust.of(level, foot, ground);
                for (int s = 0; s < count(2); s++) {
                    dust.add(level, foot.add(random.nextGaussian() * 0.4, 0.2, random.nextGaussian() * 0.4), out(i).scale(0.05).add(0.0, 0.03, 0.0), 0.3f, 1.0f, 20 + random.nextInt(10), earth, random);
                }
            }
        }
        if (age > STANDS && age < 60 && age % 3 == 0 && by instanceof LivingEntity self) {
            knock(level, self, here);
        }
        if (age == AGAIN) {
            SpectacleClient.play(level, here, SpectacleContent.HOLD_HERE_FALL.get(), 1.7f, 1.0f); // they meet the ground at its peak
        } else if (age == LOOSE) {
            slam(level, here);
        }
        if (age < SLAM || age >= LOOSE) {
            dust.tick(level);
        }
    }

    private void plant(ClientLevel level, Vec3 here) {
        SpectacleClient.play(level, here, SpectacleContent.HOLD_HERE_STAND.get(), 1.5f, 1.0f);
        Vec3 foot = here.add(way.scale(0.7));
        Ground near = new Ground(level, foot, 1.8);
        risen = new Slabs(level, near, 6, 0.25f, 0.7f, 0.38f, random);
        Slabs.crumbs(level, near, 0.1f, 0.6f, count(16), 0.15, random);
        steel(foot.add(0.0, 0.1, 0.0), count(12), 0.14);
    }

    /** Whoever comes up to it, strikes it; and it does not mind. */
    private void knock(ClientLevel level, LivingEntity by, Vec3 here) {
        List<LivingEntity> near = level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(here, 2 * RING + 5, 6.0, 2 * RING + 5), foe -> RuneTargets.isFoe(by, foe));
        if (near.isEmpty()) {
            return;
        }
        LivingEntity foe = near.get(random.nextInt(near.size()));
        Vec3 off = foe.position().subtract(here).multiply(1.0, 0.0, 1.0);
        if (off.length() > WALL + 2.4 + 0.5 * foe.getBbWidth() || off.length() < 0.5 || random.nextFloat() < 0.3f) {
            return;
        }
        double turn = Math.atan2(off.dot(across), off.dot(way)) / (2.0 * Math.PI);
        int shield = Math.floorMod((int) Math.floor(turn * ShieldWall.SHIELDS), ShieldWall.SHIELDS);
        if (age - struck[shield] < 6.0f) {
            return;
        }
        struck[shield] = age;
        // At its upper edge, where those behind it see the sparks as well.
        Vec3 at = foot(shield).add(carried).add(out(shield).scale(0.35)).add(random.nextGaussian() * 0.3, ShieldWall.TALL - 0.35 * random.nextDouble(), random.nextGaussian() * 0.3);
        SpectacleClient.play(level, at, SpectacleContent.HOLD_HERE_KNOCK.get(), 0.9f, 0.92f + 0.16f * random.nextFloat());
        for (int i = 0; i < count(18); i++) {
            sparks.add(at, out(shield).scale(0.12 - 0.24 * random.nextDouble()).add(random.nextGaussian() * 0.09, 0.05 + random.nextGaussian() * 0.09, random.nextGaussian() * 0.09),
                    6 + random.nextInt(8), 0.028f, i % 3 == 0 ? PALE : 0xFFC070, 0.04f);
        }
    }

    private void slam(ClientLevel level, Vec3 here) {
        Ground now = new Ground(level, here, RING + 4.5);
        int earth = Dust.of(level, here, now);
        broken = new Slabs(level, now, 22, 6.9f, 8.7f, 0.95f, random);
        Slabs.crumbs(level, now, WALL, 8.4f, count(90), 0.24, random);
        for (int i = 0; i < ShieldWall.SHIELDS; i++) {
            Vec3 out = out(i);
            Vec3 end = foot(i).add(carried).add(out.scale(ShieldWall.TALL));
            steel(end.add(0.0, 0.15, 0.0), count(5), 0.2);
            for (int s = 0; s < count(4); s++) {
                Vec3 at = end.add(random.nextGaussian() * 0.6, 0.3, random.nextGaussian() * 0.6);
                dust.add(level, at, out.scale(0.20 + 0.22 * random.nextDouble()).add(0.0, 0.03 + 0.03 * random.nextDouble(), 0.0), 0.6f, 2.0f, 30 + random.nextInt(16), earth, random);
            }
        }
        if (level.getEntity(caster) instanceof LivingEntity by) {
            for (LivingEntity foe : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(here, 17.0, 6.0, 17.0), foe -> RuneTargets.isFoe(by, foe) && Blood.has(foe))) {
                Vec3 out = foe.position().subtract(here).multiply(1.0, 0.0, 1.0);
                if (out.length() < 8.4) {
                    Blood.spill(foe.position().add(0.0, foe.getBbHeight() * 0.4, 0.0), out.normalize().scale(0.18), 0.07, count(7));
                }
            }
        }
    }

    private void steel(Vec3 at, int many, double speed) {
        for (int i = 0; i < many; i++) {
            double turn = random.nextDouble() * 2.0 * Math.PI;
            double out = speed * (0.4 + 0.9 * random.nextDouble());
            sparks.add(at, new Vec3(Math.cos(turn) * out, speed * (0.5 + 1.3 * random.nextDouble()), Math.sin(turn) * out), 7 + random.nextInt(8), 0.03f, i % 2 == 0 ? STEEL : PALE, 0.035f);
        }
    }

    // --- drawn ---

    @Override
    void draw(Frame f) {
        if (ground == null) {
            return;
        }
        Frame since = f.carriedBy(carriedBefore.lerp(carried, f.partial()));
        float age = f.age();
        float after = age - LOOSE;
        float close = 1.0f - ramp((float) Math.sqrt(centre.distanceToSqr(f.eye())), 26.0f, 44.0f);
        float dark = 0.16f * smooth(ramp(age, PLANT, STANDS)) + 0.20f * smooth(ramp(age, 57, 66)) + 0.16f * ramp(age, SLAM, SLAM + 0.6f);
        darken(f, NIGHT, close * dark * (1.0f - smooth(ramp(age, LOOSE, LOOSE + 12))));

        float stands = ramp(age, PLANT, STANDS);
        float left = 1.0f - ramp(age, SLAM, SLAM + 6);
        ground.shade(f.buffers(), f.pose(), since.eye(), Lights.MARK_SHADE, RING, 0.45f * stands * left);
        ground.lay(f.buffers(), f.pose(), since.eye(), Lights.PLATE_MARK, 3.5f, 0.0f, Lights.faint(STEEL, stands * left * (0.45f + 0.5f * smooth(ramp(age, 57, 66)))));
        pulse(since, age - PLANT);
        pulse(since, age - AGAIN);
        ShieldWall.draw(since, shields(age), STEEL);
        if (risen != null) {
            risen.draw(f.buffers(), f.pose(), since.eye(), age - PLANT, ramp(age, DONE, DONE + 10));
        }
        if (age >= SLAM) {
            float white = 1.0f - ramp(age, SLAM + 0.4f, LOOSE + 3);
            ground.lay(f.buffers(), f.pose(), since.eye(), Lights.HALO, 9.4f, 0.0f, Lights.faint(PALE, 0.42f * white));
            float cools = 1.0f - ramp(after, 8, 26);
            ground.shade(f.buffers(), f.pose(), since.eye(), Lights.CRACKS, 9.1f, 0.85f * cools);
            ground.lay(f.buffers(), f.pose(), since.eye(), Lights.CRACKS, 9.0f, 0.0f, Lights.faint(WeaponShape.hot(STEEL, 0.95f - 0.25f * ramp(after, -2, 3)), 0.70f * cools));
            if (after > 0.0f) {
                float wide = 4.5f + 7.0f * smooth(ramp(after, -1, 10));
                Vec3 lift = centre.add(0.0, 0.12, 0.0).subtract(since.eye());
                Lights.sheet(f.buffers(), f.pose(), Lights.SHOCK, lift, new Vec3(wide, 0.0, 0.0), new Vec3(0.0, 0.0, wide), Lights.faint(PALE, 1.0f - ramp(after, 2, 10)));
                if (broken != null) {
                    broken.draw(f.buffers(), f.pose(), since.eye(), after, ramp(age, LENGTH - 18, LENGTH - 2));
                }
            }
        }
        if (age > 9.4f && age < PLANT + 3.0f) {
            sweep(f, 9.4f, Math.min(age, PLANT), STEEL, 0.8f * (1.0f - ramp(age, PLANT, PLANT + 3)), 0.0f);
        } else if (age > AGAIN - 1.6f && age < AGAIN + 3.0f) {
            sweep(f, AGAIN - 1.6f, Math.min(age, AGAIN), STEEL, 1.1f * (1.0f - ramp(age, AGAIN, AGAIN + 3)), 0.0f);
        }
        sparks.draw(f.buffers(), f.pose(), f.eye(), age >= SLAM && age < LOOSE ? 0.0f : f.partial());
        dust.draw(f);
    }

    /** What runs through the ground from the weapon out to the wall. */
    private void pulse(Frame f, float after) {
        if (after >= 0.0f && after < 7.0f) {
            ground.lay(f.buffers(), f.pose(), f.eye(), Lights.SHOCK, 0.4f + (WALL + 0.6f) * smooth(ramp(after, -1, 4.5f)), 0.3f, Lights.faint(PALE, 1.0f - ramp(after, 2, 7)));
        }
    }

    // --- the view ---

    @Override
    void fells(ClientLevel level) {
        if (age >= SLAM - 1 && age < SLAM + 7) {
            QuietEnd.within(level, centre, 10.0);
        }
    }

    @Override
    float kick(float now) {
        for (int stroke : new int[] {PLANT, AGAIN}) {
            float since = now - stroke;
            if (since >= 0.0f && since < 4.0f) {
                return 1.1f * (1.0f - since / 4.0f) * Mth.cos(since * 2.1f);
            }
        }
        float hold = now - SLAM;
        if (hold < 0.0f) {
            return 0.0f;
        }
        if (now < LOOSE) {
            return 2.8f * ramp(hold, 0.0f, 0.5f);
        }
        float after = now - LOOSE;
        float left = 1.0f - Math.min(1.0f, after / 11.0f);
        return 4.0f * left * left * Mth.cos(after * 1.9f);
    }

    @Override
    float mostKick() {
        return 4.0f;
    }

    @Override
    float[] lookingAhead() {
        return new float[] {6.0f, 30.0f};
    }

    @Override
    UltimateCamera.Shot shot(float now, Vec3 feet, int side) {
        Vec3 right = across.scale(side);
        // Low behind them, and inside: the wall stands up round the view as well, higher than either of them.
        double creep = smooth(ramp(now, STANDS, AGAIN - 2));
        Vec3 near = feet.add(way.scale(-2.35 + 0.35 * creep)).add(right.scale(2.20 - 0.25 * creep)).add(0.0, 0.85 - 0.20 * creep, 0.0);
        Vec3 nearTo = feet.add(way.scale(1.5)).add(right.scale(-0.25)).add(0.0, 1.45 + 0.10 * creep, 0.0);
        // It has fallen, and one sees over it.
        Vec3 after = feet.add(way.scale(-3.9)).add(right.scale(1.9)).add(0.0, 2.35, 0.0);
        Vec3 afterTo = feet.add(way.scale(2.6)).add(0.0, 0.85, 0.0);
        float t = smooth(ramp(now, SLAM - 1.0f, SLAM + 9.0f));
        return new UltimateCamera.Shot(near.lerp(after, t), nearTo.lerp(afterTo, t));
    }
}
