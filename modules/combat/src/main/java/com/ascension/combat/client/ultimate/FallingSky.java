package com.ascension.combat.client.ultimate;

import com.ascension.combat.client.body.Bodies;
import com.ascension.combat.client.spectacle.SpectacleClient;
import com.ascension.combat.client.weapon.WeaponShape;
import com.ascension.combat.internal.rune.RuneTargets;
import com.ascension.combat.internal.spectacle.SpectacleContent;
import com.ascension.combat.internal.ultimate.Sight;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

/**
 * Aetherwright. Their feet leave the ground, both hands come together and go up, and where the point of their weapon is aimed the sky cracks like a pane of
 * glass. Its pieces come loose and hang over the enemy with the day still on them, each on a thread of light from the weapon; behind them is another sky, deep.
 * Nothing moves. Then they pull it all down.
 */
final class FallingSky extends Show {

    private static final ResourceLocation MOTION = Bodies.Act.named("falling_sky");
    /** The point goes into the sky. */
    private static final int CRACK = 16;
    private static final int LOOSEN = 22;
    /** From when the pieces hang still, and when the arms begin to come down. */
    private static final int HANG = 31;
    private static final int PULL = 33;
    /** The server's blows are each a tick later ({@code Ultimates.SPLINTER}): seven, one every two ticks, and then the last and largest. */
    private static final int FIRST = 38;
    private static final int EVERY = 2;
    private static final int LAST = 54;
    private static final float DROP = 4.6f;
    /** Free again. */
    private static final int DONE = 64;
    private static final int LENGTH = 92;
    private static final float REACH = 4.0f;
    private static final int VIOLET = 0xA87CF0;
    private static final int PALE = 0xEAD8FF;
    private static final int NIGHT = 0x08050F;

    private static final class Landing {
        /** Where its point goes in, and how it leans. */
        private Vec3 at;
        private Vec3 way;
    }

    private final Landing[] landings = new Landing[BrokenSky.SPLINTERS];
    private final double[][] beside = new double[BrokenSky.SPLINTERS][];
    private final Dust dust = new Dust();
    private Ground ground;
    private Slabs slabs;
    private BrokenSky broken;
    private int day = 0x7FA8E8;
    private float size = 1.0f;
    /** Where the caster stood when the sky broke: they stand still, so if they are somewhere else, a ship has carried them there. */
    private Vec3 aboard;
    private Vec3 carried = Vec3.ZERO;
    private Vec3 carriedBefore = Vec3.ZERO;

