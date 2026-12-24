package com.ascension.combat.client.body;

import com.ascension.combat.client.body.Stance.Channel;

import org.joml.Matrix3f;
import org.joml.Vector3f;

/**
 * Makes the six boxes of a player's body out of a {@link Stance}: arms that reach for where the hands are, legs that stand where the feet are, and the weapon
 * turned in the hand so that it points where it should. Nothing here knows the game; the tests and {@code tools/body-preview} use it as it is.
 *
 * <p>All of it is in the game's own space for a model: sixteenths, x to the player's left, y down from 24 above the ground, z backward.
 */
final class Skeleton {

    static final int HEAD = 0;
    static final int TORSO = 1;
    static final int RIGHT_ARM = 2;
    static final int LEFT_ARM = 3;
    static final int RIGHT_LEG = 4;
    static final int LEFT_LEG = 5;
    static final int PARTS = 6;

    /** A box may leave its joint by this much to get where it should: arms and legs have no elbows and no knees. */
    private static final float ARM_GIVES = 3.5f;
    private static final float LEG_GIVES = 3.0f;

    /** Where a hand holds, from its shoulder, on an arm that hangs down. */
    private static final Vector3f RIGHT_GRIP = new Vector3f(-1.0f, 10.0f, -2.0f);
    private static final Vector3f LEFT_GRIP = new Vector3f(1.0f, 10.0f, -1.0f);
    private static final Vector3f SOLE = new Vector3f(0.0f, 12.0f, 0.0f);
    /** The game's own turn from an arm to what it holds. */
    private static final Matrix3f HAND = new Matrix3f(-1, 0, 0, 0, 0, -1, 0, -1, 0);
    /** How a sword sits in the hand if nothing turns it: forward, its point ten degrees down along the arm. */
    private static final float SITS = (float) Math.toRadians(10.0);
    private static final Vector3f BLADE = new Vector3f(0.0f, cos(SITS), -sin(SITS));
    private static final Vector3f EDGE = new Vector3f(0.0f, -sin(SITS), -cos(SITS));
    /** From the right hand's grip to the left's, towards the butt. */
    private static final float SECOND_GRIP = 3.2f;

    final Vector3f[] place = new Vector3f[PARTS];
    final Matrix3f[] turn = new Matrix3f[PARTS];
    /** Of the weapon in the right hand, before anything the item itself says. */
    final Matrix3f item = new Matrix3f();
    /** The whole body, off where it stands: right, up, forward. */
    final Vector3f moved = new Vector3f();
    /** The whole body, to the right, in radians. */
    final float around;
    /** The grip and the way the blade points, right, up, forward, before the body's own {@link #around}. */
    final Vector3f grip = new Vector3f();
    final Vector3f blade = new Vector3f();
    /** The way its edge faces, the same. */
    final Vector3f edge = new Vector3f();
    /** Whether it is in the hand at all. */
    final boolean holds;

    /** How deep a planted weapon goes in, and how low and high the hand on it may be. */
    private static final float DEEP = 6.0f;
    private static final float LOW = 11.0f;
    private static final float HIGH = 16.5f;

