package com.ascension.combat.client.ultimate;

import com.ascension.combat.client.body.Bodies;
import com.ascension.combat.client.spectacle.Likeness;
import com.ascension.combat.client.spectacle.SpectacleClient;
import com.ascension.combat.client.weapon.WeaponShape;
import com.ascension.combat.internal.spectacle.SpectacleContent;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Reaver. They go low with the weapon drawn back, and are gone. For a second they are nowhere and everywhere: behind this one, over that one, an arm, half of
 * them, all of them, and every time with a cut. Nobody they cut knows of it. Then they stand past them all with their back to it, lift the weapon and lay it on
 * their shoulder; and as it comes to rest there the five cuts open, all at once.
 */
final class NobodySaw extends Show {

    private static final ResourceLocation MOTION = Bodies.Act.named("nobody_saw");
    /** Five swings, ten ticks of the file for each, met in the middle. */
    private static final ResourceLocation SWINGS = Bodies.Act.named("nobody_saw_cuts");
    private static final int GONE = 9;
    private static final int FIRST = 12;
    private static final int EVERY = 4;
    /** The view goes round to their front between two frames, behind a dark one. */
    private static final float TURNED = 30.0f;
    /** The weapon touches the shoulder. The server's blow falls a tick later ({@code Ultimates.OPEN}): whoever is hit turns red as soon as the news is there. */
    private static final int OPEN = 40;
    private static final int LOOSE = 43;
    /** Free again. */
    private static final int DONE = 52;
    private static final int LENGTH = 72;
    private static final int CRIMSON = 0xFF3A48;
    private static final int BLACK = 0x0A0204;
    /** Where they stand for each cut, in degrees from straight behind the enemy to the right; how far off the ground, for somebody small and as a share of somebody big. */
    private static final double[] ROUND = {104, -58, 50, -118, 72};
    private static final double[] LIFT = {0.0, 0.35, 0.05, 0.95, 0.0};
    private static final double[] LIFT_BIG = {0.10, 0.45, 0.25, 0.70, 0.30};
    /** How each cut lies, from level. */
    private static final float[] LEAN = {0.12f, 0.80f, -0.45f, 1.36f, -0.06f};
    /** Where a body comes apart when it goes, from the feet. */
    private static final float[] BANDS = {-1.0f, 0.42f, 0.86f, 1.22f, 1.58f, 9.0f};

    private final class Cut {
        private final int foe;
        private final int order;
        private final float wide;
        private final float tall;
        private final float size;
        private final float longer;
        /** From the enemy to where the Reaver stands for it. */
        private final Vec3 dir;
        private final double far;
        private final double lift;
        private Vec3 foot;
        private Vec3 before;
        private final Likeness[] seen = new Likeness[3];

        private Cut(Entity foe, int order) {
            this.foe = foe.getId();
            this.order = order;
            wide = foe.getBbWidth();
            tall = foe.getBbHeight();
            size = Mth.clamp(tall / 1.9f, 0.85f, 3.4f);
            longer = 0.92f + 0.24f * random.nextFloat();
            double turn = Math.toRadians(ROUND[order]);
            dir = way.scale(Math.cos(turn)).add(across.scale(Math.sin(turn)));
            far = 0.5 * wide + 0.42 + 0.45 * grip;
            lift = tall < 2.6f ? LIFT[order] : LIFT_BIG[order] * (tall - 1.2);
            foot = foe.position();
            before = foot;
        }

        /** The tick in which the edge meets it. */
        private int met() {
            return FIRST + EVERY * order;
        }

        private Vec3 stands() {
            return foot.add(dir.scale(far)).add(0.0, lift, 0.0);
        }

        /** The middle of it, a little towards the viewer so that a light on it is not inside it; seen from the camera. */
        private Vec3 heart(Frame f) {
            Vec3 at = before.lerp(foot, f.partial()).add(0.0, tall * 0.58, 0.0).subtract(f.eye());
            return at.subtract(at.normalize().scale(Math.min(0.62 * wide, 0.5 * at.length())));
        }

        private Bodies.Act swing(float moment) {
            return new Bodies.Act(SWINGS, 10.0f * order + 1.2f + 5.8f * ramp(moment, met() - 1.0f, met() + 0.5f), grip, 0.0f);
        }

