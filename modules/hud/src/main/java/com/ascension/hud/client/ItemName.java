package com.ascension.hud.client;

import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** The name of the item just taken in hand, over the health row for as long as vanilla shows it, in its rarity's colour. */
@OnlyIn(Dist.CLIENT)
final class ItemName {

    private static final int FADE = 10;

    private ItemStack last = ItemStack.EMPTY;
    private String words = "";
    private int colour;
    private int left;

    /** By vanilla's own rules for when a name is shown again. */
    void tick(LocalPlayer player) {
        ItemStack now = player.getInventory().getSelected();
        if (now.isEmpty()) {
            left = 0;
        } else if (last.isEmpty() || !now.is(last.getItem()) || now != last && !tip(now).equals(tip(last))) {
            left = (int) (40 * Minecraft.getInstance().options.notificationDisplayTime().get());
            Component tip = tip(now);
            words = tip.getString();
            colour = tip.visit((style, text) -> style.getColor() == null ? Optional.<Integer>empty() : Optional.of(style.getColor().getValue()), Style.EMPTY)
                    .orElse(HudPen.WHITE);
        } else if (left > 0) {
            left--;
        }
        last = now;
    }

    private static Component tip(ItemStack stack) {
        return stack.getHighlightTip(Component.empty().append(stack.getHoverName()).withStyle(stack.getRarity().getStyleModifier()));
    }

    /** @param y the middle of the capitals */
    void draw(GuiGraphics graphics, SmoothTheme theme, int middle, float y, float partialTick, float opacity) {
        if (left > 0) {
            theme.write(graphics, words, middle, y, 5.6f, true, colour, opacity * Math.min(1, (left - partialTick) / FADE), 0.5f);
        }
    }

    void reset() {
        last = ItemStack.EMPTY;
        left = 0;
    }
}
