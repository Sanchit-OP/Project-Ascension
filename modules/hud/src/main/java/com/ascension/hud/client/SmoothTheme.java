package com.ascension.hud.client;

import com.ascension.core.api.client.HudIcon;
import com.ascension.core.api.client.HudTheme;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * The HUD's look as other modules see it: their panels, rings, icons and words, drawn with {@link HudPen} from the sheet in use.
 *
 * <p>What an element asks for is collected and drawn with everything else. An element that also draws by itself
 * ({@code HudElement.themed()} false) has each thing drawn at once, so that its own drawing lies on it as it expects.
 */
@OnlyIn(Dist.CLIENT)
final class SmoothTheme implements HudTheme {

    private static final int LATER = 24;
    private static final float ICON = 8;
    private static final float GLOW = 48;
    /** The radius the piece {@code dot} is drawn at. */
    private static final float DOT = 3;
    private static final String[] ICONS = new String[HudIcon.values().length];

    static {
        for (HudIcon icon : HudIcon.values()) {
            ICONS[icon.ordinal()] = "icon/" + icon.name().toLowerCase(Locale.ROOT);
        }
    }

    final HudPen pen;
    /** Set by the layer: this element draws by itself as well. */
    boolean atOnce;
    float opacity = 1;

    private int edgeColour;
    private float edgeStrength;

    /** Words with a letter our face lacks: drawn in Minecraft's own when everything else is done. */
    private final String[] laterWords = new String[LATER];
    private final float[] laterPlaces = new float[LATER * 4];
    private final int[] laterColours = new int[LATER];
    private int later;

    SmoothTheme(HudPen pen) {
        this.pen = pen;
    }

    private void done(GuiGraphics graphics) {
        if (atOnce) {
            HudSheet sheet = pen.sheet();
            pen.finish(graphics);
            pen.begin(sheet, graphics, opacity);
        }
    }

    /** The opacity an element was given is the host's own, which the pen already knows; what is left is the element's. */
    private float own(float alpha) {
        return opacity <= 0 ? 0 : alpha / opacity;
    }

    @Override
    public void panel(GuiGraphics graphics, int x, int y, int w, int h, float alpha) {
        pen.from(graphics);
        HudSheet.Piece made = pen.sheet().panel(w, h);
        if (made != null) {
            pen.put(made, x, y, 1, HudPen.WHITE, own(alpha), 1);
        } else {
            HudSheet.Piece any = pen.sheet().piece("panel");
            pen.plate(any, x, y, w, h, any.w / 2 - 2, own(alpha));
        }
        done(graphics);
    }

    @Override
    public void divider(GuiGraphics graphics, int x, int y, int length, float alpha) {
        pen.from(graphics);
        HudSheet.Piece line = pen.sheet().piece("divider");
        pen.fill(line, x, y, line.w, length, HudPen.WHITE, own(alpha), 1);
        done(graphics);
    }

    @Override
    public void icon(GuiGraphics graphics, HudIcon icon, int x, int y, int size, int rgb, float alpha) {
        pen.from(graphics);
        pen.put(pen.sheet().piece(ICONS[icon.ordinal()]), x, y, size / ICON, HudPen.WHITE, own(alpha), 1);
        done(graphics);
    }

    @Override
    public void ringBadge(GuiGraphics graphics, int x, int y, int size, float fraction, int rgb, float alpha) {
        pen.from(graphics);
        pen.badge(x + size / 2f, y + size / 2f, size, fraction, rgb, own(alpha));
        done(graphics);
    }

    @Override
    public void ring(GuiGraphics graphics, int x, int y, int size, float fraction, int rgb, float alpha) {
        pen.from(graphics);
        pen.sweep(x + size / 2f, y + size / 2f, size, fraction, rgb, own(alpha));
        done(graphics);
    }

