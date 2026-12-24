package com.ascension.combat.client.ultimate;

import com.ascension.combat.client.body.Bodies;
import com.ascension.combat.client.spectacle.SpectacleClient;
import com.ascension.combat.client.weapon.WeaponShape;
import com.ascension.combat.internal.rune.RuneTargets;
import com.ascension.combat.internal.spectacle.SpectacleContent;
import com.ascension.combat.internal.ultimate.Ultimates;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Vanguard. They raise their weapon, drive it into the ground and hold on to it. The ground answers: a crack runs from it to the mark, and what stands there
 * cannot leave. The sky opens over the mark, and a great copy of their weapon slides out of it, stops, and comes down. For three ticks nothing moves. Then the
 * wave, the slabs, the dust and the thrown; and they stand up and pull their own weapon out.
 */
final class LastWord extends Show {

    /** The great one is of darker metal than what they hold, so that its heat is seen by day too. */
    private static final int IRON = 0xFFA39C98;
    private static final ResourceLocation MOTION = Bodies.Act.named("last_word");
    /** Their own weapon goes into the ground. */
    private static final int PLANT = 14;
    /** What stands on the mark is held ({@code Ultimates.PRESS}). */
    private static final int PRESS = 16;
    private static final int OPEN = 15;
    private static final int OUT = 18;
    private static final float FALL = 26.5f;
    /** The server's blow falls in this tick, and three ticks later it throws them ({@code Ultimates}). */
    private static final int STRIKE = 30;
    private static final int LOOSE = 33;
    /** Free again. */
    private static final int DONE = 54;
    private static final int BURN = 50;
    private static final int LENGTH = 88;
    private static final float REACH = 3.5f;
    private static final float DEEP = 1.3f;
    /** Its butt leans away from the caster, so that its flat side is seen and it comes from over the enemy and not from behind the caster. */
    private static final double LEAN = 0.20;
    private static final int HOT = 0xFF6E1C;
    private static final int GOLD = 0xEBB848;
    private static final int PALE = 0xFFD9A0;

    private final IntSet pressed = new IntOpenHashSet();
    private final Dust dust = new Dust();
    private Ground ground;
    private Slabs slabs;
    private Slabs inner;
    /** Round their own weapon in the ground. */
    private Ground near;
    private Slabs small;
    private Vec3 planted;
    /** The crack, from there to the mark: places on the ground, and how far along each is. */
    private Vec3[] seam;
    /** How long the great weapon is, and how high over the ground the sky opens for it unless there is a roof: more of both for something big. */
    private float great = 10.0f;
    private double high = 15.0;
    private double roof = Double.NaN;
    /** Where the caster stood when they drove it in: they stand still, so if they are somewhere else, a ship has carried them there. */
    private Vec3 aboard;
    private Vec3 carried = Vec3.ZERO;
    private Vec3 carriedBefore = Vec3.ZERO;
    private Vec3 carriedAtStrike = Vec3.ZERO;
    private int earth = 0xB0A898;

    LastWord(int caster, int target, boolean mine, float amount, WeaponShape shape, Vec3 from, Vec3 centre, Vec3 look) {
        super(caster, target, mine, amount, shape, from, centre, look);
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
        return age < DONE - 6;
    }

    // --- what happens ---

