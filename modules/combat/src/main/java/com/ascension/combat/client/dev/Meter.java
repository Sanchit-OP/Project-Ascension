package com.ascension.combat.client.dev;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL33;

/**
 * What a piece of drawing costs, by the processor's clock and the graphics card's own (dev clients only, and only while a script has switched it on). Frame
 * rates measure the whole machine, with whatever else it is doing at that moment; this measures one thing.
 *
 * <p>The card answers a few frames late, so questions are kept until it has. Only one can be open at a time: pieces do not nest.
 */
public final class Meter {

    private static final class Sum {
        private long processor;
        private long card;
        private int cardAnswers;
        private int pieces;
    }

    private record Question(int id, Sum sum) {
    }

    private static final Map<String, Sum> SUMS = new LinkedHashMap<>();
    private static final ArrayDeque<Question> OPEN = new ArrayDeque<>();
    private static final ArrayDeque<Integer> SPARE = new ArrayDeque<>();
    private static boolean on;
    private static Sum current;
    private static long since;

    private Meter() {
    }

    /** Starts afresh, or stops measuring. */
    static void measure(boolean wanted) {
        on = wanted;
        SUMS.clear();
        OPEN.clear(); // the answers still to come belong to what was measured before
    }

    /** What follows belongs to {@code name} until the next call; no name ends it. Does nothing at all unless a script is measuring. */
    public static void piece(String name, MultiBufferSource.BufferSource buffers) {
        if (!on) {
            return;
        }
        buffers.endBatch();
        end();
        if (name != null) {
            begin(name);
        }
    }

    /** From here on, what is done belongs to {@code name}. Whatever was drawn before must have been sent to the card already. */
    private static void begin(String name) {
        current = SUMS.computeIfAbsent(name, any -> new Sum());
        int id = SPARE.isEmpty() ? GL15.glGenQueries() : SPARE.pop();
        GL15.glBeginQuery(GL33.GL_TIME_ELAPSED, id);
        OPEN.add(new Question(id, current));
        since = System.nanoTime();
    }

    /** To here. What was drawn in between must have been sent too. */
    private static void end() {
        if (current == null) {
            return;
        }
        current.processor += System.nanoTime() - since;
        current.pieces++;
        current = null;
        GL15.glEndQuery(GL33.GL_TIME_ELAPSED);
        while (OPEN.size() > 1 && GL15.glGetQueryObjecti(OPEN.peek().id, GL15.GL_QUERY_RESULT_AVAILABLE) != 0) {
            Question answered = OPEN.poll();
            answered.sum.card += GL33.glGetQueryObjecti64(answered.id, GL15.GL_QUERY_RESULT);
            answered.sum.cardAnswers++;
            SPARE.push(answered.id);
        }
    }

    /** One line for each piece, in milliseconds a frame. */
    static List<String> report(int frames) {
        List<String> lines = new ArrayList<>();
        SUMS.forEach((name, sum) -> lines.add(String.format(Locale.ROOT, "%s: processor %.3f ms, card %.3f ms", name,
                sum.processor / 1.0e6 / Math.max(1, frames),
                sum.card / 1.0e6 / Math.max(1, sum.cardAnswers) * sum.pieces / Math.max(1, frames))));
        return lines;
    }
}
