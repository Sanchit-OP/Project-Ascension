package com.ascension.startscreens.client.screen;

import com.ascension.startscreens.AscensionStartScreens;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.NeoForgeRenderTypes;
import org.joml.Matrix4f;

/** Words, shades and pictures at any size, in the colours of First Light. */
final class Ink {
    static final int GOLD = 0xFFBE70;
    static final int WHITE = 0xFFFFFF;
    static final int PALE = 0xF6F4EE;
    static final int PLAIN = 0xD6DCE8;
    static final int DIM = 0xAAB4C6;
    static final int OFF = 0x6E7686;
    static final int DARK = 0x1A120A;
    static final int NIGHT = 0x020409;

    /** How finely the pictures of the letters are drawn: font/<weight>_<this>.json. */
    private static final int[] FINE = {2, 3, 4, 6, 8};
    /** The size both fonts are declared with; everything else is scaled from it. */
    private static final float DECLARED = 10;
    /** From the top of a line to the middle of its capitals, at that size. */
    private static final float MIDDLE = 3.5f;

    private Ink() {
    }

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(AscensionStartScreens.MOD_ID, path);
    }

    /** The same words in our lettering; what it lacks is drawn in Minecraft's own. */
    static Component set(Component words, boolean bold) {
        return set(words, bold, 4);
    }

    private static Component set(Component words, boolean bold, int fine) {
        ResourceLocation font = id((bold ? "semibold_" : "regular_") + fine);
        return words.copy().withStyle(style -> style.withFont(font));
    }

    /** The picture for letters that will cover {@code pixels} for each unit of the declared size. */
    private static int fine(float pixels) {
        for (int fine : FINE) {
            if (fine >= pixels - 0.15f) {
                return fine;
            }
        }
        return FINE[FINE.length - 1];
    }

    static float width(Component words, float size, boolean bold) {
        return font().width(set(words, bold)) * size / DECLARED;
    }

    /**
     * @param x the left end, or with {@code from} 1 the right end and 0.5 the middle
     * @param y the middle of the capitals
     */
    static void write(GuiGraphics graphics, Component words, float x, float y, float size, boolean bold, int colour, float alpha,
            float from) {
        int shown = Mth.clamp(Math.round(alpha * 255), 0, 255);
        if (shown < 4) {                          // Minecraft draws nearly clear text fully solid
            return;
        }
        float scale = size / DECLARED;
        Matrix4f pose = graphics.pose().last().pose();
        float gui = (float) Minecraft.getInstance().getWindow().getGuiScale();
        Component line = set(words, bold, fine(scale * pose.m00() * gui));
        // Each line begins on a whole pixel of the screen, or its thin strokes are shared between two and go faint.
        float left = x - from * font().width(line) * scale;
        float top = y - MIDDLE * scale;
        left = (Math.round((left * pose.m00() + pose.m30()) * gui) / gui - pose.m30()) / pose.m00();
        top = (Math.round((top * pose.m11() + pose.m31()) * gui) / gui - pose.m31()) / pose.m11();
        graphics.pose().pushPose();
        graphics.pose().translate(left, top, 0);
        graphics.pose().scale(scale, scale, 1);
        // Minecraft takes the nearest texel of a letter's picture, which leaves out whole strokes where it is drawn smaller.
        graphics.flush();
        boolean before = NeoForgeRenderTypes.enableTextTextureLinearFiltering;
        NeoForgeRenderTypes.enableTextTextureLinearFiltering = true;
        graphics.drawString(font(), line, 0, 0, FastColor.ARGB32.color(shown, colour), false);
        graphics.flush();
        NeoForgeRenderTypes.enableTextTextureLinearFiltering = before;
        graphics.pose().popPose();
    }

    /** Writes it whole, or cut with an ellipsis. */
    static void writeWithin(GuiGraphics graphics, Component words, float x, float y, float size, boolean bold, int colour, float room) {
        Component line = words;
        if (width(words, size, bold) > room) {
            String text = words.getString();
            while (text.length() > 1 && width(Component.literal(text + "..."), size, bold) > room) {
                text = text.substring(0, text.length() - 1);
            }
            line = Component.literal(text + "...");
        }
        write(graphics, line, x, y, size, bold, colour, 1, 0);
    }

    static void bar(GuiGraphics graphics, float left, float top, float right, float bottom, int colour, float alpha) {
        shade(graphics, left, top, right, bottom, colour, alpha, alpha);
    }

    /** A rectangle that goes from one strength to another, left to right. */
    static void shade(GuiGraphics graphics, float left, float top, float right, float bottom, int colour, float atLeft, float atRight) {
        int first = FastColor.ARGB32.color(Math.round(atLeft * 255), colour);
        int second = FastColor.ARGB32.color(Math.round(atRight * 255), colour);
        VertexConsumer corners = graphics.bufferSource().getBuffer(RenderType.gui());
        Matrix4f pose = graphics.pose().last().pose();
        corners.addVertex(pose, left, top, 0).setColor(first);
        corners.addVertex(pose, left, bottom, 0).setColor(first);
        corners.addVertex(pose, right, bottom, 0).setColor(second);
        corners.addVertex(pose, right, top, 0).setColor(second);
        graphics.flush();
    }

    /** A rectangle that goes from one strength to another, top to bottom. */
    static void fall(GuiGraphics graphics, float left, float top, float right, float bottom, int colour, float atTop, float atBottom) {
        int first = FastColor.ARGB32.color(Math.round(atTop * 255), colour);
        int second = FastColor.ARGB32.color(Math.round(atBottom * 255), colour);
        VertexConsumer corners = graphics.bufferSource().getBuffer(RenderType.gui());
        Matrix4f pose = graphics.pose().last().pose();
        corners.addVertex(pose, left, top, 0).setColor(first);
        corners.addVertex(pose, left, bottom, 0).setColor(second);
        corners.addVertex(pose, right, bottom, 0).setColor(second);
        corners.addVertex(pose, right, top, 0).setColor(first);
        graphics.flush();
    }

    static void picture(GuiGraphics graphics, ResourceLocation picture, float x, float y, float width, float height, float alpha) {
        if (alpha <= 0) {
            return;
        }
        SmoothPicture.prepare(picture);
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(width / 256, height / 256, 1);
        graphics.setColor(1, 1, 1, alpha);
        RenderSystem.enableBlend();
        graphics.blit(picture, 0, 0, 0, 0, 256, 256, 256, 256);
        RenderSystem.disableBlend();
        graphics.setColor(1, 1, 1, 1);
        graphics.pose().popPose();
    }

    /** One of our stretched panels (textures/gui/sprites). */
    static void panel(GuiGraphics graphics, String sprite, float x, float y, float width, float height, float alpha) {
        if (alpha <= 0) {
            return;
        }
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.setColor(1, 1, 1, alpha);
        RenderSystem.enableBlend();
        graphics.blitSprite(id(sprite), 0, 0, Math.round(width), Math.round(height));
        RenderSystem.disableBlend();
        graphics.setColor(1, 1, 1, 1);
        graphics.pose().popPose();
    }

    static int mix(int from, int to, float share) {
        return FastColor.ARGB32.lerp(Mth.clamp(share, 0, 1), from, to) & 0xFFFFFF;
    }

    static float smooth(float from, float to, float value) {
        float t = Mth.clamp((value - from) / (to - from), 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static Font font() {
        return Minecraft.getInstance().font;
    }
}
