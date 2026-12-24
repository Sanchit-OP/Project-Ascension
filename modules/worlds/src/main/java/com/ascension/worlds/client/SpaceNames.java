package com.ascension.worlds.client;

import java.text.NumberFormat;
import java.util.Locale;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/**
 * The name of the world one looks at in space, and how far it is, just under it. {@link SpaceSkyRenderer} says each frame which world that
 * is and where on the screen; this layer fades it in and out. Holds an id, two lines of text and a place on the screen, never a world.
 */
final class SpaceNames {

    private static final float FADE_SECONDS = 0.25F;
    /** Nobody has said where to look for this long: space is no longer the sky, whatever was last said. */
    private static final long FORGOTTEN_MILLIS = 250;
    private static final int NAME = 0xFFFFFF;
    private static final int DISTANCE = 0xB4BCCB;

    @Nullable
    private static ResourceLocation world;
    private static Component name = Component.empty();
    private static Component distance = Component.empty();
    private static long shownDistance = -1;
    private static float x;
    private static float y;
    private static float wanted;
    private static float shown;
    private static long last;
    private static long told;

    private SpaceNames() {
    }

    /**
     * @param planet   the world looked at
     * @param blocks   how far its approach shell is
     * @param right    where its middle is on the screen, -1 to 1
     * @param below    where its lower edge is, -1 (bottom) to 1
     * @param strength 0 to 1
     */
    static void look(ResourceLocation planet, double blocks, float right, float below, float strength) {
        if (!planet.equals(world)) {
            world = planet;
            name = Component.translatable("planet." + planet.getNamespace() + "." + planet.getPath());
            shownDistance = -1;
            shown = 0.0F;
        }
        long tens = Math.round(Math.max(0.0, blocks) / 10.0) * 10;
        if (tens != shownDistance) {
            shownDistance = tens;
            distance = Component.translatable("ascension_worlds.space.distance", NumberFormat.getIntegerInstance(Locale.ROOT).format(tens));
        }
        x = right;
        y = below;
        wanted = strength;
        told = Util.getMillis();
    }

    static void lookAway() {
        wanted = 0.0F;
    }

    static void render(GuiGraphics graphics, DeltaTracker delta) {
        long now = Util.getMillis();
        float step = Math.min(1.0F, (now - last) / 1000.0F / FADE_SECONDS);
        last = now;
        shown += Mth.clamp((now - told > FORGOTTEN_MILLIS ? 0.0F : wanted) - shown, -step, step);
        // Fainter than this the font draws nothing or, below four parts in 255, full strength.
        if (shown < 0.03F || Minecraft.getInstance().options.hideGui) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        int alpha = (int) (shown * 255.0F) << 24;
        int middle = Math.round((x * 0.5F + 0.5F) * graphics.guiWidth());
        int top = Mth.clamp(Math.round((0.5F - y * 0.5F) * graphics.guiHeight()) + 5, 4, graphics.guiHeight() - 70);
        graphics.drawString(font, name, middle - font.width(name) / 2, top, alpha | NAME, true);
        graphics.drawString(font, distance, middle - font.width(distance) / 2, top + 10, alpha | DISTANCE, true);
    }
}
