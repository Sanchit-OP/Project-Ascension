package com.ascension.combat.client.magic;

import com.ascension.combat.internal.net.ArcPayload;

import com.mojang.blaze3d.vertex.PoseStack;

import it.unimi.dsi.fastutil.ints.IntIterator;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Arc: three small lights circle a weapon while it is charged. A bolt leaves the weapon, not the eyes, and is one jagged line from enemy to enemy, there for
 * 0.3 seconds; whoever it strikes cracks with light for that long.
 */
final class ArcLook {

    private static final int MOST = 16;
    private static final float BOLT_TICKS = 6.0f;
    private static final int KNEES = 9;

    private record Bolt(int byId, int strikes, List<Integer> targets, float bornAt, float amount, long seed) {
    }

    private static final List<Bolt> BOLTS = new ArrayList<>();
    /** Whose weapon is charged, by network id. */
    private static final IntOpenHashSet CHARGED = new IntOpenHashSet();

    private ArcLook() {
    }

    static void clear() {
        BOLTS.clear();
        CHARGED.clear();
    }

    static boolean isEmpty() {
        return BOLTS.isEmpty() && CHARGED.isEmpty();
    }

    static void receive(ArcPayload arc, float now, float amount) {
        if (arc.strikes() <= 0) {
            CHARGED.remove(arc.byId());
            return;
        }
        CHARGED.add(arc.byId()); // a bolt says so too, to those who came by later
        if (!arc.targets().isEmpty() && amount > 0.0f) {
            if (BOLTS.size() >= MOST) {
                BOLTS.remove(0);
            }
            BOLTS.add(new Bolt(arc.byId(), arc.strikes(), arc.targets(), now, amount, (long) now * 7919L + arc.byId()));
        }
    }

    static void tick(ClientLevel level, float now) {
        BOLTS.removeIf(bolt -> now >= bolt.bornAt + BOLT_TICKS);
        for (IntIterator all = CHARGED.iterator(); all.hasNext();) {
            Entity one = level.getEntity(all.nextInt());
            if (one == null || !one.isAlive()) {
                all.remove();
            }
        }
    }

    static void render(ClientLevel level, PoseStack pose, MultiBufferSource buffers, Camera camera, float partial, float now) {
        Vec3 eye = camera.getPosition();
        LightLines lines = new LightLines(buffers, pose, camera, eye);
        for (int id : CHARGED) {
            if (level.getEntity(id) instanceof Player player && !player.isInvisible() && player.distanceToSqr(eye) < MagicLooks.SEEN_FROM_SQR / 4.0) {
                circling(lines, player, eye, partial, now);
            }
        }
        for (Bolt bolt : BOLTS) {
            float gone = (now - bolt.bornAt) / BOLT_TICKS;
            if (gone >= 1.0f || !(level.getEntity(bolt.byId) instanceof Player player) || player.distanceToSqr(eye) > MagicLooks.SEEN_FROM_SQR) {
                continue;
            }
            // Whole at once, a flicker, and away.
            float bright = (gone < 0.3f ? 1.0f : gone < 0.42f ? 0.6f : Math.min(1.0f, 1.9f * (1.0f - gone))) * (0.35f + 0.65f * bolt.amount);
            Vec3 from = weapon(player, partial, true).subtract(eye);
            RandomSource random = RandomSource.create(bolt.seed);
            int struck = bolt.targets.size();
            for (int i = 0; i < struck; i++) {
                Entity target = level.getEntity(bolt.targets.get(i));
                if (target == null) {
                    continue;
                }
                Vec3 feet = target.getPosition(partial).subtract(eye);
                Vec3 to = feet.add(0.0, target.getBbHeight() * 0.62, 0.0);
                leg(lines, random, from, to, bright);
                // Strikes that had nobody else to go to come round again: more cracks, not more bolts.
                int cracks = 3 + 2 * (Mth.positiveCeilDiv(bolt.strikes, struck) - 1);
                crack(lines, random, feet, target, Math.min(9, cracks), bright);
                from = to;
            }
        }
    }

