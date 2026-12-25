package com.ascension.combat.client.ultimate;

import com.ascension.combat.client.body.Bodies;
import com.ascension.combat.client.spectacle.Likeness;
import com.ascension.combat.client.spectacle.SpectacleClient;
import com.ascension.combat.client.weapon.WeaponShape;
import com.ascension.combat.internal.finisher.FinishStyle;
import com.ascension.combat.internal.spectacle.SpectacleContent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Sickles. Low past it with one cut, and the blade held out flat while it drips. It walks three more steps before it comes apart. */
final class ThreeSteps extends ByHand {

    private static final int APART = 33;
    /** The cut goes through it at this height, and slants. */
    private static final double WAIST = 0.60;
    private static final double SLANT = Math.toRadians(17.0);

    /** When the edge meets it: others see the step a few ticks after it is made. */
    private final int cuts;
    private Vec3 heart = Vec3.ZERO;

    ThreeSteps(int caster, Entity mob, boolean mine, float amount, WeaponShape shape, ItemStack weapon, Vec3 from, Vec3 look, int path) {
        super(FinishStyle.THREE_STEPS, caster, mob, mine, amount, shape, weapon, from, look, path);
        this.cuts = mine ? 9 : 11;
    }

    @Override
    Bodies.Act act(float now, float around) {
        return super.act(mine || now < 7.0f ? now : now < 11.0f ? 7.0f + 0.5f * (now - 7.0f) : Math.max(now - 2.0f, Math.min(now, 9.0f + 1.25f * (now - 11.0f))), around);
    }

    @Override
    @Nullable Lie lies(float now) {
        return now < APART ? null : standing(centre);
    }

    @Override
    void happens(ClientLevel level) {
        if (mine) {
            face(level);
        }
        heart = centre.add(0.0, WAIST * tall, 0.0);
        if (age == cuts) {
            SpectacleClient.play(level, heart, SpectacleContent.FINISH_LOW_CUT.get(), 1.0f, 1.0f);
            if (bleeds) {
                Blood.spill(heart, across.scale(0.12).add(way.scale(0.08)), 0.03, count(9));
            }
        } else if (age > 13 && age < APART && age % 3 == 0 && bleeds) {
            Bodies.Held held = held(age);
            if (held != null) {
                Blood.spill(held.point().lerp(held.grip(), 0.05 + 0.3 * random.nextDouble()), Vec3.ZERO, 0.004, 1);
            }
        } else if (age == APART) {
            SpectacleClient.play(level, heart, SpectacleContent.FINISH_HALVES.get(), 1.1f, 1.0f);
            if (bleeds) {
                Blood.spill(heart, new Vec3(0.0, 0.10, 0.0), 0.08, count(34));
            }
        } else if (age == APART + 8) {
            puffs(level, centre, 9, 0.09, 1.0f);
        }
    }

    @Override
    void body(Frame f, Lie lie) {
        float after = f.age() - APART;
        float c = (float) Math.cos(SLANT);
        float s = (float) Math.sin(SLANT);
        float high = (float) (WAIST * tall) * c;
        // Its upper half slides down along the cut, tips and lies beside it; its legs stand a moment longer, and go down on their knees and over.
        double slid = 0.55 * wide * Math.pow(ramp(after, 0.0f, 3.5f), 2.0);
        double half = 0.5 * (WAIST + 1.0) * tall;
        Vec3 own = new Vec3(0.0, half, 0.0);
        Vec3 beside = lie.way(-c, -s, 0.0);
        Vec3 middle = lie.place(0.0, half, 0.0).add(beside.scale(slid));
        float drop = ramp(after, 2.5f, 8.0f);
        double floor = centre.y + 0.10 * tall - sunk;
        Vec3 to = new Vec3(middle.x + beside.x * 0.45 * drop, middle.y + (floor - middle.y) * drop * drop, middle.z + beside.z * 0.45 * drop);
        part(f, lie.rolled(own, to, lie.way(0.0, 0.0, 1.0), (float) (0.10 * ramp(after, 0.0f, 3.5f) + 1.45 * drop * drop)), new Likeness.Side(s, c, 0.0f, high));
        Lie knees = Lie.of(lie.at().add(0.0, thick(), 0.0), lie.way(0.0, 0.0, 1.0), DOWN);
        part(f, falling(lie, knees, after, 5.0f, 12.0f), new Likeness.Side(-s, -c, 0.0f, -high));
    }

