package com.ascension.combat.client.ultimate;

import com.ascension.combat.client.spectacle.Likeness;
import com.ascension.combat.internal.CombatClientConfig;
import com.ascension.combat.internal.ultimate.Sight;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * The player's own view while they aim an ultimate, use it or finish a mob: it draws back so that they see themselves do it, and afterwards returns to what
 * they had, first person or third. It glides from wherever it is to wherever it should be, never through a wall, and always keeps to the player, so that it
 * goes along with a ship. Of nobody else's view, and not at all with {@code ultimateCamera} off.
 */
public final class UltimateCamera {

    /** Where it stands and what it looks at, in the world. {@code narrow}: 1 as the player has it, less as through a longer lens, which brings what is far behind them nearer. */
    record Shot(Vec3 from, Vec3 to, float narrow) {

        Shot(Vec3 from, Vec3 to) {
            this(from, to, 1.0f);
        }
    }

    private static final float GLIDE = 7.0f;
    /** Nearer to the head than this, and one would look at it from inside. */
    private static final double INSIDE = 0.75;

    /** What the player had, or null while the view is theirs. */
    private static CameraType before;
    /** What it shows now: the aiming, a show, or null on the way home. */
    private static Object subject;
    private static int side = 1;
    private static float startedAt;
    private static Vec3 fromOffset = Vec3.ZERO;
    private static float fromYaw;
    private static float fromPitch;
    /** The last frame: from the player's eyes, and the way it looked. */
    private static Vec3 offset = Vec3.ZERO;
    private static float yaw;
    private static float pitch;
    private static double room = 1.0;
    private static float narrow = 1.0f;
    private static float fromNarrow = 1.0f;
    private static float lastNow;
    private static int ticks;

    private UltimateCamera() {
    }

    static void register(IEventBus gameBus) {
        gameBus.addListener(EventPriority.LOW, UltimateCamera::turn);
        gameBus.addListener(EventPriority.LOWEST, UltimateCamera::place);
        gameBus.addListener(UltimateCamera::notFromInside);
        gameBus.addListener(EventPriority.LOWEST, (ViewportEvent.ComputeFov event) -> {
            if (before != null && narrow != 1.0f && event.usedConfiguredFov() && event.getCamera().getEntity() == Minecraft.getInstance().player) {
                event.setFOV(Math.toDegrees(2.0 * Math.atan(Math.tan(Math.toRadians(event.getFOV()) / 2.0) * narrow)));
            }
        });
        gameBus.addListener(EventPriority.LOWEST, (CalculatePlayerTurnEvent event) -> {
            if (holds()) {
                event.setMouseSensitivity(-0.2F / 0.6F); // the game multiplies by 0.6 and adds 0.2: nought
            }
        });
    }

    private static boolean holds() {
        Show show = UltimateView.own();
        return show != null && show.holds();
    }

    static void clear() {
        if (before != null) {
            Minecraft.getInstance().options.setCameraType(before);
        }
        before = null;
        subject = null;
    }

