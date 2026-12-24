package com.ascension.startscreens.client.screen;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.NeoForgeRenderTypes;
import org.joml.Matrix4f;

/**
 * First Light's lettering (Barlow). A letter is drawn from a picture of it, and thin strokes survive only when that picture has
 * exactly the pixels it covers. So there is a picture for every height below (tools/make-letters.py makes them from these lists),
 * words are shown at the nearest one, and every line sits on whole pixels. Words with a letter Barlow lacks are drawn in
 * Minecraft's own.
 *
 * <p>Working out a line costs more than drawing it, so lines are kept: at most {@link #KEPT}, and none from one world to the next.
 */
public final class Letters {

    /** The heights, in pixels of the screen, that letters are made for. Read by make-letters.py. */
    private static final int[] REGULAR = {9, 10, 12, 14, 16, 18, 20, 23, 26, 30, 35, 40, 47, 55, 80};
    private static final int[] SEMIBOLD = {10, 12, 14, 16, 19, 22, 26, 30, 35, 41, 48, 56, 80};
    /** What the trimmed fonts hold beside the letters below U+0180, and what they lack there. Read by make-letters.py. */
    private static final String MORE = "\u2010\u2013\u2014\u2018\u2019\u201a\u201c\u201d\u201e\u2020\u2021\u2022\u2026\u2030\u2032\u2033\u2039\u203a\u2044\u20ac\u2122\u2212\u221e\u2248\u2260\u2264\u2265";
    private static final String LESS = "\u0114\u0115\u012c\u0132\u0138\u013f\u0149\u014e\u017f";

    /** The size every font file here is declared with, and where its letters stand at that size. */
    private static final float DECLARED = 10;
    private static final float FOOT = 7;
    /** How much smaller or larger than asked for words may be shown so that their letters stay sharp. */
    private static final float NEAR = 0.085f;
    private static final int KEPT = 200;

    private static final Map<Key, Line> LINES = new HashMap<>();
    private static Language language;

    /** Words made ready: their letters, how wide they are and one unit of them, both in pixels of the screen. */
    private record Line(FormattedCharSequence words, float width, float unit, boolean ours) {
    }

    private record Key(Component words, boolean bold, float pixels, float room) {
    }

    private Letters() {
    }

    /** Forgets every line that was worked out. */
    public static void forget() {
        LINES.clear();
    }

    private static float gui() {
        return (float) Minecraft.getInstance().getWindow().getGuiScale();
    }

    private static boolean ours(String words) {
        return words.codePoints().allMatch(c -> c >= ' ' && c < 0x180 && LESS.indexOf(c) < 0 || MORE.indexOf(c) >= 0);
    }

    /** The nearest height there is, or if none is near the next larger one, to be made smaller. */
    private static int height(float pixels, boolean bold) {
        int[] made = bold ? SEMIBOLD : REGULAR;
        int height = made[0];
        for (int each : made) {
            height = Math.abs(each - pixels) < Math.abs(height - pixels) || height < pixels * (1 - NEAR) ? each : height;
        }
        return height;
    }

    /** The words in our letters for something of Minecraft's that draws them itself, at its own size. */
    static Component forMinecraft(Component words) {
        return ours(words.getString()) ? set(words, height(DECLARED * gui(), false), false) : words;
    }

    private static Component set(Component words, int height, boolean bold) {
        ResourceLocation font = Ink.id((bold ? "semibold_" : "regular_") + height);
        return words.copy().withStyle(style -> style.withFont(font));
    }

    /** The words made ready, cut with dots after them where they are wider than {@code room} pixels; 0 is any width. */
    private static Line ready(Component words, float pixels, boolean bold, float room) {
        if (language != Language.getInstance()) {        // another one was chosen, or everything was loaded again
            language = Language.getInstance();
            LINES.clear();
        }
        Key key = new Key(words, bold, pixels, room);
        Line known = LINES.get(key);
        if (known != null) {
            return known;
        }
        boolean ours = ours(words.getString());
        int height = height(pixels, bold);
        float unit = !ours ? Math.max(1, Math.round(pixels / DECLARED))      // Minecraft's own letters are only right at whole sizes
                : (Math.abs(height - pixels) <= pixels * NEAR ? height : pixels) / DECLARED;
        Function<Component, Component> set = some -> ours ? set(some, height, bold) : some;
        Font font = Minecraft.getInstance().font;
        FormattedCharSequence line = set.apply(words).getVisualOrderText();
        if (room > 0 && font.width(line) * unit > room) {
            Component dots = set.apply(CommonComponents.ELLIPSIS);
            FormattedText kept = font.substrByWidth(set.apply(words), Mth.floor(room / unit) - font.width(dots));
            line = Language.getInstance().getVisualOrder(FormattedText.composite(kept, dots));
        }
        Line ready = new Line(line, font.width(line) * unit, unit, ours);
        if (LINES.size() >= KEPT) {
            LINES.clear();
        }
        LINES.put(key, ready);
        return ready;
    }

    static float width(Component words, float size, boolean bold) {
        return ready(words, size * gui(), bold, 0).width / gui();
    }

    /**
     * @param x the left end, or with {@code from} 1 the right end and 0.5 the middle
     * @param y the middle of the capitals
     * @param room where they are cut, or 0
     */
    static void write(GuiGraphics graphics, Component words, float x, float y, float size, boolean bold, int argb, float from, float room) {
        Matrix4f pose = graphics.pose().last().pose();
        float gui = gui();
        float across = pose.m00() * gui;
        Line line = ready(words, size * across, bold, room * across);
        int capitals = Math.round(FOOT * line.unit);
        float left = Math.round(x * across + pose.m30() * gui - from * line.width);
        float top = Math.round((y * pose.m11() + pose.m31()) * gui + capitals / 2f) - FOOT * line.unit;
        graphics.pose().pushPose();
        graphics.pose().translate((left / gui - pose.m30()) / pose.m00(), (top / gui - pose.m31()) / pose.m11(), 0);
        graphics.pose().scale(line.unit / across, line.unit / across, 1);
        graphics.flush();
        boolean before = NeoForgeRenderTypes.enableTextTextureLinearFiltering;
        NeoForgeRenderTypes.enableTextTextureLinearFiltering = line.ours;     // for the few sizes no picture was made for
        graphics.drawString(Minecraft.getInstance().font, line.words, 0, 0, argb, false);
        graphics.flush();
        NeoForgeRenderTypes.enableTextTextureLinearFiltering = before;
        graphics.pose().popPose();
    }
}
