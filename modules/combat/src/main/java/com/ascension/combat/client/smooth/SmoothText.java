package com.ascension.combat.client.smooth;

import com.ascension.combat.AscensionCombat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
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
 * The smooth pages' lettering (Barlow, as on the start screens). A letter is drawn from a picture of it, and thin strokes
 * survive only when that picture has exactly the pixels it covers. So there is a picture for every height the pages use
 * (tools/make-letters.py makes them from the lists here), words are shown at the nearest one, and every line sits on
 * whole pixels. Words with a letter Barlow lacks are drawn in Minecraft's own.
 *
 * <p>Working out a line (its translation, its order, its width) costs far more than drawing it, so lines are kept until the
 * pages' pictures are given back, and never more than {@link #KEPT} of them.
 */
public final class SmoothText {

    /** The heights, in pixels of the screen, that letters are made for. Read by make-letters.py. */
    private static final int[] REGULAR = {9, 10, 14, 16, 18, 20, 27, 30, 36, 40, 60, 80};
    private static final int[] SEMIBOLD = {10, 13, 16, 20, 24, 26, 30, 36, 40, 48, 52, 80};
    /** What the trimmed fonts hold beside the letters below U+0180, and what they lack there. Read by make-letters.py. */
    private static final String MORE = "\u2010\u2013\u2014\u2018\u2019\u201a\u201c\u201d\u201e\u2020\u2021\u2022\u2026\u2030\u2032\u2033\u2039\u203a\u2044\u20ac\u2122\u2212\u221e\u2248\u2260\u2264\u2265";
    private static final String LESS = "\u0114\u0115\u012c\u0132\u0138\u013f\u0149\u014e\u017f";

    /** The size every font file here is declared with, and where its letters stand at that size. */
    private static final float DECLARED = 10;
    private static final float FOOT = 7;
    /** How much smaller or larger than asked for words may be shown so that their letters stay sharp. */
    private static final float NEAR = 0.085f;
    private static final int KEPT = 400;

    private static final Map<Key, List<Line>> LINES = new HashMap<>();
    private static Language language;

    /** The words of the page being drawn, until {@link #all} draws them. */
    private static final List<Placed> PLACED = new ArrayList<>();

    /**
     * Words made ready: their letters, how wide they are and one unit of them, both in pixels of the screen, and a number for
     * the pictures they use, 0 for Minecraft's own.
     */
    public record Line(FormattedCharSequence words, float width, float unit, int pictures) {
    }

    private record Placed(Line line, Matrix4f place, int argb) {
    }

    private record Key(Component words, boolean bold, float pixels, float room, boolean cut) {
    }

    private SmoothText() {
    }

    /** Forgets every line that was worked out. */
    static void forget() {
        LINES.clear();
    }

