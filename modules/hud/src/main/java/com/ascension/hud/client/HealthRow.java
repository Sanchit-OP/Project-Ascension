package com.ascension.hud.client;

import com.ascension.hud.internal.HealthBarModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * The health row as the sheets draw it: level, health and hunger. Where everything stands is written beside the pictures, so
 * both looks share this. Green is health, always; white is the shield, grey what is about to come back, red what was just lost.
 *
 * <p>Below three tenths a red light breathes round the bar and the figure turns to red, so that it is seen without being read.
 *
 * <p>What was lost flashes for a moment before it is red, and drains between ticks as well as at them.
 */
@OnlyIn(Dist.CLIENT)
final class HealthRow {

    private static final int GREEN_LIGHT = 0x4FE078;
    private static final int EDGE = 0xB8FFC4;
    private static final int LEVEL = 0xA6F058;
    private static final int LEVEL_WORDS = 0xE4FFC8;
    private static final int FED = 0x6FE08A;
    private static final int PECKISH = 0xFFB04A;
    private static final int STARVING = 0xFF5A64;
    private static final int QUIET = 0xD2DAE6;
    private static final int DUE = 0xBCC8DC;
    /** What the figure's green and blue lose as death comes near, and how long one breath of the red light takes, in ticks. */
    private static final int PALE = 0x65;
    private static final float BREATH = 26;

    private int maxShown = -1;
    private String maxWords = "";

    void draw(HudPen pen, HealthBarModel model, LocalPlayer player, float partialTick) {
        HudSheet sheet = pen.sheet();
        float[] bar = sheet.spot("vitals.bar");
        float from = bar[0];
        float wide = bar[2];
        long tick = player.level().getGameTime();
        float now = from + wide * model.greenEnd();
        float paid = from + wide * model.paidEnd();
        float shield = from + wide * model.whiteEnd();
        float due = from + wide * model.greyEnd();
        float lost = Math.max(due, from + wide * model.redEnd(partialTick));
        float[] at = sheet.spot("vitals.health");
        float[] right = sheet.spot("vitals.right");
        int coming = Math.round(model.regen());
        int extra = Math.round(model.shield());
        HudSheet.Piece breath = sheet.piece("vitals/breath");
        pen.lower();
        pen.put(breath, at[0] + 18, at[1]);
        if (coming > 0 || extra > 0) {
            pen.put(breath, right[0] - (coming > 0 && extra > 0 ? 14 : 6), right[1]);
        }
        pen.put(sheet.piece("vitals/under"), 0, 0);
        float danger = model.danger();
        if (danger > 0) {                                                              // a slow breath; what is left stays green
            float swell = 0.7f + 0.3f * Mth.sin((tick % 1300 + partialTick) * Mth.TWO_PI / BREATH);
            pen.put(sheet.piece("vitals/low"), 0, 0, 1, HudPen.WHITE, danger * swell, 1);
        }
        pen.crop(sheet.piece("vitals/spill"), 0, 0, from, paid, GREEN_LIGHT, 1, 0);
        pen.crop(sheet.piece("vitals/lost"), 0, 0, due, lost, HudPen.WHITE, 1, 1);
        float flash = model.flash(tick, partialTick);
        if (flash > 0) {
            pen.crop(sheet.piece("vitals/flash"), 0, 0, due, lost, HudPen.WHITE, flash * 0.8f, 0);
        }
        pen.crop(sheet.piece("vitals/due"), 0, 0, shield, due, HudPen.WHITE, 1, 1);
        pen.crop(sheet.piece("vitals/shield"), 0, 0, now, shield, HudPen.WHITE, 1, 1);
        if (paid < now) {                                                              // still there, but owed: HealthOwed
            pen.crop(sheet.piece("vitals/owed"), 0, 0, paid, now, HudPen.WHITE, 1, 1);
        }
        pen.crop(sheet.piece("vitals/now"), 0, 0, from, paid, HudPen.WHITE, 1, 1);
        pen.put(sheet.piece("vitals/over"), 0, 0);
        if (model.paidEnd() < 0.999f) {
            pen.put(sheet.piece("vitals/edge"), paid, bar[1], 1, model.shield() > 0 && paid == now ? HudPen.WHITE : EDGE, 0.9f, 0);
        }

        float[] level = sheet.spot("vitals.level");
        pen.sweep(level[0], level[1], level[2], player.experienceProgress, LEVEL, 1);
        pen.write(player.experienceLevel < 100 ? sheet.mid : sheet.small, HudNumbers.of(player.experienceLevel), level[0], level[1], LEVEL_WORDS, 1, 0.5f);
        float[] food = sheet.spot("vitals.food");
        int fed = player.getFoodData().getFoodLevel();
        pen.sweep(food[0], food[1], food[2], fed / 20.0f, fed >= 18 ? FED : fed <= 6 ? STARVING : PECKISH, 1);
        float figure = sheet.spot("vitals.figure")[0];
        pen.put(sheet.piece("food"), food[0] - figure / 2, food[1] - figure / 2);

        String health = HudNumbers.of((int) Math.ceil(model.current()));
        int max = Math.round(model.max());
        if (max != maxShown) {
            maxShown = max;
            maxWords = "/ " + max;
        }
        pen.write(sheet.big, health, at[0], at[1] - 0.7f, HudPen.WHITE - Math.round(PALE * danger) * 0x101, 1, 0);
        pen.write(sheet.light, maxWords, at[0] + pen.width(sheet.big, health) + 2, at[1] + 0.6f, QUIET, 1, 0);
        float x = right[0];
        if (coming > 0) {
            String words = HudNumbers.more(coming);
            pen.write(sheet.mid, words, x, right[1], DUE, 1, 1);
            x -= pen.width(sheet.mid, words) + 4;
        }
        if (extra > 0) {
            pen.write(sheet.mid, HudNumbers.more(extra), x, right[1], HudPen.WHITE, 1, 1);
        }
    }
}
