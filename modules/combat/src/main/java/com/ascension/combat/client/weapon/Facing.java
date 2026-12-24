package com.ascension.combat.client.weapon;

import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Leaves out the faces of a shape that turn away from the eye. Our shapes are closed, so about half of their faces are behind the other half, and what a shape
 * costs is the sending of its corners. Where the eye is follows from the view matrix, which holds in the world, for a hand, in a menu and for the light a
 * shader pack takes its shadows from.
 */
public final class Facing {

    /** A face just past edge-on is still drawn: the game sways the view a little without saying so, and a bent face shows one of its halves for longer. */
    private static final float PAST_EDGE = 0.12f;

    private static final Matrix4f BACK = new Matrix4f();       // only the render thread draws
    private static final Vector3f EYE = new Vector3f();
    private static boolean everyFace;
    private static boolean marked;

    private Facing() {
    }

    /** What is drawn from now on is kept, to be seen from elsewhere later: nothing may be left out of it. */
    public static void everyFace(boolean wanted) {
        everyFace = wanted;
    }

    /** For a dev client's pictures: the faces that would be left out are drawn in magenta, so that any of it to be seen is a mistake. */
    public static void mark(boolean wanted) {
        marked = wanted;
    }

    static boolean marked() {
        return marked;
    }

    /** Finds the eye, in the space that poses lead to. To be asked before each shape. */
    static void look() {
        RenderSystem.getModelViewMatrix().invert(BACK).getTranslation(EYE);
    }

    /** Whether a face with this corner and this normal (of length one) turns away. */
    static boolean isAway(float x, float y, float z, float nx, float ny, float nz) {
        if (everyFace) {
            return false;
        }
        float dx = x - EYE.x;
        float dy = y - EYE.y;
        float dz = z - EYE.z;
        float along = dx * nx + dy * ny + dz * nz;
        return along > 0.0f && along * along > PAST_EDGE * PAST_EDGE * (dx * dx + dy * dy + dz * dz);
    }
}
