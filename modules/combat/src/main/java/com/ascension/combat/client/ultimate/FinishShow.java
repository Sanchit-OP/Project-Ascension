package com.ascension.combat.client.ultimate;

import com.ascension.combat.client.body.Bodies;
import com.ascension.combat.client.rune.RuneKit;
import com.ascension.combat.api.rune.RunePath;
import com.ascension.combat.client.spectacle.SpectacleClient;
import com.ascension.combat.client.weapon.WeaponShape;
import com.ascension.combat.internal.finisher.FinishStyle;
import com.ascension.combat.internal.spectacle.SpectacleContent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Somebody finishes a mob (docs/progression/combat-spectacle.md section 5), with a sword or from afar; the others are {@link ByHand}. By hand: they straighten up with the blade before their face, light runs along it,
 * then one step through the mob with the cut; a thin line of light stays on it, and only when they have stood up again and shaken off the blade, without
 * looking round, does it fall. From afar it is unmade: lifted, light opening along its joints, and then in pieces that go out one at a time.
 */
final class FinishShow extends Show {

    private static final ResourceLocation SWORD = Bodies.Act.named("finish_sword");
    /** When it comes apart, unmade from afar. */
    private static final int KILL = FinishStyle.UNMAKE.kill;
    /** The tick in which the blade is shaken off, and it dies: the server says so a tick later, since a blow is seen as soon as its news is here. */
    private static final int FALLS = FinishStyle.SWORD.kill - 1;
    private static final int LENGTH = 46;
    private static final int PIECES = 11;

    /** One piece of an unmade mob. */
    private record Piece(Vec3 from, Vec3 speed, float size, float turn, float goes) {
    }

    private final FinishStyle style;
    private final int colour;
    private final float wide;
    private final float tall;
    private final Piece[] pieces = new Piece[PIECES];
    private final boolean bleeds;
    /**
     * By hand: when the edge starts to move, when it meets the mob, and when it has passed. The game shows another player's steps a few ticks after they are
     * made, so for them it swings later, or the cut would be over before they are there.
     */
    private final float swing;
    private final int cuts;
    private final float swung;
    private boolean dead;

    FinishShow(int caster, Entity mob, boolean mine, float amount, WeaponShape shape, Vec3 from, Vec3 look, FinishStyle style, int path) {
        super(caster, mob.getId(), mine, amount, shape, from, mob.position(), look);
        this.style = style;
        this.colour = path < 0 || path >= RunePath.values().length ? 0xDCE4F0 : RuneKit.ramp(RunePath.values()[path], 2) & 0xFFFFFF;
        this.wide = mob.getBbWidth();
        this.tall = mob.getBbHeight();
        this.bleeds = Blood.has(mob);
        this.swing = mine ? 17.5f : 18.5f;
        this.cuts = mine ? 18 : 20;
        this.swung = mine ? 20.0f : 22.3f;
        for (int i = 0; i < PIECES; i++) {
            double turn = random.nextDouble() * 2.0 * Math.PI;
            double high = tall * (0.08 + 0.86 * (i + random.nextDouble() * 0.6) / PIECES);
            Vec3 out = new Vec3(Math.cos(turn), 0.0, Math.sin(turn));
            pieces[i] = new Piece(out.scale(wide * 0.28).add(0.0, high, 0.0), out.scale(0.03 + 0.05 * random.nextDouble()).add(0.0, 0.015 + 0.045 * high / tall, 0.0),
                    0.17f + 0.13f * random.nextFloat() * tall / 1.9f, (float) turn, 3.0f + 1.7f * i);
        }
    }

    @Override
    int length() {
        return LENGTH;
    }

    /** As the server has it. */
    @Override
    boolean holds() {
        return age < style.length;
    }

    @Override
    ResourceLocation motion() {
        return style == FinishStyle.UNMAKE ? null : SWORD;
    }

    @Override
    Bodies.Act act(float now, float around) {
        float time = now;
        if (!mine && now > 16.5f && now < 31.0f) {
            time = now < 21.5f ? 16.5f + 0.5f * (now - 16.5f) : 19.0f + (now - 21.5f) * 12.0f / 9.5f;
        }
        return super.act(time, around);
    }