    /**
     * @param time  in ticks, for the trembling alone
     * @param reach from the grip to the point of the weapon, in sixteenths
     */
    Skeleton(Stance s, float time, float reach) {
        moved.set(s.get(Channel.HIPS, 0), s.get(Channel.HIPS, 1), s.get(Channel.HIPS, 2));
        around = rad(s.get(Channel.TURN, 0));
        Vector3f hips = new Vector3f(0.0f, 12.0f, 0.0f);
        Matrix3f chest = new Matrix3f().rotateX(rad(s.get(Channel.CHEST, 0))).rotateZ(-rad(s.get(Channel.CHEST, 2))).rotateY(rad(s.get(Channel.CHEST, 1)));
        Vector3f neck = chest.transform(new Vector3f(0.0f, -12.0f, 0.0f)).add(hips);
        put(TORSO, neck, chest);
        put(HEAD, neck, new Matrix3f().rotateY(rad(s.get(Channel.HEAD, 1))).rotateX(rad(s.get(Channel.HEAD, 0))).rotateZ(-rad(s.get(Channel.HEAD, 2))));

        float pitch = rad(s.get(Channel.BLADE, 0));
        float yaw = rad(s.get(Channel.BLADE, 1));
        blade.set(sin(yaw) * cos(pitch), sin(pitch), cos(yaw) * cos(pitch));
        holds = s.get(Channel.HELD, 0) > 0.5f;
        edge.set(sin(yaw) * sin(pitch), -cos(pitch), cos(yaw) * sin(pitch));
        edge.rotateAxis(-rad(s.get(Channel.BLADE, 2)), blade.x, blade.y, blade.z);

        float strain = s.get(Channel.STRAIN, 0);
        grip.set(s.get(Channel.RIGHT_HAND, 0), s.get(Channel.RIGHT_HAND, 1), s.get(Channel.RIGHT_HAND, 2));
        grip.y += s.get(Channel.PLANTED, 0) * (Math.clamp(reach - DEEP, LOW, HIGH) - grip.y);
        grip.add(strain * sin(time * 4.7f), strain * sin(time * 6.1f + 1.0f), strain * 0.6f * sin(time * 5.3f + 2.0f));
        Vector3f left = new Vector3f(s.get(Channel.LEFT_HAND, 0), s.get(Channel.LEFT_HAND, 1), s.get(Channel.LEFT_HAND, 2));
        left.lerp(new Vector3f(blade).mul(-SECOND_GRIP).add(grip), s.get(Channel.BOTH, 0));

        reach(RIGHT_ARM, chest.transform(new Vector3f(-5.0f, -10.0f, 0.0f)).add(hips), chest, RIGHT_GRIP, model(grip), ARM_GIVES);
        reach(LEFT_ARM, chest.transform(new Vector3f(5.0f, -10.0f, 0.0f)).add(hips), chest, LEFT_GRIP, model(left), ARM_GIVES);
        Matrix3f straight = new Matrix3f();
        reach(RIGHT_LEG, new Vector3f(-1.9f, 12.0f, 0.0f), straight, SOLE,
                model(new Vector3f(s.get(Channel.RIGHT_FOOT, 0), s.get(Channel.RIGHT_FOOT, 1), s.get(Channel.RIGHT_FOOT, 2))), LEG_GIVES);
        reach(LEFT_LEG, new Vector3f(1.9f, 12.0f, 0.0f), straight, SOLE,
                model(new Vector3f(s.get(Channel.LEFT_FOOT, 0), s.get(Channel.LEFT_FOOT, 1), s.get(Channel.LEFT_FOOT, 2))), LEG_GIVES);

        Matrix3f held = new Matrix3f(turn[RIGHT_ARM]).mul(HAND);
        Matrix3f wanted = basis(way(blade), way(edge)).mul(basis(BLADE, EDGE).transpose());
        Matrix3f turned = held.transpose().mul(wanted);
        float aimed = s.get(Channel.AIMED, 0);
        item.set(aimed >= 0.999f ? turned : aimed <= 0.001f ? new Matrix3f()
                : new Matrix3f().set(new org.joml.Quaternionf().slerp(turned.getNormalizedRotation(new org.joml.Quaternionf()), aimed)));
    }

    private void put(int part, Vector3f at, Matrix3f how) {
        place[part] = at;
        turn[part] = how;
    }

    /**
     * Turns a limb about its joint so that {@code hold}, a place on it, comes to {@code target}. A little too far or too near, and the joint gives; further
     * than that, and it does not get there.
     */
    private void reach(int part, Vector3f joint, Matrix3f from, Vector3f hold, Vector3f target, float gives) {
        Vector3f way = new Vector3f(target).sub(joint);
        Vector3f own = new Matrix3f(from).transpose().transform(new Vector3f(way)).normalize();
        // First forward and up in the plane beside the body, then out from it: whole and steady with the arm down, forward or straight up.
        float out = (float) Math.asin(Math.clamp(-own.x, -1.0f, 1.0f));
        float swing = (float) Math.atan2(own.z, own.y);
        Matrix3f straightened = new Matrix3f().set(new org.joml.Quaternionf().rotationTo(new Vector3f(hold).normalize(), new Vector3f(0.0f, 1.0f, 0.0f)));
        Matrix3f how = new Matrix3f(from).rotateX(swing).rotateZ(out).mul(straightened);
        Vector3f off = new Vector3f(target).sub(how.transform(new Vector3f(hold))).sub(joint);
        float far = off.length();
        if (far > gives) {
            off.mul(gives / far);
        }
        put(part, new Vector3f(joint).add(off), how);
    }

    /** From right, up, forward above the ground to the model's own space, with the hips where they usually are. */
    private Vector3f model(Vector3f at) {
        return new Vector3f(moved.x - at.x, 24.0f + moved.y - at.y, moved.z - at.z);
    }

    private static Vector3f way(Vector3f way) {
        return new Vector3f(way).negate();
    }

    private static Matrix3f basis(Vector3f a, Vector3f b) {
        return new Matrix3f(new Vector3f(a), new Vector3f(b), new Vector3f(a).cross(b));
    }

    private static float rad(float degrees) {
        return (float) Math.toRadians(degrees);
    }

    private static float sin(float a) {
        return (float) Math.sin(a);
    }

    private static float cos(float a) {
        return (float) Math.cos(a);
    }
}
