package com.ascension.combat.client.ultimate;

import com.ascension.combat.client.spectacle.SpectacleClient;
import com.ascension.combat.client.weapon.WeaponShape;
import com.ascension.combat.internal.spectacle.SpectacleContent;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Reaver: gone in one thin slash. Then dark copies of the weapon cut up to five enemies, one after another, and the Reaver steps out behind the last. */
final class NobodySaw extends Show {

    /** The server lets them out in this tick. */
    private static final int BACK = 48;
    private static final int LENGTH = 62;
    private static final float LONG = 3.4f;
    /** Ticks from the word that a cut comes to the blow. */
    private static final float LEAD = 4.0f;
    private static final int CRIMSON = 0xFF3A48;
    private static final int DARK = 0xFF2A161C;

    /** {@code middle}: the enemy's middle. {@code lean}: how the cut lies, from level. {@code turn}: from the left or from the right. */
    private record Cut(Vec3 middle, float size, float began, float lean, int turn, Vec3 way) {
    }

    private final List<Cut> cuts = new ArrayList<>();
    /** Marked as unseen on this client, so that not even their shadow is left. */
    private boolean hidden;
    private boolean wasHidden;
    private Vec3 left;
    private Vec3 back;

    NobodySaw(int caster, int target, boolean mine, float amount, WeaponShape shape, Vec3 from, Vec3 centre, Vec3 look) {
        super(caster, target, mine, amount, shape, from, centre, look);
        left = from;
    }

    @Override
    int length() {
        return LENGTH;
    }

    @Override
    void end(ClientLevel level) {
        if (hidden && level.getEntity(caster) instanceof Entity entity) {
            entity.setInvisible(wasHidden);
        }
        hidden = false;
    }

    /** Whether the caster is not to be seen now. */
    boolean isGone() {
        return age >= 1 && age < BACK;
    }

    @Override
    void tick(ClientLevel level) {
        if (age == 1 && level.getEntity(caster) instanceof Entity entity) {
            wasHidden = entity.isInvisible();
            hidden = true;
            entity.setInvisible(true);
        } else if (age == BACK) {
            end(level);
        }
        if (age == 1) {
            SpectacleClient.play(level, left.add(0.0, 1.0, 0.0), SpectacleContent.NOBODY_SAW_GONE.get(), 1.2f, 1.0f);
            shreds(left.add(0.0, 1.0, 0.0), 22);
        }
        for (Cut cut : cuts) {
            if (Math.abs(age - cut.began - LEAD) < 0.5f) {
                for (int i = 0; i < count(9); i++) {
                    Vec3 along = swing(cut, 1.0f);
                    sparks.add(cut.middle, along.scale(0.12 + 0.3 * random.nextDouble()).add(random.nextGaussian() * 0.05, random.nextGaussian() * 0.05, random.nextGaussian() * 0.05),
                            6 + random.nextInt(6), 0.035f, CRIMSON, 0.01f);
                }
            }
        }
        if (age == BACK) {
            Entity entity = level.getEntity(caster);
            back = entity == null ? left : entity.position();
            SpectacleClient.play(level, back.add(0.0, 1.0, 0.0), SpectacleContent.NOBODY_SAW_BACK.get(), 1.0f, 1.0f);
            shreds(back.add(0.0, 1.0, 0.0), 14);
        }
    }

    private void shreds(Vec3 at, int full) {
        for (int i = 0; i < count(full); i++) {
            sparks.add(at.add(random.nextGaussian() * 0.18, random.nextGaussian() * 0.4, random.nextGaussian() * 0.18),
                    new Vec3(random.nextGaussian() * 0.05, 0.02 * random.nextGaussian(), random.nextGaussian() * 0.05), 7 + random.nextInt(7), 0.03f, CRIMSON, -0.003f);
        }
    }

    @Override
    void cut(Entity foe, int index) {
        if (cuts.size() >= 8) {
            return;
        }
        Vec3 middle = foe.position().add(0.0, foe.getBbHeight() * 0.55, 0.0);
        float size = Mth.clamp(foe.getBbHeight() / 1.9f, 0.8f, 2.4f);
        // Turned so that the caster, who still looks on from where they were, sees each cut from its flat side.
        Vec3 toward = middle.subtract(left).multiply(1.0, 0.0, 1.0);
        cuts.add(new Cut(middle, size, age, (index % 3 - 1) * 0.55f + 0.12f, index % 2 == 0 ? 1 : -1, toward.lengthSqr() < 0.01 ? way : toward.normalize()));
        SpectacleClient.play((ClientLevel) foe.level(), middle, SpectacleContent.NOBODY_SAW_CUT.get(), 1.1f, 0.92f + 0.05f * index);
    }

