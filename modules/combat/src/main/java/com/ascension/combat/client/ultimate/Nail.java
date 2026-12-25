package com.ascension.combat.client.ultimate;

import com.ascension.combat.client.body.Bodies;
import com.ascension.combat.client.spectacle.SpectacleClient;
import com.ascension.combat.client.weapon.WeaponShape;
import com.ascension.combat.internal.finisher.FinishStyle;
import com.ascension.combat.internal.spectacle.SpectacleContent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Maces. Its legs are swept away and it lies on its back; a foot on it, the mace held out over it in one hand. Then the hand opens. */
final class Nail extends ByHand {

    private static final int SWEPT = 8;
    private static final int DOWN_AT = 12;
    private static final int OPENS = 27;
    private static final int LANDS = 31;
    private static final int TAKES = 44;

    private Vec3 under = Vec3.ZERO;
    private @Nullable Lie falls;
    private @Nullable Lie stuck;
    private Slabs slabs;

    Nail(int caster, Entity mob, boolean mine, float amount, WeaponShape shape, ItemStack weapon, Vec3 from, Vec3 look, int path) {
        super(FinishStyle.NAIL, caster, mob, mine, amount, shape, weapon, from, look, path);
    }

    /** Under the hand that will let it go. */
    private Vec3 aim() {
        Bodies.Held held = Bodies.held(act(OPENS, 0.0f), way, leftHanded);
        Vec3 at = feet(age + 1).add(held == null ? way.scale(0.7) : held.grip());
        return new Vec3(at.x, ground.at(at.x, at.z), at.z);
    }

    @Override
    @Nullable Lie lies(float now) {
        if (now < SWEPT || ground == null) {
            return null;
        }
        Vec3 floor = under.add(0.0, thick(), 0.0);
        Lie down = upright ? Lie.of(floor.add(way.scale(-head)), way, UP) : rolledOver(floor, 0.75);
        Lie lie = falling(standing(centre), down, now, SWEPT, DOWN_AT);
        return now < LANDS ? lie : lie.moved(UP.scale(0.12 * Math.sin(Math.PI * ramp(now, LANDS, LANDS + 6))));
    }

    @Override
    void happens(ClientLevel level) {
        if (age <= DOWN_AT) {
            under = aim();
        }
        if (mine) {
            face(level);
        }
        if (age < SWEPT + 2) {
            walk(level, centre.add(way.scale(-0.85 - 0.3 * wide)), 0.30);
        }
        if (age == 6) {
            SpectacleClient.play(level, centre, SpectacleContent.FINISH_TRIP.get(), 1.0f, 0.94f);
        } else if (age == DOWN_AT) {
            puffs(level, under.add(way.scale(-0.7)), 9, 0.09, 1.0f);
            Slabs.crumbs(level, new Ground(level, under, 1.0), 0.1f, 0.7f, count(6), 0.1, random);
        } else if (age == OPENS) {
            falls = inHand(OPENS);
            stuck = inHand(TAKES);
        } else if (age == LANDS) {
            SpectacleClient.play(level, under, SpectacleContent.FINISH_NAIL.get(), 1.3f, 1.0f);
            Ground near = new Ground(level, under, 2.4);
            slabs = new Slabs(level, near, 10, 0.35f, 1.15f, 0.50f, random);
            Slabs.crumbs(level, near, 0.1f, 1.1f, count(34), 0.20, random);
            puffs(level, under, 12, 0.13, 1.3f);
            if (bleeds) {
                Blood.spill(under.add(0.0, 0.2, 0.0), new Vec3(0.0, 0.05, 0.0), 0.13, count(34));
            }
        }
    }

    @Override
    void body(Frame f, Lie lie) {
        // Its head is under the mace, in the end.
        limp(f, lie, smooth(ramp(f.age(), SWEPT, DOWN_AT + 2.0f)), f.age() < LANDS || !upright);
    }

    @Override
    void light(Frame f) {
        float age = f.age();
        if (slabs != null) {
            slabs.draw(f.buffers(), f.pose(), f.eye(), age - LANDS, ramp(age, length() - 6.0f, length()));
            float after = age - LANDS;
            if (after < 8.0f) {
                Vec3 at = under.add(0.0, 0.10, 0.0).subtract(f.eye());
                float ring = 0.5f + 2.1f * smooth(ramp(after, -1.0f, 6.0f));
                Lights.sheet(f.buffers(), f.pose(), Lights.SHOCK, at, new Vec3(ring, 0.0, 0.0), new Vec3(0.0, 0.0, ring), Lights.faint(colour, 0.8f * (1.0f - ramp(after, 1.0f, 8.0f))));
            }
        }
        if (age >= OPENS && age < TAKES && falls != null && stuck != null) {
            float t = ramp(age, OPENS, LANDS);
            loose(f, falls.towards(stuck, t * t));
        }
    }

    @Override
    int[] strokes() {
        return new int[] {SWEPT - 2, LANDS - 3};
    }

    @Override
    float kick(float now) {
        return push(now, DOWN_AT, 0.5f, 5.0f) + push(now, LANDS, 2.0f, 8.0f);
    }

    @Override
    float[] lookingAhead() {
        return new float[] {5.0f, 22.0f, 38.0f};
    }

    @Override
    UltimateCamera.Shot shot(float now, Vec3 feet, int side) {
        if (!upright) {
            return broad(feet, side);
        }
        Vec3 right = across.scale(side);
        Vec3 aside = feet.add(right.scale(2.6)).add(way.scale(-0.5)).add(0.0, 1.25, 0.0);
        Vec3 asideTo = feet.add(way.scale(0.7)).add(0.0, 0.8, 0.0);
        // From beside its head: the arm, the mace under it and what lies there are one line.
        double creep = smooth(ramp(now, 14, OPENS));
        Vec3 low = feet.add(way.scale(1.45)).add(right.scale(2.20 - 0.25 * creep)).add(0.0, 0.55, 0.0);
        Vec3 lowTo = feet.add(way.scale(0.42)).add(0.0, 0.96, 0.0);
        float t = smooth(ramp(now, 9.0f, 17.0f));
        return new UltimateCamera.Shot(aside.lerp(low, t), asideTo.lerp(lowTo, t));
    }
}