    /** Where the weapon is: by the hand of a player one sees, and low at the side of one's own view, where the game draws it. */
    private static Vec3 weapon(Player player, float partial, boolean tip) {
        Minecraft mc = Minecraft.getInstance();
        double side = player.getMainArm() == HumanoidArm.RIGHT ? 1.0 : -1.0;
        if (player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) {
            Vec3 look = player.getViewVector(partial);
            Vec3 up = player.getUpVector(partial);
            Vec3 right = look.cross(up);
            return player.getEyePosition(partial).add(look.scale(tip ? 1.15 : 0.95)).add(right.scale(side * (tip ? 0.40 : 0.50))).add(up.scale(tip ? -0.16 : -0.26));
        }
        float body = Mth.lerp(partial, player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD;
        Vec3 ahead = new Vec3(-Mth.sin(body), 0.0, Mth.cos(body));
        Vec3 right = new Vec3(-ahead.z, 0.0, ahead.x);
        return player.getPosition(partial).add(right.scale(side * 0.38)).add(ahead.scale(tip ? 0.85 : 0.50)).add(0.0, player.getBbHeight() * (tip ? 0.55 : 0.46), 0.0);
    }

    private static void circling(LightLines lines, Player player, Vec3 eye, float partial, float now) {
        Minecraft mc = Minecraft.getInstance();
        boolean own = player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
        Vec3 middle = weapon(player, partial, false).subtract(eye);
        Vec3 along = player.getViewVector(partial);
        Vec3 right = along.cross(player.getUpVector(partial));
        Vec3 up = right.cross(along);
        float wide = own ? 0.17f : 0.30f;
        float size = own ? 0.016f : 0.045f;
        for (int i = 0; i < 3; i++) {
            float angle = now * 0.22f + i * Mth.TWO_PI / 3.0f;
            float swing = Mth.sin(now * 0.13f + i * 2.1f) * wide * 0.5f;
            Vec3 at = middle.add(right.scale(Mth.cos(angle) * wide)).add(up.scale(Mth.sin(angle) * wide)).add(along.scale(swing));
            lines.dot((float) at.x, (float) at.y, (float) at.z, size * 2.6f, LightLines.EDGE, 0.55f);
            lines.dot((float) at.x, (float) at.y, (float) at.z, size, LightLines.CORE, 0.95f);
        }
    }

    /** One jagged line, with two short forks off it. */
    private static void leg(LightLines lines, RandomSource random, Vec3 from, Vec3 to, float bright) {
        float[] at = new float[KNEES * 3];
        jag(at, random, from, to, 0.15f);
        draw(lines, at, KNEES, 0.130f, 0.036f, bright);
        for (int fork = 0; fork < 2; fork++) {
            int knee = 2 + random.nextInt(KNEES - 4);
            Vec3 root = new Vec3(at[knee * 3], at[knee * 3 + 1], at[knee * 3 + 2]);
            Vec3 way = to.subtract(from).scale(0.16).add((random.nextFloat() - 0.5) * 0.7, (random.nextFloat() - 0.35) * 0.6, (random.nextFloat() - 0.5) * 0.7);
            float[] side = new float[4 * 3];
            jag(side, random, root, root.add(way), 0.2f);
            draw(lines, side, 4, 0.070f, 0.017f, bright * 0.8f);
        }
    }

    /** Points from one place to the other, each off the straight way by up to {@code by} of the whole length. */
    private static void jag(float[] at, RandomSource random, Vec3 from, Vec3 to, float by) {
        int last = at.length / 3 - 1;
        float reach = Math.min(0.55f, (float) from.distanceTo(to) * by);
        for (int i = 0; i <= last; i++) {
            float part = i / (float) last;
            float off = i == 0 || i == last ? 0.0f : reach;
            at[i * 3] = (float) Mth.lerp(part, from.x, to.x) + (random.nextFloat() * 2.0f - 1.0f) * off;
            at[i * 3 + 1] = (float) Mth.lerp(part, from.y, to.y) + (random.nextFloat() * 2.0f - 1.0f) * off;
            at[i * 3 + 2] = (float) Mth.lerp(part, from.z, to.z) + (random.nextFloat() * 2.0f - 1.0f) * off;
        }
    }

    private static void draw(LightLines lines, float[] at, int points, float edge, float core, float bright) {
        for (int pass = 0; pass < 2; pass++) {
            float half = pass == 0 ? edge : core;
            float alpha = pass == 0 ? bright * 0.6f : bright;
            for (int i = 0; i < points - 1; i++) {
                int a = i * 3;
                float near0 = near(lines, at, a);
                float near1 = near(lines, at, a + 3);
                lines.line(at[a], at[a + 1], at[a + 2], at[a + 3], at[a + 4], at[a + 5], half * near0, half * near1, pass == 0 ? LightLines.EDGE : LightLines.CORE,
                        alpha * near0, alpha * near1);
            }
        }
    }

    /** Thin and faint close to the eye, so that one's own bolt never fills the view. */
    private static float near(LightLines lines, float[] at, int i) {
        return Mth.clamp((lines.away(at[i], at[i + 1], at[i + 2]) - 0.5f) / 1.6f, 0.15f, 1.0f);
    }

    /** Short bright cracks over the side of a body that faces the eye. */
    private static void crack(LightLines lines, RandomSource random, Vec3 feet, Entity target, int count, float bright) {
        float wide = target.getBbWidth() * 0.5f + 0.05f;
        float tall = target.getBbHeight();
        float facing = (float) Math.atan2(-feet.z, -feet.x);
        float[] at = new float[5 * 3];
        for (int one = 0; one < count; one++) {
            float angle = facing + (random.nextFloat() - 0.5f) * 2.2f;
            float high = tall * (0.2f + 0.65f * random.nextFloat());
            float turn = random.nextBoolean() ? 1.0f : -1.0f;
            for (int i = 0; i < 5; i++) {
                at[i * 3] = (float) feet.x + Mth.cos(angle) * wide;
                at[i * 3 + 1] = (float) feet.y + high;
                at[i * 3 + 2] = (float) feet.z + Mth.sin(angle) * wide;
                angle += turn * (0.05f + 0.22f * random.nextFloat());
                high = Mth.clamp(high + (random.nextFloat() - 0.5f) * 0.32f * Math.min(tall, 2.4f) / 2.0f, 0.05f, tall);
            }
            draw(lines, at, 5, 0.070f, 0.021f, bright);
        }
    }
}
