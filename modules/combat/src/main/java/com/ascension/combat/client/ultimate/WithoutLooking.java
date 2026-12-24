package com.ascension.combat.client.ultimate;

import com.ascension.combat.client.spectacle.SpectacleClient;
import com.ascension.combat.client.weapon.WeaponShape;
import com.ascension.combat.internal.finisher.FinishStyle;
import com.ascension.combat.internal.spectacle.SpectacleContent;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

/** Bows. Straight up into the sky; they turn round and walk. Three steps later the arrow comes down through it behind them, and they do not look. */
final class WithoutLooking extends ByHand {

    private static final int LOOSED = 11;
    /** Half way round: from here on they face the other way (and so does the motion). */
    private static final int TURNED = 15;
    private static final int LANDS = 36;
    private static final int TIPS = 37;
    private static final int DOWN_AT = 43;
    private static final ItemStack ARROW = new ItemStack(Items.ARROW);
    /** From how an arrow lies in its picture to one that points down. */
    private static final Quaternionf POINTS_DOWN = new Quaternionf().rotationTo(0.70710677f, 0.70710677f, 0.0f, 0.0f, -1.0f, 0.0f);

    private Vec3 bow = Vec3.ZERO;
    private Slabs slabs;

    WithoutLooking(int caster, Entity mob, boolean mine, float amount, WeaponShape shape, ItemStack weapon, Vec3 from, Vec3 look, int path) {
        super(FinishStyle.WITHOUT_LOOKING, caster, mob, mine, amount, shape, weapon, from, look, path);
    }

    @Override
    int length() {
        return LANDS + 28;
    }

    @Override
    Vec3 facing() {
        return age < TURNED ? way : way.scale(-1.0);
    }

    @Override
    @Nullable Lie lies(float now) {
        if (now < LANDS) {
            return null;
        }
        Lie stood = standing(centre.add(0.0, -0.05 * tall * ramp(now, LANDS, LANDS + 1.5f), 0.0));
        Vec3 floor = centre.add(0.0, thick(), 0.0);
        // It falls the way it looked: after them.
        Lie down = upright ? Lie.of(floor, way.scale(-1.0), DOWN) : Lie.of(floor.add(across.scale(-0.5 * tall)), across, way.scale(-1.0));
        return falling(stood, down, now, TIPS, DOWN_AT);
    }

    @Override
    void happens(ClientLevel level) {
        if (age < 7 && mine) {
            look(level, way, 0.45f);
        } else if (age >= 12 && age < 22) {
            look(level, way.scale(-1.0), 0.40f);
        }
        if (age >= 17 && age < style.length - 2) {
            walk(level, from.add(way.scale(-3.4)), 0.105);
        }
        Vec3 heart = centre.add(0.0, 0.6 * tall, 0.0);
        if (age == LOOSED) {
            bow = feet(age).add(0.0, 2.1, 0.0).add(way.scale(0.1));
            SpectacleClient.play(level, bow, SpectacleContent.FINISH_LOOSE.get(), 1.0f, 1.0f);
            for (int i = 0; i < count(8); i++) {
                sparks.add(bow, new Vec3(random.nextGaussian() * 0.04, 0.10 + 0.25 * random.nextDouble(), random.nextGaussian() * 0.04), 7 + random.nextInt(6), 0.025f, colour, 0.02f);
            }
        } else if (age == LANDS - 4) {
            SpectacleClient.play(level, heart, SpectacleContent.FINISH_PIERCE.get(), 1.2f, 1.0f); // the arrow is there a fifth of a second into it
        } else if (age == LANDS) {
            Ground near = new Ground(level, centre, 2.0);
            slabs = new Slabs(level, near, 9, 0.45f * wide, 0.55f + 0.75f * wide, 0.46f, random);
            Slabs.crumbs(level, near, 0.1f, 0.9f, count(30), 0.22, random);
            puffs(level, centre, 12, 0.13, 1.2f);
            for (int i = 0; i < count(24); i++) {
                sparks.add(centre.add(0.0, tall, 0.0), new Vec3(random.nextGaussian() * 0.12, 0.05 + 0.20 * random.nextDouble(), random.nextGaussian() * 0.12), 7 + random.nextInt(7), 0.032f, colour, 0.03f);
            }
            if (bleeds) {
                Blood.spill(centre.add(0.0, 0.75 * tall, 0.0), new Vec3(0.0, 0.06, 0.0), 0.10, count(26));
                Blood.spill(centre.add(0.0, 0.3 * tall, 0.0), new Vec3(0.0, -0.10, 0.0), 0.06, count(12));
            }
        } else if (age == DOWN_AT) {
            puffs(level, centre.add(way.scale(-0.5 * tall)), 8, 0.08, 0.9f);
        }
    }

    @Override
    void body(Frame f, Lie lie) {
        limp(f, lie, smooth(ramp(f.age(), LANDS + 1.0f, LANDS + 5.0f)), true);
    }

