package com.ascension.startscreens.client.sky;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/**
 * The one sky painter of the running game, shared by the loading overlay and the screens. Render thread only.
 *
 * <p>Opened when first drawn and closed when a world opens, so playing costs no graphics memory.
 */
public final class TheSky {
    /** A screen that draws this sky itself, so the loading overlay may leave at once instead of fading. */
    public interface Continues {
    }

    private static final double LOOKING_UP_PER_SECOND = 4.5;

    private static SkyPainter painter;
    private static long opened = System.nanoTime();
    private static long sunrise;
    private static double up;
    private static long lastShown;

    private TheSky() {
    }

    public static void openedAt(long nanos) {
        opened = nanos;
    }

    public static double seconds(long now) {
        return (now - opened) / 1e9;
    }

    /** Loading is over: the sun starts to climb from this moment. */
    public static void sunIsUpNext(long now) {
        sunrise = now;
    }

    /** 0 at the end of loading, 1 once it is morning; always 1 when these screens were not reached from loading. */
    public static double risen(long now) {
        return sunrise == 0 ? 1 : Frame.risen((now - sunrise) / 1e9);
    }

    /**
     * The sky behind a screen.
     *
     * @param target how far this screen looks up from Earth, 0 to 1; the camera gets there by itself
     * @param name where the pack's name stands, or null for a screen without it
     */
    public static void show(GuiGraphics graphics, double target, Place name) {
        long now = System.nanoTime();
        double passed = (now - lastShown) / 1e9;
        up = passed > 1 ? target : up + (target - up) * (1 - Math.exp(-passed * LOOKING_UP_PER_SECOND));
        lastShown = now;
        draw(graphics, new Frame(1, risen(now), up, seconds(now), name == null ? 0 : 1, name), 1);
    }

    public static void draw(GuiGraphics graphics, Frame frame, double alpha) {
        RenderSystem.assertOnRenderThread();
        graphics.flush();
        var target = Minecraft.getInstance().getMainRenderTarget();
        GlState before = GlState.save();
        try {
            if (painter == null) {
                SkyPainter fresh = new SkyPainter();
                fresh.open();
                painter = fresh;
            }
            painter.draw(target.width, target.height, frame, alpha);
        } finally {
            before.restore();
        }
    }

    public static void close() {
        if (painter != null) {
            painter.close();
            painter = null;
        }
    }
}
