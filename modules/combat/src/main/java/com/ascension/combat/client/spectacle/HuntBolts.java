package com.ascension.combat.client.spectacle;

import com.ascension.combat.client.AddedLight;
import com.ascension.combat.client.spectacle.ThornMesh.Pass;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * A Hunt in the air: a dark barbed bolt drawn over the arrow, and a crimson tail that fades behind it. The tail is made of where the arrow has
 * been, so it goes on if the arrow does and dies away by itself when the arrow stops. Also the thin ring that opens where the shot left the bow.
 */
final class HuntBolts {

    private static final int MAX_BOLTS = 32;
    private static final int TAIL_POINTS = 7;
    /** How long the tail hangs in the air once the arrow is gone. */
    private static final int FADE_TICKS = 9;
    /** How long to wait for an arrow whose cue came first: they arrive a moment apart, never a second. */
    private static final int WAIT_TICKS = 20;
    private static final int RING_TICKS = 6;
    private static final ResourceLocation TAIL = ThornMesh.texture("tail");
    private static final ResourceLocation RING = ThornMesh.texture("ring");

    private static final float[] BODY_RADII = {0.03f, 0.085f, 0.105f, 0.075f, 0.0f};
    private static final float[] BODY_AT = {-1.05f, -0.75f, -0.2f, 0.2f, 0.55f};

    private static final class Bolt {
        private final float bornAt;
        private final Vec3 from;
        private final List<Vec3> tail = new ArrayList<>(TAIL_POINTS);
        private boolean seen;
        /** When the arrow stopped being a Hunt in the air, or -1. */
        private float goneAt = -1.0f;

        private Bolt(float bornAt, Vec3 from) {
            this.bornAt = bornAt;
            this.from = from;
            this.tail.add(from);
        }

        private void end(Vec3 at, float now) {
            if (this.goneAt < 0.0f) {
                this.goneAt = now;
                if (at != null) {
                    this.tail.add(at);
                }
            }
        }
    }

    private record Ring(Vec3 position, Vec3 direction, float bornAt) {
    }

    private static final Map<Integer, Bolt> BOLTS = new HashMap<>();
    private static final List<Ring> RINGS = new ArrayList<>();

    private HuntBolts() {
    }

    static void clear() {
        BOLTS.clear();
        RINGS.clear();
    }

    static boolean isEmpty() {
        return BOLTS.isEmpty() && RINGS.isEmpty();
    }

    static void loose(int arrowId, Vec3 position, Vec3 direction, float now) {
        if (BOLTS.size() < MAX_BOLTS) {
            BOLTS.put(arrowId, new Bolt(now, position));
            RINGS.add(new Ring(position.add(direction.scale(1.3)), direction, now));
        }
    }

    /** Whether this arrow is a Hunt that has met nothing yet that stops it. */
    static boolean inTheAir(int arrowId) {
        Bolt bolt = BOLTS.get(arrowId);
        return bolt != null && bolt.goneAt < 0.0f;
    }

    /** Whether a Hunt left from near here a moment ago. */
    static boolean justLoosed(Vec3 at, double reach) {
        float now = SpectacleClient.now(0.0f);
        for (Bolt bolt : BOLTS.values()) {
            if (now - bolt.bornAt <= 1.0f && bolt.from.distanceToSqr(at) < reach * reach) {
                return true;
            }
        }
        return false;
    }

    /** The arrow is in the ground: it is an ordinary arrow again, and only its tail is left to fade. */
    static void land(int arrowId, Vec3 at, float now) {
        Bolt bolt = BOLTS.get(arrowId);
        if (bolt != null) {
            bolt.end(at, now);
        }
    }

    /** A Hunt struck somebody at this place: its tail runs all the way there. The bolt ends when its arrow does, not here. */
    static void struck(Vec3 at) {
        for (Bolt bolt : BOLTS.values()) {
            if (bolt.goneAt < 0.0f && bolt.tail.get(bolt.tail.size() - 1).distanceToSqr(at) < 36.0) {
                bolt.tail.add(at);
                return;
            }
        }
    }

