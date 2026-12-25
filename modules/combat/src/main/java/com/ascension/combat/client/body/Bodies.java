package com.ascension.combat.client.body;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.api.client.BodyMotions;
import com.ascension.combat.client.ultimate.UltimateView;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.slf4j.Logger;

/** The motions this client has read, and who is in the middle of one. Files and numbers only, no players (ADR-0007). */
public final class Bodies {

    /** A player's model is drawn a little smaller than its sixteenths. */
    static final float SIXTEENTH = 0.9375f / 16.0f;
    /** Sneaking lowers the whole model by this much; a pose that stands on its feet takes it back. */
    private static final float SNEAKING = 0.125f;

    private static final Logger LOGGER = LogUtils.getLogger();

    private static Map<ResourceLocation, Motion> motions = Map.of();

    /**
     * One player in the middle of a move.
     *
     * @param motion which, {@code assets/<namespace>/body_motion/<path>.json}
     * @param time   where in it, in ticks
     * @param reach  from the grip to the point of what is in the hand, in blocks as they see it
     * @param around how far to its right the game's own body has to be turned to face the way the motion plays, in degrees
     */
    public record Act(ResourceLocation motion, float time, float reach, float around) {

        public static ResourceLocation named(String name) {
            return ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, name);
        }
    }

    private Bodies() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterClientReloadListenersEvent event) -> event.registerReloadListener(new SimpleJsonResourceReloadListener(new Gson(), "body_motion") {
            @Override
            protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
                Map<ResourceLocation, Motion> read = new HashMap<>();
                files.forEach((id, file) -> {
                    try {
                        read.put(id, Motion.read(file.getAsJsonObject()));
                    } catch (RuntimeException e) {
                        LOGGER.error("Body motion {} cannot be read: {}", id, e.getMessage());
                    }
                });
                motions = read;
            }
        }));
    }

    /** Set once by a bridge that really moves bodies. */
    private static boolean moved;

    public static void connect() {
        moved = true;
    }

    /** Whether anything on this client moves bodies at all. If not, nothing may be drawn on a weapon that is not where a motion has it. */
    public static boolean areMoved() {
        return moved;
    }

    /** Somebody who is drawn in a pose for its own sake and not as they stand there, and that pose. */
    private static int posing = -1;
    private static @Nullable Act pose;

    /** From now until this is called again with nobody, a player is in this pose whatever they are in the middle of. */
    public static void pose(int playerId, @Nullable Act act) {
        posing = act == null ? -1 : playerId;
        pose = act;
    }

    private static @Nullable Act act(int playerId, float partial) {
        return playerId == posing ? pose : UltimateView.act(playerId, partial);
    }

    public static boolean isMoving(int playerId) {
        return act(playerId, 0.0f) != null;
    }

    public static @Nullable BodyMotions.Pose of(Player player, float partial) {
        Act act = act(player.getId(), partial);
        Motion motion = act == null ? null : motions.get(act.motion);
        float weight = motion == null ? 0.0f : motion.weight(act.time);
        return weight <= 0.0f ? null : new Posed(skeleton(motion, act), weight, act.around, player.getMainArm() == HumanoidArm.LEFT, player.isCrouching());
    }

    private static Skeleton skeleton(Motion motion, Act act) {
        return new Skeleton(motion.at(act.time), act.time, act.reach / SIXTEENTH);
    }

    /** Where the weapon in the main hand is: its grip and its point, from the player's feet, in the world's own directions; and the way its edge faces, one long. */
    public record Held(Vec3 grip, Vec3 point, Vec3 edge) {

        public Held from(Vec3 feet) {
            return new Held(grip.add(feet), point.add(feet), edge);
        }
    }

    /** @param facing level and one long, the way the motion plays. Null when there is no such motion */
    public static @Nullable Held held(Act act, Vec3 facing, boolean leftHanded) {
        Motion motion = motions.get(act.motion);
        if (motion == null) {
            return null;
        }
        Skeleton s = skeleton(motion, act);
        Vector3f point = new Vector3f(s.blade).mul(act.reach / SIXTEENTH).add(s.grip);
        Vec3 grip = world(s, s.grip, facing, leftHanded);
        Vec3 edge = world(s, new Vector3f(s.edge).mul(16.0f).add(s.grip), facing, leftHanded).subtract(grip).normalize();
        return new Held(grip, world(s, point, facing, leftHanded), edge);
    }

    private static Vec3 world(Skeleton s, Vector3f at, Vec3 facing, boolean leftHanded) {
        double turn = s.around;
        // Turned about the middle of the body, not about where it stands.
        double r = at.x - s.moved.x;
        double f = at.z - s.moved.z;
        double right = r * Math.cos(turn) + f * Math.sin(turn) + s.moved.x;
        double forward = f * Math.cos(turn) - r * Math.sin(turn) + s.moved.z;
        if (leftHanded) {
            right = -right;
        }
        Vec3 side = new Vec3(-facing.z, 0.0, facing.x);
        return side.scale(right * SIXTEENTH).add(facing.scale(forward * SIXTEENTH)).add(0.0, at.y * SIXTEENTH, 0.0);
    }

    private static final class Posed implements BodyMotions.Pose {

        private final Skeleton skeleton;
        private final float weight;
        private final float around;
        private final boolean mirrored;
        private final boolean sneaking;

        private Posed(Skeleton skeleton, float weight, float around, boolean mirrored, boolean sneaking) {
            this.skeleton = skeleton;
            this.weight = weight;
            this.around = around;
            this.mirrored = mirrored;
            this.sneaking = sneaking;
        }

        @Override
        public void part(BodyMotions.Part part, Vector3f place, Vector3f turn) {
            int box = switch (part) {
                case HEAD -> Skeleton.HEAD;
                case TORSO -> Skeleton.TORSO;
                case RIGHT_ARM -> mirrored ? Skeleton.LEFT_ARM : Skeleton.RIGHT_ARM;
                case LEFT_ARM -> mirrored ? Skeleton.RIGHT_ARM : Skeleton.LEFT_ARM;
                case RIGHT_LEG -> mirrored ? Skeleton.LEFT_LEG : Skeleton.RIGHT_LEG;
                case LEFT_LEG -> mirrored ? Skeleton.RIGHT_LEG : Skeleton.LEFT_LEG;
            };
            Vector3f to = new Vector3f(skeleton.place[box]);
            if (mirrored) {
                to.x = -to.x;
            }
            place.lerp(to, weight);
            mix(turn, skeleton.turn[box]);
        }

        @Override
        public void mainItem(Vector3f turn) {
            mix(turn, skeleton.item);
        }

        @Override
        public boolean hasLetGo() {
            return !skeleton.holds;
        }

        private void mix(Vector3f turn, Matrix3f to) {
            Quaternionf now = new Quaternionf().rotationZYX(turn.z, turn.y, turn.x);
            Quaternionf then = to.getNormalizedRotation(new Quaternionf());
            if (mirrored) {
                then.set(then.x, -then.y, -then.z, then.w);
            }
            new Matrix3f().set(now.slerp(then, weight)).getEulerAnglesZYX(turn);
        }

        @Override
        public Vector3f moved() {
            Vector3f moved = new Vector3f(skeleton.moved).mul(SIXTEENTH);
            if (mirrored) {
                moved.x = -moved.x;
            }
            // The way it moves is the way it is turned to, not the way the game has the body.
            moved.rotateY(-(float) Math.toRadians(around));
            if (sneaking) {
                moved.y += SNEAKING;
            }
            return moved.mul(weight);
        }

        @Override
        public float around() {
            return ((mirrored ? -skeleton.around : skeleton.around) + (float) Math.toRadians(around)) * weight;
        }
    }
}