    /**
     * Draws all of a page's words. {@code words} only says where they go; they are drawn afterwards, those with the same letters
     * together, since every change of picture is a draw call and those are what a page of words costs. No two may overlap.
     */
    public static void all(GuiGraphics graphics, Runnable words) {
        graphics.flush();
        boolean before = NeoForgeRenderTypes.enableTextTextureLinearFiltering;
        try {
            words.run();
            PLACED.sort(Comparator.comparingInt(placed -> placed.line.pictures));
            NeoForgeRenderTypes.enableTextTextureLinearFiltering = false;
            for (Placed placed : PLACED) {
                if (placed.line.pictures > 0 && !NeoForgeRenderTypes.enableTextTextureLinearFiltering) {
                    graphics.flush();
                    NeoForgeRenderTypes.enableTextTextureLinearFiltering = true;       // for the few sizes no picture was made for
                }
                font().drawInBatch(placed.line.words, 0, 0, placed.argb, false, placed.place, graphics.bufferSource(),
                        Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
            }
            graphics.flush();
        } finally {
            PLACED.clear();
            NeoForgeRenderTypes.enableTextTextureLinearFiltering = before;
        }
    }

    private static Font font() {
        return Minecraft.getInstance().font;
    }

    private static float gui() {
        return (float) Minecraft.getInstance().getWindow().getGuiScale();
    }

    private static float pixels(GuiGraphics graphics) {
        return graphics.pose().last().pose().m00() * gui();
    }

    private static boolean ours(String words) {
        return words.codePoints().allMatch(c -> c >= ' ' && c < 0x180 && LESS.indexOf(c) < 0 || MORE.indexOf(c) >= 0);
    }

    /** The words made ready, broken into lines no wider than {@code room} pixels, or cut there with dots after them; 0 is any width. */
    private static List<Line> ready(Component words, float pixels, boolean bold, float room, boolean cut) {
        if (language != Language.getInstance()) {        // another one was chosen, or everything was loaded again
            language = Language.getInstance();
            LINES.clear();
        }
        Key key = new Key(words, bold, pixels, room, cut);
        List<Line> known = LINES.get(key);
        if (known != null) {
            return known;
        }
        float unit;
        int pictures;
        Function<Component, Component> set;
        if (ours(words.getString())) {
            int[] made = bold ? SEMIBOLD : REGULAR;
            int height = made[0];
            for (int each : made) {                      // the nearest, shown as it is; or if none is near, the next larger one made smaller
                height = Math.abs(each - pixels) < Math.abs(height - pixels) || height < pixels * (1 - NEAR) ? each : height;
            }
            unit = (Math.abs(height - pixels) <= pixels * NEAR ? height : pixels) / DECLARED;
            pictures = height + (bold ? 1000 : 0);
            ResourceLocation name = ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "smooth/" + (bold ? "semibold_" : "regular_") + height);
            set = some -> some.copy().withStyle(style -> style.withFont(name));
        } else {
            unit = Math.max(1, Math.round(pixels / DECLARED));       // Minecraft's own letters are only right at whole sizes
            pictures = 0;
            set = some -> some;
        }
        Font font = font();
        List<FormattedCharSequence> lines;
        if (room == 0 || font.width(set.apply(words)) * unit <= room) {
            lines = List.of(set.apply(words).getVisualOrderText());
        } else if (cut) {
            Component dots = set.apply(CommonComponents.ELLIPSIS);
            FormattedText kept = font.substrByWidth(set.apply(words), Mth.floor(room / unit) - font.width(dots));
            lines = List.of(Language.getInstance().getVisualOrder(FormattedText.composite(kept, dots)));
        } else {
            lines = font.split(set.apply(words), Mth.floor(room / unit));
        }
        List<Line> ready = lines.stream().map(line -> new Line(line, font.width(line) * unit, unit, pictures)).toList();
        if (LINES.size() >= KEPT) {
            LINES.clear();
        }
        LINES.put(key, ready);
        return ready;
    }

    /** How wide the words are on a page drawn at its full size. */
    public static float width(Component words, float size, boolean bold) {
        return ready(words, size * gui(), bold, 0, false).getFirst().width / gui();
    }

    /**
     * @param x the left end; with {@code from} 1 the right end, with 0.5 the middle
     * @param y the middle of the capitals
     */
    public static void write(GuiGraphics graphics, Component words, float x, float y, float size, boolean bold, int argb, float from) {
        line(graphics, ready(words, size * pixels(graphics), bold, 0, false).getFirst(), x, y, argb, from);
    }

    /** Words broken into lines no wider than {@code room}, for {@link #line}. */
    public static List<Line> split(GuiGraphics graphics, Component words, float size, boolean bold, float room) {
        return ready(words, size * pixels(graphics), bold, room * pixels(graphics), false);
    }

    /** The words, or as many of them as fit in {@code room} with dots after them. */
    public static Line cut(GuiGraphics graphics, Component words, float size, boolean bold, float room) {
        return ready(words, size * pixels(graphics), bold, room * pixels(graphics), true).getFirst();
    }

    /** Only while {@link #all} runs. */
    public static void line(GuiGraphics graphics, Line line, float x, float y, int argb, float from) {
        if (argb >>> 24 < 4) {                           // Minecraft draws nearly clear letters fully solid
            return;
        }
        Matrix4f pose = graphics.pose().last().pose();
        float gui = gui();
        float across = pose.m00() * gui;
        int capitals = Math.round(FOOT * line.unit);
        float left = Math.round(x * across + pose.m30() * gui - from * line.width);
        float top = Math.round((y * pose.m11() + pose.m31()) * gui + capitals / 2f) - FOOT * line.unit;
        PLACED.add(new Placed(line, new Matrix4f(pose).translate((left / gui - pose.m30()) / pose.m00(), (top / gui - pose.m31()) / pose.m11(), 0)
                .scale(line.unit / across, line.unit / across, 1), argb));
    }

    /** {@code argb} with its strength scaled. */
    public static int faded(int argb, float strength) {
        return Math.round((argb >>> 24) * Mth.clamp(strength, 0, 1)) << 24 | argb & 0xFFFFFF;
    }
}
