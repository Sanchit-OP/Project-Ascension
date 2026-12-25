package com.ascension.combat.client.ultimate;

import com.ascension.combat.client.spectacle.SpectacleClient;
import com.ascension.combat.client.weapon.WeaponShape;
import com.ascension.combat.internal.finisher.FinishStyle;
import com.ascension.combat.internal.spectacle.SpectacleContent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Spears. Thrown: it is carried back and hangs on the spear in the ground. They walk up without hurry, set a foot against it, and pull the spear out. */
final class Pinned extends ByHand {

    private static final int THROWN = 10;
    private static final int HIT = 12;
    private static final int STICKS = 14;
    private static final int PULL = 37;
    private static final int OUT = 38;
    private static final int DOWN_AT = 43;
    /** How steep the spear stands. */
    private static final double DEEP = Math.sin(Math.toRadians(55.0));
    private static final double LEVEL = Math.cos(Math.toRadians(55.0));
    /** How high up its body the spear goes through. */
    private static final double BREAST = 0.62;

    private @Nullable Vec3 there;
    private Vec3 was = Vec3.ZERO;
    private @Nullable Lie thrown;
    private @Nullable Lie stuck;
    /** How far back it leans, in radians. */
    private double leans;

    Pinned(int caster, Entity mob, boolean mine, float amount, WeaponShape shape, ItemStack weapon, Vec3 from, Vec3 look, int path) {
        super(FinishStyle.PINNED, caster, mob, mine, amount, shape, weapon, from, look, path);
    }

    private Lie leaning(Vec3 at, double by) {
        double c = Math.cos(by);
        double s = Math.sin(by);
        return Lie.of(at, UP.scale(c).add(way.scale(s)), way.scale(-c).add(UP.scale(s)));
    }

    @Override
    @Nullable Lie lies(float now) {
        if (now < HIT || there == null) {
            return null;
        }
        if (now < OUT) {
            float t = ramp(now, HIT, STICKS);
            // It still moves a little, and then no more.
            double shudder = 0.05 * Math.sin((now - STICKS) * 2.3) * (1.0 - ramp(now, STICKS, STICKS + 8));
            return standing(was).towards(leaning(there, leans + (now > STICKS ? shudder : 0.0)), 1.0f - (1.0f - t) * (1.0f - t));
        }
        return falling(leaning(there, leans), leaning(there.add(0.0, thick(), 0.0), Math.PI / 2.0), now, OUT, DOWN_AT);
    }

    @Override
    void happens(ClientLevel level) {
        if (mine) {
            face(level);
        }
        if (age == THROWN) {
            thrown = hand(THROWN - 0.4f);
            pin(level);
            SpectacleClient.play(level, centre, SpectacleContent.FINISH_THROW.get(), 1.1f, 1.0f); // it is there two ticks later, and in the ground at four
        } else if (age == HIT && bleeds) {
            Blood.spill(was.add(0.0, BREAST * tall, 0.0), way.scale(0.20), 0.05, count(18));
        } else if (age == STICKS && there != null) {
            Vec3 foot = there.add(way.scale(0.9));
            Slabs.crumbs(level, new Ground(level, foot, 1.2), 0.05f, 0.5f, count(12), 0.14, random);
            puffs(level, foot, 8, 0.08, 1.0f);
        } else if (age == OUT && there != null) {
            Vec3 breast = leaning(there, leans).place(0.0, BREAST * tall, 0.1);
            SpectacleClient.play(level, breast, SpectacleContent.FINISH_PULL.get(), 1.1f, 1.0f);
            if (bleeds) {
                Blood.spill(breast, way.scale(-0.14).add(0.0, 0.06, 0.0), 0.05, count(26));
            }
        } else if (age == DOWN_AT && there != null) {
            puffs(level, there.add(way.scale(0.5 * tall)), 8, 0.08, 0.9f);
        }
        if (age > STICKS && age < PULL - 1 && there != null) {
            walk(level, there.add(way.scale(-0.22)), 0.155);
        }
    }

    /** Where the spear is in the hand; about there, if nothing moves their body on this client. */
    private Lie hand(float then) {
        Lie held = inHand(then);
        return held != null ? held : Lie.of(feet(then).add(way.scale(0.3)).add(across.scale(leftHanded ? -0.35 : 0.35)).add(0.0, 1.35, 0.0), way, DOWN);
    }