    FallingSky(int caster, int target, boolean mine, float amount, WeaponShape shape, Vec3 from, Vec3 centre, Vec3 look) {
        super(caster, target, mine, amount, shape, from, centre, look);
        for (int i = 0; i < beside.length; i++) {
            double turn = 2.4 * i + 0.6 * random.nextDouble();
            double out = 0.7 + 2.1 * random.nextDouble();
            beside[i] = new double[] {Math.cos(turn) * out, Math.sin(turn) * out};
        }
        beside[beside.length - 1] = new double[] {0.0, 0.0};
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

    /** The tick in which this one goes in. The last is the largest. */
    private static int hits(int splinter) {
        return splinter == BrokenSky.SPLINTERS - 1 ? LAST : FIRST + EVERY * splinter;
    }

    // --- what happens ---

    /** Where the enemy is, put back to where the ship was when the sky broke. */
    private Vec3 here() {
        return centre.subtract(carried);
    }

    @Override
    void tick(ClientLevel level) {
        follow(level);
        Entity by = level.getEntity(caster);
        carriedBefore = carried;
        if (aboard != null && by != null && ground.isDeck() && age <= DONE) {
            carried = by.position().subtract(aboard);
        }
        if (ground == null || age < CRACK && age % 2 == 0 && ground.middle.distanceToSqr(centre) > 0.02) {
            ground = new Ground(level, centre, 8.0);
        }
        if (age == 1 && level.getEntity(target) instanceof LivingEntity foe) {
            size = 1.0f + 0.10f * Mth.clamp(Math.max(foe.getBbHeight(), foe.getBbWidth()) - 2.0f, 0.0f, 7.0f);
        }
        if (mine) {
            face(level);
        }
        if (age == 1 && by != null) {
            SpectacleClient.play(level, by.position().add(0.0, 1.5, 0.0), SpectacleContent.FALLING_SKY_RISE.get(), 1.2f, 1.0f);
        } else if (age == CRACK && by != null) {
            crack(level, by);
        } else if (age == PULL && by != null) {
            SpectacleClient.play(level, by.position().add(0.0, 2.0, 0.0), SpectacleContent.FALLING_SKY_PULL.get(), 1.2f, 1.0f);
            aim(level);
        }
        if (age > 2 && age < 12 && by != null) {
            // Grit and grass come up with them.
            for (int i = 0; i < count(2); i++) {
                double turn = random.nextDouble() * 2.0 * Math.PI;
                double out = 0.3 + 0.9 * random.nextDouble();
                sparks.add(by.position().add(Math.cos(turn) * out, 0.05, Math.sin(turn) * out), new Vec3(-Math.cos(turn) * 0.015, 0.05 + 0.07 * random.nextDouble(), -Math.sin(turn) * 0.015),
                        16 + random.nextInt(10), 0.022f, VIOLET, -0.002f);
            }
        }
        for (int i = 0; i < landings.length; i++) {
            if (landings[i] != null) {
                if (age <= hits(i) - 3) {
                    settle(i); // it goes for whoever it was meant for, even if they walk
                } else if (age == hits(i)) {
                    hit(level, i);
                } else if (age == breaks(i)) {
                    burst(i);
                }
            }
        }
        dust.tick(level);
    }

    private void crack(ClientLevel level, Entity by) {
        aboard = by.position();
        double far = centre.subtract(aboard).horizontalDistance();
        double floor = ground.at(centre.x, centre.z);
        double high = 8.6 + 0.24 * far + 0.6 * 10.0 * (size - 1.0);
        Sight up = Sight.along(level, centre.add(0.0, 1.2, 0.0), centre.add(0.0, high + 3.0, 0.0), ClipContext.Block.COLLIDER, null);
        boolean low = up.block() != null;
        Vec3 at = low ? new Vec3(centre.x, centre.y + 1.2 + (high + 1.8) * up.share() - 0.06, centre.z) : new Vec3(centre.x, floor + high, centre.z).add(way.scale(1.3));
        if (low) {
            // There is no day in a roof: the pieces are of what it is made of.
            day = up.block().getMapColor(level, by.blockPosition()).col;
            int lit = LevelRenderer.getLightColor(level, by.blockPosition().above());
            float bright = Math.max(lit >> 4 & 15, lit >> 20 & 15) / 15.0f;
            day = mix(day, 0x191428, 0.75f - 0.55f * bright);
        } else {
            Vec3 sky = level.getSkyColor(by.getEyePosition(), 1.0f);
            int now = Math.round((float) sky.x * 255.0f) << 16 | Math.round((float) sky.y * 255.0f) << 8 | Math.round((float) sky.z * 255.0f);
            // Lighter than overhead, as it is lower down; and at night at least a dusk, or nobody would see the pieces.
            day = mix(mix(now, 0xFFFFFF, 0.16f * (float) sky.z), 0x3A3068, 0.55f * (1.0f - (float) sky.z));
        }
        broken = new BrokenSky(at, (low ? 2.7f : 4.7f) * (0.8f + 0.2f * size), way, low ? 0.0f : 30.0f, aboard.add(way.scale(-3.0)).add(0.0, 1.0, 0.0), random);
        SpectacleClient.play(level, at.lerp(by.getEyePosition(), 0.4), SpectacleContent.FALLING_SKY_CRACK.get(), 1.7f, 1.0f);
    }

    private static int mix(int a, int b, float t) {
        int out = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            out |= Math.round(Mth.lerp(t, a >> shift & 255, b >> shift & 255)) << shift;
        }
        return out;
    }