    /** Which way the blade points at this share of its swing, from its hand: half a turn round the enemy's middle, in a plane that faces the caster. */
    private static Vec3 swing(Cut cut, float t) {
        double angle = Mth.lerp(t, 2.75f, 0.25f);
        Vec3 aside = new Vec3(-cut.way.z, 0.0, cut.way.x).scale(cut.turn);
        Vec3 flat = aside.scale(Math.cos(cut.lean)).add(0.0, Math.sin(cut.lean), 0.0);
        Vec3 over = aside.scale(-Math.sin(cut.lean)).add(0.0, Math.cos(cut.lean), 0.0);
        return flat.scale(-Math.cos(angle)).add(over.scale(Math.sin(angle) * 0.55)).add(cut.way.scale(0.35)).normalize();
    }

    @Override
    void draw(Frame f) {
        float age = f.age();
        Vec3 eye = f.eye();
        slash(f, left.add(0.0, 1.05, 0.0), age, 1.6f);
        if (back != null && (!mine || f.camera().isDetached())) { // through one's own eyes it would lie across the whole view
            slash(f, back.add(0.0, 1.05, 0.0), age - BACK, 1.4f);
        }
        for (Cut cut : cuts) {
            float at = age - cut.began;
            if (at < 0.0f || at > 15.0f) {
                continue;
            }
            float t = Mth.clamp(at / (LEAD + 2.0f), 0.0f, 1.0f);
            float swung = t * t * (3.0f - 2.0f * t);
            float seen = ramp(at, 0.0f, 1.0f) * (1.0f - ramp(at, 6.5f, 9.0f));
            Vec3 heart = cut.middle.subtract(cut.way.scale(0.5)).subtract(eye);
            float length = LONG * cut.size;
            if (seen > 0.05f) {
                Vec3 along = swing(cut, swung);
                Vec3 tip = heart.add(along.scale(length * 0.62));
                shape.draw(f.buffers(), f.pose(), tip, along, along.cross(cut.way), length,
                        new WeaponShape.Look(light(f.level(), cut.middle, 0.35f), 1.0f - seen, DARK, CRIMSON, 0.05f, 0.30f, 0.8f));
            }
            // The cut itself: thin, right through, there for a moment longer than the blade.
            float thin = ramp(at, LEAD - 1.0f, LEAD) * (1.0f - ramp(at, LEAD + 3.0f, 15.0f));
            Vec3 aside = new Vec3(-cut.way.z, 0.0, cut.way.x).scale(cut.turn);
            Vec3 flat = aside.scale(Math.cos(cut.lean)).add(0.0, Math.sin(cut.lean), 0.0);
            Vec3 over = aside.scale(-Math.sin(cut.lean)).add(0.0, Math.cos(cut.lean), 0.0);
            float wide = cut.size * (1.55f + 0.25f * ramp(at, LEAD, 12.0f));
            crescent(f, heart.subtract(cut.way.scale(0.15)), flat.scale(wide), over.scale(wide * 0.62 * (0.35 + 0.65 * thin)), thin);
        }
        sparks.draw(f.buffers(), f.pose(), eye, f.partial());
    }

    /** One upright slash, where somebody goes or comes back. */
    private void slash(Frame f, Vec3 at, float age, float size) {
        if (age < 0.0f || age > 9.0f) {
            return;
        }
        float strength = ramp(age, 0.0f, 1.0f) * (1.0f - ramp(age, 2.0f, 9.0f));
        Vec3 over = new Vec3(across.x * 0.25, 1.0, across.z * 0.25).normalize();
        crescent(f, at.subtract(f.eye()), over.scale(size), across.scale(size * 0.45 * (0.3 + 0.7 * strength)), strength);
    }

    /** Dark first and the light upon it: crimson alone turns white against a bright sky. */
    private static void crescent(Frame f, Vec3 at, Vec3 right, Vec3 over, float strength) {
        Lights.shade(f.buffers(), f.pose(), Lights.SLASH_SHADE, at, right, over, 0x22060C, 0.90f * strength);
        Lights.sheet(f.buffers(), f.pose(), Lights.SLASH, at, right, over, WeaponShape.hot(CRIMSON, 1.0f * strength));
    }
}