    @Override
    boolean hasShot() {
        return style != FinishStyle.UNMAKE && age < style.length - 2;
    }

    boolean lifts(int entity) {
        return style == FinishStyle.UNMAKE && entity == target && age < KILL + 1;
    }

    /** Once it has come apart there is no body left to fall over. */
    @Override
    boolean hides(int entity, float partial) {
        return style == FinishStyle.UNMAKE && entity == target && dead;
    }

    float lift(float partial) {
        return 0.55f * smooth(ramp(age + partial, 1.0f, KILL - 3.0f));
    }

    @Override
    void tick(ClientLevel level) {
        if (style == FinishStyle.UNMAKE) {
            tickUnmake(level);
        } else {
            tickCut(level);
        }
    }

    private void tickCut(ClientLevel level) {
        if (age < FALLS) {
            follow(level);
        } else {
            before = centre;
        }
        Vec3 heart = heart(1.0f);
        if (mine && age < 6 && level.getEntity(caster) instanceof LivingEntity self) {
            float to = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
            self.setYRot(self.getYRot() + Mth.wrapDegrees(to - self.getYRot()) * 0.5f);
            self.setXRot(self.getXRot() * 0.5f);
        }
        if (age == 1) {
            SpectacleClient.play(level, heart, SpectacleContent.FINISH_GRAB.get(), 1.0f, 1.0f);
        } else if (age == cuts) {
            SpectacleClient.play(level, heart, SpectacleContent.FINISH_THRUST.get(), 1.0f, 1.0f);
            for (int i = 0; i < count(16); i++) {
                sparks.add(heart, across.scale(0.10 + 0.20 * random.nextDouble()).add(random.nextGaussian() * 0.07, random.nextGaussian() * 0.06, random.nextGaussian() * 0.07),
                        6 + random.nextInt(7), 0.03f, colour, 0.02f);
            }
            if (bleeds) {
                Blood.spill(heart, across.scale(0.16).add(way.scale(0.05)), 0.03, count(8));
            }
        } else if (age == FALLS) {
            dead = isDead(level);
            SpectacleClient.play(level, heart, SpectacleContent.FINISH_SPLIT.get(), 0.8f, 1.15f);
            if (bleeds) {
                Blood.spill(heart, across.scale(0.10), 0.09, count(26));
                Bodies.Held held = held(age);
                if (held != null) {
                    // Shaken off the blade, down and away from them.
                    Blood.spill(held.point().lerp(held.grip(), 0.25), across.scale(0.14).add(0.0, -0.12, 0.0), 0.03, count(9));
                }
            }
        }
    }

    private boolean isDead(ClientLevel level) {
        return !(level.getEntity(target) instanceof LivingEntity living) || !living.isAlive() || living.getHealth() <= 0.0f;
    }

    private Vec3 heart(float partial) {
        return centre(partial).add(0.0, tall * 0.58, 0.0);
    }

    private void tickUnmake(ClientLevel level) {
        if (age < KILL) {
            follow(level);
        } else {
            before = centre;
        }
        Vec3 heart = centre.add(0.0, tall * 0.55, 0.0);
        if (age == 1) {
            SpectacleClient.play(level, heart, SpectacleContent.UNMAKE_LIFT.get(), 1.0f, 1.0f);
        }
        if (age > 3 && age < KILL) {
            for (int i = 0; i < count(2); i++) {
                Vec3 at = heart.add(random.nextGaussian() * wide * 0.35, random.nextGaussian() * tall * 0.3, random.nextGaussian() * wide * 0.35);
                sparks.add(at, new Vec3(0.0, 0.05 + 0.04 * random.nextDouble(), 0.0), 8 + random.nextInt(6), 0.025f, colour, -0.002f);
            }
        }
        if (age != KILL) {
            return;
        }
        dead = isDead(level);
        SpectacleClient.play(level, heart, SpectacleContent.UNMAKE_APART.get(), 1.0f, 1.0f);
        for (int i = 0; i < count(26); i++) {
            sparks.add(heart, new Vec3(random.nextGaussian() * 0.10, 0.04 + random.nextGaussian() * 0.10, random.nextGaussian() * 0.10), 8 + random.nextInt(9), 0.04f, colour, 0.025f);
        }
    }

