package com.ascension.compat.immersivedamageindicators.internal;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

import toni.immersivedamageindicators.particle.DamageParticle;
import toni.immersivemessages.api.ImmersiveMessage;
import toni.lib.animation.Binding;
import toni.lib.animation.easing.EasingType;

/**
 * How a beat's number behaves (Sanchit, 2026-12-24: quiet). A hit's number bursts out at twice its size and shoots up two blocks. This one is half as big, stands
 * still close over the head, under the hits' numbers, comes and goes softly, and is gone when the next beat brings the next one. Where it would lie on another
 * enemy's it stands a row higher; where three rows are taken it is left out, and the enemy's motes have to do.
 */
final class QuietNumber {

    private static final float SIZE = 0.8f;
    private static final int LIFE = 10;
    private static final float FADE = 2.5f;
    /** Over the feet, in blocks: where a hit's number comes to rest. */
    private static final float HEIGHT = 2.0f;
    /** Upwards from there, in the letters' own pixels. A hit's number has 24. */
    private static final float LIFT = 8.0f;
    /** A pixel of a letter, seen from one block away: the number is as big on the screen from any distance. */
    private static final double PIXEL = 0.006 * SIZE;
    private static final double ROW = 10.0 * PIXEL;
    private static final double WIDE = 26.0 * PIXEL;
    private static final int ROWS = 3;

    /** Where numbers stand on the screen, and until which tick. Nothing of the level (ADR-0007), and never more than a second of it. */
    private record Place(double across, double up, long until) {
    }

    private static final List<Place> TAKEN = new ArrayList<>();

    private QuietNumber() {
    }

    static void show(DamageParticle particle, ImmersiveMessage message, int color) {
        Minecraft mc = Minecraft.getInstance();
        long born = mc.level == null ? 0L : mc.level.getGameTime();
        float height = HEIGHT + freeRow(mc.gameRenderer.getMainCamera(), particle.getPos().add(0.0, HEIGHT, 0.0), born);
        boolean room = height < 1000.0f;
        // It does not rise: the particle's own drift is over before it begins.
        particle.setParticleSpeed(0.0, 0.0, 0.0);
        particle.visualDY = room ? height : HEIGHT;
        particle.prevVisualDY = particle.visualDY;
        particle.setLifetime(room ? LIFE : 0);
        int full = particle.opacity;
        // The colour is read from the timeline again after the pose, so it has to be in there. Of two that run at once the later one counts.
        message.animation.transition(Binding.Color, 0f, 99f, color, color, EasingType.EaseOutSine);
        message.onPoseMessage = (msg, animation, context, bgOffset, anchor, align, objectWidth, objectHeight) -> {
            float age = mc.level == null ? LIFE : mc.level.getGameTime() - born + mc.getTimer().getGameTimeDeltaPartialTick(false);
            float seen = Mth.clamp(Math.min(age, LIFE - age) / FADE, 0.0f, 1.0f);
            particle.opacity = Math.max(8, (int) (full * seen * seen * (3.0f - 2.0f * seen))); // the font takes less than 4 for "nobody said", and draws it whole
            context.pose().translate(objectWidth / 2f, objectHeight / 2f - LIFT, 0f);
            context.pose().scale(SIZE, SIZE, SIZE);
            context.pose().translate(objectWidth / -2f, objectHeight / -2f, 0f);
            return animation.getKeyframe();
        };
    }

    /** How many blocks higher this number has to stand to be read, or far too many when there is no room for it. */
    private static float freeRow(Camera camera, Vec3 at, long now) {
        TAKEN.removeIf(place -> place.until <= now || place.until > now + LIFE);
        Vec3 way = at.subtract(camera.getPosition());
        double deep = dot(way, camera.getLookVector());
        if (deep < 0.1) {
            return 0.0f; // behind whoever looks
        }
        double across = dot(way, camera.getLeftVector()) / deep;
        double up = dot(way, camera.getUpVector()) / deep;
        for (int row = 0; row < ROWS; row++) {
            double here = up + row * ROW;
            if (TAKEN.stream().noneMatch(place -> Math.abs(place.across - across) < WIDE && Math.abs(place.up - here) < ROW * 0.95)) {
                TAKEN.add(new Place(across, here, now + LIFE - 1));
                return (float) (row * ROW * deep);
            }
        }
        return Float.MAX_VALUE;
    }

    private static double dot(Vec3 way, Vector3f along) {
        return way.x * along.x() + way.y * along.y() + way.z * along.z();
    }
}
