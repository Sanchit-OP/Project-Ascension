package com.ascension.hud.client;

import com.ascension.hud.internal.HudConfig;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.slf4j.Logger;

/**
 * The parts of the HUD that are vanilla's in a game without this mod and ours in one with it: the hotbar, the name of the item
 * in hand, the status effects and the bosses' bars, with the pen that draws them and everything the elements ask for.
 *
 * <p>Two sittings a frame: the hotbar where vanilla draws its own, so that what other mods hang over it still does, and all the
 * rest in {@link HudLayer}. If the pictures cannot be read or drawn, {@link #sheet} is null and vanilla has all of it back.
 */
@OnlyIn(Dist.CLIENT)
final class SmoothHud {

    private static final Logger LOG = LogUtils.getLogger();

    static final HudPen PEN = new HudPen();
    static final SmoothTheme THEME = new SmoothTheme(PEN);
    static final Hotbar HOTBAR = new Hotbar();
    static final ItemName ITEM_NAME = new ItemName();
    static final EffectRings EFFECTS = new EffectRings();
    static final BossBars BOSSES = new BossBars();

    private SmoothHud() {
    }

    /** What to draw from in this frame, or null for vanilla's HUD and the old look. */
    static HudSheet sheet() {
        if (!HudConfig.INSTANCE.enabled.getAsBoolean() || HudLook.current() == HudLook.OLD || !HudPen.usable()) {
            return null;
        }
        return HudSheets.current(HudLook.current().sheet, Minecraft.getInstance().getWindow().getGuiScale() * HudConfig.INSTANCE.scale.get());
    }

    static float opacity() {
        return HudConfig.INSTANCE.opacity.get().floatValue();
    }

    /** Returns whether it was drawn; if not, vanilla's is. */
    static boolean hotbar(GuiGraphics graphics, float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        HudSheet sheet = sheet();
        if (sheet == null || player == null || player.isSpectator() || minecraft.getCameraEntity() != player) {
            return false;
        }
        try {
            int w = graphics.guiWidth();
            int h = graphics.guiHeight();
            PEN.begin(sheet, graphics, opacity());
            THEME.edge(graphics);
            HOTBAR.lower(PEN, player, w, h);
            PEN.drawLower(graphics);
            HOTBAR.items(graphics, player, partialTick, w, h);
            HOTBAR.upper(PEN, player, partialTick, w, h);
            PEN.finish(graphics);
            return true;
        } catch (IllegalStateException e) {
            broken(e);
            return false;
        }
    }

    /** A piece is missing: a resource pack with a sheet of its own that is not whole. */
    static void broken(RuntimeException e) {
        LOG.error("The HUD cannot be drawn; vanilla's is used until the resources are loaded again.", e);
        HudSheets.fail();
    }

    static void tick(LocalPlayer player) {
        ITEM_NAME.tick(player);
        EFFECTS.tick(player);
    }

    static void reset() {
        ITEM_NAME.reset();
        EFFECTS.reset();
    }
}