    static void tick(ClientLevel level, float now) {
        RINGS.removeIf(ring -> now >= ring.bornAt() + RING_TICKS);
        for (Iterator<Map.Entry<Integer, Bolt>> it = BOLTS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Bolt> entry = it.next();
            Bolt bolt = entry.getValue();
            Entity arrow = level.getEntity(entry.getKey());
            if (bolt.goneAt >= 0.0f) {
                if (now >= bolt.goneAt + FADE_TICKS) {
                    it.remove();
                }
            } else if (arrow != null) {
                bolt.seen = true;
                bolt.tail.add(arrow.position());
                while (bolt.tail.size() > TAIL_POINTS) { // more than one over when it has gone through somebody
                    bolt.tail.remove(0);
                }
            } else if (bolt.seen || now >= bolt.bornAt + WAIT_TICKS) {
                bolt.end(null, now);
            }
        }
    }

    static void render(ClientLevel level, PoseStack pose, MultiBufferSource buffers, Vec3 camera, float partial, boolean glow) {
        for (Map.Entry<Integer, Bolt> entry : BOLTS.entrySet()) {
            Entity arrow = entry.getValue().goneAt >= 0.0f ? null : level.getEntity(entry.getKey());
            if (arrow == null || arrow.distanceToSqr(camera) > SpectacleClient.MAX_DISTANCE_SQR) {
                continue;
            }
            Vec3 at = arrow.getPosition(partial);
            Vec3 way = arrow.getDeltaMovement();
            if (way.lengthSqr() < 1.0e-6) {
                continue;
            }
            way = way.normalize();
            // It leaves from the shooter's own eye, so it grows to its size over its first blocks and never fills their view.
            float size = SpectacleMath.clamp((float) (at.distanceTo(camera) - 2.5) / 3.0f);
            if (size <= 0.0f) {
                continue;
            }
            Pass pass = glow
                    ? Pass.glow(buffers.getBuffer(AddedLight.of(ThornMesh.BOLT_GLOW)), 1.0f)
                    : Pass.bark(buffers.getBuffer(RenderType.entityCutoutNoCull(ThornMesh.BARK)),
                            LevelRenderer.getLightColor(level, arrow.blockPosition()), 1.0f);
            pose.pushPose();
            pose.translate(at.x - camera.x, at.y - camera.y, at.z - camera.z);
            pose.scale(size, size, size);
            bolt(pose.last(), pass, way);
            pose.popPose();
        }
    }