    @Override
    void draw(Frame f) {
        float age = f.age();
        Vec3 middle = centre(f.partial());
        if (style == FinishStyle.UNMAKE) {
            unmake(f, middle, age);
        } else {
            cut(f, age);
        }
        sparks.draw(f.buffers(), f.pose(), f.eye(), f.partial());
    }

    // --- by hand ---

    private void cut(Frame f, float age) {
        // Held before the face: a glint starts at the hilt, runs up the edge and stands on the point for a moment.
        float glint = ramp(age, 6.0f, 11.0f);
        float shine = ramp(age, 5.0f, 7.0f) * (1.0f - ramp(age, 13.0f, 15.5f));
        Bodies.Held held = shine > 0.0f ? held(age) : null;
        if (held != null) {
            Vec3 grip = held.grip().subtract(f.eye());
            Vec3 point = held.point().subtract(f.eye());
            Vec3 at = grip.lerp(point, 0.18 + 0.80 * smooth(glint));
            Lights.line(f.buffers(), f.pose(), Lights.STREAK, grip.lerp(point, 0.12), at, 0.055, WeaponShape.hot(colour, 1.05f * shine));
            float star = shine * (0.65f + 0.75f * ramp(age, 10.0f, 11.5f) * (1.0f - ramp(age, 12.0f, 14.5f)));
            Lights.facing(f.buffers(), f.pose(), f.camera(), Lights.STAR, at.scale(0.985), 0.42f * star, age * 0.03f, WeaponShape.hot(colour, 1.2f * shine));
        }
        // The edge, and what it leaves in the air.
        if (age > swing && age < swung + 3.0f) {
            float fade = 1.0f - ramp(age, swung, swung + 3.0f);
            sweep(f, Math.max(swing, age - 3.0f), Math.min(age, swung), colour, 1.3f * fade, ramp(age, swung, swung + 1.0f));
        }
        // A thin line across it that it does not know of yet; it opens when the blade is shaken off.
        float line = ramp(age, cuts + 0.3f, cuts + 1.0f) * (1.0f - ramp(age, FALLS + 2.0f, FALLS + 9.0f));
        if (line > 0.0f) {
            Vec3 heart = heart(f.partial()).subtract(f.eye());
            Vec3 toEye = heart.scale(-1.0).multiply(1.0, 0.0, 1.0).normalize();
            Vec3 aside = new Vec3(-toEye.z, 0.0, toEye.x);
            float open = ramp(age, FALLS - 0.5f, FALLS + 1.0f);
            float strong = 0.40f + 0.75f * (1.0f - ramp(age, cuts + 1.0f, cuts + 5.0f)) + 0.6f * open * (1.0f - ramp(age, FALLS + 1.0f, FALLS + 6.0f));
            Vec3 lean = aside.scale(0.985).add(0.0, -0.17, 0.0).scale(Math.min(wide, 1.0f) * (0.95 + 0.7 * open));
            Vec3 at = heart.add(toEye.scale(wide * 0.62));
            Lights.shade(f.buffers(), f.pose(), Lights.SLASH_SHADE, at, lean, new Vec3(0.0, 0.10 + 0.16 * open, 0.0), 0x060508, 0.85f * line);
            Lights.sheet(f.buffers(), f.pose(), Lights.SLASH, at, lean, new Vec3(0.0, 0.055 + 0.13 * open, 0.0), WeaponShape.hot(colour, strong * line));
        }
    }

    // --- the view ---

    @Override
    void fells(ClientLevel level) {
        if (age >= (style == FinishStyle.UNMAKE ? KILL : FALLS)) {
            QuietEnd.of(level, target, style == FinishStyle.UNMAKE);
        }
    }

    @Override
    float kick(float now) {
        float after = now - 18.0f;
        return after < 0.0f || after > 5.0f ? 0.0f : 0.9f * (1.0f - after / 5.0f) * Mth.cos(after * 1.9f);
    }

    @Override
    float[] lookingAhead() {
        return new float[] {8.0f, 18.0f, 30.0f};
    }

