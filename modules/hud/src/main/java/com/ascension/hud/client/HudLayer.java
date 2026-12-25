package com.ascension.hud.client;

import com.ascension.core.api.client.HudAnchor;
import com.ascension.core.api.client.HudElement;
import com.ascension.core.api.client.HudRegistry;
import com.ascension.hud.internal.HudConfig;
import com.ascension.hud.internal.HudLayout;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * Draws every registered element where {@link HudLayout} puts it.
 *
 * <p>Runs every frame (ADR-0007): the scratch arrays are sized once and reused, so a frame
 * allocates nothing unless elements were added, and it reads only what each element already has
 * cached.
 */
@OnlyIn(Dist.CLIENT)
public final class HudLayer implements LayeredDraw.Layer {

    private final HudLayout layout = new HudLayout();

    private HudElement[] shown = new HudElement[0];
    private HudAnchor[] anchors = new HudAnchor[0];
    private int[] widths = new int[0];
    private int[] heights = new int[0];
    private int[] xs = new int[0];
    private int[] ys = new int[0];

    /** Which elements the config hides; recomputed only when its list changes. */
    private boolean[] hidden = new boolean[0];
    private java.util.List<? extends String> hiddenSource;
    private int hiddenFor = -1;

    /**
     * Whether the player has hidden the health row. Then vanilla's hearts must stay, or there would
     * be no health on screen at all; {@link HudClient} reads this before cancelling them.
     */
    static volatile boolean vitalsHidden;

    /** The same for the animal one rides. */
    static volatile boolean mountHidden;

    /** How far up from the foot of the screen its middle was taken in the last frame, for what vanilla and other mods put there. */
    static int reach;

    /** The same for the chat's lowest line. */
    static int underChat;

    /** Room for the name of the item in hand over what stands on the hotbar. */
    private static final int NAME = 7;

