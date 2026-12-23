package com.ascension.combat.client.smooth;

import com.ascension.combat.AscensionCombat;
import java.util.List;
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
 * The smooth pages' lettering (Barlow, as on the start screens), at any size. Minecraft draws a letter from a picture of
 * it without smoothing, so each size takes the picture nearest to the pixels it will cover, and every line starts on a
 * whole pixel. A letter Barlow lacks is drawn in Minecraft's own.
 */
public final class SmoothText {

    /** The size every font file here is declared with. */
    private static final float DECLARED = 10;
    /** From the top of a line to the middle of its capitals, at that size. */
    private static final float MIDDLE = 3.5f;
    /** How finely the pictures of the letters are drawn: font/smooth/<weight>_<this>.json. */
    private static final int[] FINE = {2, 3, 4, 6, 8};

    private SmoothText() {
    }

    private static Font font() {
        return Minecraft.getInstance().font;
    }

    /**
     * Draws all of a page's words in one go. Meanwhile letters are sampled softly, as pictures are: Minecraft takes the nearest
     * texel, which leaves out whole strokes where a letter's picture is a little larger than its place on the screen.
     */
    public static void all(GuiGraphics graphics, Runnable words) {
        graphics.flush();
        boolean before = NeoForgeRenderTypes.enableTextTextureLinearFiltering;
        NeoForgeRenderTypes.enableTextTextureLinearFiltering = true;
        try {
            graphics.drawManaged(words);
        } finally {
            NeoForgeRenderTypes.enableTextTextureLinearFiltering = before;
        }
    }

    private static Component set(Component words, boolean bold, int fine) {
        ResourceLocation name = ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID,
                "smooth/" + (bold ? "semibold_" : "regular_") + fine);
        return words.copy().withStyle(style -> style.withFont(name));
    }

    /** The picture for letters that will cover {@code pixels} for each unit of the declared size. */
    private static int fine(GuiGraphics graphics, float size) {
        float pixels = size / DECLARED * graphics.pose().last().pose().m00() * (float) Minecraft.getInstance().getWindow().getGuiScale();
        for (int fine : FINE) {
            if (fine >= pixels - 0.15f) {
                return fine;
            }
        }
        return FINE[FINE.length - 1];
    }

    public static float width(Component words, float size, boolean bold) {
        return font().width(set(words, bold, 4)) * size / DECLARED;
    }

    /**
     * @param x the left end; with {@code from} 1 the right end, with 0.5 the middle
     * @param y the middle of the capitals
     */
    public static void write(GuiGraphics graphics, Component words, float x, float y, float size, boolean bold, int argb, float from) {
        line(graphics, set(words, bold, fine(graphics, size)).getVisualOrderText(), x, y, size, argb, from);
    }

    /** Words broken into lines no wider than {@code room}, for {@link #line}. */
    public static List<FormattedCharSequence> split(GuiGraphics graphics, Component words, float size, boolean bold, float room) {
        return font().split(set(words, bold, fine(graphics, size)), Mth.floor(room * DECLARED / size));
    }

    /** As much of the words as fits in {@code room}, letter by letter, with dots after it. */
    public static FormattedCharSequence cut(GuiGraphics graphics, Component words, float size, boolean bold, float room) {
        int fine = fine(graphics, size);
        FormattedText kept = font().substrByWidth(set(words, bold, fine), Mth.floor((room - width(CommonComponents.ELLIPSIS, size, bold)) * DECLARED / size));
        return Language.getInstance().getVisualOrder(FormattedText.composite(kept, set(CommonComponents.ELLIPSIS, bold, fine)));
    }

    public static void line(GuiGraphics graphics, FormattedCharSequence words, float x, float y, float size, int argb, float from) {
        if (argb >>> 24 < 4) {                        // Minecraft draws nearly clear letters fully solid
            return;
        }
        float scale = size / DECLARED;
        float left = x - (from == 0 ? 0 : from * font().width(words) * scale);
        float top = y - MIDDLE * scale;
        Matrix4f pose = graphics.pose().last().pose();
        float real = (float) Minecraft.getInstance().getWindow().getGuiScale();
        left = (Math.round((left * pose.m00() + pose.m30()) * real) / real - pose.m30()) / pose.m00();
        top = (Math.round((top * pose.m11() + pose.m31()) * real) / real - pose.m31()) / pose.m11();
        graphics.pose().pushPose();
        graphics.pose().translate(left, top, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font(), words, 0, 0, argb, false);
        graphics.pose().popPose();
    }

    /** {@code argb} with its strength scaled. */
    public static int faded(int argb, float strength) {
        return Math.round((argb >>> 24) * Mth.clamp(strength, 0, 1)) << 24 | argb & 0xFFFFFF;
    }
}