    @Override
    UltimateCamera.Shot shot(float now, Vec3 feet, int side) {
        Vec3 right = across.scale(side);
        Vec3 mob = centre;
        boolean past = feet.subtract(mob).dot(way) > 0.4;
        // From below, before them: the blade and the face behind it. The mob is only a shoulder at the edge of the picture.
        Vec3 pose = feet.add(way.scale(1.35 + 0.015 * now)).add(right.scale(1.50)).add(0.0, 0.62, 0.0);
        Vec3 poseTo = feet.add(0.0, 1.62, 0.0);
        // From the side, for the step and the cut.
        Vec3 mid = feet.lerp(mob, 0.5);
        // High enough to see the cut as a ring and not from its edge.
        Vec3 aside = mid.add(right.scale(3.3)).add(way.scale(0.4)).add(0.0, 1.95, 0.0);
        Vec3 asideTo = mid.add(0.0, 0.95, 0.0);
        float t = smooth(ramp(now, 12.5f, 17.0f));
        Vec3 from = pose.lerp(aside, t);
        Vec3 to = poseTo.lerp(asideTo, t);
        if (past) {
            // Round to their front: they walk out of it, and it falls behind them.
            Vec3 front = feet.add(way.scale(2.35)).add(right.scale(1.15)).add(0.0, 1.10, 0.0);
            float u = smooth(ramp(now, 21.0f, 29.0f));
            // On a bow, not straight through them.
            from = from.lerp(front, u).add(right.scale(0.9 * Math.sin(Math.PI * u)));
            to = to.lerp(feet.add(way.scale(-0.5)).add(0.0, 1.25, 0.0), u);
        }
        return new UltimateCamera.Shot(from, to);
    }

    // --- from afar ---

    private void unmake(Frame f, Vec3 middle, float age) {
        Vec3 foot = middle.add(0.0, lift(0.0f), 0.0).subtract(f.eye());
        float open = smooth(ramp(age, 3.0f, KILL - 1.0f)) * (1.0f - ramp(age, KILL, KILL + 5.0f));
        if (open > 0.0f) {
            // Neck, shoulders, waist, knees: thin cracks across it, each turned a little otherwise, on the side the viewer sees.
            Vec3 toEye = foot.scale(-1.0).multiply(1.0, 0.0, 1.0).normalize();
            Vec3 aside = new Vec3(-toEye.z, 0.0, toEye.x);
            double[] at = {0.80, 0.66, 0.47, 0.26};
            for (int i = 0; i < at.length; i++) {
                float mine = Mth.clamp(open * 1.6f - 0.2f * i, 0.0f, 1.0f);
                Vec3 lean = aside.scale(Math.cos(0.32 * (i % 2 == 0 ? 1 : -1.4))).add(0.0, Math.sin(0.32 * (i % 2 == 0 ? 1 : -1.4)), 0.0);
                Vec3 here = foot.add(0.0, tall * at[i], 0.0).add(toEye.scale(wide * 0.62));
                Lights.sheet(f.buffers(), f.pose(), Lights.SLASH, here, lean.scale(wide * (0.35 + 0.45 * mine)), new Vec3(0.0, 0.10 + 0.10 * mine, 0.0), WeaponShape.hot(colour, 0.95f * mine));
            }
            Lights.facing(f.buffers(), f.pose(), f.camera(), Lights.HALO, foot.add(0.0, tall * 0.55, 0.0), 0.5f * tall * open, 0.0f, Lights.faint(colour, 0.35f * open));
        }
        float after = age - KILL;
        if (after < 0.0f || !dead) {
            return;
        }
        for (Piece piece : pieces) {
            float left = 1.0f - ramp(after, piece.goes, piece.goes + 3.5f);
            if (left <= 0.0f) {
                continue;
            }
            float slow = 14.0f * (1.0f - (float) Math.exp(-after / 14.0f));
            Vec3 here = foot.add(piece.from).add(piece.speed.scale(slow * 1.6));
            // Bright for a moment as each goes out.
            float flare = ramp(after, piece.goes - 1.5f, piece.goes) * left;
            Stones.draw(f, here.add(f.eye()), piece.size * (0.4f + 0.6f * left), piece.turn + after * 0.09f, colour, 0.55f + 0.5f * flare);
            Lights.facing(f.buffers(), f.pose(), f.camera(), Lights.STAR, here, 0.5f * flare, 0.0f, Lights.faint(colour, flare));
        }
    }
}