        private @Nullable Bodies.Held blade(float moment) {
            Bodies.Held held = Bodies.held(swing(moment), dir.scale(-1.0), leftHanded);
            Vec3 at = stands();
            return held == null ? null : held.from(at);
        }
    }

    private final List<Cut> cuts = new ArrayList<>();
    private final Vec3 start;
    /** Marked as unseen on this client, so that not even their shadow is left. */
    private boolean hidden;
    private boolean wasHidden;
    private Likeness low;
    private Likeness still;
    /** Away from all of them, once the Reaver stands past them. */
    private Vec3 outward;

    NobodySaw(int caster, int target, boolean mine, float amount, WeaponShape shape, Vec3 from, Vec3 centre, Vec3 look) {
        super(caster, target, mine, amount, shape, from, centre, look);
        start = from;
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
        return age < DONE - 4;
    }

    @Override
    Vec3 facing() {
        return outward == null ? way : outward;
    }

    @Override
    void end(ClientLevel level) {
        if (hidden && level.getEntity(caster) instanceof Entity entity) {
            entity.setInvisible(wasHidden);
        }
        hidden = false;
    }

    /** The game shows another player's steps a few ticks after they are made. */
    private float back() {
        return mine ? 31.0f : 32.0f;
    }

    /** Whether the caster is not to be seen now: they flicker twice before they go. */
    boolean isGone(float now) {
        return now >= GONE && now < back() || flickers(now);
    }

    private static boolean flickers(float now) {
        return now >= 5.6f && now < 6.1f || now >= 7.5f && now < 8.2f;
    }

    // --- what happens ---

    @Override
    void cut(Entity foe, int index) {
        if (index >= 1 && index <= ROUND.length && cuts.stream().noneMatch(cut -> cut.order == index - 1)) {
            cuts.add(new Cut(foe, index - 1));
        }
    }

    @Override
    void tick(ClientLevel level) {
        before = centre;
        for (Cut cut : cuts) {
            cut.before = cut.foot;
            if (age < LOOSE && level.getEntity(cut.foe) instanceof Entity foe) {
                cut.foot = foe.position();
            }
        }
        if (mine) {
            face(level);
        }
        Entity by = level.getEntity(caster);
        if (age == 1) {
            SpectacleClient.play(level, start, SpectacleContent.NOBODY_SAW_STANCE.get(), 0.9f, 1.0f);
        } else if (age == GONE && by != null) {
            wasHidden = by.isInvisible();
            hidden = true;
            by.setInvisible(true);
            SpectacleClient.play(level, start.add(0.0, 1.0, 0.0), SpectacleContent.NOBODY_SAW_GONE.get(), 1.2f, 1.0f);
            shreds(start.add(0.0, 0.8, 0.0), 18);
        } else if (age == TURNED && by != null) {
            Vec3 past = by.position().subtract(middle()).multiply(1.0, 0.0, 1.0);
            outward = past.lengthSqr() < 0.04 ? way : past.normalize();
        } else if (age == back()) {
            end(level);
        } else if (age == OPEN - 5 && by != null) {
            SpectacleClient.play(level, by.position().add(0.0, 1.4, 0.0), SpectacleContent.NOBODY_SAW_BACK.get(), 0.9f, 1.0f); // its click is as the weapon comes to rest
        }
        for (Cut cut : cuts) {
            Vec3 heart = cut.foot.add(0.0, cut.tall * 0.58, 0.0);
            if (age == cut.met() - 4) {
                SpectacleClient.play(level, heart, SpectacleContent.NOBODY_SAW_CUT.get(), 1.1f, 0.92f + 0.05f * cut.order);
            } else if (age == cut.met()) {
                Bodies.Held was = cut.blade(age - 0.5f);
                Bodies.Held is = cut.blade(age + 0.2f);
                Vec3 along = was == null || is == null ? across : is.point().subtract(was.point()).normalize();
                for (int i = 0; i < count(9); i++) {
                    sparks.add(heart, along.scale(0.10 + 0.28 * random.nextDouble()).add(random.nextGaussian() * 0.04, random.nextGaussian() * 0.04, random.nextGaussian() * 0.04),
                            5 + random.nextInt(6), 0.03f, CRIMSON, 0.01f);
                }
            }
        }
        if (age == OPEN) {
            SpectacleClient.play(level, middle(), SpectacleContent.NOBODY_SAW_OPEN.get(), 1.6f, 1.0f);
        } else if (age == LOOSE) {
            for (Cut cut : cuts) {
                open(level, cut);
            }
        }
    }

