package com.ascension.hud.client;

import com.ascension.core.api.client.HudItemRests;
import net.minecraft.Util;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.ItemDecoratorHandler;

/**
 * The hotbar in place of vanilla's: the same slots in the same places, so that whatever another mod draws beside or over them
 * still fits. The items and what other mods write on them are drawn as vanilla does it; counts, wear and rest are ours.
 *
 * <p>The chosen slot's frame slides to the next one in about a twentieth of a second. Holds numbers only, never a player or an item.
 */
@OnlyIn(Dist.CLIENT)
final class Hotbar {

    static final int WIDTH = 182;
    static final int HEIGHT = 22;
    /** How far the off hand's slot reaches out beside the bar. */
    static final int OFFHAND = 29;
    private static final int ATTACK = 22;
    private static final float SLIDE_MS = 18;

    private float shown = -1;
    private long shownAt;

    /** How much room is taken beside the bar on each side. */
    static int beside(LocalPlayer player, boolean leftSide) {
        boolean offhandLeft = player.getMainArm() == HumanoidArm.RIGHT;
        int room = !player.getOffhandItem().isEmpty() && offhandLeft == leftSide ? OFFHAND : 0;
        boolean indicator = Minecraft.getInstance().options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR;
        return room + (indicator && offhandLeft != leftSide ? ATTACK : 0);
    }

    void lower(HudPen pen, LocalPlayer player, int screenW, int screenH) {
        HudSheet sheet = pen.sheet();
        float left = screenW / 2 - WIDTH / 2;
        float top = screenH - HEIGHT;
        pen.from(left, top, 1);
        pen.lower();
        pen.put(sheet.piece("hotbar/bar"), 0, 0);
        int chosen = player.getInventory().selected;
        long now = Util.getMillis();
        if (shown < 0 || Math.abs(chosen - shown) > 4.5f) {
            shown = chosen;                                                            // round the end it does not run back along the whole bar
        } else {
            shown += (chosen - shown) * (1 - (float) Math.exp(-Math.min(200, now - shownAt) / SLIDE_MS));
            if (Math.abs(chosen - shown) < 0.01f) {
                shown = chosen;
            }
        }
        shownAt = now;
        pen.put(sheet.piece("hotbar/select"), 20 * shown, 0);
        boolean offhandLeft = player.getMainArm() == HumanoidArm.RIGHT;
        if (!player.getOffhandItem().isEmpty()) {
            pen.put(sheet.piece("hotbar/offhand"), offhandLeft ? -OFFHAND : WIDTH + 7, 0);
        }
        if (Minecraft.getInstance().options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR) {
            float ready = player.getAttackStrengthScale(0);
            if (ready < 1) {
                pen.badge(offhandLeft ? WIDTH + 13 : -13, 13, 16, ready, 0xFFE2B0, 1);
            }
        }
    }

    void items(GuiGraphics graphics, LocalPlayer player, float partialTick, int screenW, int screenH) {
        int left = screenW / 2 - WIDTH / 2;
        int y = screenH - 19;
        int seed = 1;
        for (int i = 0; i < 9; i++) {
            item(graphics, player, player.getInventory().items.get(i), left + 3 + 20 * i, y, partialTick, seed++);
        }
        ItemStack offhand = player.getOffhandItem();
        if (!offhand.isEmpty()) {
            item(graphics, player, offhand, left + (player.getMainArm() == HumanoidArm.RIGHT ? 3 - OFFHAND : WIDTH + 10), y, partialTick, seed);
        }
    }

    private static void item(GuiGraphics graphics, Player player, ItemStack stack, int x, int y, float partialTick, int seed) {
        if (stack.isEmpty()) {
            return;
        }
        float pop = stack.getPopTime() - partialTick;
        if (pop > 0) {                                                                 // vanilla's own little jump of an item just picked up
            float size = 1 + pop / 5;
            graphics.pose().pushPose();
            graphics.pose().translate(x + 8, y + 12, 0);
            graphics.pose().scale(1 / size, (size + 1) / 2, 1);
            graphics.pose().translate(-(x + 8), -(y + 12), 0);
        }
        graphics.renderItem(player, stack, x, y, seed);
        if (pop > 0) {
            graphics.pose().popPose();
        }
        if (HudItemRests.remaining(stack) <= 0) {
            Font font = Minecraft.getInstance().font;
            ItemDecoratorHandler.of(stack).render(graphics, font, stack, x, y);
        }
    }

    void upper(HudPen pen, LocalPlayer player, float partialTick, int screenW, int screenH) {
        pen.from(screenW / 2 - WIDTH / 2, screenH - HEIGHT, 1);
        pen.upper();
        for (int i = 0; i < 9; i++) {
            marks(pen, player, player.getInventory().items.get(i), 3 + 20 * i, partialTick);
        }
        ItemStack offhand = player.getOffhandItem();
        if (!offhand.isEmpty()) {
            marks(pen, player, offhand, player.getMainArm() == HumanoidArm.RIGHT ? 3 - OFFHAND : WIDTH + 10, partialTick);
        }
        pen.lower();
    }

    /** What an item says about itself: that it rests, what is left of it, how many there are. */
    private static void marks(HudPen pen, LocalPlayer player, ItemStack stack, float x, float partialTick) {
        if (stack.isEmpty()) {
            return;
        }
        HudSheet sheet = pen.sheet();
        float rest = HudItemRests.remaining(stack);
        float veil = Math.max(rest, player.getCooldowns().getCooldownPercent(stack.getItem(), partialTick));
        if (veil > 0) {
            pen.foot(sheet.piece("hotbar/veil"), x, 3, 16 * (1 - veil), 1);
        }
        if (stack.isBarVisible()) {
            HudSheet.Piece under = sheet.piece("wear/under");
            HudSheet.Piece fill = sheet.piece("wear/fill");
            pen.put(under, x + 1, 17.4f - fill.h);
            pen.crop(fill, x + 1, 17.4f - fill.h, 0, fill.w * stack.getBarWidth() / 13f, stack.getBarColor(), 1, 1);
        }
        if (rest > 0) {
            int seconds = HudItemRests.seconds(stack);
            if (seconds > 0) {
                pen.write(sheet.mid, HudNumbers.of(seconds), x + 8, 11, HudPen.WHITE, 1, 0.5f);
            }
        }
        if (stack.getCount() != 1) {
            pen.write(sheet.small, HudNumbers.of(stack.getCount()), x + 17, 17.2f, HudPen.WHITE, 1, 1);
        }
    }
}
