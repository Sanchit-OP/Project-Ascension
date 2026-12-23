package com.ascension.combat.client.spectacle;

import com.ascension.combat.client.AddedLight;
import com.ascension.combat.client.spectacle.ThornMesh.Pass;
import com.ascension.combat.internal.net.SpectaclePayload;
import com.ascension.combat.internal.weapons.HeartwoodOfPallasEffects;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Corruption on a target: one thorn for each stack, in a ring round its feet, so the stacks can be counted from across the fight. They wilt in the
 * last second and a half, and when a Hunt uses them up they snap shut on the target. {@link CorruptionVeins} draws the same state on its skin.
 */
final class CorruptionMarks {

    private static final int MAX_MARKS = 64;
    private static final int CLOSE_TICKS = 3;
    private static final int GROW_TICKS = 5;

    /** A target's stacks, by the server's word; {@code closedAt} is when a Hunt used them, or -1. */
    private static final class Mark {
        private int stacks;
        private float expiresAt;
        private float closedAt = -1.0f;
        private final float[] bornAt = new float[SpectacleMath.MAX_THORNS];
    }

    /** By network id. Ids only: an entity that has gone is looked up, not found, and forgotten. */
    private static final Map<Integer, Mark> MARKS = new HashMap<>();

    private CorruptionMarks() {
    }

    static void clear() {
        MARKS.clear();
    }

    /** New stacks on a target. Returns how many it now shows. */
    static void set(SpectaclePayload cue, float now) {
        Mark mark = MARKS.get(cue.subjectId());
        if (mark == null || mark.closedAt >= 0.0f || cue.count() < mark.stacks) {
            if (mark == null && MARKS.size() >= MAX_MARKS) {
                return;
            }
            mark = new Mark();
            MARKS.put(cue.subjectId(), mark);
        }
        Arrays.fill(mark.bornAt, Math.min(mark.stacks, SpectacleMath.MAX_THORNS), Math.min(cue.count(), SpectacleMath.MAX_THORNS), now);
        mark.stacks = cue.count();
        mark.expiresAt = now + cue.strength() * HeartwoodOfPallasEffects.CORRUPTION_DECAY_TICKS;
    }

    static void close(int targetId, float now) {
        Mark mark = MARKS.get(targetId);
        if (mark != null) {
            mark.closedAt = now;
        }
    }

    static void tick(ClientLevel level, float now) {
        MARKS.entrySet().removeIf(entry -> {
            Mark mark = entry.getValue();
            Entity target = level.getEntity(entry.getKey());
            return target == null || !target.isAlive() && mark.closedAt < 0.0f
                    || now >= mark.expiresAt || mark.closedAt >= 0.0f && now >= mark.closedAt + CLOSE_TICKS;
        });
    }

    /** How far the veins have spread on this entity, 0 to 4. */
    static int veinStage(int entityId) {
        Mark mark = MARKS.get(entityId);
        return mark == null || mark.closedAt >= 0.0f ? 0 : SpectacleMath.veinStage(mark.stacks);
    }

    static float wilt(int entityId, float now) {
        Mark mark = MARKS.get(entityId);
        return mark == null ? 0.0f : SpectacleMath.wilt(mark.expiresAt - now);
    }

    static boolean isEmpty() {
        return MARKS.isEmpty();
    }

    static void render(ClientLevel level, PoseStack pose, MultiBufferSource buffers, Vec3 camera, float partial, float now, boolean glow) {
        for (Map.Entry<Integer, Mark> entry : MARKS.entrySet()) {
            Entity target = level.getEntity(entry.getKey());
            if (target == null || target.distanceToSqr(camera) > SpectacleClient.MAX_DISTANCE_SQR || target.isInvisible()) {
                continue;
            }
            Mark mark = entry.getValue();
            float wilt = SpectacleMath.wilt(mark.expiresAt - now);
            Pass pass = glow
                    ? Pass.glow(buffers.getBuffer(AddedLight.of(ThornMesh.BARK_GLOW)), (1.0f - wilt) * (0.8f + 0.2f * Mth.sin(now * 0.25f)))
                    : Pass.bark(buffers.getBuffer(RenderType.entityCutoutNoCull(ThornMesh.BARK)),
                            LevelRenderer.getLightColor(level, target.blockPosition().above(target.getBbHeight() > 1.0f ? 1 : 0)), 1.0f - 0.45f * wilt);

            pose.pushPose();
            pose.translate(Mth.lerp(partial, target.xo, target.getX()) - camera.x, Mth.lerp(partial, target.yo, target.getY()) - camera.y,
                    Mth.lerp(partial, target.zo, target.getZ()) - camera.z);
            ring(pose.last(), pass, target, mark, wilt, now);
            pose.popPose();
        }
    }

    private static void ring(PoseStack.Pose pose, Pass pass, Entity target, Mark mark, float wilt, float now) {
        float radius = Math.min(target.getBbWidth() * 0.5f + 0.18f, 5.0f);
        float height = Mth.clamp(target.getBbHeight() * 0.36f, 0.42f, 1.5f);
        float shut = mark.closedAt < 0.0f ? 0.0f : SpectacleMath.easeOut((now - mark.closedAt) / CLOSE_TICKS);
        int thorns = Math.min(mark.stacks, SpectacleMath.MAX_THORNS);
        float[] points = new float[12];
        float[] radii = new float[4];
        for (int i = 0; i < thorns; i++) {
            boolean outer = i >= SpectacleMath.RING_SLOTS;
            float grown = SpectacleMath.easeOut((now - mark.bornAt[i]) / GROW_TICKS);
            // The second ring stands outside the first, half a step round, so its thorns fill the gaps.
            double angle = Math.toRadians(now * 0.6) + (i % SpectacleMath.RING_SLOTS + (outer ? 0.5 : 0.0)) * 2.0 * Math.PI / SpectacleMath.RING_SLOTS;
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);
            float tall = height * grown * (outer ? 0.8f : 1.0f) * (1.0f - 0.55f * wilt);
            float foot = radius + (outer ? 0.62f : 0.34f) * (0.7f + 0.3f * height);
            foot = Mth.lerp(shut, foot, target.getBbWidth() * 0.35f);
            // Out of the ground, up, and in over the target like a claw; a wilting one falls outward instead.
            float tip = Mth.lerp(shut, Mth.lerp(wilt, radius - 0.10f, foot + 0.22f), 0.0f);
            put(points, 0, foot, -0.06f, cos, sin);
            put(points, 1, foot + 0.10f * (1.0f - shut), tall * 0.42f, cos, sin);
            put(points, 2, Mth.lerp(0.45f, foot, tip) + 0.03f, tall * 0.80f, cos, sin);
            put(points, 3, tip, tall * (1.0f - 0.35f * wilt), cos, sin);
            float thick = 0.075f * (0.7f + 0.45f * height) * grown;
            radii[0] = thick;
            radii[1] = thick * 0.85f;
            radii[2] = thick * 0.5f;
            radii[3] = 0.0f;
            ThornMesh.draw(pose, pass, points, radii);
        }
    }

    private static void put(float[] points, int i, float out, float y, float cos, float sin) {
        points[i * 3] = out * cos;
        points[i * 3 + 1] = y;
        points[i * 3 + 2] = out * sin;
    }
}
