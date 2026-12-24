package com.ascension.hud.client;

import com.ascension.hud.AscensionHud;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.slf4j.Logger;

/**
 * Holds the one {@link HudSheet} that is in use and changes it when the GUI scale does. A new one is read in the background and
 * the old one goes on until it is there. If one cannot be read, vanilla has its hotbar back, the rest is drawn plainly
 * ({@link DefaultTheme}) and the log says why.
 *
 * <p>Render thread only, apart from the reading.
 */
@OnlyIn(Dist.CLIENT)
final class HudSheets {

    private static final Logger LOG = LogUtils.getLogger();
    static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(AscensionHud.MOD_ID, "hud_sheet");
    private static final int SMALLEST = 2;
    private static final int LARGEST = 6;

    private static HudSheet sheet;
    private static CompletableFuture<HudSheet> reading;
    private static String wantedLook;
    private static int wantedScale;
    private static boolean broken;

    private HudSheets() {
    }

    /** The sheet in use, or null while the first is being read or after one failed. */
    static HudSheet current(String look, double pixelsPerUnit) {
        int scale = Math.max(SMALLEST, Math.min(LARGEST, (int) Math.ceil(pixelsPerUnit - 0.01)));
        if (reading != null && reading.isDone()) {
            take();
        }
        if (!broken && reading == null && (sheet == null || scale != wantedScale || !look.equals(wantedLook))) {
            wantedScale = scale;
            wantedLook = look;
            ResourceManager resources = Minecraft.getInstance().getResourceManager();
            String name = look + "_" + scale;
            ResourceLocation picture = ResourceLocation.fromNamespaceAndPath(AscensionHud.MOD_ID, "textures/gui/hud/" + name + ".png");
            ResourceLocation index = picture.withPath("textures/gui/hud/" + name + ".json");
            reading = CompletableFuture.supplyAsync(() -> {
                try {
                    return HudSheet.read(resources, picture, index, name, scale);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }, Util.backgroundExecutor());
        }
        return sheet;
    }

    private static void take() {
        try {
            HudSheet read = reading.join();
            Minecraft.getInstance().getTextureManager().register(TEXTURE, new HudSheet.Texture(read));
            sheet = read;
        } catch (RuntimeException e) {
            LOG.error("The HUD's pictures cannot be read; it is drawn plainly until the resources are loaded again.", e);
            fail();
        }
        reading = null;
    }

    /** Without pictures from here on, until the resources are loaded again. */
    static void fail() {
        broken = true;
        sheet = null;
    }

    /** Whether the first one is on its way. */
    static boolean waiting() {
        return sheet == null && reading != null;
    }

    /** The resource packs were loaded again: the pictures may be others now. */
    static void forget() {
        if (reading != null) {
            reading.thenAccept(HudSheet::discard);
            reading = null;
        }
        broken = false;
        sheet = null;
    }
}
