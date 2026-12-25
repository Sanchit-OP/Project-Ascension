package com.ascension.hud.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ascension.core.api.client.HudAnchor;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class HudLayoutTest {

    private final HudLayout layout = new HudLayout();
    private final int[] x = new int[8];
    private final int[] y = new int[8];

    private void place(HudAnchor[] anchors, int[] w, int[] h, int screenW, int screenH) {
        layout.compute(anchors.length, anchors, w, h, screenW, screenH, x, y);
    }

    @Test
    void statBlockSitsJustLeftOfTheHotbarAndBottomAligned() {
        // 480x270 is a 1920x1080 window at GUI scale 4. Hotbar spans 149..331.
        place(new HudAnchor[] {HudAnchor.HOTBAR_LEFT}, new int[] {66}, new int[] {36}, 480, 270);
        assertEquals(149 - HudLayout.GAP - 66, x[0]);
        assertEquals(270 - 36, y[0]);
    }

    @Test
    void rightAnchorSitsJustRightOfTheHotbar() {
        place(new HudAnchor[] {HudAnchor.HOTBAR_RIGHT}, new int[] {20}, new int[] {20}, 480, 270);
        assertEquals(331 + HudLayout.GAP, x[0]);
    }

    @Test
    void sharedAnchorStacksAwayFromTheHotbar() {
        place(new HudAnchor[] {HudAnchor.HOTBAR_RIGHT, HudAnchor.HOTBAR_RIGHT},
                new int[] {20, 20}, new int[] {20, 20}, 480, 270);
        assertEquals(x[0] + 20 + HudLayout.GAP, x[1]);
    }

    @Test
    void aboveRowStartsAtTheHotbarLeftAndStacksUp() {
        place(new HudAnchor[] {HudAnchor.ABOVE_HOTBAR, HudAnchor.ABOVE_HOTBAR},
                new int[] {100, 100}, new int[] {8, 8}, 480, 270);
        assertEquals(149, x[0]);
        assertEquals(270 - 22 - HudLayout.GAP - 8, y[0]);
        assertEquals(y[0] - 8 - HudLayout.GAP, y[1]);
    }

    @Test
    void centreAnchorClearsTheRowAboveTheHotbar() {
        place(new HudAnchor[] {HudAnchor.CENTER_ABOVE_HOTBAR}, new int[] {40}, new int[] {40}, 480, 270);
        assertEquals(220, x[0]);
        int bottom = y[0] + 40;
        assertEquals(270 - 22 - HudLayout.GAP - HudLayout.ROW_HEIGHT - HudLayout.GAP, bottom);
    }

    @Test
    void centreAnchorClearsEverythingStackedAboveTheHotbar() {
        // The health row (26 tall) and the skill points note (12 tall) are both on the row above the
        // hotbar; the oxygen emblem, centred, must sit above both, not through the note.
        place(new HudAnchor[] {HudAnchor.CENTER_ABOVE_HOTBAR, HudAnchor.ABOVE_HOTBAR, HudAnchor.ABOVE_HOTBAR},
                new int[] {40, 182, 92}, new int[] {40, 26, 12}, 480, 270);
        int stackTop = y[2];
        int emblemBottom = y[0] + 40;
        assertEquals(stackTop - HudLayout.GAP, emblemBottom);
    }

    @Test
    void anchorsDoNotShareAStack() {
        place(new HudAnchor[] {HudAnchor.HOTBAR_LEFT, HudAnchor.HOTBAR_RIGHT},
                new int[] {50, 20}, new int[] {20, 20}, 480, 270);
        assertEquals(331 + HudLayout.GAP, x[1]);
    }

    @Test
    void positionsNeverGoOffTheLeftOrTop() {
        place(new HudAnchor[] {HudAnchor.HOTBAR_LEFT}, new int[] {200}, new int[] {40}, 200, 30);
        assertEquals(0, x[0]);
        assertEquals(0, y[0]);
    }

    @Test
    void layoutIsRepeatable() {
        HudAnchor[] a = {HudAnchor.TOP_LEFT, HudAnchor.TOP_LEFT};
        place(a, new int[] {10, 10}, new int[] {10, 10}, 480, 270);
        int first = y[1];
        place(a, new int[] {10, 10}, new int[] {10, 10}, 480, 270);
        assertEquals(first, y[1]);
    }

    @Test
    void whatDoesNotFitBesideTheHotbarGoesOverIt() {
        // 149 units are free: the ultimate, three worn actives and six runes take 24, 68 and 140.
        place(new HudAnchor[] {HudAnchor.HOTBAR_RIGHT, HudAnchor.HOTBAR_RIGHT, HudAnchor.HOTBAR_RIGHT},
                new int[] {24, 68, 140}, new int[] {24, 20, 20}, 480, 270);
        assertEquals(331 + HudLayout.GAP + 24 + HudLayout.GAP, x[1]);
        assertEquals(270 - 20, y[1]);
        assertEquals(331 + HudLayout.GAP, x[2]);
        assertEquals(270 - 24 - HudLayout.GAP - 20, y[2]);
    }

    @Test
    void aThingInTheViewTakesNoRoom() {
        place(new HudAnchor[] {HudAnchor.SCREEN, HudAnchor.ABOVE_HOTBAR}, new int[] {0, 182}, new int[] {0, 26}, 480, 270);
        assertEquals(0, x[0]);
        assertEquals(0, y[0]);
        assertEquals(30, layout.aboveHotbar());
        assertEquals(52, layout.reach());
    }

    private record Box(String name, int left, int top, int right, int bottom) {
        boolean meets(Box o) {
            return left < o.right && o.left < right && top < o.bottom && o.top < bottom;
        }
    }

    /** Everything at once, at the sizes people play at: nothing lies on another thing, on the crosshair, or off the screen. */
    @Test
    void nothingLiesOnAnythingElseAtAnyOrdinarySize() {
        for (int[] window : new int[][] {{1920, 1080}, {2560, 1440}}) {
            for (int gui = 2; gui <= 4; gui++) {
                for (int offhand = 0; offhand < 3; offhand++) {
                    for (int middle = 0; middle < 3; middle++) {
                        everything(window[0] / gui, window[1] / gui, offhand == 1 ? 29 : 0, offhand == 2 ? 29 : 0, middle);
                    }
                }
            }
        }
    }

    private static void want(List<Box> wanted, List<HudAnchor> places, String name, HudAnchor anchor, int w, int h) {
        wanted.add(new Box(name, 0, 0, w, h));
        places.add(anchor);
    }

    private void everything(int w, int h, int roomLeft, int roomRight, int middle) {
        List<Box> wanted = new ArrayList<>();
        List<HudAnchor> places = new ArrayList<>();
        // Two of the three that stack in the middle: on an animal with skill points left over there is no air ring.
        if (middle != 0) {
            want(wanted, places, "air", HudAnchor.CENTER_ABOVE_HOTBAR, 48, 56);
        }
        want(wanted, places, "stats", HudAnchor.HOTBAR_LEFT, 76, 36);
        want(wanted, places, "ultimate", HudAnchor.HOTBAR_RIGHT, 24, 24);
        want(wanted, places, "worn actives", HudAnchor.HOTBAR_RIGHT, 68, 20);
        // Six runes in a row are the most at the smallest of these sizes.
        want(wanted, places, "runes", HudAnchor.HOTBAR_RIGHT, roomRight > 0 ? 116 : 140, 20);
        want(wanted, places, "health", HudAnchor.ABOVE_HOTBAR, 182, 26);
        if (middle != 2) {
            want(wanted, places, "mount", HudAnchor.ABOVE_HOTBAR, 182, 12);
        }
        if (middle != 1) {
            want(wanted, places, "skill points", HudAnchor.ABOVE_HOTBAR, 40, 12);
        }
        want(wanted, places, "chart", HudAnchor.TOP_RIGHT, 104, 54 + 118);
        int count = wanted.size();
        int[] wide = wanted.stream().mapToInt(Box::right).toArray();
        int[] high = wanted.stream().mapToInt(Box::bottom).toArray();
        int[] px = new int[count];
        int[] py = new int[count];
        layout.compute(count, places.toArray(HudAnchor[]::new), wide, high, w, h, roomLeft, roomRight, px, py);
        List<Box> boxes = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            boxes.add(new Box(wanted.get(i).name, px[i], py[i], px[i] + wide[i], py[i] + high[i]));
        }
        int left = (w - HudLayout.HOTBAR_WIDTH) / 2;
        boxes.add(new Box("hotbar", left - roomLeft, h - 22, left + 182 + roomRight, h));
        boxes.add(new Box("crosshair", w / 2 - 5, h / 2 - 5, w / 2 + 5, h / 2 + 5));
        boxes.add(new Box("three bosses", (w - 200) / 2, 4, (w + 200) / 2, 12 + 2 * 23 + 6));
        String where = w + " by " + h + ", " + middle + ", off hand " + roomLeft + "/" + roomRight + ": ";
        for (Box a : boxes) {
            assertTrue(a.left >= 0 && a.top >= 0 && a.right <= w && a.bottom <= h, where + a + " leaves the screen");
            for (Box b : boxes) {
                assertFalse(a != b && a.meets(b), where + a + " lies on " + b);
            }
        }
        // The item's name goes between the stack over the hotbar and the air; its letters are six units high.
        int name = h - HudLayout.HOTBAR_HEIGHT - layout.aboveHotbar() - 9;
        for (Box a : boxes) {
            // The air's own box is empty at its foot (OxygenElement keeps clear of the name there).
            assertFalse(!a.name.equals("air") && a.meets(new Box("item name", w / 2 - 60, name, w / 2 + 60, name + 6)), where + a + " lies on the item's name");
        }
        // The chat at its full width, over the item's name too. The air's ring is drawn over it, the seconds under the ring stand clear.
        int foot = h - Math.max(40, layout.underChat(count, places.toArray(HudAnchor[]::new), high, px, py, w, h, 332));
        Box chat = new Box("lowest line of the chat", 0, foot - 9, 332, foot);
        for (Box a : boxes) {
            assertFalse(!a.name.equals("air") && a.meets(chat), where + a + " lies on the chat");
        }
        if (middle != 0) {
            Box air = boxes.get(0);
            Box seconds = new Box("seconds of air", air.left, air.top + 41, air.right, air.top + 47);
            assertFalse(new Box("chat", 0, 0, 332, foot).meets(seconds), where + "the seconds of air lie on the chat");
        }
        assertFalse(chat.meets(new Box("item name", w / 2 - 60, name, w / 2 + 60, name + 6)), where + "the item's name lies on the chat");
        assertTrue(foot - 4 * 9 >= h / 2 + 5, where + "four lines of the chat reach the crosshair");
    }

    @Test
    void theChatKeepsItsPlaceWhereNothingIsInItsWay() {
        HudAnchor[] anchors = {HudAnchor.HOTBAR_LEFT, HudAnchor.ABOVE_HOTBAR, HudAnchor.ABOVE_HOTBAR};
        int[] wide = {76, 182, 40};
        int[] high = {36, 26, 12};
        // GUI scale 2: the lines end before the hotbar begins, and the stats beside it are lower than the chat.
        place(anchors, wide, high, 960, 540);
        assertEquals(37, layout.underChat(3, anchors, high, x, y, 960, 540, 332));
        // GUI scale 3: over the health row, the skill points and the item's name. A chat made narrow stays down.
        place(anchors, wide, high, 640, 360);
        assertEquals(22 + 30 + 16 + 9, layout.underChat(3, anchors, high, x, y, 640, 360, 332));
        assertEquals(0, layout.underChat(3, anchors, high, x, y, 640, 360, 120));
    }

    @Test
    void whatStandsBesideTheHotbarPushesItsNeighboursAside() {
        layout.compute(2, new HudAnchor[] {HudAnchor.HOTBAR_LEFT, HudAnchor.HOTBAR_RIGHT}, new int[] {76, 24}, new int[] {36, 24}, 640, 360, 29, 0, x, y);
        assertEquals(229 - 29 - HudLayout.GAP - 76, x[0]);
        assertEquals(411 + HudLayout.GAP, x[1]);
    }
}