    /** The body, and three rows of barbs swept back along it. */
    private static void bolt(PoseStack.Pose pose, Pass pass, Vec3 way) {
        float[] points = new float[BODY_AT.length * 3];
        for (int i = 0; i < BODY_AT.length; i++) {
            put(points, i, way.scale(BODY_AT[i]));
        }
        ThornMesh.draw(pose, pass, points, BODY_RADII);

        Vec3 side = way.cross(Math.abs(way.y) > 0.9 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0)).normalize();
        Vec3 up = side.cross(way);
        for (int row = 0; row < 3; row++) {
            for (int s = 0; s < 3; s++) {
                double angle = (s + row * 0.5) * 2.0 * Math.PI / 3.0;
                Vec3 out = side.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
                Vec3 root = way.scale(0.05 - row * 0.32);
                float[] barb = new float[6];
                put(barb, 0, root.add(out.scale(0.05)));
                put(barb, 1, root.add(out.scale(0.26)).add(way.scale(-0.28)));
                ThornMesh.draw(pose, pass, barb, new float[] {0.045f, 0.0f});
            }
        }
    }

    private static void put(float[] points, int i, Vec3 point) {
        points[i * 3] = (float) point.x;
        points[i * 3 + 1] = (float) point.y;
        points[i * 3 + 2] = (float) point.z;
    }

    /** The tails and the rings, which are only light: drawn after everything solid. */
    static void renderLight(ClientLevel level, PoseStack pose, MultiBufferSource buffers, Vec3 camera, float partial, float now) {
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        for (Map.Entry<Integer, Bolt> entry : BOLTS.entrySet()) {
            Bolt bolt = entry.getValue();
            Entity arrow = bolt.goneAt >= 0.0f ? null : level.getEntity(entry.getKey());
            float left = bolt.goneAt < 0.0f ? 1.0f : SpectacleMath.clamp(1.0f - (now - bolt.goneAt) / FADE_TICKS);
            List<Vec3> line = new ArrayList<>(bolt.tail);
            if (arrow != null) {
                // The last point is where the arrow is this tick; the head of the tail must be where it is drawn this frame.
                if (line.size() > 1) {
                    line.remove(line.size() - 1);
                }
                line.add(arrow.getPosition(partial));
            }
            if (line.size() >= 2) {
                tail(pose.last(), buffers.getBuffer(RenderType.entityTranslucentEmissive(TAIL)), line, camera, left);
            }
        }
        for (Ring ring : RINGS) {
            ring(pose.last(), buffers.getBuffer(RenderType.entityTranslucentEmissive(RING)), ring, now);
        }
        pose.popPose();
    }

    private static void tail(PoseStack.Pose pose, VertexConsumer consumer, List<Vec3> line, Vec3 camera, float left) {
        int last = line.size() - 1;
        for (int i = 0; i < last; i++) {
            Vec3 from = line.get(i);
            Vec3 to = line.get(i + 1);
            Vec3 along = to.subtract(from);
            Vec3 across = along.cross(from.subtract(camera));
            if (across.lengthSqr() < 1.0e-6) {
                continue;
            }
            across = across.normalize();
            float f0 = i / (float) last;
            float f1 = (i + 1) / (float) last;
            tailVertex(pose, consumer, from, across.scale(0.16 * f0), f0, 0.0f, camera, left);
            tailVertex(pose, consumer, from, across.scale(-0.16 * f0), f0, 1.0f, camera, left);
            tailVertex(pose, consumer, to, across.scale(-0.16 * f1), f1, 1.0f, camera, left);
            tailVertex(pose, consumer, to, across.scale(0.16 * f1), f1, 0.0f, camera, left);
        }
    }

    private static void tailVertex(PoseStack.Pose pose, VertexConsumer consumer, Vec3 at, Vec3 aside, float along, float v, Vec3 camera,
            float left) {
        // Nothing near the eye: the shooter looks straight down their own tail, and it must not cover the crosshair.
        float near = SpectacleMath.clamp((float) (at.distanceTo(camera) - 2.0) / 4.0f);
        light(pose, consumer, at.add(aside), along, v, along * 0.9f * near * left);
    }

    private static void ring(PoseStack.Pose pose, VertexConsumer consumer, Ring ring, float now) {
        float age = SpectacleMath.clamp((now - ring.bornAt()) / RING_TICKS);
        double size = 0.15 + 0.45 * SpectacleMath.easeOut(age);
        Vec3 way = ring.direction();
        Vec3 side = way.cross(Math.abs(way.y) > 0.9 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0)).normalize().scale(size);
        Vec3 up = side.cross(way);
        float alpha = 0.9f * (1.0f - age);
        light(pose, consumer, ring.position().subtract(side).subtract(up), 0.0f, 0.0f, alpha);
        light(pose, consumer, ring.position().add(side).subtract(up), 1.0f, 0.0f, alpha);
        light(pose, consumer, ring.position().add(side).add(up), 1.0f, 1.0f, alpha);
        light(pose, consumer, ring.position().subtract(side).add(up), 0.0f, 1.0f, alpha);
    }

    private static void light(PoseStack.Pose pose, VertexConsumer consumer, Vec3 at, float u, float v, float alpha) {
        consumer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z)
                .setColor(1.0f, 1.0f, 1.0f, Mth.clamp(alpha, 0.0f, 1.0f))
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0.0f, 1.0f, 0.0f);
    }
}