    @Override
    void light(Frame f) {
        float age = f.age();
        float start = cuts - 0.7f;
        if (age > start && age < cuts + 5.0f) {
            sweep(f, Math.max(start, age - 3.0f), Math.min(age, cuts + 1.6f), colour, 1.2f * (1.0f - ramp(age, cuts + 1.6f, cuts + 5.0f)), ramp(age, cuts + 1.6f, cuts + 2.6f));
        }
        // The line it does not know of; it shows when it opens.
        float line = ramp(age, cuts, cuts + 0.7f) * (1.0f - ramp(age, APART + 2.0f, APART + 6.0f));
        if (line > 0.0f) {
            Vec3 at = centre(f.partial()).add(0.0, WAIST * tall, 0.0).subtract(f.eye());
            Vec3 toEye = at.scale(-1.0).multiply(1.0, 0.0, 1.0).normalize();
            Vec3 aside = new Vec3(-toEye.z, 0.0, toEye.x);
            float open = ramp(age, APART - 0.5f, APART + 1.0f);
            float strong = 0.18f + 0.8f * (1.0f - ramp(age, cuts + 0.7f, cuts + 4.0f)) + 0.9f * open;
            double lean = Math.signum(aside.dot(across)) * Math.sin(SLANT);
            Vec3 along = aside.scale(Math.cos(SLANT)).add(0.0, lean, 0.0).scale(Math.min(wide, 1.0f) * (0.85 + 0.8 * open));
            at = at.add(toEye.scale(wide * 0.62));
            Lights.shade(f.buffers(), f.pose(), Lights.SLASH_SHADE, at, along, new Vec3(0.0, 0.08 + 0.14 * open, 0.0), 0x060508, 0.8f * line);
            Lights.sheet(f.buffers(), f.pose(), Lights.SLASH, at, along, new Vec3(0.0, 0.045 + 0.11 * open, 0.0), WeaponShape.hot(colour, strong * line));
        }
    }

    @Override
    int[] strokes() {
        return new int[] {cuts - 2};
    }

    @Override
    float kick(float now) {
        return push(now, cuts, 0.8f, 5.0f) + push(now, APART, 0.5f, 5.0f);
    }

    @Override
    float[] lookingAhead() {
        return new float[] {5.0f, 22.0f, 34.0f};
    }

    @Override
    UltimateCamera.Shot shot(float now, Vec3 feet, int side) {
        // Always on the side of the free hand: the blade goes through it on the other. Then half before them: the blade held out, their face, and behind their
        // back the mob, which walks away from them, are side by side.
        Vec3 free = across.scale(leftHanded ? 1.0 : -1.0);
        Vec3 mid = feet.lerp(centre, 0.5);
        Vec3 aside = mid.add(free.scale(2.8)).add(way.scale(-0.3)).add(0.0, 0.85, 0.0);
        Vec3 asideTo = mid.add(0.0, 0.85, 0.0);
        double creep = smooth(ramp(now, 16, APART));
        Vec3 front = feet.add(way.scale(1.70 - 0.15 * creep)).add(free.scale(2.25 - 0.15 * creep)).add(0.0, 0.95, 0.0);
        Vec3 frontTo = feet.add(way.scale(-0.95)).add(free.scale(-0.25)).add(0.0, 1.08, 0.0);
        float t = smooth(ramp(now, 10.0f, 17.0f));
        return new UltimateCamera.Shot(aside.lerp(front, t), asideTo.lerp(frontTo, t), 1.0f - 0.16f * t);
    }
}
