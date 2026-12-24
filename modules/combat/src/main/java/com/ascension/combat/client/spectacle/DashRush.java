package com.ascension.combat.client.spectacle;

import com.ascension.combat.internal.net.DashPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * What a dash looks like through the dasher's own eyes. The trail everybody sees lies behind them, so without this they would see nothing of it: soft
 * streaks of cut air, or of Rocketbelt's burning fuel, hang along the way still to go and rush past on every side. Never in the middle, where the eyes are.
 *
 * <p>Drawn and not particles: the game's puffs of cloud are squares of a hand's width when one is that close. Holds places and numbers only (ADR-0007),
 * and nothing a quarter of a second after the dash.
 */
public final class DashRush {

    private static final float LIFE = 5.0f;
    private static final int EACH_TICK = 12;
    private static final double EYES = 0.9;

    /** {@code warm}: 0 for air; for fire from 0.4, red, to 1, nearly yellow. */
    private record Streak(Vec3 from, Vec3 along, float width, float warm, float born) {
    }

    private static final List<Streak> STREAKS = new ArrayList<>();

    private DashRush() {
    }

    static boolean isEmpty() {
        return STREAKS.isEmpty();
    }

    static void clear() {
        STREAKS.clear();
    }

    static void tick(int clock) {
        STREAKS.removeIf(streak -> clock - streak.born > LIFE);
    }

    /** One tick's share: {@code feet} is where the dasher is, {@code way} where they go, {@code next} how far the next tick takes them. */
    public static void stream(DashPayload.Trail kind, Vec3 feet, float height, Vec3 way, double next, RandomSource random) {
        boolean fire = kind == DashPayload.Trail.FIRE;
        Vec3 aside = new Vec3(way.z, 0.0, -way.x);
        for (int i = 0; i < EACH_TICK; i++) {
            // Round the line the eyes travel along; fire stays below it, at the belt and lower.
            double angle = Math.PI * (fire ? 1.02 + 0.96 * random.nextDouble() : 2.0 * (i + random.nextDouble()) / EACH_TICK);
            double off = fire ? 0.7 + 0.7 * random.nextDouble() : 0.8 + 1.1 * random.nextDouble();
            double up = Math.max(0.12, height * EYES + Math.sin(angle) * off);
            Vec3 from = feet.add(way.scale(next * (0.4 + 1.4 * random.nextDouble()))).add(aside.scale(Math.cos(angle) * off)).add(0.0, up, 0.0);
            double length = fire ? 0.5 + 0.7 * random.nextDouble() : 1.0 + 1.6 * random.nextDouble();
            float width = fire ? 0.05f + 0.06f * random.nextFloat() : 0.018f + 0.022f * random.nextFloat();
            STREAKS.add(new Streak(from, way.scale(length), width, fire ? 0.4f + 0.6f * random.nextFloat() : 0.0f, SpectacleClient.now(0.0f)));
        }
    }

    static void render(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 camera, float now) {
        if (STREAKS.isEmpty()) {
            return;
        }
        VertexConsumer buffer = buffers.getBuffer(com.ascension.combat.client.AddedLight.of(Radiance.STREAK));
        for (Streak streak : STREAKS) {
            float age = now - streak.born;
            float strength = Mth.clamp(age + 0.3f, 0.0f, 1.0f) * Mth.clamp((LIFE - age) / 3.0f, 0.0f, 1.0f);
            Vec3 a = streak.from.subtract(camera);
            Vec3 b = a.add(streak.along);
            Vec3 across = streak.along.cross(a);
            if (strength <= 0.01f || across.lengthSqr() < 1.0e-6) {
                continue;
            }
            across = across.normalize().scale(streak.width);
            int colour = streak.warm > 0.0f ? colour(strength, 1.0f, 0.2f + 0.5f * streak.warm, 0.04f + 0.14f * streak.warm) : colour(0.75f * strength, 0.86f, 0.95f, 1.0f);
            corner(buffer, pose, a, across, -1.0, 0.0f, 0.0f, colour);
            corner(buffer, pose, b, across, -1.0, 1.0f, 0.0f, colour);
            corner(buffer, pose, b, across, 1.0, 1.0f, 1.0f, colour);
            corner(buffer, pose, a, across, 1.0, 0.0f, 1.0f, colour);
            corner(buffer, pose, a, across, 1.0, 0.0f, 1.0f, colour);
            corner(buffer, pose, b, across, 1.0, 1.0f, 1.0f, colour);
            corner(buffer, pose, b, across, -1.0, 1.0f, 0.0f, colour);
            corner(buffer, pose, a, across, -1.0, 0.0f, 0.0f, colour);
        }
    }

    private static void corner(VertexConsumer buffer, PoseStack.Pose pose, Vec3 at, Vec3 across, double side, float u, float v, int colour) {
        Radiance.vertex(buffer, pose, (float) (at.x + across.x * side), (float) (at.y + across.y * side), (float) (at.z + across.z * side), u, v, colour);
    }

    private static int colour(float strength, float red, float green, float blue) {
        return FastColor.ARGB32.colorFromFloat(1.0f, red * strength, green * strength, blue * strength);
    }
}
