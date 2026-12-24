package com.ascension.journal.internal;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One player's ping over a minute, from the only number the game keeps.
 *
 * <p>Vanilla asks each client for an answer every fifteen seconds and mixes the time it took into an average that moves by a
 * quarter at a time, which hides exactly what matters here: how much the ping jumps. The mixing can be undone. If the average
 * went from {@code before} to {@code now}, the answer took {@code 4 * now - 3 * before}, give or take the three milliseconds that
 * whole numbers lose.
 */
public final class PingMeter {

    private int average = -1;
    private int last = -1;
    private int count;
    private long sum;
    private int least;
    private int most;
    private long jumps;
    private int jumpCount;

    /** Call about once a second with what the game says; only a change is news. */
    public void see(int gamesAverage) {
        if (average < 0) {
            average = gamesAverage;
            return;
        }
        if (gamesAverage == average) {
            return;
        }
        int took = Math.max(0, 4 * gamesAverage - 3 * average);
        average = gamesAverage;
        least = count == 0 ? took : Math.min(least, took);
        most = count == 0 ? took : Math.max(most, took);
        sum += took;
        count++;
        if (last >= 0) {
            jumps += Math.abs(took - last);
            jumpCount++;
        }
        last = took;
    }

    /** What was seen since the last call, and a fresh start. With no news the game's own average is all there is to say. */
    public Map<String, Object> take() {
        Map<String, Object> map = new LinkedHashMap<>();
        if (count == 0) {
            map.put("avg", Math.max(0, average));
        } else {
            map.put("avg", Math.round((double) sum / count));
            map.put("min", least);
            map.put("max", most);
            if (jumpCount > 0) {
                map.put("jump", Math.round((double) jumps / jumpCount));
            }
        }
        count = 0;
        sum = 0;
        jumps = 0;
        jumpCount = 0;
        return map;
    }
}
