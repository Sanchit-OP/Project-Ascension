package com.ascension.compat.playeranimator.internal;

import com.ascension.combat.api.client.BodyMotions;
import com.ascension.combat.api.client.BodyMotions.Part;

import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.core.util.Vec3f;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.HumanoidArm;

import org.joml.Vector3f;

/**
 * One player's layer in Player Animator: asleep until ascension-combat says that a move has this player's body, and then its poses, frame by frame.
 *
 * <p>It lives in the player's own stack of animations and goes with it, so it may know its player (ADR-0007 is about what outlives them).
 */
public final class MoveAnimation implements IAnimation {

    private static final Vec3f NOWHERE = new Vec3f(0.0f, -1.0E6f, 0.0f);

    private final AbstractClientPlayer player;
    private BodyMotions.Pose pose;

    public MoveAnimation(AbstractClientPlayer player) {
        this.player = player;
    }

    @Override
    public boolean isActive() {
        return BodyMotions.isMoving(player.getId());
    }

    @Override
    public void setupAnim(float partial) {
        pose = BodyMotions.of(player, partial);
    }

    @Override
    public Vec3f get3DTransform(String model, TransformType type, float partial, Vec3f now) {
        if (pose == null || type != TransformType.POSITION && type != TransformType.ROTATION) {
            return now;
        }
        if (model.equals("body")) {
            if (type == TransformType.POSITION) {
                // The library moves it before the game turns a model the right way up: x to the right, y up, z backward.
                Vector3f moved = pose.moved();
                return new Vec3f(now.getX() + moved.x, now.getY() + moved.y, now.getZ() - moved.z);
            }
            return new Vec3f(now.getX(), now.getY() - pose.around(), now.getZ());
        }
        if (model.equals(player.getMainArm() == HumanoidArm.LEFT ? "leftItem" : "rightItem")) {
            if (type == TransformType.POSITION) {
                // Whatever another animation did to it belongs to that one's pose. What the hand has let go of is put where nobody sees it.
                return pose.hasLetGo() ? NOWHERE : Vec3f.ZERO;
            }
            Vector3f turn = new Vector3f(now.getX(), now.getY(), now.getZ());
            pose.mainItem(turn);
            return new Vec3f(turn.x, turn.y, turn.z);
        }
        Part part = switch (model) {
            case "head" -> Part.HEAD;
            case "torso" -> Part.TORSO;
            case "rightArm" -> Part.RIGHT_ARM;
            case "leftArm" -> Part.LEFT_ARM;
            case "rightLeg" -> Part.RIGHT_LEG;
            case "leftLeg" -> Part.LEFT_LEG;
            default -> null;
        };
        if (part == null) {
            return now;
        }
        // The library asks for the place and for the turns one at a time; each answer leaves the other half alone.
        Vector3f place = new Vector3f();
        Vector3f turn = new Vector3f();
        (type == TransformType.POSITION ? place : turn).set(now.getX(), now.getY(), now.getZ());
        pose.part(part, place, turn);
        Vector3f answer = type == TransformType.POSITION ? place : turn;
        return new Vec3f(answer.x, answer.y, answer.z);
    }
}