    /** Once a tick: whose turn it is. */
    static void tick() {
        ticks++;
        Minecraft mc = Minecraft.getInstance();
        Object wanted = null;
        if (CombatClientConfig.INSTANCE.ultimateCamera.get() && mc.player != null && mc.getCameraEntity() == mc.player) {
            Show show = UltimateView.own();
            if (show != null && show.hasShot()) {
                wanted = show;
            } else if (Aiming.isOn()) {
                wanted = Aiming.class;
            }
        }
        if (wanted == null && subject == null && before != null && ticks > startedAt + GLIDE) {
            // Between two frames, never within one: the frame that was begun as a view from outside would still draw the hand.
            mc.options.setCameraType(before);
            before = null;
        }
        if (wanted == subject || before == null && wanted == null) {
            return;
        }
        if (before == null) {
            before = mc.options.getCameraType();
            offset = own(mc.player, before, mc.player.getViewVector(1.0f));
            yaw = mc.player.getYRot();
            pitch = mc.player.getXRot();
            room = 1.0;
            narrow = 1.0f;
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
        subject = wanted;
        fromOffset = offset;
        fromYaw = yaw;
        fromPitch = pitch;
        fromNarrow = narrow;
        startedAt = ticks;
        if (wanted instanceof Show show) {
            side = roomier(mc.player, show);
        }
    }

    /** The side on which the view has more room, right if both are free. */
    private static int roomier(LocalPlayer player, Show show) {
        Vec3 eye = player.getEyePosition();
        double[] free = new double[2];
        for (int i = 0; i < 2; i++) {
            for (float age : show.lookingAhead()) {
                Shot shot = show.shot(age, player.position(), i == 0 ? 1 : -1);
                free[i] += free(player, eye, shot.from.subtract(eye));
            }
        }
        return free[1] > free[0] + 0.3 ? -1 : 1;
    }

    /** What their own view would be: at the eyes, or four blocks behind them. */
    private static Vec3 own(LocalPlayer player, CameraType type, Vec3 look) {
        if (type.isFirstPerson()) {
            return Vec3.ZERO;
        }
        Vec3 back = look.scale(type.isMirrored() ? 4.0 : -4.0);
        return back.scale(free(player, player.getEyePosition(), back));
    }

    private static void turn(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (before == null || player == null || mc.getCameraEntity() != player) {
            return;
        }
        float partial = (float) event.getPartialTick();
        float now = ticks + partial;
        Vec3 eye = player.getEyePosition(partial);
        Vec3 look = Vec3.directionFromRotation(event.getPitch(), event.getYaw());
        Vec3 to;
        float toYaw = event.getYaw();
        float toPitch = event.getPitch();
        float toNarrow = 1.0f;
        if (subject instanceof Show show) {
            Shot shot = show.shot(show.age + partial, player.getPosition(partial), side);
            to = clipped(player, eye, shot.from.subtract(eye), now);
            toNarrow = shot.narrow;
            Vec3 way = shot.to.subtract(eye.add(to));
            toYaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
            toPitch = (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
        } else if (subject != null) {
            // Over the right shoulder, so that they do not stand in their own way.
            Vec3 right = Vec3.directionFromRotation(0.0f, event.getYaw() + 90.0f);
            to = clipped(player, eye, look.scale(-4.6).add(right.scale(1.3)).add(0.0, 0.55, 0.0), now);
        } else {
            to = own(player, before, look);
            if (before.isMirrored()) {
                toYaw += 180.0f;
                toPitch = -toPitch;
            }
        }
        float t = Show.smooth(Mth.clamp((now - startedAt) / GLIDE, 0.0f, 1.0f));
        offset = fromOffset.lerp(to, t);
        yaw = Mth.rotLerp(t, fromYaw, toYaw);
        pitch = Mth.lerp(t, fromPitch, toPitch);
        narrow = Mth.lerp(t, fromNarrow, toNarrow);
        event.setYaw(yaw);
        event.setPitch(pitch);
        lastNow = now;
    }

    /** Drawn in at once by a wall, and let out again slowly. */
    private static Vec3 clipped(LocalPlayer player, Vec3 eye, Vec3 to, float now) {
        double free = free(player, eye, to);
        room = free < room ? free : room + (free - room) * Math.min(1.0, Math.max(0.0f, now - lastNow) * 0.25);
        return to.scale(room);
    }

    /** What share of the way from the eyes is free for a view with its corners. */
    private static double free(LocalPlayer player, Vec3 eye, Vec3 to) {
        double far = to.length();
        if (far < 0.01) {
            return 1.0;
        }
        double free = far;
        for (int i = 0; i < 8; i++) {
            Vec3 corner = eye.add(((i & 1) * 2 - 1) * 0.12, ((i >> 1 & 1) * 2 - 1) * 0.12, ((i >> 2 & 1) * 2 - 1) * 0.12);
            free = Math.min(free, far * Sight.along(player.level(), corner, corner.add(to), ClipContext.Block.VISUAL, player).share());
        }
        return free >= far ? 1.0 : Math.max(0.0, free - 0.05) / far;
    }

    /** The game asks how far back a third person view stands at the very moment when it has put it at the player's eyes. */
    private static void place(CalculateDetachedCameraDistanceEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (before != null && mc.player != null && event.getCamera().getEntity() == mc.player) {
            event.getCamera().setPosition(event.getCamera().getPosition().add(offset));
            event.setDistance(0.0f);
        }
    }

    private static void notFromInside(RenderPlayerEvent.Pre event) {
        if (before != null && !Likeness.isTaking() && event.getEntity() == Minecraft.getInstance().player && offset.lengthSqr() < INSIDE * INSIDE) {
            event.setCanceled(true);
        }
    }
}