    /** What flies when time goes on: along the cut, to both sides. */
    private void open(ClientLevel level, Cut cut) {
        Vec3 heart = cut.foot.add(0.0, cut.tall * 0.58, 0.0);
        Vec3 aside = new Vec3(-facing().z, 0.0, facing().x);
        Vec3 along = aside.scale(Math.cos(LEAN[cut.order])).add(0.0, Math.sin(LEAN[cut.order]), 0.0);
        for (int i = 0; i < count(12); i++) {
            double out = (random.nextBoolean() ? 1.0 : -1.0) * (0.10 + 0.34 * random.nextDouble());
            sparks.add(heart.add(along.scale(out * 2.0 * cut.size)), along.scale(out).add(random.nextGaussian() * 0.03, random.nextGaussian() * 0.03, random.nextGaussian() * 0.03),
                    8 + random.nextInt(10), 0.04f, CRIMSON, 0.012f);
        }
        if (level.getEntity(cut.foe) instanceof Entity foe && Blood.has(foe)) {
            Blood.spill(heart, along.scale(0.18), 0.07, count(9));
            Blood.spill(heart, along.scale(-0.18), 0.07, count(9));
        }
    }

    private void shreds(Vec3 at, int full) {
        for (int i = 0; i < count(full); i++) {
            sparks.add(at.add(random.nextGaussian() * 0.25, random.nextGaussian() * 0.35, random.nextGaussian() * 0.25),
                    new Vec3(random.nextGaussian() * 0.05, 0.02 * random.nextGaussian(), random.nextGaussian() * 0.05), 7 + random.nextInt(7), 0.03f, CRIMSON, -0.003f);
        }
    }

    private Vec3 middle() {
        Vec3 all = Vec3.ZERO;
        for (Cut cut : cuts) {
            all = all.add(cut.foot);
        }
        return cuts.isEmpty() ? centre : all.scale(1.0 / cuts.size());
    }

    // --- drawn ---

    @Override
    void draw(Frame f) {
        float age = f.age();
        float close = 1.0f - ramp((float) Math.sqrt(middle().distanceToSqr(f.eye())), 26.0f, 44.0f);
        darken(f, BLACK, close * night(age));
        Entity by = f.level().getEntity(caster);
        for (Cut cut : cuts) {
            Vec3 heart = cut.heart(f);
            if (age >= OPEN) {
                gash(f, cut, heart, age - OPEN);
            } else {
                line(f, cut, heart, age - cut.met());
            }
        }
        if (by instanceof LivingEntity body) {
            goes(f, body, age);
            for (Cut cut : cuts) {
                strikes(f, body, cut, age - cut.met());
            }
        }
        sparks.draw(f.buffers(), f.pose(), f.eye(), f.partial());
    }

    /** How dark the world is: darker as they go low, a blink of light at each cut, one moment of nothing as the view turns, darkest when the cuts open. */
    private float night(float age) {
        float dark = 0.50f * smooth(ramp(age, 2.0f, GONE)) * (1.0f - smooth(ramp(age, LOOSE, LOOSE + 14)));
        for (Cut cut : cuts) {
            float after = age - cut.met();
            dark -= after < 0.0f || after > 2.0f ? 0.0f : 0.16f * (1.0f - after / 2.0f);
        }
        float blink = ramp(age, TURNED - 0.9f, TURNED - 0.2f) * (1.0f - ramp(age, TURNED + 0.2f, TURNED + 1.4f));
        float hold = 0.16f * ramp(age, OPEN, OPEN + 0.6f) * (1.0f - ramp(age, LOOSE, LOOSE + 4));
        return Math.max(dark + hold, mine ? 0.97f * blink : 0.0f);
    }