    @Override
    void light(Frame f) {
        float age = f.age();
        Vec3 eye = f.eye();
        if (age < LOOSED && age > 5.0f) {
            // Drawn: a glint gathers at its head.
            Vec3 hand = feet(age).add(0.0, 2.35, 0.0).add(way.scale(0.1)).subtract(eye);
            float bright = smooth(ramp(age, 5.0f, 10.0f));
            Lights.facing(f.buffers(), f.pose(), f.camera(), Lights.STAR, hand.scale(0.985), 0.38f * bright, age * 0.05f, WeaponShape.hot(colour, 1.1f * bright));
        }
        float up = age - LOOSED;
        if (up >= 0.0f && up < 7.0f) {
            streak(f, bow.y + 7.0 * up, 5.0f, bow, 1.0f - ramp(up, 2.0f, 7.0f), 0.05);
        }
        float left = LANDS - age;
        if (left < 3.0f && age < LANDS + 10.0f) {
            float over = Math.max(0.0f, left);
            streak(f, centre.y + 0.4 + 11.0 * over + 15.0, 15.0f, centre, 1.0f - ramp(age, LANDS + 2.0f, LANDS + 10.0f), 0.17);
        }
        if (slabs != null) {
            slabs.draw(f.buffers(), f.pose(), eye, age - LANDS, ramp(age, length() - 6.0f, length()));
            float after = age - LANDS;
            if (after < 7.0f) {
                Vec3 at = centre.add(0.0, 0.10, 0.0).subtract(eye);
                float ring = 0.6f + 2.0f * smooth(ramp(after, -1.0f, 5.0f));
                Lights.sheet(f.buffers(), f.pose(), Lights.SHOCK, at, new Vec3(ring, 0.0, 0.0), new Vec3(0.0, 0.0, ring), Lights.faint(colour, 0.8f * (1.0f - ramp(after, 1.0f, 7.0f))));
            }
        }
        if (age >= LANDS - 1.5f && age < length()) {
            float gone = ramp(age, length() - 4.0f, length());
            arrow(f, centre.add(0.0, 0.42 + 11.0 * Math.max(0.0f, left) - gone, 0.0));
        }
    }

    /** What an arrow leaves in the air: from its tail down along its way, by day dark at the rim. */
    private void streak(Frame f, double top, float far, Vec3 at, float strong, double width) {
        if (strong <= 0.02f) {
            return;
        }
        Vec3 a = new Vec3(at.x, top, at.z).subtract(f.eye());
        Vec3 b = a.add(0.0, -far, 0.0);
        Lights.shadeLine(f.buffers(), f.pose(), a, b, width * 2.2, 0x0A0A12, 0.55f * strong);
        Lights.line(f.buffers(), f.pose(), Lights.STREAK, a, b, width, WeaponShape.hot(colour, 1.3f * strong));
    }

    private static void arrow(Frame f, Vec3 middle) {
        Vec3 at = middle.subtract(f.eye());
        for (int i = 0; i < 2; i++) {
            PoseStack stack = new PoseStack();
            stack.last().pose().set(f.pose().pose());
            stack.last().normal().set(f.pose().normal());
            stack.translate(at.x, at.y, at.z);
            stack.mulPose(new Quaternionf().rotationXYZ(0.10f, 0.4f + i * 1.5707964f, 0.05f));
            stack.mulPose(POINTS_DOWN);
            Minecraft.getInstance().getItemRenderer().renderStatic(null, ARROW, ItemDisplayContext.NONE, false, stack, f.buffers(), f.level(), light(f.level(), middle, 0.2f), OverlayTexture.NO_OVERLAY, 0);
        }
    }

    @Override
    float kick(float now) {
        return push(now, LOOSED, 0.7f, 5.0f) + push(now, LANDS, 1.0f, 6.0f);
    }

    @Override
    float[] lookingAhead() {
        return new float[] {7.0f, 26.0f, 40.0f};
    }

    @Override
    UltimateCamera.Shot shot(float now, Vec3 feet, int side) {
        Vec3 right = across.scale(side);
        // Low beside them, looking up along the bow; then far before them through a long lens, so that the mob stands large behind their shoulder.
        Vec3 low = feet.add(way.scale(0.9)).add(right.scale(1.75)).add(0.0, 0.55, 0.0);
        Vec3 lowTo = feet.add(0.0, 1.95, 0.0);
        Vec3 ahead = feet.add(way.scale(-4.6 + 0.5 * ramp(now, 19, 47))).add(right.scale(1.75)).add(0.0, 0.70, 0.0);
        Vec3 aheadTo = feet.add(way.scale(1.9)).add(0.0, 1.12, 0.0);
        float t = smooth(ramp(now, 11.5f, 19.0f));
        // Round them, not through them.
        return new UltimateCamera.Shot(low.lerp(ahead, t).add(right.scale(0.9 * Math.sin(Math.PI * t))), lowTo.lerp(aheadTo, t), 1.0f - 0.52f * t);
    }
}