    @Override
    public void glow(GuiGraphics graphics, int cx, int cy, int radius, int rgb, float strength) {
        pen.from(graphics);
        pen.put(pen.sheet().piece("glow"), cx, cy, radius / GLOW, rgb, own(strength), 0);
        done(graphics);
    }

    @Override
    public void edgeGlow(GuiGraphics graphics, int rgb, float strength) {
        if (own(strength) > edgeStrength) {
            edgeStrength = own(strength);
            edgeColour = rgb;
        }
    }

    /**
     * Draws the glow of the screen's edge that was asked for. It is asked for by an element, when the hotbar has been drawn already, so it is
     * kept for the next frame and lies under all of the HUD then instead of over a part of it.
     */
    void edge(GuiGraphics graphics) {
        if (edgeStrength > 0) {
            pen.from(0, 0, 1);
            pen.fill(pen.sheet().piece("edge"), 0, 0, graphics.guiWidth(), graphics.guiHeight(), edgeColour, edgeStrength, 0.55f);
            edgeStrength = 0;
        }
    }

    @Override
    public boolean smooth() {
        return true;
    }

    @Override
    public void circle(GuiGraphics graphics, float cx, float cy, float radius, int rgb, float alpha, boolean dotted) {
        pen.from(graphics);
        pen.circle(cx, cy, radius, rgb, own(alpha), dotted);
        done(graphics);
    }

    @Override
    public void dot(GuiGraphics graphics, float cx, float cy, float radius, int rgb, float alpha) {
        pen.from(graphics);
        pen.put(pen.sheet().piece("dot"), cx, cy, radius / DOT, rgb, own(alpha), 1);
        done(graphics);
    }

    @Override
    public void sign(GuiGraphics graphics, ResourceLocation picture, float u0, float v0, float u1, float v1, float x, float y, float size, int rgb, float alpha) {
        pen.from(graphics);
        pen.sign(picture, u0, v0, u1, v1, x, y, size, size, rgb, own(alpha));
        done(graphics);
    }

    @Override
    public void write(GuiGraphics graphics, String words, float x, float y, float size, boolean strong, int rgb, float alpha, float end) {
        pen.from(graphics);
        HudSheet.Letters letters = pen.sheet().face(size, strong);
        if (letters.has(words)) {
            pen.write(letters, words, x, y, rgb, own(alpha), end);
        } else if (later < LATER) {
            var pose = graphics.pose().last().pose();
            int at = later * 4;
            laterPlaces[at] = pose.m30() + x * pose.m00();
            laterPlaces[at + 1] = pose.m31() + y * pose.m11();
            laterPlaces[at + 2] = pose.m00();
            laterPlaces[at + 3] = end;
            laterColours[later] = Math.max(4, Math.min(255, Math.round(alpha * 255))) << 24 | rgb & 0xFFFFFF;
            laterWords[later++] = words;
        }
        done(graphics);
    }

    @Override
    public float measure(String words, float size, boolean strong) {
        HudSheet.Letters letters = pen.sheet().face(size, strong);
        return letters.has(words) ? pen.width(letters, words) : Minecraft.getInstance().font.width(words);
    }

    /** After the pen has finished. */
    void writeLater(GuiGraphics graphics) {
        Font font = Minecraft.getInstance().font;
        for (int i = 0; i < later; i++) {
            graphics.pose().pushPose();
            graphics.pose().setIdentity();
            graphics.pose().translate(laterPlaces[i * 4], laterPlaces[i * 4 + 1], 250);
            graphics.pose().scale(laterPlaces[i * 4 + 2], laterPlaces[i * 4 + 2], 1);
            graphics.drawString(font, laterWords[i], Math.round(-laterPlaces[i * 4 + 3] * font.width(laterWords[i])), -4, laterColours[i], true);
            graphics.pose().popPose();
            laterWords[i] = null;
        }
        later = 0;
    }

    @Override
    public Component bold(String text) {
        return HudFonts.bold(text);
    }

    @Override
    public Component light(String text) {
        return HudFonts.light(text);
    }
}
