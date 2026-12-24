package com.ascension.combat.client.ultimate;

import com.ascension.combat.client.rune.RuneKit;
import com.ascension.combat.api.rune.RunePath;
import com.ascension.combat.client.spectacle.SpectacleClient;
import com.ascension.combat.client.weapon.WeaponShape;
import com.ascension.combat.internal.spectacle.SpectacleContent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Somebody finishes a mob (docs/progression/combat-spectacle.md section 5). Run through or split by a dark copy of their own weapon, with their path's cut on
 * top; or unmade from afar: lifted, light opening along its joints, and then in pieces that go out one at a time.
 */
final class FinishShow extends Show {

    /** The server's blow falls in this tick ({@code Finishers}). */
    private static final int KILL = 16;
    private static final int HOLD = 24;
    private static final int LENGTH = 40;
    private static final int PIECES = 11;
    private static final int DARK = 0xFF24242C;
    private static final int PLAIN = 0xFF74747E;
    static final int THRUST = 0;
    static final int SPLIT = 1;
    static final int UNMAKE = 2;

    /** One piece of an unmade mob. */
    private record Piece(Vec3 from, Vec3 speed, float size, float turn, float goes) {
    }

    private final int style;
    private final int colour;
    private final float wide;
    private final float tall;
    private final Piece[] pieces = new Piece[PIECES];
    private boolean dead;

