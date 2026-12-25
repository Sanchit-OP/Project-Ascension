package com.ascension.startscreens.client.screen;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.fml.ModList;

/**
 * Keeps the mod Essential usable on our screens (it is in the pack since 1.0, for playing without a server).
 *
 * <p>Essential draws its buttons itself, over the screen. What it adds to the screen are only stand-ins that say where a button is: move one and its button
 * follows, hide one and its button goes. It draws at the end of {@code Screen.render}, which ours never called, and as long as nobody calls it the stand-ins
 * show as grey boxes with their inner names. So while Essential is there, the widgets are drawn through {@code Screen.render}.
 *
 * <p>Nothing here names a class of Essential: without it, and with a version that names things differently, this does nothing.
 */
final class Essential {
    static final boolean HERE = ModList.get().isLoaded("essential");
    private static final Logger LOG = LoggerFactory.getLogger("AscensionStartScreens");
    private static final MethodHandle SCREEN_RENDER = screenRender();
    /** What helps to play together. The rest (its player figure, wardrobe, pictures, accounts, notices) is still behind its settings and its keys. */
    private static final Set<String> KEPT = Set.of("<essential_invite_host>", "<essential_social>", "<essential_settings>");

    private Essential() {
    }

    /** Whether a widget of another mod is shown on our screens. One of Essential's that is not is hidden, so that its button goes too. */
    static boolean keeps(AbstractWidget widget) {
        String name = widget.getMessage().getString();
        if (!HERE || !name.startsWith("<essential_") || KEPT.contains(name)) {
            return true;
        }
        widget.visible = false;
        return false;
    }

    /**
     * Draws the title's widgets through {@code Screen.render}. The title cannot call that itself: {@code super} is {@code TitleScreen}, whose own way also draws
     * Minecraft's logo and panorama. False if it was not done, and the title draws its widgets as always.
     */
    static boolean draws(TitleScreen title, GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (SCREEN_RENDER == null) {
            return false;
        }
        try {
            SCREEN_RENDER.invoke(title, graphics, mouseX, mouseY, partialTick);
            return true;
        } catch (RuntimeException | Error error) {
            throw error;
        } catch (Throwable error) {
            throw new IllegalStateException(error);
        }
    }

    private static MethodHandle screenRender() {
        if (!HERE) {
            return null;
        }
        try {
            return MethodHandles.privateLookupIn(TitleScreen.class, MethodHandles.lookup()).findSpecial(Screen.class, "render",
                    MethodType.methodType(void.class, GuiGraphics.class, int.class, int.class, float.class), TitleScreen.class);
        } catch (ReflectiveOperationException | RuntimeException error) {
            LOG.warn("Essential's buttons cannot be shown on the title screen", error);
            return null;
        }
    }
}