    // --- the Reaver, in pieces ---

    /** Before they are gone, as they go, and as they are there again. */
    private void goes(Frame f, LivingEntity body, float age) {
        if (flickers(age) || age >= GONE && age < GONE + 2.0f) {
            if (low == null) {
                low = Likeness.of(body, new Bodies.Act(MOTION, 7.5f, grip, 0.0f), wasHidden, f.partial());
            }
            Vec3 at = body.getPosition(f.partial()).subtract(f.eye());
            pieces(f, low, at, way, age, flickers(age) ? 0.18f : 0.25f + 0.55f * (age - GONE), flickers(age) ? 0.0f : 0.45f * (age - GONE), light(f.level(), start.add(0.0, 1.0, 0.0), 0.3f));
        } else if (age >= back() - 0.8f && age < back()) {
            if (still == null) {
                still = Likeness.of(body, new Bodies.Act(MOTION, 32.0f, grip, 0.0f), wasHidden, f.partial());
            }
            Vec3 at = body.getPosition(f.partial());
            pieces(f, still, at.subtract(f.eye()), facing(), age, 0.30f * (back() - age), 0.2f, light(f.level(), at.add(0.0, 1.0, 0.0), 0.3f));
        }
    }

    /** One of the five: an arm first, then all of them with the cut, and then only pieces that the eye still has. */
    private void strikes(Frame f, LivingEntity body, Cut cut, float at) {
        if (at < -2.5f || at > 4.2f) {
            return;
        }
        int now = at < -1.6f ? 0 : at < -0.9f ? -1 : at < 0.15f ? 1 : at < 2.6f ? 2 : -1;
        Vec3 stands = cut.stands();
        Vec3 facing = cut.dir.scale(-1.0);
        if (now >= 0) {
            if (cut.seen[now] == null) {
                float moment = cut.met() + (now == 0 ? -1.0f : now == 1 ? -0.35f : 0.5f);
                cut.seen[now] = Likeness.of(body, cut.swing(moment), wasHidden, f.partial());
            }
            int lit = light(f.level(), stands.add(0.0, 1.0, 0.0), 0.45f);
            if (now == 0) {
                // Not where they strike from yet, and only a part: an arm with the weapon, or half of them.
                Vec3 off = cut.dir.scale(1.3).add(across.scale(cut.order % 2 == 0 ? 0.9 : -0.9));
                Likeness.Side side = cut.order % 2 == 0 ? new Likeness.Side(leftHanded ? -0.8f : 0.8f, 0.6f, 0.0f, 0.98f) : Likeness.Side.above(0.92f);
                show(f, cut.seen[0], stands.add(off).subtract(f.eye()), facing, lit, new Likeness.Look(0.75f, CRIMSON, 0.7f, side));
            } else if (now == 1 || at < 1.4f) {
                show(f, cut.seen[now], stands.subtract(f.eye()), facing, lit, new Likeness.Look(1.0f, CRIMSON, 0.42f));
            } else {
                pieces(f, cut.seen[2], stands.subtract(f.eye()), facing, f.age(), 0.30f + 0.45f * (at - 1.4f), 0.30f + 0.5f * (at - 1.4f), lit);
            }
        }
        if (Bodies.areMoved() && at > -0.9f) {
            // What the edge leaves in the air, far longer than the edge.
            float fade = 1.0f - ramp(at, 0.8f, 4.0f);
            sweep(f, cut::blade, cut.met() - 1.0f, cut.met() + Math.min(at, 0.5f), 1.0 + 0.75 * cut.size / Math.max(0.8, grip), CRIMSON, 1.35f * fade, ramp(at, 0.5f, 2.0f));
        }
    }

    /** Torn into bands that slide away from each other: {@code apart} blocks, and this share of them are not there at all. */
    private void pieces(Frame f, Likeness likeness, Vec3 at, Vec3 facing, float age, float apart, float missing, int light) {
        Vec3 aside = new Vec3(-facing.z, 0.0, facing.x);
        int beat = (int) Math.floor(age * 1.7f);
        for (int i = 0; i + 1 < BANDS.length; i++) {
            float chance = chance(beat * 7 + i);
            if (chance < missing) {
                continue;
            }
            double off = apart * (2.0f * chance(beat * 13 + i * 5 + 3) - 1.0f);
            show(f, likeness, at.add(aside.scale(off)), facing, light, new Likeness.Look(Math.max(0.15f, 0.8f - missing), CRIMSON, 0.55f + 0.5f * missing,
                    Likeness.Side.above(BANDS[i]), Likeness.Side.below(BANDS[i + 1])));
        }
    }