    FinishShow(int caster, Entity mob, boolean mine, float amount, WeaponShape shape, Vec3 from, Vec3 look, int style, int path) {
        super(caster, mob.getId(), mine, amount, shape, from, mob.position(), look);
        this.style = style;
        this.colour = path < 0 || path >= RunePath.values().length ? 0xDCE4F0 : RuneKit.ramp(RunePath.values()[path], 2) & 0xFFFFFF;
        this.wide = mob.getBbWidth();
        this.tall = mob.getBbHeight();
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

    /** Whether the player still stands still for it, as the server has it. */
    boolean holds() {
        return age <= HOLD;
    }

    boolean lifts(int entity) {
        return style == UNMAKE && entity == target && age < KILL + 1;
    }

    /** Once it has come apart there is no body left to fall over. */
    boolean hides(int entity) {
        return style == UNMAKE && entity == target && dead;
    }

    float lift(float partial) {
        return 0.55f * smooth(ramp(age + partial, 1.0f, KILL - 3.0f));
    }

    @Override
    void tick(ClientLevel level) {
        if (age < KILL) {
            follow(level);
        } else {
            before = centre;
        }
        Vec3 heart = centre.add(0.0, tall * 0.55, 0.0);
        if (age == 1) {
            SpectacleClient.play(level, heart, (style == UNMAKE ? SpectacleContent.UNMAKE_LIFT : SpectacleContent.FINISH_GRAB).get(), 1.0f, 1.0f);
        }
        if (style == UNMAKE && age > 3 && age < KILL) {
            for (int i = 0; i < count(2); i++) {
                Vec3 at = heart.add(random.nextGaussian() * wide * 0.35, random.nextGaussian() * tall * 0.3, random.nextGaussian() * wide * 0.35);
                sparks.add(at, new Vec3(0.0, 0.05 + 0.04 * random.nextDouble(), 0.0), 8 + random.nextInt(6), 0.025f, colour, -0.002f);
            }
        }
        if (age != KILL) {
            return;
        }
        dead = !(level.getEntity(target) instanceof LivingEntity living) || !living.isAlive() || living.getHealth() <= 0.0f;
        SpectacleClient.play(level, heart, (style == UNMAKE ? SpectacleContent.UNMAKE_APART : style == SPLIT ? SpectacleContent.FINISH_SPLIT : SpectacleContent.FINISH_THRUST).get(), 1.0f, 1.0f);
        Vec3 burst = style == SPLIT ? new Vec3(0.0, 0.05, 0.0) : way.scale(style == THRUST ? 0.24 : 0.0);
        for (int i = 0; i < count(26); i++) {
            sparks.add(heart, burst.scale(random.nextDouble()).add(random.nextGaussian() * 0.10, 0.04 + random.nextGaussian() * 0.10, random.nextGaussian() * 0.10), 8 + random.nextInt(9), 0.04f,
                    colour, 0.025f);
        }
    }

    @Override
    void draw(Frame f) {
        float age = f.age();
        Vec3 middle = centre(f.partial());
        if (style == UNMAKE) {
            unmake(f, middle, age);
        } else {
            strike(f, middle, age);
        }
        sparks.draw(f.buffers(), f.pose(), f.eye(), f.partial());
    }

    // --- by hand ---

    private void strike(Frame f, Vec3 middle, float age) {
        Vec3 heart = middle.add(0.0, tall * 0.55, 0.0).subtract(f.eye());
        float long_ = 1.5f + 0.75f * tall;
        float seen = ramp(age, 0.0f, 4.0f) * (1.0f - ramp(age, KILL + 6.0f, KILL + 14.0f));
        float blow = (float) Math.pow(ramp(age, KILL - 4.0f, KILL), 2.0);
        Vec3 along;
        Vec3 tip;
        Vec3 side;
        if (style == THRUST) {
            // From over the shoulder that holds nothing, so that its own player sees it whole: drawn back, then straight through and out behind.
            along = way.scale(0.80).add(across.scale(0.40)).add(0.0, -0.44, 0.0).normalize();
            double back = Mth.lerp(blow, 0.35 + 0.45 * smooth(ramp(age, 2.0f, 12.0f)), -(wide * 0.5 + 0.75));
            tip = heart.subtract(along.scale(wide * 0.5 + back));
            side = way.scale(-0.44).add(0.0, -0.80, 0.0);
        } else {
            // Stood up beside it, flat to whoever fights it, then brought down through the whole of it.
            double angle = Mth.lerp(blow, 1.25 + 0.30 * smooth(ramp(age, 2.0f, 12.0f)), -0.45);
            along = across.scale(Math.cos(angle)).add(0.0, Math.sin(angle), 0.0);
            Vec3 hold = heart.subtract(across.scale(long_ * 0.62)).subtract(way.scale(wide * 0.5 + 0.25)).add(0.0, 0.25, 0.0);
            tip = hold.add(along.scale(long_ * 0.80));
            side = across.scale(-Math.sin(angle)).add(0.0, Math.cos(angle), 0.0);
        }
        if (seen > 0.03f) {
            float hot = 0.12f + 0.30f * ramp(age, 6.0f, KILL);
            shape.draw(f.buffers(), f.pose(), tip, along, side, long_,
                    new WeaponShape.Look(light(f.level(), middle.add(0.0, 1.0, 0.0), 0.35f), 1.0f - seen, shape.ofPicture() ? PLAIN : DARK, colour, 0.06f, hot, 0.7f));
        }
        float cut = ramp(age, KILL - 1.0f, KILL) * (1.0f - ramp(age, KILL + 2.0f, KILL + 13.0f));
        if (cut > 0.0f) {
            float size = 0.75f + 0.45f * tall;
            Vec3 right = style == SPLIT ? new Vec3(0.0, 0.85, 0.0).add(across.scale(-0.53)) : across.scale(0.82).add(0.0, 0.57, 0.0);
            Vec3 over = style == SPLIT ? new Vec3(0.0, 0.53, 0.0).add(across.scale(0.85)) : across.scale(-0.57).add(0.0, 0.82, 0.0);
            Vec3 at = heart.subtract(way.scale(wide * 0.5 + 0.1));
            Lights.shade(f.buffers(), f.pose(), Lights.SLASH_SHADE, at, right.scale(size), over.scale(size * 0.5 * (0.3 + 0.7 * cut)), 0x08080C, 0.9f * cut);
            Lights.sheet(f.buffers(), f.pose(), Lights.SLASH, at, right.scale(size), over.scale(size * 0.5 * (0.3 + 0.7 * cut)), WeaponShape.hot(colour, 0.95f * cut));
        }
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
