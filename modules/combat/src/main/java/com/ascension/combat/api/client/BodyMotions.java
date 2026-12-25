package com.ascension.combat.api.client;

import com.ascension.combat.client.body.Bodies;

import net.minecraft.world.entity.player.Player;

import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * What a player's body does in one of this module's moves, for whoever is able to move it (client only; ADR-0042). This module does not turn a player's
 * arms by itself: the game has no way to, and the libraries that add one are other people's. A bridge to such a library asks here, each frame and for each
 * player it draws. Without a bridge everything else about a move is the same, and the body stands still.
 */
public final class BodyMotions {

    /** The boxes of a player's model. */
    public enum Part {
        HEAD, TORSO, RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG
    }

    /** How one player's body is at one moment. It has come in or gone out by some share, so what the game itself had in mind is asked for and mixed in. */
    public interface Pose {

        /**
         * One box of the model.
         *
         * @param place where its joint is, in the model's own sixteenths: what the game has, replaced by what it should be
         * @param turn  its turns about x, y and z in radians, as the game's model keeps them: the same
         */
        void part(Part part, Vector3f place, Vector3f turn);

        /** What the main hand's item is turned by, in the hand, before its own display settings; about z first, then y, then x, in radians. */
        void mainItem(Vector3f turn);

        /** Whether the hand has let go of the main hand's item, which is then not to be drawn in it: the move draws it wherever it is. */
        default boolean hasLetGo() {
            return false;
        }

        /** How far the whole body is from where it stands, in blocks: to its right, up, forward. */
        Vector3f moved();

        /** How far the whole body is turned to its right, in radians. */
        float around();
    }

    private BodyMotions() {
    }

    /** A bridge says once that it is there. Some light is only drawn along a weapon that somebody's body really swings. */
    public static void connect() {
        Bodies.connect();
    }

    /** Whether a move of ours has this player's body now. Cheap: for every player, every frame. */
    public static boolean isMoving(int playerId) {
        return Bodies.isMoving(playerId);
    }

    /** How their body is at this moment, or null when no move has it. */
    public static @Nullable Pose of(Player player, float partial) {
        return Bodies.of(player, partial);
    }
}
