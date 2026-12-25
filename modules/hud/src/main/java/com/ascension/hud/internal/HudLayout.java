package com.ascension.hud.internal;

import com.ascension.core.api.client.HudAnchor;
import java.util.Arrays;

/**
 * Turns anchors and sizes into positions. Pure arithmetic, no Minecraft types, so it is checked
 * by unit tests; whether it looks right is checked in a client (ADR-0008).
 *
 * <p>Geometry is vanilla's hotbar, whose place and size ours keeps: 182 by 22 GUI units, centred,
 * flush with the bottom of the screen. Everything is relative to it so the layout holds at any GUI
 * scale and aspect ratio.
 *
 * <p>One instance keeps its scratch space, so {@link #compute} allocates nothing and can run every
 * frame (ADR-0007).
 */
public final class HudLayout {

    public static final int HOTBAR_WIDTH = 182;
    public static final int HOTBAR_HEIGHT = 22;

    /** Space between neighbours. */
    static final int GAP = 4;

    /** Height assumed for the row above the hotbar when nothing is on it; the centre anchor clears it. */
    static final int ROW_HEIGHT = 14;

    /** Margin from a screen corner. */
    static final int MARGIN = 4;

    private static final int ANCHORS = HudAnchor.values().length;

    /** How far each anchor's stack has grown; beside the hotbar, how far its present row has. */
    private final int[] used = new int[ANCHORS];

    /** Beside the hotbar: how high the rows below the present one reach, and how high the present one is. */
    private final int[] below = new int[ANCHORS];
    private final int[] tallest = new int[ANCHORS];

    /** How high the name of the item in hand reaches over what stands on the hotbar. */
    private static final int NAME = 9;

    /** How much of the foot of the air's box, 56 units high, its words take. */
    private static final int WORDS = 15;

    private int above;
    private int reach;

    /** How high the stack over the hotbar is, from the hotbar's top edge to its own, the gap under it with it; 0 with nothing there. */
    public int aboveHotbar() {
        return above;
    }

    /** How far the HUD reaches up from the foot of the screen in its middle, where vanilla puts its messages. */
    public int reach() {
        return reach;
    }

    /**
     * Places {@code count} visible elements, in the order given (the stacking order).
     *
     * @param anchors where each wants to sit
     * @param widths  GUI units
     * @param heights GUI units
     * @param outX    receives each element's left edge
     * @param outY    receives each element's top edge
     */
    public void compute(int count, HudAnchor[] anchors, int[] widths, int[] heights,
                        int screenW, int screenH, int[] outX, int[] outY) {
        compute(count, anchors, widths, heights, screenW, screenH, 0, 0, outX, outY);
    }

    /**
     * The same with something else standing beside the hotbar, such as the off hand's slot.
     *
     * @param roomLeft  how much of the space left of the hotbar is taken
     * @param roomRight how much of the space right of it is taken
     */
    public void compute(int count, HudAnchor[] anchors, int[] widths, int[] heights,
                        int screenW, int screenH, int roomLeft, int roomRight, int[] outX, int[] outY) {
        Arrays.fill(used, 0);
        Arrays.fill(below, 0);
        Arrays.fill(tallest, 0);
        int left = (screenW - HOTBAR_WIDTH) / 2;
        int right = left + HOTBAR_WIDTH;

        // How tall the stack on the row above the hotbar is, so the centre anchor can clear all of
        // it, not a guess at one row: the health row, and the skill points note when it is there.
        int aboveStack = ROW_HEIGHT;
        int stacked = 0;
        for (int i = 0; i < count; i++) {
            if (anchors[i] == HudAnchor.ABOVE_HOTBAR) {
                stacked += heights[i] + GAP;
            }
        }
        if (stacked > 0) {
            aboveStack = stacked - GAP;
        }
        above = stacked;
        reach = HOTBAR_HEIGHT + stacked;
        for (int i = 0; i < count; i++) {
            HudAnchor anchor = anchors[i];
            int w = widths[i];
            int h = heights[i];
            int slot = anchor.ordinal();
            int offset = used[slot];
            int x;
            int y;
            switch (anchor) {
                case HOTBAR_LEFT -> {
                    offset = beside(slot, w, h, left - roomLeft);
                    x = left - roomLeft - GAP - w - offset;
                    y = screenH - h - below[slot];
                }
                case HOTBAR_RIGHT -> {
                    offset = beside(slot, w, h, screenW - right - roomRight);
                    x = right + roomRight + GAP + offset;
                    y = screenH - h - below[slot];
                }
                case ABOVE_HOTBAR -> {
                    x = left;
                    y = screenH - HOTBAR_HEIGHT - GAP - h - offset;
                    used[slot] += h + GAP;
                }
                case CENTER_ABOVE_HOTBAR -> {
                    x = (screenW - w) / 2;
                    y = screenH - HOTBAR_HEIGHT - GAP - aboveStack - GAP - h - offset;
                    used[slot] += h + GAP;
                    reach = Math.max(reach, screenH - y);
                }
                case TOP_LEFT -> {
                    x = MARGIN;
                    y = MARGIN + offset;
                    used[slot] += h + GAP;
                }
                case TOP_RIGHT -> {
                    x = screenW - MARGIN - w;
                    y = MARGIN + offset;
                    used[slot] += h + GAP;
                }
                case SCREEN -> {
                    x = 0;
                    y = 0;
                }
                default -> throw new IllegalStateException("Unhandled anchor " + anchor);
            }
            outX[i] = Math.max(0, x);
            outY[i] = Math.max(0, y);
        }
    }

    /**
     * How far up from the foot of the screen the lowest line of the chat has to begin, to stand clear of all that is on the hotbar and beside it, the
     * item's name with it. Of what stands in the middle, the air, only the words at its foot count: the seconds left must never have a line behind
     * them. Its ring hides a few letters and stays readable, and over all of it the chat would jump with every dive.
     *
     * @param chatRight where the chat's lines end
     * @param ys        where {@link #compute} put the elements, and {@code xs} the same
     * @return 0 with nothing in the chat's way
     */
    public int underChat(int count, HudAnchor[] anchors, int[] heights, int[] xs, int[] ys, int screenW, int screenH, int chatRight) {
        int top = chatRight > (screenW - HOTBAR_WIDTH) / 2 ? HOTBAR_HEIGHT + Math.max(GAP, above) + NAME : 0;
        for (int i = 0; i < count; i++) {
            HudAnchor anchor = anchors[i];
            boolean low = anchor == HudAnchor.HOTBAR_LEFT || anchor == HudAnchor.HOTBAR_RIGHT || anchor == HudAnchor.ABOVE_HOTBAR;
            if (low && xs[i] < chatRight) {
                top = Math.max(top, screenH - ys[i] + 1);
            } else if (anchor == HudAnchor.CENTER_ABOVE_HOTBAR && xs[i] < chatRight) {
                top = Math.max(top, screenH - ys[i] - heights[i] + heights[i] * WORDS / 56 + 1);
            }
        }
        return top;
    }

    /** Where along the row beside the hotbar the next one goes; over the row, if there is no more room in it up to the screen's edge. */
    private int beside(int slot, int w, int h, int room) {
        if (used[slot] > 0 && GAP + used[slot] + w > room) {
            below[slot] += tallest[slot] + GAP;
            tallest[slot] = 0;
            used[slot] = 0;
        }
        int offset = used[slot];
        used[slot] += w + GAP;
        tallest[slot] = Math.max(tallest[slot], h);
        return offset;
    }
}
