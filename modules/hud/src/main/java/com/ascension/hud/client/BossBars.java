package com.ascension.hud.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.BossEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * A boss's health at the top of the screen, in vanilla's order and room. What a blow took stays pale for a moment, as on the
 * player's own bar. A bar that another mod draws by itself never comes here.
 */
@OnlyIn(Dist.CLIENT)
final class BossBars {

    /** The room a bar takes, its name with it. */
    static final int STEP = 23;
    private static final int MOST = 6;
    /** In the order of {@link BossEvent.BossBarColor}. */
    private static final int[] COLOURS = {0xF070C0, 0x58A0FF, 0xFF4A50, 0x62D868, 0xF4C84A, 0xB470F0, 0xE8ECF4};

    private final LerpingBossEvent[] bars = new LerpingBossEvent[MOST];
    private final Component[] names = new Component[MOST];
    private final String[] words = new String[MOST];
    private final float[] trails = new float[MOST];
    private final float[] tops = new float[MOST];
    private int count;
    private long drawnAt;

    /** For this frame. Returns whether there was room for it. */
    boolean add(LerpingBossEvent bar, int y) {
        if (count == MOST) {
            return false;
        }
        if (bars[count] != bar) {
            bars[count] = bar;
            trails[count] = bar.getProgress();
            names[count] = null;
        }
        if (names[count] != bar.getName()) {
            names[count] = bar.getName();
            words[count] = bar.getName().getString();
        }
        tops[count++] = y;
        return true;
    }

    void draw(GuiGraphics graphics, SmoothTheme theme, int screenW, float opacity) {
        long now = net.minecraft.Util.getMillis();
        float gone = 1 - (float) Math.exp(-Math.min(200, now - drawnAt) / 350f);
        drawnAt = now;
        HudPen pen = theme.pen;
        for (int i = 0; i < count; i++) {
            HudSheet sheet = pen.sheet();
            float[] size = sheet.spot("boss");
            float share = bars[i].getProgress();
            trails[i] = share >= trails[i] ? share : trails[i] + (share - trails[i]) * gone;
            int colour = COLOURS[bars[i].getColor().ordinal()];
            pen.from((screenW - size[0]) / 2, tops[i] + 5, 1);
            pen.lower();
            pen.put(sheet.piece("boss/under"), 0, 0);
            HudSheet.Piece fill = sheet.piece("boss/fill");
            pen.crop(fill, 0, 0, size[0] * share, size[0] * trails[i], 0xFFE8D8, 0.75f, 1);
            pen.crop(fill, 0, 0, 0, size[0] * share, colour, 1, 1);
            if (share > 0.004f && share < 0.996f) {
                pen.put(sheet.piece("vitals/edge"), size[0] * share, (size[1] - sheet.spot("vitals.bar")[3]) / 2, 1, HudPen.pale(colour), 0.8f, 0);
            }
            int parts = parts(bars[i].getOverlay());
            for (int part = 1; part < parts; part++) {
                pen.put(sheet.piece("boss/notch"), size[0] * part / parts, 0);
            }
            graphics.pose().pushPose();
            graphics.pose().translate((screenW - size[0]) / 2, tops[i] + 5, 0);
            theme.write(graphics, words[i], size[0] / 2, -7.5f, 5.6f, true, 0xF4F1EA, opacity, 0.5f);
            graphics.pose().popPose();
        }
        for (int i = count; i < MOST; i++) {
            bars[i] = null;
            names[i] = null;
        }
        count = 0;
    }

    private static int parts(BossEvent.BossBarOverlay overlay) {
        return switch (overlay) {
            case PROGRESS -> 1;
            case NOTCHED_6 -> 6;
            case NOTCHED_10 -> 10;
            case NOTCHED_12 -> 12;
            case NOTCHED_20 -> 20;
        };
    }
}
