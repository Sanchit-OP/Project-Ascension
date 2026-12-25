package com.ascension.combat.client.ultimate;

import com.ascension.combat.client.spectacle.SpectacleClient;
import com.ascension.combat.client.weapon.WeaponShape;
import com.ascension.combat.internal.finisher.FinishStyle;
import com.ascension.combat.internal.spectacle.SpectacleContent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Axes. Its leg is hooked away and it goes down on its face; a foot on its back, the axe goes up slowly, and comes down. It stands there until they take it again. */
final class Headsman extends ByHand {

    private static final int TRIPS = 8;
    private static final int DOWN_AT = 12;
    private static final int CHOP = 30;
    private static final int LETS_GO = 34;
    private static final int TAKES = 47;

    private Vec3 block = Vec3.ZERO;
    private @Nullable Lie stands;
    private Slabs slabs;

    Headsman(int caster, Entity mob, boolean mine, float amount, WeaponShape shape, ItemStack weapon, Vec3 from, Vec3 look, int path) {
        super(FinishStyle.HEADSMAN, caster, mob, mine, amount, shape, weapon, from, look, path);
    }

    private Vec3 aim() {
        Vec3 at = feet(age + 1).add(way.scale(0.60 + 0.37 * grip));
        return new Vec3(at.x, ground.at(at.x, at.z), at.z);
    }

    @Override
    @Nullable Lie lies(float now) {
        if (now < TRIPS || ground == null) {
            return null;
        }
        Vec3 floor = block.add(0.0, thick(), 0.0);
        Lie down = upright ? Lie.of(floor.add(way.scale(-neck)), way, DOWN) : rolledOver(floor, 0.45);
        return falling(standing(centre), down, now, TRIPS, DOWN_AT);
    }

    @Override
    void happens(ClientLevel level) {
        if (age <= DOWN_AT) {
            block = aim();
        }
        if (mine) {
            face(level);
        }
        if (age < TRIPS) {
            walk(level, centre.add(way.scale(-1.15 - 0.3 * wide)), 0.32);
        }
        if (age == 6) {
            SpectacleClient.play(level, centre, SpectacleContent.FINISH_TRIP.get(), 1.0f, 1.0f); // it meets the ground at tick 12
        } else if (age == DOWN_AT) {
            puffs(level, block.add(way.scale(-0.5)), 9, 0.09, 1.0f);
            Slabs.crumbs(level, new Ground(level, block, 1.0), 0.1f, 0.7f, count(6), 0.1, random);
        } else if (age == CHOP) {
            SpectacleClient.play(level, block, SpectacleContent.FINISH_CHOP.get(), 1.2f, 1.0f);
            Ground near = new Ground(level, block, 1.6);
            slabs = new Slabs(level, near, 6, 0.30f, 0.65f, 0.36f, random);
            Slabs.crumbs(level, near, 0.1f, 0.6f, count(16), 0.16, random);
            puffs(level, block, 6, 0.07, 0.8f);
            for (int i = 0; i < count(10); i++) {
                sparks.add(block.add(0.0, 0.1, 0.0), new Vec3(random.nextGaussian() * 0.12, 0.08 + 0.14 * random.nextDouble(), random.nextGaussian() * 0.12), 6 + random.nextInt(6), 0.025f, 0xFFC070, 0.04f);
            }
            if (bleeds) {
                Blood.spill(block.add(0.0, 0.2, 0.0), way.scale(0.10).add(across.scale(0.05)), 0.07, count(26));
                Blood.spill(block.add(0.0, 0.2, 0.0), way.scale(-0.02).add(0.0, 0.10, 0.0), 0.05, count(10));
            }
        } else if (age == LETS_GO) {
            stands = inHand(LETS_GO - 1.1f);
        }
    }

    @Override
    void body(Frame f, Lie lie) {
        float t = smooth(ramp(f.age(), TRIPS, DOWN_AT + 1.0f));
        if (f.age() < CHOP || !upright) {
            limp(f, lie, t, true);
            return;
        }
        limp(f, lie, t, false);
        // Its head rolls a little way off, to the far side of it, and lies still.
        float after = f.age() - CHOP;
        double far = 0.42 * tall * (1.0 - Math.exp(-after / 4.5));
        Vec3 to = way.scale(0.90).add(across.scale(leftHanded ? 0.50 : -0.50));
        double half = 0.115 * tall;
        Vec3 middle = lie.place(0.0, head, 0.0);
        Vec3 there = middle.add(to.scale(far));
        double hop = 0.35 * Math.max(0.0, Math.sin(Math.PI * ramp(after, 0.0f, 5.0f)));
        there = new Vec3(there.x, ground.at(there.x, there.z) + half + hop - sunk, there.z);
        head(f, lie.rolled(new Vec3(0.0, head, 0.0), there, UP.cross(to).normalize(), (float) (far / half)));
    }

    @Override
    void light(Frame f) {
        float age = f.age();
        if (age > 6.6f && age < 11.0f) {
            edge(f, Math.max(6.6f, age - 1.8f), Math.min(age, 9.0f), 0.6f * (1.0f - ramp(age, 9.0f, 11.0f)), ramp(age, 9.0f, 10.0f));
        } else if (age > 27.8f && age < CHOP + 3.0f) {
            edge(f, Math.max(27.8f, age - 1.5f), Math.min(age, CHOP), 1.0f - ramp(age, CHOP - 0.5f, CHOP + 1.5f), ramp(age, CHOP, CHOP + 1.0f));
        }
        if (slabs != null) {
            slabs.draw(f.buffers(), f.pose(), f.eye(), age - CHOP, ramp(age, length() - 6.0f, length()));
        }
        if (age >= LETS_GO && age < TAKES) {
            loose(f, stands);
        }
    }

    /** Only the axe's own edge leaves light, far out on its shaft. */
    private void edge(Frame f, float from, float to, float strength, float settled) {
        sweep(f, this::held, from, to, 0.80, 1.06, colour, strength, settled);
    }

    @Override
    int[] strokes() {
        return new int[] {TRIPS - 2, CHOP - 3};
    }

    @Override
    float kick(float now) {
        return push(now, DOWN_AT, 0.5f, 5.0f) + push(now, CHOP, 1.9f, 7.0f);
    }

    @Override
    float[] lookingAhead() {
        return new float[] {5.0f, 22.0f, 40.0f};
    }

    @Override
    UltimateCamera.Shot shot(float now, Vec3 feet, int side) {
        if (!upright) {
            return broad(feet, side);
        }
        Vec3 right = across.scale(side);
        // From the side, for the leg; then lower and a little before them, so that the axe goes up against the sky.
        Vec3 aside = feet.add(right.scale(2.7)).add(way.scale(0.1)).add(0.0, 1.15, 0.0);
        Vec3 asideTo = feet.add(way.scale(0.75)).add(0.0, 0.75, 0.0);
        double creep = smooth(ramp(now, 14, CHOP));
        Vec3 low = feet.add(way.scale(1.45)).add(right.scale(2.45 - 0.25 * creep)).add(0.0, 0.55, 0.0);
        Vec3 lowTo = feet.add(way.scale(0.42)).add(0.0, 1.27, 0.0);
        float t = smooth(ramp(now, 10.0f, 18.0f));
        return new UltimateCamera.Shot(aside.lerp(low, t), asideTo.lerp(lowTo, t));
    }
}