    @Override
    public void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        long started = HudFrameCost.begin();
        try {
            draw(graphics, deltaTracker);
        } finally {
            HudFrameCost.end(started);
            HudFrameCost.frame();
        }
    }

    private void draw(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        boolean on = HudConfig.INSTANCE.enabled.getAsBoolean();
        HudRegistry.hostDraws(on);
        if (minecraft.player == null || minecraft.options.hideGui || !on) {
            return;
        }
        List<HudElement> elements = HudRegistry.elements();
        int total = elements.size();
        ensureCapacity(total);
        HudSheet sheet = SmoothHud.sheet();
        refreshHidden(total);
        if (sheet == null && SmoothHud.waiting()) {
            return;
        }
        float scale = HudConfig.INSTANCE.scale.get().floatValue();

        int count = 0;
        for (int i = 0; i < total; i++) {
            HudElement element = elements.get(i);
            if (hidden[i] || !element.visible()) {
                continue;
            }
            shown[count] = element;
            anchors[count] = element.anchor();
            // Laid out at its scaled size, so a larger HUD still lines up along the hotbar.
            widths[count] = Math.round(element.width() * scale);
            heights[count] = Math.round(element.height() * scale);
            count++;
        }
        float opacity = SmoothHud.opacity();
        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
        if (sheet != null) {
            layout.compute(count, anchors, widths, heights, graphics.guiWidth(), graphics.guiHeight(), Hotbar.beside(minecraft.player, true),
                    Hotbar.beside(minecraft.player, false), xs, ys);
            reach = Math.max(layout.reach(), HudLayout.HOTBAR_HEIGHT + layout.aboveHotbar() + NAME);
            underChat = underChat(minecraft, graphics, count);
            smooth(graphics, minecraft.player, sheet, count, scale, opacity, partialTick);
            return;
        }
        layout.compute(count, anchors, widths, heights,
                graphics.guiWidth(), graphics.guiHeight(), xs, ys);
        reach = layout.reach();
        underChat = underChat(minecraft, graphics, count);
        for (int i = 0; i < count; i++) {
            float size = anchors[i] == HudAnchor.SCREEN ? 1.0f : scale;
            graphics.pose().pushPose();
            graphics.pose().translate(xs[i], ys[i], 0);
            graphics.pose().scale(size, size, 1.0f);
            DefaultTheme.INSTANCE.origin(xs[i], ys[i], size);
            shown[i].render(graphics, DefaultTheme.INSTANCE, partialTick, opacity);
            graphics.pose().popPose();
            shown[i] = null;
        }
    }

    private int underChat(Minecraft minecraft, GuiGraphics graphics, int count) {
        ChatComponent chat = minecraft.gui.getChat();
        // A line's ground goes four units past its room on the left and eight on the right.
        int right = chat.getWidth() + (int) Math.ceil(12 * chat.getScale());
        return layout.underChat(count, anchors, heights, xs, ys, graphics.guiWidth(), graphics.guiHeight(), right);
    }

    /** Everything but the hotbar, collected and drawn at once: panels and rings, the pictures on them, then every word. */
    private void smooth(GuiGraphics graphics, LocalPlayer player, HudSheet sheet, int count, float scale, float opacity, float partialTick) {
        HudPen pen = SmoothHud.PEN;
        SmoothTheme theme = SmoothHud.THEME;
        int w = graphics.guiWidth();
        int h = graphics.guiHeight();
        theme.opacity = opacity;
        pen.begin(sheet, graphics, opacity);
        try {
            theme.edge(graphics);                                                      // in a frame without the hotbar, which draws it otherwise
            for (int i = 0; i < count; i++) {
                float size = anchors[i] == HudAnchor.SCREEN ? 1.0f : scale;
                graphics.pose().pushPose();
                graphics.pose().translate(xs[i], ys[i], 0);
                graphics.pose().scale(size, size, 1.0f);
                theme.atOnce = !shown[i].themed(theme);
                if (theme.atOnce) {
                    pen.finish(graphics);
                    pen.begin(sheet, graphics, opacity);
                }
                shown[i].render(graphics, theme, partialTick, opacity);
                graphics.pose().popPose();
                shown[i] = null;
            }
            theme.atOnce = false;
            SmoothHud.EFFECTS.draw(pen, w, partialTick);
            SmoothHud.BOSSES.draw(graphics, theme, w, opacity);
            if (!player.isSpectator()) {
                SmoothHud.ITEM_NAME.draw(graphics, theme, w / 2, h - HudLayout.HOTBAR_HEIGHT - Math.max(4, layout.aboveHotbar()) - 5.5f, partialTick, opacity);
            }
            pen.drawLower(graphics);
            SmoothHud.EFFECTS.customPictures(graphics, w);
            pen.finish(graphics);
            theme.writeLater(graphics);
        } catch (IllegalStateException e) {
            SmoothHud.broken(e);
        }
    }

    /** Rebuilds the hidden flags if the config list, or the set of elements, changed. */
    private void refreshHidden(int total) {
        java.util.List<? extends String> list = HudConfig.INSTANCE.hiddenElements.get();
        if (list == hiddenSource && total == hiddenFor) {
            return;
        }
        if (hidden.length < total) {
            hidden = new boolean[total];
        }
        com.ascension.hud.internal.HudVisibility.compute(HudRegistry.ids(), list, hidden);
        hiddenSource = list;
        hiddenFor = total;
        vitalsHidden = hides(HudClient.VITALS_ID);
        mountHidden = hides(HudClient.MOUNT_ID);
    }

    private boolean hides(net.minecraft.resources.ResourceLocation id) {
        int at = HudRegistry.ids().indexOf(id);
        return at >= 0 && hidden[at];
    }

    private void ensureCapacity(int n) {
        if (shown.length >= n) {
            return;
        }
        shown = new HudElement[n];
        anchors = new HudAnchor[n];
        widths = new int[n];
        heights = new int[n];
        xs = new int[n];
        ys = new int[n];
    }
}