    /** The same for the same number, 0 to 1: a film of it and a second look at it show the same. */
    private static float chance(int number) {
        double v = Math.sin(number * 127.1 + 311.7) * 43758.5453;
        return (float) (v - Math.floor(v));
    }

    private static void show(Frame f, Likeness likeness, Vec3 at, Vec3 facing, int light, Likeness.Look look) {
        List<Vec3> edges = likeness.draw(f.buffers(), f.pose(), at, facing, light, look);
        for (int i = 0; i + 1 < edges.size(); i += 2) {
            Lights.line(f.buffers(), f.pose(), Lights.WHITE, edges.get(i), edges.get(i + 1), 0.011, WeaponShape.hot(CRIMSON, 1.3f));
        }
    }

    // --- the cuts ---

    /** Bright as the edge goes through, and then only a hair of light that stays on it. */
    private void line(Frame f, Cut cut, Vec3 heart, float at) {
        if (at < -0.3f) {
            return;
        }
        float fresh = 1.0f - ramp(at, 0.3f, 3.5f);
        double wide = Mth.lerp(fresh, Math.min(0.62 + 0.3 * cut.wide, 0.95 * cut.size), 1.9 * cut.size);
        // It stirs just before the weapon comes to rest.
        float soon = ramp(f.age(), OPEN - 4.0f, OPEN);
        lies(f, cut, heart, wide, wide * (0.16 + 0.34 * fresh), Lights.SLASH_SHADE, Lights.SLASH, 0.42f + 0.9f * fresh + 0.35f * soon * Math.abs(Mth.sin(f.age() * 2.4f)), 0.85f);
    }

    /** All five, all at once: a white stroke right through, that is torn open into the dark behind the world. */
    private void gash(Frame f, Cut cut, Vec3 heart, float at) {
        float left = 1.0f - smooth(ramp(at, 4.0f, 20.0f));
        if (left <= 0.0f) {
            return;
        }
        float sprung = smooth(ramp(at, 0.0f, 0.8f));
        double wide = 2.75 * cut.size * cut.longer * (0.35 + 0.65 * sprung) * (0.88 + 0.12 * left);
        float white = 1.0f - ramp(at, 1.0f, 4.5f);
        double open = 0.95 * cut.size * (0.25 + 0.75 * smooth(ramp(at, 0.2f, 3.4f))) * left;
        Lights.facing(f.buffers(), f.pose(), f.camera(), Lights.HALO, heart, 2.4f * cut.size, 0.0f, Lights.faint(CRIMSON, 0.50f * (1.0f - ramp(at, 1.0f, 12.0f))));
        lies(f, cut, heart, wide, open, Lights.GASH_SHADE, Lights.GASH, 1.30f - 0.35f * ramp(at, 3.0f, 14.0f), 0.97f);
        if (white > 0.0f) {
            lies(f, cut, heart, wide * 1.25, 0.62 * cut.size, null, Lights.SLASH, 1.9f * white, 0.0f);
            lies(f, cut, heart, wide * 1.05, 0.24 * cut.size, null, Lights.SLASH, 2.0f * white, 0.0f);
        }
        if (at < 14.0f) {
            Vec3 floor = cut.foot.add(0.0, 0.06, 0.0).subtract(f.eye());
            double pool = 2.2 * cut.size;
            Lights.sheet(f.buffers(), f.pose(), Lights.HALO, floor, new Vec3(pool, 0.0, 0.0), new Vec3(0.0, 0.0, pool), Lights.faint(CRIMSON, 0.55f * (1.0f - ramp(at, 2.0f, 14.0f))));
        }
    }