    @Override
    void tick(ClientLevel level) {
        if (age <= STRIKE - 2) {
            follow(level);
        } else {
            before = centre;
        }
        if (age == 1 && level.getEntity(target) instanceof LivingEntity foe) {
            float more = Mth.clamp(1.5f * (Math.max(foe.getBbHeight(), 0.8f * foe.getBbWidth()) - 3.0f), 0.0f, 9.0f);
            great += more;
            high += 0.9 * more;
        }
        if (ground == null || age < STRIKE && age % 2 == 0 && ground.middle.distanceToSqr(centre) > 0.02) {
            ground = new Ground(level, centre, 9.0);
        }
        if (Double.isNaN(roof) || age < OUT && age % 4 == 0) {
            Sight up = Sight.along(level, centre.add(0.0, 1.2, 0.0), centre.add(0.0, high + 1.0, 0.0), ClipContext.Block.COLLIDER, null);
            roof = up.block() == null ? floor() + high : Math.min(floor() + high, centre.y + 1.2 + (high - 0.2) * up.share() - 0.06);
        }
        carriedBefore = carried;
        if (aboard != null && near.isDeck() && age <= DONE && level.getEntity(caster) instanceof LivingEntity by) {
            carried = by.position().subtract(aboard);
            carriedAtStrike = age <= STRIKE - 2 ? carried : carriedAtStrike;
        }
        if (mine) {
            face(level);
        }
        if (age == 1) {
            SpectacleClient.play(level, centre.add(0.0, 4.0, 0.0), SpectacleContent.LAST_WORD_RISE.get(), 1.3f, 1.0f);
        }
        if (age == PLANT) {
            plant(level);
        }
        if (age >= PRESS && age < STRIKE) {
            press(level);
        }
        if (planted != null && age > PLANT && age < 24) {
            // Where the crack has got to.
            Vec3 head = along(ramp(age, PLANT, 23));
            for (int i = 0; i < count(3); i++) {
                sparks.add(head.add(0.0, 0.1, 0.0), new Vec3(random.nextGaussian() * 0.07, 0.08 + 0.14 * random.nextDouble(), random.nextGaussian() * 0.07), 9 + random.nextInt(8), 0.03f, HOT, 0.03f);
            }
        }
        if (age > OUT && age < FALL) {
            // Hot chips come off its edge where it slides out of the sky.
            Vec3 mouth = mouth(centre);
            for (int i = 0; i < count(2); i++) {
                sparks.add(mouth.add(random.nextGaussian() * 0.7, 0.0, random.nextGaussian() * 0.7), new Vec3(random.nextGaussian() * 0.04, -0.05, random.nextGaussian() * 0.04),
                        18 + random.nextInt(10), 0.035f, HOT, 0.03f);
            }
        }
        if (age == STRIKE) {
            strike(level);
        }
        if (age == LOOSE) {
            land(level);
        }
        if (age >= STRIKE && age < LOOSE) {
            return; // nothing moves, the dust neither
        }
        dust.tick(level);
        if (age > LOOSE && age < LENGTH - 14) {
            float gone = ramp(age, BURN, LENGTH - 20);
            for (int i = 0; i < count(age < BURN ? 1 : 4); i++) {
                Vec3 at = tip(age, centre).subtract(axis().scale(great * (1.0f - gone) * (age < BURN ? random.nextFloat() * 0.4f : 0.97f + 0.05f * random.nextFloat())));
                sparks.add(at.add(random.nextGaussian() * 0.2, 0.0, random.nextGaussian() * 0.2), new Vec3(random.nextGaussian() * 0.02, 0.03 + 0.06 * random.nextDouble(),
                        random.nextGaussian() * 0.02), 12 + random.nextInt(14), 0.03f, HOT, -0.002f);
            }
        }
    }

    /** Turns the player's own head to it, so that they look at it when their view comes home. */
    private void face(ClientLevel level) {
        if (age < 7 && level.getEntity(caster) instanceof LivingEntity self) {
            float to = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
            self.setYRot(self.getYRot() + Mth.wrapDegrees(to - self.getYRot()) * 0.45f);
            self.setXRot(self.getXRot() + (-4.0f - self.getXRot()) * 0.45f);
        }
    }

