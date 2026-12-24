package com.ascension.worlds.client;

import com.ascension.core.api.client.HudAnchor;
import com.ascension.core.api.client.HudElement;
import com.ascension.core.api.client.HudRegistry;
import com.ascension.core.api.client.HudTheme;
import java.text.NumberFormat;
import java.util.Locale;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/**
 * The name of the world one looks at in space, and how far it is, just under it. {@link SpaceSkyRenderer} says each frame which world that
 * is and where on the screen; this fades it in and out, in the HUD's own letters where there is a host for them (ADR-0024).
 * Holds an id, two lines of text and a place on the screen, never a world.
 */
final class SpaceNames implements HudElement {

    private static final float FADE_SECONDS = 0.25F;
    /** Nobody has said where to look for this long: space is no longer the sky, whatever was last said. */
    private static final long FORGOTTEN_MILLIS = 250;
    private static final int NAME = 0xFFFFFF;
    private static final int DISTANCE = 0xD2DAE6;
    /** How high the two lines are together, and how far they stay from the crosshair. */
    private static final int HIGH = 18;
    private static final int CLEAR = 9;

    @Nullable
    private static ResourceLocation world;
    private static Component name = Component.empty();
    private static Component distance = Component.empty();
    private static String nameWords = "";
    private static String distanceWords = "";
    private static long shownDistance = -1;
    private static float x;
    private static float lower;
    private static float upper;
    private static float wanted;
    private static float shown;
    private static long last;
    private static long told;

    static final SpaceNames INSTANCE = new SpaceNames();

    private SpaceNames() {
    }

    /**
     * @param planet   the world looked at
     * @param blocks   how far its approach shell is
     * @param right    where its middle is on the screen, -1 to 1
     * @param below    where its lower edge is, -1 (bottom) to 1
     * @param above    and its upper one
     * @param strength 0 to 1
     */
    static void look(ResourceLocation planet, double blocks, float right, float below, float above, float strength) {
        if (!planet.equals(world)) {
            world = planet;
            name = Component.translatable("planet." + planet.getNamespace() + "." + planet.getPath());
            nameWords = name.getString();
            shownDistance = -1;
            shown = 0.0F;
        }
        long tens = Math.round(Math.max(0.0, blocks) / 10.0) * 10;
        if (tens != shownDistance) {
            shownDistance = tens;
            distance = Component.translatable("ascension_worlds.space.distance", NumberFormat.getIntegerInstance(Locale.ROOT).format(tens));
            distanceWords = distance.getString();
        }
        x = right;
        lower = below;
        upper = above;
        wanted = strength;
        told = Util.getMillis();
    }

    static void lookAway() {
        wanted = 0.0F;
    }

    /** Once a frame. Returns whether there is anything to be seen: fainter than this the font draws nothing or, below four parts in 255, full strength. */
    private static boolean fade(long now) {
        float step = Math.min(1.0F, (now - last) / 1000.0F / FADE_SECONDS);
        last = now;
        shown += Mth.clamp((now - told > FORGOTTEN_MILLIS ? 0.0F : wanted) - shown, -step, step);
        return shown >= 0.03F;
    }

    /** By itself, as a layer of vanilla's HUD: for a game without a HUD host, or whose player has switched it off. */
    static void layer(GuiGraphics graphics, DeltaTracker delta) {
        if (!HudRegistry.hostPresent() && fade(Util.getMillis()) && !Minecraft.getInstance().options.hideGui) {
            plain(graphics, 1.0F);
        }
    }

    @Override
    public HudAnchor anchor() {
        return HudAnchor.SCREEN;
    }

    @Override
    public int width() {
        return 0;
    }

    @Override
    public int height() {
        return 0;
    }

    @Override
    public boolean visible() {
        return fade(Util.getMillis());
    }

    @Override
    public boolean themed(HudTheme theme) {
        return theme.smooth();
    }

    @Override
    public void render(GuiGraphics graphics, HudTheme theme, float partialTick, float opacity) {
        if (!theme.smooth()) {
            plain(graphics, opacity);
            return;
        }
        int middle = middle(graphics);
        int top = top(graphics, middle, Math.round(theme.measure(nameWords, 5.6F, true)));
        theme.write(graphics, nameWords, middle, top + 4, 5.6F, true, NAME, shown * opacity, 0.5F);
        theme.write(graphics, distanceWords, middle, top + 12.4F, 4.7F, false, DISTANCE, shown * opacity, 0.5F);
    }

    private static int middle(GuiGraphics graphics) {
        return Math.round((x * 0.5F + 0.5F) * graphics.guiWidth());
    }

    /** Which of the places {@link SpaceView#nameTop} knows; the HUD's height is what is stacked over the hotbar by now, ours or vanilla's. */
    private static int top(GuiGraphics graphics, int middle, int wide) {
        int high = graphics.guiHeight();
        Gui gui = Minecraft.getInstance().gui;
        return SpaceView.nameTop(Math.round((0.5F - lower * 0.5F) * high), Math.round((0.5F - upper * 0.5F) * high), HIGH, high - Math.max(gui.leftHeight, gui.rightHeight),
                high / 2, Math.abs(middle - graphics.guiWidth() / 2) < wide / 2 + CLEAR ? CLEAR : -1);
    }

    private static void plain(GuiGraphics graphics, float opacity) {
        Font font = Minecraft.getInstance().font;
        int alpha = Math.max(4, (int) (shown * opacity * 255.0F)) << 24;
        int middle = middle(graphics);
        int top = top(graphics, middle, font.width(name));
        graphics.drawString(font, name, middle - font.width(name) / 2, top, alpha | NAME, true);
        graphics.drawString(font, distance, middle - font.width(distance) / 2, top + 10, alpha | DISTANCE, true);
    }
}
