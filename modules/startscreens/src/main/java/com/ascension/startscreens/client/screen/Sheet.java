package com.ascension.startscreens.client.screen;

import com.ascension.startscreens.client.sky.Place;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;

/**
 * Sizes for one window, in Minecraft's GUI units.
 *
 * <p>The screens were drawn on a sheet of 1920 x 1080. Pictures follow the window ({@code unit}); words and rows follow
 * the player's GUI scale too ({@code size}), so they are never smaller than the player asked for, and never so small
 * beside the picture that the page falls apart.
 *
 * @param width of the screen
 * @param height of the screen
 * @param unit one pixel of the design sheet
 * @param pixel one real pixel
 * @param size 1 for text and rows as large as on the sheet at GUI scale 4
 */
record Sheet(int width, int height, float unit, float pixel, float size) {
    static Sheet of(int width, int height) {
        Window window = Minecraft.getInstance().getWindow();
        float pixel = (float) (1 / window.getGuiScale());
        float unit = Math.min(window.getWidth() / 1920f, window.getHeight() / 1080f) * pixel;
        return new Sheet(width, height, unit, pixel, Math.max(1, unit * 3.4f));
    }

    /** The left edge everything stands on. */
    float left() {
        return Math.max(8, 120 * unit);
    }

    float right() {
        return width - Math.max(8, 60 * unit);
    }

    /** Small print: 19 pixels of the sheet, but always enough real pixels to read. */
    float small() {
        return Math.max(19 * unit, 14 * pixel);
    }

    /** The name in the top left corner, in real pixels, as the sky painter wants it. */
    Place name() {
        return new Place(left() / pixel, 190 * unit / pixel, 104 * unit / pixel);
    }

    float nameBottom() {
        return 294 * unit;
    }
}
