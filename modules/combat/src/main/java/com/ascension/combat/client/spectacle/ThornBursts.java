package com.ascension.combat.client.spectacle;

import com.ascension.combat.client.AddedLight;
import com.ascension.combat.client.spectacle.ThornMesh.Pass;
import com.ascension.combat.internal.spectacle.SpectacleContent;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Thorn branches that tear out of the far side of a target, hold for half a second and crumble to embers. The harder the Hunt hit, the more there
 * are and the further they reach. They point the way the arrow was going, so they are right whether it stops there or goes on through. A Hunt that
 * hits only the world leaves the same thing small, dead and dark.
 */
final class ThornBursts {

    private static final int MAX_BURSTS = 24;
    private static final int GROW_TICKS = 3;
    private static final int HOLD_TICKS = 13;
    private static final int CRUMBLE_TICKS = 8;
    private static final int DEAD_HOLD_TICKS = 28;
    /** The most embers one burst drops in one tick; over its eight ticks that is 64. */
    private static final int EMBERS_PER_TICK = 8;

    /** A line of points (x, y, z in turn, from the burst's own middle) and how thick it is at each. */
    private record Branch(float[] points, float[] radii) {
    }

    private static final class Burst {
        private final int targetId;
        private final Vec3 offset;
        private Vec3 middle;
        private final float bornAt;
        private final boolean dead;
        /** How many of its particles to show: fewer for another player's. */
        private final float amount;
        private final List<Branch> branches = new ArrayList<>();

        private Burst(int targetId, Vec3 offset, Vec3 middle, float bornAt, boolean dead, float amount) {
            this.targetId = targetId;
            this.offset = offset;
            this.middle = middle;
            this.bornAt = bornAt;
            this.dead = dead;
            this.amount = amount;
        }

        private int hold() {
            return this.dead ? DEAD_HOLD_TICKS : HOLD_TICKS;
        }
    }

    private static final List<Burst> BURSTS = new ArrayList<>();

    private ThornBursts() {
    }

    static void clear() {
        BURSTS.clear();
    }

    static boolean isEmpty() {
        return BURSTS.isEmpty();
    }

    /** Out of the far side of {@code target}, the way the arrow was going. */
    static void hit(ClientLevel level, Entity target, Vec3 direction, float share, float amount, float now) {
        // Never far down: a shot from above would hide its branches in the ground.
        Vec3 way = new Vec3(direction.x, Math.max(direction.y, -0.12), direction.z).normalize();
        Vec3 offset = new Vec3(way.x * target.getBbWidth() * 0.3, target.getBbHeight() * 0.58, way.z * target.getBbWidth() * 0.3);
        Burst burst = new Burst(target.getId(), offset, target.position().add(offset), now, false, amount);
        RandomSource random = RandomSource.create(target.getId() * 31L + (long) now);
        float reach = SpectacleMath.reach(share, target.getBbHeight()) + target.getBbWidth() * 0.5f;
        int count = SpectacleMath.branches(share);
        for (int i = 0; i < count; i++) {
            // Most lean well out to the sides: the shooter stands straight in front, and must see them past the target's own body.
            grow(burst, random, way, i == 0 ? 0.08f : 0.40f + 0.75f * random.nextFloat(), reach * (i == 0 ? 1.0f : 0.55f + 0.4f * random.nextFloat()),
                    0.055f + 0.045f * reach);
        }
        add(burst);
        scatter(level, SpectacleContent.THORN_CHIP.get(), burst.middle, way, Math.round(10 * amount), 0.22, random);
        scatter(level, SpectacleContent.THORN_EMBER.get(), burst.middle, way, Math.round((8 + 14 * share) * amount), 0.32, random);
    }

    /** A few dead thorns standing out of the surface a Hunt struck. */
    static void miss(ClientLevel level, Vec3 position, Vec3 normal, float amount, float now) {
        Burst burst = new Burst(-1, Vec3.ZERO, position, now, true, amount);
        RandomSource random = RandomSource.create((long) (position.x * 71.0 + position.z * 131.0) + (long) now);
        for (int i = 0; i < 4; i++) {
            grow(burst, random, normal, 0.35f + 0.5f * random.nextFloat(), 0.45f + 0.3f * random.nextFloat(), 0.05f);
        }
        add(burst);
        scatter(level, SpectacleContent.THORN_CHIP.get(), position.add(normal.scale(0.1)), normal, Math.round(8 * amount), 0.12, random);
    }

    private static void add(Burst burst) {
        if (BURSTS.size() >= MAX_BURSTS) {
            BURSTS.remove(0);
        }
        BURSTS.add(burst);
    }

    /** One crooked branch leaning {@code lean} away from {@code way}, with a side thorn at each of its knees. */
    private static void grow(Burst burst, RandomSource random, Vec3 way, float lean, float length, float thick) {
        Vector3f heading = way.toVector3f();
        turn(heading, random, lean);
        if (!burst.dead) {
            heading.y = Math.max(heading.y, -0.25f);
            heading.normalize();
        }
        int knees = 4;
        float[] points = new float[(knees + 1) * 3];
        float[] radii = new float[knees + 1];
        radii[0] = thick;
        for (int i = 1; i <= knees; i++) {
            float step = length / knees * (0.8f + 0.4f * random.nextFloat());
            for (int axis = 0; axis < 3; axis++) {
                points[i * 3 + axis] = points[i * 3 - 3 + axis] + heading.get(axis) * step;
            }
            radii[i] = thick * (float) Math.pow(1.0f - i / (float) knees, 0.75);
            if (i < knees) {
                sideThorn(burst, random, points, i, heading, length * (0.16f + 0.12f * random.nextFloat()), radii[i] * 0.75f);
                turn(heading, random, 0.42f);
            }
        }
        burst.branches.add(new Branch(points, radii));
    }

