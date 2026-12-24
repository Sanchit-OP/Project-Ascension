package com.ascension.combat.client.ultimate;

import com.ascension.combat.client.spectacle.SpectacleClient;
import com.ascension.combat.client.weapon.WeaponShape;
import com.ascension.combat.internal.spectacle.SpectacleContent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Vanguard: the weapon in your hand, ten blocks long, is forged in the air above the target from its tip up, falls, stands in the broken ground while it
 * cools, and burns away from the top.
 */
final class LastWord extends Show {

    /** The server's blow falls in this tick ({@code Ultimates}). */
    private static final int STRIKE = 30;
    private static final int FALL = 23;
    private static final int BURN = 46;
    private static final int LENGTH = 72;
    private static final float REACH = 3.5f;
    private static final float LONG = 10.0f;
    private static final float DEEP = 1.3f;
    private static final int HOT = 0xFF6E1C;
    private static final int GOLD = 0xEBB848;

    private Ground ground;
    private Slabs slabs;

    LastWord(int caster, int target, boolean mine, float amount, WeaponShape shape, Vec3 from, Vec3 centre, Vec3 look) {
        super(caster, target, mine, amount, shape, from, centre, look);
    }

    @Override
    int length() {
        return LENGTH;
    }

    @Override
    void tick(ClientLevel level) {
        if (age <= STRIKE - 2) {
            follow(level);
        } else {
            before = centre;
        }
        if (ground == null || age < STRIKE && age % 2 == 0 && ground.middle.distanceToSqr(centre) > 0.02) {
            ground = new Ground(level, centre, 6.5);
        }
        if (age == 1) {
            SpectacleClient.play(level, centre.add(0.0, 4.0, 0.0), SpectacleContent.LAST_WORD_RISE.get(), 1.3f, 1.0f);
        }
        if (age == FALL - 3 && level.getEntity(caster) instanceof LivingEntity living) {
            living.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        }
        if (age > 2 && age < FALL) {
            // Chips of hot metal come off as it is made.
            Vec3 tip = tip(age, centre);
            for (int i = 0; i < count(3); i++) {
                Vec3 at = tip.subtract(along(age).scale(LONG * ramp(age, 2, 16) * random.nextFloat()));
                sparks.add(at, new Vec3(random.nextGaussian() * 0.05, 0.02 + 0.06 * random.nextDouble(), random.nextGaussian() * 0.05), 14 + random.nextInt(10), 0.035f, HOT, 0.022f);
            }
        }
        if (age == STRIKE) {
            land(level);
        }
        if (age > STRIKE && age < LENGTH - 12) {
            float gone = ramp(age, BURN, LENGTH - 8);
            for (int i = 0; i < count(age < BURN ? 1 : 5); i++) {
                Vec3 at = tip(age, centre).subtract(along(age).scale(LONG * (1.0f - gone) * (age < BURN ? random.nextFloat() * 0.4f : 0.97f + 0.05f * random.nextFloat())));
                sparks.add(at.add(random.nextGaussian() * 0.2, 0.0, random.nextGaussian() * 0.2), new Vec3(random.nextGaussian() * 0.02, 0.03 + 0.06 * random.nextDouble(),
                        random.nextGaussian() * 0.02), 12 + random.nextInt(14), 0.03f, HOT, -0.002f);
            }
        }
    }

    private void land(ClientLevel level) {
        Vec3 at = new Vec3(centre.x, floor(), centre.z);
        SpectacleClient.play(level, at, SpectacleContent.LAST_WORD_LAND.get(), 1.6f, 1.0f);
        slabs = new Slabs(level, ground, 13, 1.0f, REACH, 1.35f, random);
        Slabs.crumbs(level, ground, 0.4f, REACH, count(70), 0.28, random);
        for (int i = 0; i < count(80); i++) {
            double way = random.nextDouble() * 2.0 * Math.PI;
            double out = 0.12 + 0.42 * random.nextDouble();
            sparks.add(at.add(Math.cos(way) * 0.5, 0.2, Math.sin(way) * 0.5), new Vec3(Math.cos(way) * out, 0.15 + 0.5 * random.nextDouble(), Math.sin(way) * out),
                    12 + random.nextInt(16), 0.05f, HOT, 0.045f);
        }
    }

    /** The ground under the target; a target high in the air is struck where it is. */
    private double floor() {
        return ground == null ? centre.y : ground.at(centre.x, centre.z);
    }

