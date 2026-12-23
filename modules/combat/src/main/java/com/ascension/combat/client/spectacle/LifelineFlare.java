package com.ascension.combat.client.spectacle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Lifeline, on the gauntlet that gives it: as the shield comes up the stone on the back of the hand bursts into red light and the whole fist glows like
 * metal out of a fire; while the shield holds it beats like a heart, and when the shield is gone it goes dark.
 *
 * <p>Keeps network ids and times. The game itself tells every client how much of a player's shield is left.
 */
public final class LifelineFlare {

    private static final float FLASH_TICKS = 12.0f;
    private static final float BEAT_TICKS = 18.0f;
    /** Red light: what is left of the gold pictures when most of their green is taken out. */
    private static final float RED = 1.0f;
    private static final float GREEN = 0.32f;
    private static final float BLUE = 0.34f;

    private record Flare(float from, float until) {
    }

    private static final Map<Integer, Flare> FLARES = new HashMap<>();

    private LifelineFlare() {
    }

    static void clear() {
        FLARES.clear();
    }

    static void begin(int entityId, int ticks, float now) {
        FLARES.put(entityId, new Flare(now, now + ticks));
    }

    static void tick(ClientLevel level, float now) {
        FLARES.entrySet().removeIf(entry -> now > entry.getValue().until || !(level.getEntity(entry.getKey()) instanceof LivingEntity wearer)
                || now > entry.getValue().from + FLASH_TICKS && wearer.getAbsorptionAmount() <= 0.0f);
    }

    /** How hot the gauntlet is, 0 to 1. */
    public static float heat(LivingEntity wearer) {
        Flare flare = FLARES.get(wearer.getId());
        if (flare == null) {
            return 0.0f;
        }
        float age = age(flare);
        float flash = SpectacleMath.clamp(1.0f - age / FLASH_TICKS);
        return Math.max(flash, 0.12f + 0.5f * beat(age));
    }

    private static float age(Flare flare) {
        return SpectacleClient.now(net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false)) - flare.from;
    }

    /** Two beats close together and a rest. */
    private static float beat(float age) {
        float at = age % BEAT_TICKS;
        float first = SpectacleMath.clamp(1.0f - at / 5.0f);
        float second = at < 5.0f ? 0.0f : SpectacleMath.clamp(1.0f - (at - 5.0f) / 7.0f) * 0.7f;
        return Math.max(first * first, second * second);
    }

    /** The light round the fist, seen from outside. {@code heart} is relative to the camera. */
    public static void light(MultiBufferSource buffers, PoseStack.Pose pose, Camera camera, LivingEntity wearer, Vec3 heart, float size) {
        Flare flare = FLARES.get(wearer.getId());
        if (flare == null) {
            return;
        }
        float age = age(flare);
        float flash = SpectacleMath.clamp(1.0f - age / FLASH_TICKS);
        float grown = SpectacleMath.easeOut(SpectacleMath.clamp(age / 4.0f));
        int halo = tint(0.45f * beat(age) + flash);
        int rays = tint(flash);
        Radiance.facing(buffers, pose, camera, Radiance.HALO, heart, size * (0.55f + 0.75f * grown * flash), 0.0f, halo, -0.25f);
        if (flash > 0.0f) {
            Radiance.facing(buffers, pose, camera, Radiance.RAYS, heart, size * 1.7f * grown, age * 0.03f, rays, -0.22f);
            Radiance.facing(buffers, pose, camera, Radiance.RAYS_FINE, heart, size * 2.2f * grown, 1.0f - age * 0.02f, rays, -0.22f);
        }
    }

    /** The same in the wearer's own hand; {@code heart} is in the eye's space, and the pose brings it back to the game's. */
    public static void inHand(MultiBufferSource buffers, PoseStack.Pose pose, LivingEntity wearer, Vector3f heart) {
        Flare flare = FLARES.get(wearer.getId());
        if (flare == null) {
            return;
        }
        float age = age(flare);
        float flash = SpectacleMath.clamp(1.0f - age / FLASH_TICKS);
        float grown = SpectacleMath.easeOut(SpectacleMath.clamp(age / 4.0f));
        square(buffers, pose, Radiance.HALO, heart, 0.28f + 0.3f * grown * flash, 0.0f, tint(0.4f * beat(age) + 0.8f * flash));
        if (flash > 0.0f) {
            square(buffers, pose, Radiance.RAYS, heart, 0.75f * grown, age * 0.03f, tint(0.8f * flash));
        }
    }

    private static void square(MultiBufferSource buffers, PoseStack.Pose pose, ResourceLocation picture, Vector3f at, float radius, float roll, int colour) {
        float x = Mth.cos(roll) * radius;
        float y = Mth.sin(roll) * radius;
        float z = at.z() + 0.12f;
        VertexConsumer buffer = buffers.getBuffer(RenderType.eyes(picture));
        Radiance.vertex(buffer, pose, at.x() - x + y, at.y() - y - x, z, 0.0f, 1.0f, colour);
        Radiance.vertex(buffer, pose, at.x() + x + y, at.y() + y - x, z, 1.0f, 1.0f, colour);
        Radiance.vertex(buffer, pose, at.x() + x - y, at.y() + y + x, z, 1.0f, 0.0f, colour);
        Radiance.vertex(buffer, pose, at.x() - x - y, at.y() - y + x, z, 0.0f, 0.0f, colour);
    }

    private static int tint(float strength) {
        float value = SpectacleMath.clamp(strength) * 255.0f;
        return FastColor.ARGB32.color(255, Math.round(value * RED), Math.round(value * GREEN), Math.round(value * BLUE));
    }
}