    /** Whom each is meant for: everybody gets one, then the ground between them, and the last for whom it was all called down upon. */
    private void aim(ClientLevel level) {
        List<LivingEntity> foes = new ArrayList<>();
        if (level.getEntity(caster) instanceof LivingEntity by) {
            foes.addAll(level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(centre, REACH * 2, REACH * 2 + 2, REACH * 2),
                    foe -> RuneTargets.isFoe(by, foe) && Math.sqrt(foe.getBoundingBox().distanceToSqr(centre)) <= REACH));
            foes.sort(Comparator.comparingDouble(foe -> foe.position().distanceToSqr(centre)));
        }
        for (int i = 0; i < landings.length; i++) {
            landings[i] = new Landing();
            if (i < landings.length - 1 && !foes.isEmpty() && i < 2 * foes.size()) {
                LivingEntity foe = foes.get(i % foes.size());
                Vec3 off = foe.position().subtract(centre);
                double aside = 0.25 + 0.3 * foe.getBbWidth();
                beside[i] = new double[] {off.x + random.nextGaussian() * aside * 0.6, off.z + random.nextGaussian() * aside * 0.6};
            }
            settle(i);
        }
    }

    private void settle(int i) {
        Vec3 at = here().add(beside[i][0], 0.0, beside[i][1]);
        landings[i].at = new Vec3(at.x, ground.at(at.x, at.z), at.z);
        landings[i].way = landings[i].at.subtract(broken.hanging(i)).normalize();
    }

    private float large(int i) {
        return size * (i == landings.length - 1 ? 1.45f : 0.85f);
    }

    /** How long it stands in the ground. */
    private static int breaks(int i) {
        return i == BrokenSky.SPLINTERS - 1 ? LAST + 15 : hits(i) + 11 + i % 3 * 2;
    }

    private void hit(ClientLevel level, int i) {
        boolean last = i == landings.length - 1;
        Vec3 at = landings[i].at.add(carried);
        SpectacleClient.play(level, at, last ? SpectacleContent.FALLING_SKY_LAST.get() : SpectacleContent.FALLING_SKY_STAR.get(), last ? 1.7f : 1.0f, last ? 1.0f : 1.06f - 0.03f * i);
        Ground here = new Ground(level, at, last ? 4.0 : 1.2);
        Slabs.crumbs(level, here, 0.1f, last ? 2.6f : 0.8f, count(last ? 46 : 9), last ? 0.30 : 0.2, random);
        glass(at.add(0.0, 0.3, 0.0), count(last ? 44 : 12), last ? 0.30 : 0.17);
        int earth = Dust.of(level, at, here);
        for (int s = 0; s < count(last ? 18 : 3); s++) {
            double turn = random.nextDouble() * 2.0 * Math.PI;
            double out = (last ? 0.24 : 0.07) * (0.6 + 0.6 * random.nextDouble());
            dust.add(level, at.add(Math.cos(turn) * 0.4, 0.25, Math.sin(turn) * 0.4), new Vec3(Math.cos(turn) * out, 0.03, Math.sin(turn) * out), 0.35f, last ? 1.7f : 0.9f,
                    22 + random.nextInt(14), earth, random);
        }
        if (last) {
            slabs = new Slabs(level, here, 11, 0.9f, 2.3f, 0.85f, random);
        }
        // Through somebody.
        if (level.getEntity(caster) instanceof LivingEntity by) {
            for (LivingEntity foe : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(last ? 2.2 : 0.7, 2.5, last ? 2.2 : 0.7))) {
                if (RuneTargets.isFoe(by, foe) && Blood.has(foe)) {
                    Blood.spill(foe.position().add(0.0, foe.getBbHeight() * 0.7, 0.0), landings[i].way.multiply(0.12, -0.05, 0.12), 0.09, count(last ? 9 : 6));
                }
            }
        }
    }

    private void burst(int i) {
        float half = 0.5f * broken.pointOf(i) * large(i);
        Vec3 up = landings[i].way.scale(-half);
        for (int part = 0; part < 3; part++) {
            glass(landings[i].at.add(carried).add(up.scale(0.4 + 0.8 * part)), count(i == landings.length - 1 ? 14 : 7), 0.08);
        }
    }

    private void glass(Vec3 at, int many, double speed) {
        for (int s = 0; s < many; s++) {
            double turn = random.nextDouble() * 2.0 * Math.PI;
            double out = speed * (0.3 + 0.9 * random.nextDouble());
            sparks.add(at, new Vec3(Math.cos(turn) * out, speed * (0.4 + 1.5 * random.nextDouble()), Math.sin(turn) * out), 8 + random.nextInt(11), 0.035f, s % 3 == 0 ? PALE : VIOLET, 0.035f);
        }
    }

    // --- drawn ---

    @Override
    void draw(Frame f) {
        if (ground == null) {
            return;
        }
        Vec3 along = carriedBefore.lerp(carried, f.partial());
        Frame since = f.carriedBy(along);
        float age = f.age();
        Vec3 eye = f.eye();
        Vec3 middle = centre(f.partial());
        float close = 1.0f - ramp((float) Math.sqrt(centre.distanceToSqr(eye)), 26.0f, 44.0f);
        float dark = 0.12f * smooth(ramp(age, 2, 12)) + 0.10f * ramp(age, CRACK, CRACK + 0.6f) + 0.22f * smooth(ramp(age, LOOSEN, HANG));
        darken(f, NIGHT, close * dark * (1.0f - smooth(ramp(age, LAST + 2, LAST + 18))));

        if (broken != null) {
            float healed = smooth(ramp(age, LAST + 6, LENGTH - 4));
            broken.deep(since, age, ramp(age, LOOSEN - 0.5f, LOOSEN + 0.5f) * (1.0f - healed));
            // It gives way in three jerks.
            float reach = 0.42f * ramp(age, CRACK, CRACK + 0.5f) + 0.24f * ramp(age, CRACK + 2.6f, CRACK + 3.0f) + 0.34f * ramp(age, CRACK + 5.2f, CRACK + 5.8f);
            broken.cracks(since, reach, 1.0f - healed, 1.0f - ramp(age, LOOSEN + 0.5f, LOOSEN + 3.5f));
        }
        mark(f, middle, age);
        if (broken != null) {
            starlight(since, age);
            broken.pieces(since, day, age, LOOSEN, HANG, age - PULL - 1.0f, (i, hung) -> falls(i, hung, age));
        }
        for (int i = 0; i < landings.length; i++) {
            if (landings[i] != null) {
                landed(since, i, age - hits(i));
            }
        }
        if (slabs != null) {
            slabs.draw(f.buffers(), f.pose(), since.eye(), age - LAST, ramp(age, LENGTH - 16, LENGTH - 2));
        }
        hands(f, since, age);
        sparks.draw(f.buffers(), f.pose(), eye, f.partial());
        dust.draw(f);
    }

    private void mark(Frame f, Vec3 middle, float age) {
        float seen = ramp(age, 0, 6) * (1.0f - ramp(age, LAST, LAST + 8));
        ground.shade(f.buffers(), f.pose(), f.eye(), Lights.MARK_SHADE, REACH, 0.55f * seen);
        ground.lay(f.buffers(), f.pose(), f.eye(), Lights.CHART_MARK, REACH, 0.0f, Lights.faint(VIOLET, seen * (0.55f + 0.45f * ramp(age, CRACK, HANG))));
        ground.lay(f.buffers(), f.pose(), f.eye(), Lights.RING, 0.3f + (REACH + 1.2f) * (1.0f - ramp(age, 2, PULL)), 0.0f, Lights.faint(PALE, 0.55f * seen));
    }

    /** What falls through the hole before anything else does. */
    private void starlight(Frame f, float age) {
        float on = smooth(ramp(age, LOOSEN, HANG)) * (1.0f - ramp(age, LAST + 2, LAST + 14));
        Vec3 foot = new Vec3(here().x, ground.at(here().x, here().z), here().z).subtract(f.eye());
        Vec3 from = broken.middle().subtract(f.eye());
        Lights.line(f.buffers(), f.pose(), Lights.SHAFT, foot, from, 3.4, Lights.faint(0x8C78E8, 0.24f * on));
        Lights.line(f.buffers(), f.pose(), Lights.SHAFT, foot, from, 1.5, Lights.faint(0xC8B8FF, 0.16f * on));
    }

    /** Where a splinter is once it has been let go: null when it has burst. */
    private @Nullable BrokenSky.Pose falls(int i, BrokenSky.Pose hung, float age) {
        float grown = Mth.lerp(smooth(ramp(age, LOOSEN + 2, HANG)), 1.0f, large(i));
        if (landings[i] == null || age < hits(i) - DROP) {
            return new BrokenSky.Pose(hung.at(), hung.turned(), grown);
        }
        if (age >= breaks(i)) {
            return null;
        }
        float t = ramp(age, hits(i) - DROP, hits(i));
        Vec3 way = landings[i].way;
        double point = broken.pointOf(i) * grown;
        Vec3 end = landings[i].at.subtract(way.scale(point * 0.62)); // a third of it is in the ground
        Quaternionf turned = new Quaternionf(hung.turned()).slerp(broken.down(i, way), Math.min(1.0f, t * 2.5f));
        float shaking = age < hits(i) ? 0.0f : 0.05f * (1.0f - ramp(age, hits(i), hits(i) + 4.0f)) * Mth.sin((age - hits(i)) * 5.0f);
        return new BrokenSky.Pose(hung.at().lerp(end, Math.pow(t, 2.3)), turned.rotateX(shaking), grown);
    }

    /** What it leaves in the air behind it, and on the ground under it. */
    private void landed(Frame f, int i, float at) {
        boolean last = i == landings.length - 1;
        Vec3 way = landings[i].way;
        Vec3 foot = landings[i].at;
        if (at > -DROP * 0.6f && at < 3.0f) {
            float t = ramp(at, -DROP, 0.0f);
            Vec3 now = broken.hanging(i).lerp(foot, Math.pow(t, 2.3)).subtract(f.eye());
            Vec3 tail = now.subtract(way.scale((last ? 9.0 : 6.0) * t));
            float faint = 1.0f - ramp(at, 0.0f, 3.0f);
            Lights.line(f.buffers(), f.pose(), Lights.STREAK, tail, now, 0.42 * large(i), Lights.faint(VIOLET, 0.55f * faint));
            Lights.line(f.buffers(), f.pose(), Lights.STREAK, tail, now, 0.12 * large(i), Lights.faint(PALE, 0.70f * faint));
        }
        if (at < 0.0f || at > 14.0f) {
            return;
        }
        Vec3 lift = foot.add(0.0, 0.07, 0.0).subtract(f.eye());
        float wide = (last ? 5.6f : 1.3f) * smooth(ramp(at, -0.5f, last ? 9.0f : 6.0f));
        Lights.sheet(f.buffers(), f.pose(), Lights.SHOCK, lift, new Vec3(wide, 0.0, 0.0), new Vec3(0.0, 0.0, wide), Lights.faint(last ? PALE : VIOLET, 1.0f - ramp(at, 1.0f, last ? 10.0f : 7.0f)));
        float split = (last ? 3.6f : 1.0f) * size;
        Lights.sheet(f.buffers(), f.pose(), Lights.CRACKS, lift, new Vec3(split * Mth.cos(i), 0.0, split * Mth.sin(i)), new Vec3(-split * Mth.sin(i), 0.0, split * Mth.cos(i)),
                Lights.faint(WeaponShape.hot(VIOLET, 1.2f), 1.0f - ramp(at, 5.0f, 14.0f)));
        if (last && at < 5.0f) {
            Vec3 heart = lift.add(0.0, 0.8, 0.0);
            Vec3 toEye = heart.normalize().scale(-1.4);
            float now = 1.0f - ramp(at, 0.5f, 5.0f);
            Lights.facing(f.buffers(), f.pose(), f.camera(), Lights.HALO, heart.add(toEye), 5.5f, 0.0f, Lights.faint(VIOLET, 0.70f * now));
            Lights.facing(f.buffers(), f.pose(), f.camera(), Lights.STAR, heart.add(toEye), 5.0f, 0.0f, Lights.faint(0xF4ECFF, now));
        }
    }

    /** From the point of their weapon: the light that gathers on it, the stroke that breaks the sky, and the threads on which the pieces hang. */
    private void hands(Frame f, Frame since, float age) {
        Bodies.Held held = held(age);
        Vec3 feet = stood(age);
        Vec3 point = held != null ? held.point() : feet == null ? null : feet.add(way.scale(0.3)).add(0.0, 2.3 + 0.9 * ramp(age, 4, 11), 0.0);
        if (point == null) {
            return;
        }
        Vec3 seen = point.subtract(f.eye());
        float bright = smooth(ramp(age, 5, 13)) * (1.0f - ramp(age, CRACK + 1, CRACK + 5)) + 0.45f * ramp(age, CRACK + 3, HANG) * (1.0f - ramp(age, PULL, FIRST));
        if (bright > 0.0f) {
            Lights.facing(f.buffers(), f.pose(), f.camera(), Lights.HALO, seen, 0.75f + 0.25f * bright, 0.0f, Lights.faint(VIOLET, 0.55f * bright));
            Lights.facing(f.buffers(), f.pose(), f.camera(), Lights.STAR, seen, 0.45f + 0.35f * bright, 0.0f, Lights.faint(PALE, bright));
        }
        if (broken == null) {
            return;
        }
        float stroke = 1.0f - ramp(age, CRACK + 0.8f, CRACK + 4.0f);
        if (age >= CRACK - 0.2f && stroke > 0.0f) {
            Vec3 sky = broken.middle().subtract(since.eye());
            Lights.line(f.buffers(), f.pose(), Lights.SHAFT, seen, sky, 0.10 + 0.30 * stroke, Lights.faint(VIOLET, stroke));
            Lights.line(f.buffers(), f.pose(), Lights.SHAFT, seen, sky, 0.05 + 0.08 * stroke, Lights.faint(0xFFFFFF, stroke));
            Lights.facing(f.buffers(), f.pose(), f.camera(), Lights.STAR, sky, 4.5f * stroke, 0.0f, Lights.faint(PALE, stroke));
        }
        // They draw tight as everything stands still, and carry the pull.
        float taut = smooth(ramp(age, HANG - 5, HANG));
        if (taut > 0.0f) {
            for (int i = 0; i < landings.length; i++) {
                float gone = 1.0f - ramp(age, hits(i) - DROP, hits(i) - DROP + 1.5f);
                Vec3 to = broken.hanging(i).subtract(since.eye());
                Lights.line(f.buffers(), f.pose(), Lights.WHITE, seen, seen.lerp(to, taut), 0.012 + 0.012 * ramp(age, PULL, PULL + 2), Lights.faint(WeaponShape.hot(VIOLET, 1.3f), 0.85f * taut * gone));
            }
        }
        if (age > PULL + 0.5f && age < FIRST + 4.0f) {
            sweep(f, PULL, Math.min(age, PULL + 4.0f), VIOLET, 1.1f * (1.0f - ramp(age, FIRST, FIRST + 4.0f)), ramp(age, FIRST - 0.5f, FIRST + 1.0f));
        }
    }

    // --- the view ---

    @Override
    void fells(ClientLevel level) {
        if (age >= FIRST - 1 && age < LAST + 7) {
            QuietEnd.within(level, centre, 6.5);
        }
    }

    @Override
    float kick(float now) {
        float cracked = now - CRACK;
        if (cracked >= 0.0f && cracked < 5.0f) {
            return -1.3f * (1.0f - cracked / 5.0f) * Mth.cos(cracked * 2.2f);
        }
        if (now >= FIRST && now < LAST) {
            float after = (now - FIRST) % EVERY;
            return now < hits(landings.length - 2) + EVERY ? 0.7f * (1.0f - after / EVERY) * ((int) ((now - FIRST) / EVERY) % 2 == 0 ? 1.0f : -1.0f) : 0.0f;
        }
        float after = now - LAST;
        if (after < 0.0f) {
            return 0.0f;
        }
        float left = 1.0f - Math.min(1.0f, after / 10.0f);
        return 3.6f * left * left * Mth.cos(after * 1.9f);
    }

    @Override
    float mostKick() {
        return 4.0f;
    }

    @Override
    float[] lookingAhead() {
        return new float[] {6.0f, 14.0f, 30.0f};
    }

    @Override
    UltimateCamera.Shot shot(float now, Vec3 feet, int side) {
        double far = centre.subtract(feet).horizontalDistance();
        Vec3 right = across.scale(side);
        // Low behind them as they leave the ground; lower still, and looking up, when the sky breaks; and up a little to see where it comes down.
        Vec3 near = feet.add(way.scale(-2.6 - 0.03 * now)).add(right.scale(1.5)).add(0.0, 0.75, 0.0);
        Vec3 nearTo = feet.add(way.scale(1.2)).add(0.0, 1.55 + 0.75 * smooth(ramp(now, 3, 12)), 0.0);
        double creep = 0.7 * smooth(ramp(now, CRACK + 2, PULL));
        Vec3 under = feet.add(way.scale(-3.2 + creep)).add(right.scale(1.75)).add(0.0, 0.55, 0.0);
        double high = broken == null ? 9.0 : broken.middle().y - feet.y;
        Vec3 underTo = feet.add(way.scale(Math.max(4.0, far))).add(0.0, 0.52 * high + 0.4, 0.0);
        float up = smooth(ramp(now, CRACK - 2.5f, CRACK + 4.0f));
        // Everything comes down, the view with it.
        float down = smooth(ramp(now, PULL + 2, FIRST + 6));
        Vec3 watch = feet.add(way.scale(-3.3)).add(right.scale(1.85)).add(0.0, 1.25, 0.0);
        Vec3 watchTo = feet.add(way.scale(Math.max(3.5, far))).add(0.0, 1.5 + 0.06 * far, 0.0);
        return new UltimateCamera.Shot(near.lerp(under, up).lerp(watch, down), nearTo.lerp(underTo, up).lerp(watchTo, down));
    }
}