    /** Where it will hang: a little behind where it stands, at least so far away that there is a walk to it. */
    private void pin(ClientLevel level) {
        was = centre;
        double far = centre.subtract(feet(age)).horizontalDistance();
        Vec3 to = feet(age).add(way.scale(Math.max(far + 0.8, 3.0)));
        to = new Vec3(to.x, ground.at(to.x, to.z), to.z);
        Entity mob = level.getEntity(target);
        there = mob == null || level.noCollision(mob, mob.getBoundingBox().move(to.subtract(centre)).contract(0.1, 0.0, 0.1).move(0.0, 0.05, 0.0)) ? to : centre;
        double long_ = Mth.clamp(grip, 0.9f, 2.4f);
        double high = upright ? Mth.clamp(0.52 * long_ * DEEP, 0.35, 0.92 * BREAST * tall) : 0.95 * BREAST * tall;
        leans = Math.acos(high / (BREAST * tall));
        Vec3 breast = leaning(there, leans).place(0.0, BREAST * tall, 0.0);
        Vec3 points = way.scale(LEVEL).add(DOWN.scale(DEEP));
        Vec3 point = breast.add(points.scale(high / DEEP + 0.22));
        stuck = Lie.of(point.subtract(points.scale(grip)), points, way.scale(-DEEP).add(DOWN.scale(LEVEL)));
    }

    @Override
    void body(Frame f, Lie lie) {
        limp(f, lie, smooth(ramp(f.age(), HIT, STICKS + 4.0f)), true);
    }

    @Override
    void light(Frame f) {
        float age = f.age();
        if (thrown == null || stuck == null || age < THROWN - 0.4f) {
            return;
        }
        if (age < STICKS + 4.0f) {
            // Its way through the air.
            float t = ramp(age, THROWN, HIT + 1.0f);
            Vec3 a = thrown.at().subtract(f.eye());
            Vec3 b = a.lerp(stuck.at().subtract(f.eye()), t);
            float strong = 0.9f * (1.0f - ramp(age, HIT, STICKS + 4.0f));
            Lights.shadeLine(f.buffers(), f.pose(), b, a, 0.12, 0x0A0A12, 0.5f * strong);
            Lights.line(f.buffers(), f.pose(), Lights.STREAK, b, a, 0.05, WeaponShape.hot(colour, 1.2f * strong));
        }
        if (age < PULL) {
            loose(f, thrown.towards(stuck, ramp(age, THROWN - 0.4f, STICKS - 1.0f)));
        } else if (age < OUT + 0.5f) {
            Lie hand = hand(OUT + 0.5f);
            float t = ramp(age, PULL, OUT + 0.5f);
            loose(f, stuck.towards(hand, t * t));
        }
    }

    @Override
    int[] strokes() {
        return new int[] {THROWN - 2, OUT - 2};
    }

    @Override
    float kick(float now) {
        return push(now, HIT, 1.2f, 6.0f) + push(now, OUT, 0.9f, 5.0f);
    }

    @Override
    float[] lookingAhead() {
        return new float[] {7.0f, 24.0f, 40.0f};
    }

    @Override
    UltimateCamera.Shot shot(float now, Vec3 feet, int side) {
        if (!upright) {
            return broad(feet, side);
        }
        Vec3 right = across.scale(side);
        Vec3 behind = feet.add(way.scale(-2.1)).add(right.scale(1.75)).add(0.0, 1.20, 0.0);
        Vec3 behindTo = feet.add(way.scale(2.2)).add(0.0, 1.15, 0.0);
        // Beside it, low: it hangs there at one side of the picture, and they come into it from the other.
        Vec3 at = there == null ? centre : there;
        double creep = smooth(ramp(now, 16, PULL));
        Vec3 aside = at.add(right.scale(2.85 - 0.45 * creep)).add(way.scale(0.35)).add(0.0, 0.70, 0.0);
        Vec3 asideTo = at.lerp(feet, 0.45).add(way.scale(0.25)).add(0.0, 0.98, 0.0);
        float t = smooth(ramp(now, 13.0f, 20.0f));
        return new UltimateCamera.Shot(behind.lerp(aside, t).add(right.scale(1.1 * Math.sin(Math.PI * t))), behindTo.lerp(asideTo, t));
    }
}
