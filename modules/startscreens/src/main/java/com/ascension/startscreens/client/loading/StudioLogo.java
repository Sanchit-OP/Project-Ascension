package com.ascension.startscreens.client.loading;

import com.ascension.startscreens.client.sky.Frame;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.GL32C;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The Mojang Studios logo, for a moment on the night side of Earth while the game loads.
 *
 * <p>We ship no copy of it: Minecraft puts it on the graphics card from the player's own game files before its first
 * loading frame, for its own overlay, and we draw that one. Nobody waits for it: when loading ends first, the title is there
 * and can be pressed while the logo fades. If Minecraft could not read it, or another mod put a picture of its own in that
 * place, loading goes on without it.
 */
public final class StudioLogo {
    private static final Logger LOG = LoggerFactory.getLogger("AscensionStartScreens");
    private static final ResourceLocation PICTURE = ResourceLocation.withDefaultNamespace("textures/gui/title/mojangstudios.png");
    /** On the 1920 x 1080 sheet, and never smaller than this many pixels. */
    private static final double WIDE = 360;
    private static final double LEAST_WIDE = 220;
    private static final double MIDDLE_FROM_BOTTOM = 150;
    /** A frame that took longer counts as this much, so that a busy moment does not swallow the logo. */
    private static final double LONGEST_FRAME = 0.1;

    private static double since;
    private static double over;
    private static long lastFrame;
    private static boolean looked;
    private static boolean gone;

    private StudioLogo() {
    }

    /** Called for every frame of the loading overlay, then of the title. */
    public static void draw(GuiGraphics graphics, boolean loading, double alpha) {
        if (gone) {
            return;
        }
        long now = System.nanoTime();
        double passed = lastFrame == 0 ? 0 : Math.min((now - lastFrame) / 1e9, LONGEST_FRAME);
        lastFrame = now;
        since += passed;
        over += loading ? 0 : passed;
        double strength = alpha * Frame.credit(since, over);
        if (strength <= 0) {
            gone = looked || !loading;                // it has been, or loading was over before it could come
            return;
        }
        try {
            if (!looked) {
                looked = true;
                gone = !prepare();
                LOG.info(gone ? "Minecraft's own Mojang Studios logo is not there; loading goes on without it"
                        : "The Mojang Studios logo, from the player's own game files");
                if (gone) {
                    return;
                }
            }
            show(graphics, (float) strength);
        } catch (RuntimeException error) {
            LOG.warn("The Mojang Studios logo could not be drawn; loading goes on without it", error);
            gone = true;
        }
    }

    /** @return false if what stands under this name is not what Minecraft's own overlay put there */
    private static boolean prepare() {
        AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(PICTURE);
        if (!texture.getClass().getName().startsWith(LoadingOverlay.class.getName() + "$")) {   // its own small class for it
            return false;
        }
        texture.bind();                               // we show it at a third of its size: without these, its edges are rough
        GL32C.glTexParameteri(GL32C.GL_TEXTURE_2D, GL32C.GL_TEXTURE_MAX_LEVEL, 1000);
        GL32C.glGenerateMipmap(GL32C.GL_TEXTURE_2D);
        texture.setFilter(true, true);
        return true;
    }

    /** The file holds the logo's left half above its right half, so it is drawn in two pieces, as Minecraft does. */
    private static void show(GuiGraphics graphics, float strength) {
        var window = Minecraft.getInstance().getWindow();
        double sheet = Math.min(window.getWidth() / 1920.0, window.getHeight() / 1080.0);
        double gui = window.getGuiScale();
        int half = (int) Math.round(Math.max(WIDE * sheet, LEAST_WIDE) / 2 / gui);
        int high = Math.round(half / 2F);
        int x = graphics.guiWidth() / 2;
        int y = (int) Math.round(graphics.guiHeight() - MIDDLE_FROM_BOTTOM * sheet / gui - high / 2.0);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            graphics.setColor(1, 1, 1, strength);
            graphics.blit(PICTURE, x - half, y, half, high, 0, 0, 120, 60, 120, 120);
            graphics.blit(PICTURE, x, y, half, high, 0, 60, 120, 60, 120, 120);
        } finally {
            graphics.setColor(1, 1, 1, 1);
            RenderSystem.disableBlend();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
        }
    }
}