    private Vec3 along(float age) {
        // Its butt leans away from the caster, so that it hangs there whole before their eyes, and is thrown down upon the target.
        float lean = Mth.lerp(smooth(ramp(age, FALL - 6, STRIKE)), 0.62f, 0.16f);
        return way.scale(-Mth.sin(lean)).add(0.0, -Mth.cos(lean), 0.0);
    }

    private Vec3 tip(float age, Vec3 centre) {
        Vec3 end = new Vec3(centre.x, floor() - DEEP, centre.z).add(way.scale(0.25));
        // Hanging behind it, drawn back and up a little further before it comes down.
        float back = smooth(ramp(age, 13, FALL));
        Vec3 high = new Vec3(centre.x, floor() + 2.7 + 1.5 * back, centre.z).add(way.scale(3.4 + 0.9 * back));
        float down = (float) Math.pow(ramp(age, FALL, STRIKE), 2.6);
        return high.lerp(end, down);
    }

    @Override
    void draw(Frame f) {
        if (ground == null) {
            return;
        }
        float age = f.age();
        Vec3 eye = f.eye();
        Vec3 middle = centre(f.partial());
        float after = age - STRIKE;
        if (after < 0.0f) {
            float seen = ramp(age, 0, 5);
            ground.lay(f.buffers(), f.pose(), eye, Lights.FORGE_MARK, REACH, 0.0f, Lights.faint(HOT, seen * (0.55f + 0.45f * ramp(age, 15, STRIKE))));
            float shut = 1.0f - ramp(age, 2, STRIKE);
            ground.lay(f.buffers(), f.pose(), eye, Lights.RING, 0.4f + (REACH + 1.6f) * shut, 0.0f, Lights.faint(GOLD, seen * 0.9f));
        } else {
            float left = 1.0f - ramp(age, BURN - 6, LENGTH - 4);
            ground.lay(f.buffers(), f.pose(), eye, Lights.CRACKS, REACH + 0.6f, 0.7f, Lights.faint(WeaponShape.hot(HOT, 1.0f - 0.35f * ramp(after, 0, 8)), left));
            ground.lay(f.buffers(), f.pose(), eye, Lights.SHOCK, 1.0f + 5.5f * smooth(ramp(after, 0, 9)), 0.0f, Lights.faint(0xFFD9A0, 1.0f - ramp(after, 1, 9)));
            if (slabs != null) {
                slabs.draw(f.buffers(), f.pose(), eye, after, ramp(age, LENGTH - 16, LENGTH - 2));
            }
        }

        Vec3 along = along(age);
        Vec3 tip = tip(age, middle);
        float made = 1.0f - smooth(ramp(age, 1, 15));
        float gone = smooth(ramp(age, BURN, LENGTH - 8));
        float from = after < 0.0f ? made : gone;
        if (from < 0.995f) {
            float cool = ramp(after, 1, 16);
            float butt = after < 0.0f ? 0.10f + 0.15f * made : Mth.lerp(cool, 0.30f, 0.0f);
            float hot = after < 0.0f ? 0.42f + 0.16f * ramp(age, FALL, STRIKE) : Mth.lerp(cool, 0.80f, 0.16f);
            float edge = after < 0.0f ? 1.0f * Math.min(1.0f, made * 8.0f) : 1.0f * Math.min(1.0f, gone * 12.0f);
            WeaponShape.Look look = new WeaponShape.Look(light(f.level(), tip.add(0.0, 2.0, 0.0), 0.5f), from, -1, HOT, butt, hot, edge);
            shape.draw(f.buffers(), f.pose(), tip.subtract(eye), along, across, LONG, look);
            if (age > FALL + 1 && after < 1.5f) {
                // Where it was a moment ago, still glowing in the air.
                for (int i = 1; i <= 3; i++) {
                    float then = age - 0.55f * i;
                    float faint = (0.20f - 0.05f * i) * (1.0f - ramp(after, 0, 1.5f));
                    shape.draw(f.buffers(), f.pose(), tip(then, middle).subtract(eye), along(then), across, LONG, new WeaponShape.Look(0, 0.0f, 0, HOT, faint, faint, 0.0f));
                }
            }
        }
        sparks.draw(f.buffers(), f.pose(), eye, f.partial());
    }

    @Override
    float kick(float now) {
        float after = now - STRIKE;
        if (after < 0.0f || after > 12.0f) {
            return 0.0f;
        }
        float left = 1.0f - after / 12.0f;
        return 1.9f * left * left * Mth.cos(after * 1.7f);
    }
}