    private void plant(ClientLevel level) {
        Vec3 feet = stood(age);
        if (feet == null) {
            return;
        }
        aboard = feet;
        Bodies.Held held = Bodies.held(act(20.0f, 0.0f), way, leftHanded);
        Vec3 out = held == null ? way.scale(0.8) : new Vec3(held.grip().x, 0.0, held.grip().z);
        near = new Ground(level, feet.add(out), 2.2);
        planted = new Vec3(near.middle.x, near.at(near.middle.x, near.middle.z), near.middle.z);
        near = new Ground(level, planted, 2.2);
        small = new Slabs(level, near, 7, 0.25f, 0.8f, 0.42f, random);
        Slabs.crumbs(level, near, 0.1f, 0.7f, count(22), 0.16, random);
        earth = Dust.of(level, planted, near);
        for (int i = 0; i < count(7); i++) {
            double turn = random.nextDouble() * 2.0 * Math.PI;
            dust.add(level, planted.add(Math.cos(turn) * 0.3, 0.15, Math.sin(turn) * 0.3), new Vec3(Math.cos(turn) * 0.09, 0.02, Math.sin(turn) * 0.09), 0.2f, 0.65f, 24 + random.nextInt(12),
                    earth, random);
        }
        for (int i = 0; i < count(14); i++) {
            double turn = random.nextDouble() * 2.0 * Math.PI;
            sparks.add(planted.add(0.0, 0.1, 0.0), new Vec3(Math.cos(turn) * 0.14, 0.10 + 0.16 * random.nextDouble(), Math.sin(turn) * 0.14), 8 + random.nextInt(8), 0.03f, HOT, 0.04f);
        }
        level.playLocalSound(planted.x, planted.y, planted.z, SoundEvents.MACE_SMASH_GROUND, net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 0.75f, false);
        // The crack goes where the ground goes, a little to this side and that.
        Vec3 to = new Vec3(centre.x, planted.y, centre.z);
        double far = to.subtract(planted).horizontalDistance();
        int bits = Mth.clamp((int) Math.ceil(far / 0.45), 1, 60);
        seam = new Vec3[bits + 1];
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        double y = planted.y;
        for (int i = 0; i <= bits; i++) {
            double t = (double) i / bits;
            double aside = i == 0 || i == bits ? 0.0 : (0.16 * Math.sin(i * 1.9) + 0.22 * (random.nextDouble() - 0.5)) * Math.min(1.0, 4.0 * t * (1.0 - t) + 0.3);
            Vec3 here = planted.lerp(to, t).add(across.scale(aside));
            double top = near.isDeck() ? y : Ground.top(level, at, Mth.floor(here.x), y + 0.05, Mth.floor(here.z));
            y = Double.isNaN(top) ? y : top;
            seam[i] = new Vec3(here.x, y + 0.04, here.z);
        }
    }