    private static void sideThorn(Burst burst, RandomSource random, float[] points, int knee, Vector3f heading, float length, float thick) {
        Vector3f out = new Vector3f(heading);
        turn(out, random, 1.0f);
        float x = points[knee * 3];
        float y = points[knee * 3 + 1];
        float z = points[knee * 3 + 2];
        burst.branches.add(new Branch(new float[] {x, y, z, x + out.x * length, y + out.y * length, z + out.z * length}, new float[] {thick, 0.0f}));
    }

    /** Leans a direction by about {@code angle} radians, to a random side. */
    private static void turn(Vector3f heading, RandomSource random, float angle) {
        Vector3f any = new Vector3f(random.nextFloat() - 0.5f, random.nextFloat() - 0.5f, random.nextFloat() - 0.5f);
        Vector3f side = heading.cross(any, new Vector3f());
        if (side.lengthSquared() > 1.0e-6f) {
            heading.mul(Mth.cos(angle)).add(side.normalize().mul(Mth.sin(angle))).normalize();
        }
    }

    static void tick(ClientLevel level, float now) {
        BURSTS.removeIf(burst -> now >= burst.bornAt + burst.hold() + CRUMBLE_TICKS);
        for (Burst burst : BURSTS) {
            Entity target = burst.targetId < 0 ? null : level.getEntity(burst.targetId);
            if (target != null && target.isAlive()) {
                burst.middle = target.position().add(burst.offset);
            }
            if (now >= burst.bornAt + burst.hold()) {
                crumble(level, burst);
            }
        }
    }

    private static void crumble(ClientLevel level, Burst burst) {
        int embers = Math.round(Math.min(EMBERS_PER_TICK, burst.branches.size() / 4.0f + 1.0f) * burst.amount);
        ParticleOptions kind = burst.dead ? SpectacleContent.THORN_CHIP.get() : SpectacleContent.THORN_EMBER.get();
        for (int i = 0; i < (burst.dead ? Math.min(embers, 1) : embers); i++) {
            Branch branch = burst.branches.get(level.random.nextInt(burst.branches.size()));
            int at = level.random.nextInt(branch.radii().length) * 3;
            level.addParticle(kind, burst.middle.x + branch.points()[at], burst.middle.y + branch.points()[at + 1],
                    burst.middle.z + branch.points()[at + 2], (level.random.nextDouble() - 0.5) * 0.04, 0.0, (level.random.nextDouble() - 0.5) * 0.04);
        }
    }

    private static void scatter(ClientLevel level, ParticleOptions kind, Vec3 at, Vec3 way, int count, double speed, RandomSource random) {
        for (int i = 0; i < count; i++) {
            level.addParticle(kind, at.x, at.y, at.z,
                    way.x * speed * random.nextDouble() + (random.nextDouble() - 0.5) * speed,
                    way.y * speed * random.nextDouble() + (random.nextDouble() - 0.25) * speed,
                    way.z * speed * random.nextDouble() + (random.nextDouble() - 0.5) * speed);
        }
    }

    static void render(ClientLevel level, PoseStack pose, MultiBufferSource buffers, Vec3 camera, float partial, float now, boolean glow) {
        for (Burst burst : BURSTS) {
            if (burst.middle.distanceToSqr(camera) > SpectacleClient.MAX_DISTANCE_SQR || glow && burst.dead) {
                continue;
            }
            float age = now - burst.bornAt;
            float grown = SpectacleMath.easeOut((age + 0.5f) / GROW_TICKS);
            float gone = SpectacleMath.clamp((age - burst.hold()) / CRUMBLE_TICKS);
            // The light runs out of the branches before the wood does.
            Pass pass = glow
                    ? Pass.glow(buffers.getBuffer(AddedLight.of(ThornMesh.BARK_GLOW)), 1.0f - gone)
                    : Pass.bark(buffers.getBuffer(RenderType.entityCutoutNoCull(burst.dead ? ThornMesh.DEAD : ThornMesh.BARK)),
                            LevelRenderer.getLightColor(level, BlockPos.containing(burst.middle.add(0.0, burst.dead ? 0.3 : 0.0, 0.0))), 1.0f);
            Entity target = burst.targetId < 0 ? null : level.getEntity(burst.targetId);
            Vec3 middle = target != null && target.isAlive() ? target.getPosition(partial).add(burst.offset) : burst.middle;

            pose.pushPose();
            pose.translate(middle.x - camera.x, middle.y - camera.y, middle.z - camera.z);
            pose.scale(grown, grown, grown);
            for (Branch branch : burst.branches) {
                ThornMesh.draw(pose.last(), pass, branch.points(), gone <= 0.0f ? branch.radii() : thinned(branch.radii(), gone));
            }
            pose.popPose();
        }
    }

    /** A branch part way to dust: thinner all along, and gone from the tip first. */
    private static float[] thinned(float[] radii, float gone) {
        float[] thin = new float[radii.length];
        for (int i = 0; i < thin.length; i++) {
            float fromTip = 1.0f - i / (float) (thin.length - 1);
            thin[i] = radii[i] * SpectacleMath.clamp(1.0f + 0.6f * fromTip - 1.6f * gone);
        }
        return thin;
    }
}
