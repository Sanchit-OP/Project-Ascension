package com.ascension.combat.client.ultimate;

import com.ascension.combat.api.rune.RunePath;
import com.ascension.combat.internal.net.UltimateStatusPayload;

/** What the server last said about this player's own ultimate, counted on from there. Numbers only. */
public final class ClientUltimate {

    /** As the server counts them: 80 seconds of fighting, and five minutes of rest ({@code UltimateRules}). */
    static final int FULL = 80 * 20;
    static final int REST = 5 * 60 * 20;

    private static final UltimateStatusPayload NOTHING = new UltimateStatusPayload(0, 0, false, -1);

    private static UltimateStatusPayload told = NOTHING;
    private static int ago;
    /** Ticks since it became ready, for the one pulse that says so. */
    private static int readyFor = Integer.MAX_VALUE;

    private ClientUltimate() {
    }

    public static void accept(UltimateStatusPayload payload) {
        boolean before = isReady();
        boolean known = told.path() >= 0;
        told = payload;
        ago = 0;
        if (!before && isReady()) {
            readyFor = known ? 0 : Integer.MAX_VALUE; // whoever joins with a full one is not told twice
        }
    }

    public static void clear() {
        told = NOTHING;
        ago = 0;
        readyFor = Integer.MAX_VALUE;
    }

    /** One tick of this client. Returns whether it became ready in it. */
    static boolean tick() {
        if (told.path() < 0) {
            return false;
        }
        boolean before = isReady();
        ago++;
        if (!before && isReady()) {
            readyFor = 0;
        } else if (readyFor < Integer.MAX_VALUE) {
            readyFor++;
        }
        return readyFor == 0;
    }

    /** The path whose move this player has, or null while they have none. */
    public static RunePath path() {
        return told.path() < 0 || told.path() >= RunePath.values().length ? null : RunePath.values()[told.path()];
    }

    /** How full the ring is, 0 to 1. */
    public static float charge(float partial) {
        return Math.min(1.0f, (told.charge() + (told.filling() ? ago + partial : 0.0f)) / FULL);
    }

    /** Ticks it still rests. */
    public static int rest() {
        return Math.max(0, told.rest() - ago);
    }

    public static boolean isReady() {
        return told.path() >= 0 && rest() == 0 && charge(0.0f) >= 1.0f;
    }

    static int readyFor() {
        return readyFor;
    }
}