    private void press(ClientLevel level) {
        if (level.getEntity(caster) instanceof LivingEntity by) {
            for (LivingEntity foe : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(centre, REACH * 2, REACH * 2 + 2, REACH * 2))) {
                if (RuneTargets.isFoe(by, foe) && !foe.getType().is(Ultimates.BOSSES) && Math.sqrt(foe.getBoundingBox().distanceToSqr(centre)) <= REACH) {
                    pressed.add(foe.getId());
                }
            }
        }
    }

    /** How far down it presses this one now: 0 not at all, 1 as far as it goes. */
    float presses(int entity, float partial) {
        float now = age + partial;
        return now < PRESS || now > LOOSE + 1 || !pressed.contains(entity) ? 0.0f : smooth(ramp(now, PRESS, 22)) * (1.0f - ramp(now, LOOSE, LOOSE + 1));
    }

    /** The moment itself. */
    private void strike(ClientLevel level) {
        Vec3 at = new Vec3(centre.x, floor(), centre.z);
        SpectacleClient.play(level, at, SpectacleContent.LAST_WORD_LAND.get(), 1.6f, 1.0f);
        level.setSkyFlashTime(3); // the game leaves it out for whoever has switched lightning flashes off
        for (int id : pressed) {
            Entity foe = level.getEntity(id);
            if (foe != null && Blood.has(foe)) {
                Vec3 out = foe.position().subtract(centre).multiply(1.0, 0.0, 1.0);
                Blood.spill(foe.position().add(0.0, foe.getBbHeight() * 0.6, 0.0), out.lengthSqr() < 0.01 ? Vec3.ZERO : out.normalize().scale(0.16), 0.07, count(7));
            }
        }
    }

    private void land(ClientLevel level) {
        Vec3 at = new Vec3(centre.x, floor(), centre.z);
        earth = Dust.of(level, at, ground);
        slabs = new Slabs(level, ground, 15, 1.7f, REACH + 0.2f, 1.45f, random);
        inner = new Slabs(level, ground, 9, 0.7f, 1.5f, 0.85f, random);
        Slabs.crumbs(level, ground, 0.4f, REACH, count(80), 0.30, random);
        for (int i = 0; i < count(80); i++) {
            double turn = random.nextDouble() * 2.0 * Math.PI;
            double out = 0.12 + 0.42 * random.nextDouble();
            sparks.add(at.add(Math.cos(turn) * 0.5, 0.2, Math.sin(turn) * 0.5), new Vec3(Math.cos(turn) * out, 0.15 + 0.5 * random.nextDouble(), Math.sin(turn) * out),
                    12 + random.nextInt(16), 0.05f, HOT, 0.045f);
        }
        // A wall of it rolling outward, some thrown up in the middle, and some that stays.
        for (int i = 0; i < count(30); i++) {
            double turn = 2.0 * Math.PI * (i + random.nextDouble()) / 30.0;
            double out = 0.42 + 0.22 * random.nextDouble();
            dust.add(level, at.add(Math.cos(turn) * 1.4, 0.35, Math.sin(turn) * 1.4), new Vec3(Math.cos(turn) * out, 0.02 + 0.03 * random.nextDouble(), Math.sin(turn) * out), 0.7f, 2.1f,
                    30 + random.nextInt(18), earth, random);
        }
        for (int i = 0; i < count(12); i++) {
            double turn = random.nextDouble() * 2.0 * Math.PI;
            dust.add(level, at.add(Math.cos(turn) * 0.9, 0.5, Math.sin(turn) * 0.9), new Vec3(Math.cos(turn) * 0.10, 0.12 + 0.18 * random.nextDouble(), Math.sin(turn) * 0.10), 0.6f, 1.9f,
                    34 + random.nextInt(16), earth, random);
        }
        for (int i = 0; i < count(14); i++) {
            double turn = random.nextDouble() * 2.0 * Math.PI;
            double far = 1.0 + 4.5 * random.nextDouble();
            dust.add(level, at.add(Math.cos(turn) * far, 0.45, Math.sin(turn) * far), new Vec3(Math.cos(turn) * 0.03, 0.006, Math.sin(turn) * 0.03), 1.0f, 2.4f, 46 + random.nextInt(8), earth, random);
        }
    }

    // --- where things are ---

    /** The ground under the target; a target high in the air is struck where it is. */
    private double floor() {
        return ground == null ? centre.y : ground.at(centre.x, centre.z);
    }

    /** From its butt to its point. */
    private Vec3 axis() {
        return new Vec3(-way.x * Math.sin(LEAN), -Math.cos(LEAN), -way.z * Math.sin(LEAN));
    }

    /** How far it has to come, from the hole in the sky to where its point ends. */
    private double fall() {
        return (roof - floor() + DEEP) / Math.cos(LEAN);
    }

    private Vec3 end(Vec3 centre) {
        return new Vec3(centre.x, floor() - DEEP, centre.z).add(way.scale(0.25));
    }

    /** The middle of the hole in the sky. */
    private Vec3 mouth(Vec3 centre) {
        return end(centre).subtract(axis().scale(fall()));
    }

    /** How much of its way is still before it, in blocks: it slides out slowly, stops, draws back a hand's breadth, and falls. */
    private double left(float age) {
        double all = fall();
        double shown = Math.min(0.66 * great, all * 0.55);
        float slide = ramp(age, OUT, 25.0f);
        double out = shown * (1.0f - (1.0f - slide) * (1.0f - slide)) - 0.55 * smooth(ramp(age, 24.8f, FALL));
        return (all - out) * (1.0 - Math.pow(ramp(age, FALL, STRIKE), 2.4));
    }

    private Vec3 tip(float age, Vec3 centre) {
        return end(centre).subtract(axis().scale(left(age)));
    }

    /** The place on the crack this share of the way along it. */
    private Vec3 along(float share) {
        if (seam == null) {
            return centre;
        }
        float at = Mth.clamp(share, 0.0f, 1.0f) * (seam.length - 1);
        int i = Math.min(seam.length - 2, (int) at);
        return i < 0 ? seam[0] : seam[i].lerp(seam[i + 1], at - i);
    }

    // --- drawn ---

    @Override
    void draw(Frame f) {
        if (ground == null) {
            return;
        }
        Vec3 along = carriedBefore.lerp(carried, f.partial());
        Frame since = f.carriedBy(along);
        f = f.age() < STRIKE - 2 ? f : f.carriedBy(along.subtract(carriedAtStrike)); // until then it goes along with the target
        float age = f.age();
        Vec3 eye = f.eye();
        Vec3 middle = centre(f.partial());
        float after = Math.max(0.0f, age - LOOSE);
        boolean struck = age >= STRIKE;

        // Less and less day as the sky opens, least of all while nothing moves; only for whoever is near enough to be in it.
        float close = 1.0f - ramp((float) Math.sqrt(centre.distanceToSqr(eye)), 26.0f, 44.0f);
        float dark = 0.34f * smooth(ramp(age, OPEN, 25)) + 0.24f * ramp(age, STRIKE, STRIKE + 0.7f);
        darken(f, close * dark * (1.0f - smooth(ramp(age, LOOSE, LOOSE + 15))));

        sky(f, middle, age);
        if (!struck) {
            float seen = ramp(age, 0, 5);
            ground.shade(f.buffers(), f.pose(), eye, Lights.MARK_SHADE, REACH, 0.5f * seen);
            ground.lay(f.buffers(), f.pose(), eye, Lights.FORGE_MARK, REACH, 0.0f, Lights.faint(HOT, seen * (0.40f + 0.60f * ramp(age, 20, STRIKE))));
            float shut = 1.0f - ramp(age, 2, STRIKE);
            ground.lay(f.buffers(), f.pose(), eye, Lights.RING, 0.4f + (REACH + 1.6f) * shut, 0.0f, Lights.faint(GOLD, seen * 0.9f));
            Lights.curtain(f.buffers(), f.pose(), new Vec3(middle.x - eye.x, floor() - eye.y, middle.z - eye.z), REACH, 0.9f + 0.5f * ramp(age, 18, STRIKE), age * 0.01f,
                    Lights.faint(HOT, seen * (0.35f + 0.45f * ramp(age, 18, STRIKE))));
        } else {
            float left = 1.0f - ramp(age, BURN, LENGTH - 6);
            float shining = 1.0f - 0.45f * ramp(after, 0, 12);
            ground.lay(f.buffers(), f.pose(), eye, Lights.CRACKS, REACH + 1.5f, 0.7f, Lights.faint(WeaponShape.hot(HOT, 1.15f * shining), left));
            ground.lay(f.buffers(), f.pose(), eye, Lights.CRACKS, REACH - 1.2f, 2.9f, Lights.faint(WeaponShape.hot(HOT, 1.1f * shining), left));
            if (after > 0.0f) {
                ground.lay(f.buffers(), f.pose(), eye, Lights.SHOCK, 1.0f + 8.0f * smooth(ramp(after, 0, 10)), 0.0f, Lights.faint(PALE, 1.0f - ramp(after, 1, 10)));
                ground.lay(f.buffers(), f.pose(), eye, Lights.SHOCK, 0.5f + 5.5f * smooth(ramp(after, 3, 17)), 1.3f, Lights.faint(HOT, 0.6f * (1.0f - ramp(after, 5, 17))));
                float sunk = ramp(age, LENGTH - 18, LENGTH - 2);
                slabs.draw(f.buffers(), f.pose(), eye, after, sunk);
                inner.draw(f.buffers(), f.pose(), eye, after, sunk);
            }
        }
        crack(since, age);
        great(f, middle, age);
        if (age > 11.6f && age < PLANT + 1.6f) {
            sweep(f, Math.max(12.0f, age - 1.6f), Math.min(age, PLANT), HOT, 0.8f * (1.0f - ramp(age, PLANT, PLANT + 1.6f)), 0.0f);
        }
        if (struck) {
            flash(f, age);
        }
        sparks.draw(f.buffers(), f.pose(), eye, age >= STRIKE && age < LOOSE ? 0.0f : f.partial());
        dust.draw(f);
    }

    /** The sky turned aside: slow dark cloud round a hole full of light, and the light that falls through it upon the mark. */
    private void sky(Frame f, Vec3 middle, float age) {
        float open = smooth(ramp(age, OPEN, 25)) * (1.0f - smooth(ramp(age, LOOSE + 4, LOOSE + 22)));
        if (open <= 0.01f) {
            return;
        }
        Vec3 mouth = mouth(middle).subtract(f.eye());
        boolean low = roof - floor() < high - 0.5;
        float wide = low ? 4.2f : 13.0f;
        for (int layer = 0; layer < 4; layer++) {
            float size = wide * (0.62f + 0.16f * layer) * (0.55f + 0.45f * open);
            float turn = (layer % 2 == 0 ? 0.010f : -0.007f) * age + layer * 1.7f;
            Vec3 right = new Vec3(Mth.cos(turn) * size, 0.0, Mth.sin(turn) * size);
            Vec3 over = new Vec3(-Mth.sin(turn) * size, 0.0, Mth.cos(turn) * size);
            Lights.shade(f.buffers(), f.pose(), Lights.CLOUD, mouth.add(0.0, low ? 0.0 : 0.45 * (3 - layer), 0.0), right, over, 0x14121C, 0.80f * open);
        }
        float hole = (low ? 2.4f : 3.7f) * open;
        float breath = 0.92f + 0.08f * Mth.sin(age * 0.9f);
        Lights.sheet(f.buffers(), f.pose(), Lights.HOLE, mouth.add(0.0, 0.05, 0.0), new Vec3(hole * 1.9, 0.0, 0.0), new Vec3(0.0, 0.0, hole * 1.9), Lights.faint(0xFFC070, open * breath));
        // The shaft, turned to the viewer as a pillar is, and dimmer once the weapon has filled the hole.
        Vec3 foot = new Vec3(middle.x, floor(), middle.z).subtract(f.eye());
        float beam = open * (1.0f - 0.6f * ramp(age, FALL, STRIKE)) * (1.0f - ramp(age, LOOSE, LOOSE + 10));
        Lights.line(f.buffers(), f.pose(), Lights.SHAFT, foot, mouth, 2.9 * open, Lights.faint(0xFFB45C, 0.34f * beam));
        Lights.line(f.buffers(), f.pose(), Lights.SHAFT, foot, mouth, 1.2 * open, Lights.faint(0xFFE0B0, 0.30f * beam));
    }

    private void crack(Frame f, float age) {
        if (planted == null) {
            return;
        }
        Vec3 eye = f.eye();
        float left = 1.0f - ramp(age, DONE - 4, DONE + 12);
        float answer = ramp(age, PLANT, PLANT + 1.5f) * left;
        near.lay(f.buffers(), f.pose(), eye, Lights.CRACKS, 1.15f, 1.9f, Lights.faint(WeaponShape.hot(HOT, 1.2f - 0.4f * ramp(age, 18, 30)), answer));
        near.lay(f.buffers(), f.pose(), eye, Lights.SHOCK, 0.3f + 1.8f * smooth(ramp(age, PLANT, PLANT + 6)), 0.4f, Lights.faint(PALE, 1.0f - ramp(age, PLANT + 1, PLANT + 6)));
        small.draw(f.buffers(), f.pose(), eye, age - PLANT, ramp(age, DONE + 2, DONE + 14));
        if (seam == null || seam.length < 2) {
            return;
        }
        float head = ramp(age, PLANT + 0.5f, 23.5f) * (seam.length - 1);
        float fade = 1.0f - ramp(age, STRIKE + 2, STRIKE + 18);
        for (int i = 0; i < seam.length - 1 && i < head; i++) {
            float part = Math.min(1.0f, head - i);
            Vec3 a = seam[i].subtract(eye);
            Vec3 b = seam[i].lerp(seam[i + 1], part).subtract(eye);
            Vec3 half = b.subtract(a).scale(0.5);
            Vec3 aside = new Vec3(-half.z, 0.0, half.x).normalize().scale(0.34);
            float fresh = 1.0f - 0.45f * ramp(head - i, 0.0f, 8.0f);
            Lights.sheet(f.buffers(), f.pose(), Lights.SEAM, a.add(half), half.scale(1.06), aside, Lights.faint(WeaponShape.hot(HOT, 1.25f * fresh), fade));
        }
    }

    private void great(Frame f, Vec3 middle, float age) {
        if (age < OUT) {
            return;
        }
        Vec3 along = axis();
        Vec3 tip = tip(age, middle);
        double out = fall() - left(age);
        float hidden = Mth.clamp(1.0f - (float) out / great, 0.0f, 1.0f);
        float after = age - STRIKE;
        float gone = smooth(ramp(age, BURN, LENGTH - 20));
        float from = Math.max(hidden, gone);
        if (from >= 0.995f) {
            return;
        }
        float cool = ramp(after, 2, 18);
        float butt = after < 0.0f ? 0.05f : Mth.lerp(cool, 0.50f, 0.0f);
        float hot = after < 0.0f ? 0.32f + 0.40f * ramp(age, FALL, STRIKE) : Mth.lerp(cool, 0.95f, 0.16f);
        float edge = after < 0.0f ? Math.min(1.0f, hidden * 10.0f) : Math.max(gone > 0.0f ? Math.min(1.0f, gone * 12.0f) : 0.0f, hidden > 0.0f ? 0.5f * (1.0f - cool) : 0.0f);
        WeaponShape.Look look = new WeaponShape.Look(light(f.level(), tip.add(0.0, 2.0, 0.0), after < 0.0f ? 0.1f : 0.5f), from, IRON, HOT, butt, hot, edge);
        shape.draw(f.buffers(), f.pose(), tip.subtract(f.eye()), along, across, great, look);
        if (age > FALL + 0.6f && after < 1.0f) {
            // Where it was a moment ago, still glowing in the air.
            for (int i = 1; i <= 4; i++) {
                float then = age - 0.42f * i;
                float faint = (0.24f - 0.05f * i) * (1.0f - ramp(after, 0, 1.0f));
                float cut = Mth.clamp(1.0f - (float) (fall() - left(then)) / great, 0.0f, 1.0f);
                shape.draw(f.buffers(), f.pose(), tip(then, middle).subtract(f.eye()), along, across, great, new WeaponShape.Look(0, cut, 0, HOT, faint, faint, 0.0f));
            }
        }
        if (after > -2.0f && after < 8.0f) {
            // The line it came down on.
            float thin = 1.0f - ramp(after, 0, 8);
            Lights.line(f.buffers(), f.pose(), Lights.SHAFT, end(middle).add(0.0, DEEP, 0.0).subtract(f.eye()), mouth(middle).subtract(f.eye()), 0.25 + 0.8 * thin,
                    Lights.faint(PALE, 0.8f * thin * ramp(after, -2, 0)));
        }
    }

    /** Light upon the dark: at its whitest in the first tick, and gone by the time things move again. */
    private void flash(Frame f, float age) {
        Vec3 at = new Vec3(centre.x, floor() + 0.4, centre.z).subtract(f.eye());
        float now = 1.0f - ramp(age, STRIKE + 0.5f, LOOSE + 2);
        if (now > 0.0f) {
            Vec3 toEye = at.scale(-1.0 / Math.max(1.0, at.length()));
            Lights.facing(f.buffers(), f.pose(), f.camera(), Lights.HALO, at.add(toEye), 7.0f, 0.0f, Lights.faint(0xFFA850, 0.65f * now));
            Lights.facing(f.buffers(), f.pose(), f.camera(), Lights.STAR, at.add(toEye.scale(1.5)), 7.5f - 2.0f * ramp(age, STRIKE, LOOSE), 0.0f, Lights.faint(0xFFF0D8, now));
            ground.lay(f.buffers(), f.pose(), f.eye(), Lights.HALO, REACH + 1.0f, 0.0f, Lights.faint(0xFFC890, now));
        }
    }

    // --- the view ---

    @Override
    float kick(float now) {
        float planted = now - PLANT;
        if (planted >= 0.0f && planted < 5.0f) {
            return 1.1f * (1.0f - planted / 5.0f) * Mth.cos(planted * 2.1f);
        }
        float hold = now - STRIKE;
        if (hold < 0.0f) {
            return 0.0f;
        }
        if (now < LOOSE) {
            return 3.2f * ramp(hold, 0.0f, 0.5f); // thrown once, and held with everything else
        }
        float after = now - LOOSE;
        float left = 1.0f - Math.min(1.0f, after / 11.0f);
        return 4.6f * left * left * Mth.cos(after * 1.9f);
    }

    @Override
    float mostKick() {
        return 5.0f;
    }

    @Override
    float[] lookingAhead() {
        return new float[] {6.0f, 14.0f, 28.0f};
    }

    @Override
    UltimateCamera.Shot shot(float now, Vec3 feet, int side) {
        double far = centre.subtract(feet).horizontalDistance();
        Vec3 right = across.scale(side);
        // Low behind them while they raise it; then back and up, so that they, the enemy and the sky are in one picture.
        Vec3 near = feet.add(way.scale(-2.5 - 0.35 * ramp(now, 0, 14))).add(right.scale(1.9)).add(0.0, 1.30, 0.0);
        Vec3 nearTo = feet.add(way.scale(1.4)).add(0.0, 1.75, 0.0);
        // Low and near, so that it stands over them; and slowly nearer still until it falls.
        double creep = 0.9 * smooth(ramp(now, 18, STRIKE));
        Vec3 wide = feet.add(way.scale(-3.9 + creep)).add(right.scale(2.1 - 0.2 * creep)).add(0.0, 1.50 + 0.6 * smooth(ramp(now, LOOSE, DONE)), 0.0);
        double height = Mth.lerp(0.7, feet.y, floor());
        Vec3 wideTo = feet.add(way.scale(Math.max(4.5, far))).multiply(1.0, 0.0, 1.0).add(0.0, height + 3.7 + 0.16 * far + 0.3 * (great - 10.0) - 2.4 * smooth(ramp(now, LOOSE + 2, DONE - 6)), 0.0);
        float t = smooth(ramp(now, 13.5f, 21.0f));
        return new UltimateCamera.Shot(near.lerp(wide, t), nearTo.lerp(wideTo, t));
    }
}
