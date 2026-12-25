package com.ascension.combat.client.body;

/**
 * How somebody stands at one moment, as numbers one can think in: where the hands and feet are, which way the chest leans, where the blade points. Sixteenths
 * of a block and degrees; right, up and forward are the player's own, from the ground between their feet. {@link Skeleton} makes a body of it.
 */
final class Stance {

    /** The names a motion's file uses, and how many numbers each has. The order is the order in {@link #value}. */
    enum Channel {
        /** Off its usual place, 12 above the ground. */
        HIPS("hips", 3, 0.0f, 0.0f, 0.0f),
        /** The whole body, to the right. */
        TURN("turn", 1, 0.0f),
        /** The chest: forward, twisted to the right, tipped to the right. */
        CHEST("chest", 3, 0.0f, 0.0f, 0.0f),
        /** Down, to the right, tipped to the right. */
        HEAD("head", 3, 0.0f, 0.0f, 0.0f),
        RIGHT_HAND("right_hand", 3, 6.5f, 11.5f, 1.5f),
        LEFT_HAND("left_hand", 3, -6.5f, 11.5f, 1.5f),
        /** 1: the left hand is on the hilt behind the right one, whatever {@link #LEFT_HAND} says. */
        BOTH("both", 1, 0.0f),
        RIGHT_FOOT("right_foot", 3, 2.0f, 0.0f, 0.0f),
        LEFT_FOOT("left_foot", 3, -2.0f, 0.0f, 0.0f),
        /** Where the point is: up, to the right, and how far the edge is rolled to the right. Level and forward is 0, 0, 0 with the edge down. */
        BLADE("blade", 3, 10.0f, 0.0f, 0.0f),
        /** 0: the weapon sits in the hand as the game has it, and {@link #BLADE} counts for nothing. */
        AIMED("aimed", 1, 1.0f),
        /** 1: the point stands in the ground, so the right hand is as high as this weapon is long, within what the arms can reach. */
        PLANTED("planted", 1, 0.0f),
        /** 1: the weapon is in the hand. 0: the hand has let go of it, and wherever it is now is the move's to draw. */
        HELD("held", 1, 1.0f),
        /** How hard the arms tremble. */
        STRAIN("strain", 1, 0.0f);

        final String id;
        final int size;
        final float[] usual;
        int at;

        Channel(String id, int size, float... usual) {
            this.id = id;
            this.size = size;
            this.usual = usual;
        }
    }

    static final int SIZE;

    static {
        int at = 0;
        for (Channel channel : Channel.values()) {
            channel.at = at;
            at += channel.size;
        }
        SIZE = at;
    }

    final float[] value = new float[SIZE];

    float get(Channel channel, int part) {
        return value[channel.at + part];
    }
}