    /** One cut, turned to the viewer, leaning as it was struck: dark first and the light upon it, for crimson alone turns white against a bright sky. */
    private static void lies(Frame f, Cut cut, Vec3 at, double wide, double high, @Nullable ResourceLocation dark, ResourceLocation light, float strength, float shade) {
        Vec3 toEye = at.normalize().scale(-1.0);
        Vec3 aside = new Vec3(-toEye.z, 0.0, toEye.x).normalize();
        Vec3 up = toEye.cross(aside).scale(-1.0);
        float lean = LEAN[cut.order];
        Vec3 flat = aside.scale(Math.cos(lean)).add(up.scale(Math.sin(lean)));
        Vec3 over = aside.scale(-Math.sin(lean)).add(up.scale(Math.cos(lean)));
        if (dark != null) {
            Lights.shade(f.buffers(), f.pose(), dark, at, flat.scale(wide), over.scale(high), BLACK, shade * Math.min(1.0f, strength));
        }
        Lights.sheet(f.buffers(), f.pose(), light, at, flat.scale(wide), over.scale(high), WeaponShape.hot(CRIMSON, strength));
    }

    // --- the view ---

    @Override
    void fells(ClientLevel level) {
        if (age >= OPEN - 1 && age < LOOSE + 7) {
            QuietEnd.within(level, middle(), 10.0);
        }
    }

    @Override
    float kick(float now) {
        for (Cut cut : cuts) {
            float after = now - cut.met();
            if (after >= 0.0f && after < 3.0f) {
                return (cut.order % 2 == 0 ? 0.8f : -0.8f) * (1.0f - after / 3.0f) * Mth.cos(after * 2.0f);
            }
        }
        if (now < OPEN) {
            return 0.0f;
        }
        if (now < LOOSE) {
            return -2.0f * ramp(now, OPEN, OPEN + 0.5f);
        }
        float left = 1.0f - Math.min(1.0f, (now - LOOSE) / 9.0f);
        return -3.0f * left * left * Mth.cos((now - LOOSE) * 1.8f);
    }

    @Override
    float mostKick() {
        return 3.0f;
    }

    @Override
    float[] lookingAhead() {
        return new float[] {6.0f, 20.0f, 36.0f};
    }

    @Override
    UltimateCamera.Shot shot(float now, Vec3 feet, int side) {
        if (now >= TURNED) {
            // Low before them, looking up: all of it happens at their back.
            Vec3 face = facing();
            Vec3 right = new Vec3(-face.z, 0.0, face.x).scale(side);
            double near = 3.15 - 0.35 * ramp(now, TURNED, OPEN) + 0.5 * smooth(ramp(now, LOOSE, DONE));
            return new UltimateCamera.Shot(feet.add(face.scale(near)).add(right.scale(1.25)).add(0.0, 0.62 + 0.4 * smooth(ramp(now, LOOSE, DONE)), 0.0),
                    feet.add(face.scale(-0.6)).add(right.scale(-0.25)).add(0.0, 1.38, 0.0));
        }
        // On the side away from the weapon, which is drawn back beside them: from the other it would be in the picture and nothing else.
        Vec3 right = across.scale(leftHanded ? 1.0 : -1.0);
        Vec3 behind = start.add(way.scale(-2.35 - 0.02 * now)).add(right.scale(1.45)).add(0.0, 0.85, 0.0);
        Vec3 behindTo = start.add(way.scale(2.2)).add(0.0, 0.95, 0.0);
        double aside = 0.0;
        for (Cut cut : cuts) {
            aside = Math.max(aside, Math.abs(cut.foot.subtract(start).dot(across)) - cut.foot.subtract(start).dot(way) * 0.6);
        }
        double pull = Mth.clamp(aside, 0.0, 4.0);
        Vec3 wide = start.add(way.scale(-1.7 - pull + 1.2 * ramp(now, GONE, TURNED))).add(right.scale(0.6)).add(0.0, 1.75 + 0.3 * pull, 0.0);
        Vec3 wideTo = middle().add(0.0, 1.0, 0.0);
        float t = smooth(ramp(now, 8.0f, 12.0f));
        return new UltimateCamera.Shot(behind.lerp(wide, t), behindTo.lerp(wideTo, t));
    }
}
