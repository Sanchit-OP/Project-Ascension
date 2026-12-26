package com.ascension.combat.client;

import static com.ascension.combat.client.LibraryScreen.LIST_W;
import static com.ascension.combat.client.LibraryScreen.LIST_X;
import static com.ascension.combat.client.LibraryScreen.LIST_Y;
import static com.ascension.combat.client.LibraryScreen.ROWS;
import static com.ascension.combat.client.LibraryScreen.ROW_H;

import com.ascension.combat.client.smooth.SmoothBatch;
import com.ascension.combat.client.smooth.SmoothFrame;
import com.ascension.combat.client.smooth.SmoothPages;
import com.ascension.combat.client.smooth.SmoothText;
import com.ascension.combat.internal.enchanting.library.LibraryMenu;
import com.ascension.combat.internal.enchanting.library.StoredExperience;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * Draws the Enchantment Library's page in the smooth style (docs/progression/magic-sources.md): a hall of books in a brass
 * frame, from one picture ({@link SmoothPages#LIBRARY}) and in two passes, all shapes and then all words. It decides
 * nothing; what can be pressed is the screen's, and what a press does is the server's. Items are drawn after it, by the game.
 */
final class SmoothLibraryPage {

    private static final int CORNER = 37;
    private static final int WIDTH = 312;
    private static final int HEIGHT = 232;
    private static final int RIGHT = 141;
    private static final int RIGHT_END = 303;
    private static final int VIOLET = 0xFFC9A2FF;
    private static final int PLATE = 0xB0070A16;
    private static final long OPENING_MS = 140;

    private final LibraryScreen screen;
    private static final long NEWS_MS = 4000;
    /** What the server says of a page that was just opened is no news. */
    private static final long SETTLING_MS = 700;
    private long openedAt;
    /** What the library held a moment ago, to say what the last book did. */
    private int[] levels = {};
    private int[] shares = {};
    private int kept;
    private Component news;
    private long newsAt;

    SmoothLibraryPage(LibraryScreen screen) {
        this.screen = screen;
    }

    private static Component words(String key, Object... with) {
        return Component.translatable("container.ascension_combat.enchantment_library." + key, with);
    }

    /** Draws everything but the items. Draws nothing for the few frames its picture is still being read. */
    void render(GuiGraphics g, LibraryMenu menu, List<Integer> held, int cost, int mouseX, int mouseY) {
        if (!SmoothPages.LIBRARY.ready()) {
            return;
        }
        long now = Util.getMillis();
        openedAt = openedAt == 0 ? now : openedAt;
        float opened = 1 - Mth.square(1 - Mth.clamp((now - openedAt) / (float) OPENING_MS, 0, 1));
        List<Integer> picked = held.stream().filter(menu::isSelected).toList();
        int over = screen.rowAt(mouseX, mouseY, held.size());
        LocalPlayer player = Minecraft.getInstance().player;
        boolean creative = player != null && player.getAbilities().instabuild;
        int levels = player == null ? 0 : player.experienceLevel;
        boolean hasBlank = menu.getSlot(LibraryMenu.BLANK).hasItem();
        boolean finished = menu.getSlot(LibraryMenu.OUTPUT).hasItem();
        boolean pays = creative || levels >= cost;
        boolean ready = cost > 0 && hasBlank && !finished && pays;

        watch(menu, now);

        g.pose().pushPose();
        g.pose().translate(screen.left(), screen.top(), 0);
        SmoothBatch b = SmoothBatch.begin(g, SmoothPages.LIBRARY).strength(opened);
        SmoothFrame.page(b, "hall", WIDTH, HEIGHT, 19.5f);
        b.plate("plate/body", LIST_X - 2, 24, LIST_X + LIST_W + 2, HEIGHT - 7, 4, PLATE);
        b.plate("plate/body", RIGHT - 2, 24, RIGHT_END + 2, 140, 4, PLATE);
        list(b, menu, held, over);
        for (Slot slot : menu.slots) {
            if (slot.index > LibraryMenu.OUTPUT) {
                b.at("well", slot.x + 8, slot.y + 8);
            }
        }
        b.line(RIGHT + 2, 53, RIGHT_END - 2, 53, 0.8f, 0xA0000000 | SmoothFrame.BRASS & 0xFFFFFF, SmoothFrame.BRASS & 0xFFFFFF);
        b.line(RIGHT + 2, 101, RIGHT_END - 2, 101, 0.8f, 0xA0000000 | SmoothFrame.BRASS & 0xFFFFFF, SmoothFrame.BRASS & 0xFFFFFF);
        stand(b, menu.getSlot(LibraryMenu.INPUT), "tome", held.isEmpty());
        stand(b, menu.getSlot(LibraryMenu.BLANK), "blank", cost > 0 && !hasBlank && !finished);
        stand(b, menu.getSlot(LibraryMenu.OUTPUT), "tome", finished);
        if (cost > 0) {
            b.at("xp", 169, 111);
        }
        b.at(ready ? "onward" : "onward_barred", 191, 122);
        b.at("xp", LibraryScreen.KEPT_X + 4, 11.5f);
        amount(b, screen.amount);
        experience(b, screen.xpIn, LibraryScreen.XP_IN_X);
        experience(b, screen.xpOut, LibraryScreen.XP_OUT_X);
        boolean overTake = ready && screen.take.isHovered();
        SmoothFrame.button(b, LibraryScreen.TAKE_X, LibraryScreen.TAKE_Y, LibraryScreen.TAKE_W, LibraryScreen.TAKE_H, ready, true, overTake || ready && screen.take.isFocused());
        b.end();

        Component why = cost == 0 || finished ? null : !pays ? words("needs_levels", levels) : !hasBlank ? words("needs_book") : null;
        SmoothText.all(g, () -> {
            // other mods put buttons in the window's corner: in a small window the title stands clear of them
            SmoothText.write(g, screen.getTitle(), Math.max(12, CORNER - screen.left()), 11, 13, true, SmoothText.faded(SmoothFrame.PALE, opened), 0);
            SmoothText.write(g, words("xp", StoredExperience.levelOf(menu.storedExperience())), LibraryScreen.KEPT_X + 10.5f, 11.5f, 9.8f, false,
                    SmoothText.faded(menu.storedExperience() > 0 ? SmoothFrame.GOOD : SmoothFrame.DIM, opened), 0);
            boolean all = screen.amount.getValue().isEmpty();
            if (!all || !screen.amount.isFocused()) {
                SmoothText.write(g, all ? words("all") : Component.literal(screen.amount.getValue()), LibraryScreen.AMOUNT_X + LibraryScreen.AMOUNT_W / 2f, 11.5f,
                        10.4f, !all, SmoothText.faded(all ? SmoothFrame.DIM : SmoothFrame.PALE, opened), 0.5f);
            }
            for (Button button : List.of(screen.xpIn, screen.xpOut)) {
                SmoothFrame.buttonWords(g, button.getMessage(), button.getX() - screen.left(), LibraryScreen.XP_Y, LibraryScreen.XP_W, LibraryScreen.XP_H,
                        button.active, false, opened);
            }
            listWords(g, menu, held, over, opened);
            SmoothText.write(g, words("in"), 171, 33, 10.4f, true, SmoothText.faded(SmoothFrame.PALE, opened), 0);
            boolean told = news != null && now - newsAt < NEWS_MS;
            line(g, told ? news : words("joins"), 171, 44, 9.4f, false, RIGHT_END - 172, SmoothText.faded(told ? SmoothFrame.GOOD : SmoothFrame.DIM, opened));
            pickedWords(g, menu, picked, opened);
            if (cost > 0) {
                SmoothText.write(g, words("cost", cost), 175.5f, 111, 10.4f, true, pays ? SmoothFrame.GOOD : SmoothFrame.BAD, 0);
            }
            SmoothFrame.buttonWords(g, screen.take.getMessage(), LibraryScreen.TAKE_X, LibraryScreen.TAKE_Y, LibraryScreen.TAKE_W, LibraryScreen.TAKE_H,
                    ready, true, opened);
            if (why != null) {
                SmoothText.write(g, why, RIGHT_END - 2, 133.5f, 9.4f, false, pays ? SmoothFrame.GOLD : SmoothFrame.BAD, 1);
            }
        });
        g.pose().popPose();
    }

    /** Sees what a book did: which level it raised, how far the next one is now, or how much experience it became. */
    private void watch(LibraryMenu menu, long now) {
        int size = menu.catalog().size();
        int[] wereLevels = levels;
        int[] wereShares = shares;
        int gained = menu.storedExperience() - kept;
        levels = new int[size];
        shares = new int[size];
        kept = menu.storedExperience();
        int changed = -1;
        int changes = 0;
        for (int i = 0; i < size; i++) {
            levels[i] = menu.storedLevel(i);
            shares[i] = menu.share(i);
            if (wereLevels.length == size && (levels[i] > wereLevels[i] || levels[i] == wereLevels[i] && shares[i] > wereShares[i])) {
                changed = i;
                changes++;
            }
        }
        if (now - openedAt < SETTLING_MS || changes == 0 && gained <= 0) {
            return;
        }
        Component said = changes == 0 ? null : changes > 1 ? words("news.many", changes) : levels[changed] > wereLevels[changed]
                ? Enchantment.getFullname(menu.catalog().get(changed), levels[changed]).copy().withColor(SmoothFrame.GOOD & 0xFFFFFF)
                : words("news.share", menu.catalog().get(changed).value().description(), shares[changed] / 10, Component.translatable("enchantment.level." + (levels[changed] + 1)));
        Component points = gained > 0 ? words("news.xp", gained) : null;
        news = said == null ? points : points == null ? said : Component.empty().append(points).append(", ").append(said);
        newsAt = now;
    }

    // ------------------------------------------------------------------------------------- shapes

    private static void experience(SmoothBatch b, Button button, int x) {
        SmoothFrame.button(b, x, LibraryScreen.XP_Y, LibraryScreen.XP_W, LibraryScreen.XP_H, button.active, false,
                button.active && (button.isHovered() || button.isFocused()));
    }

    /** The place for the number of levels. The cursor stands behind the number, or where the first will be. */
    private static void amount(SmoothBatch b, EditBox amount) {
        float x = LibraryScreen.AMOUNT_X;
        float y = LibraryScreen.XP_Y;
        boolean typing = amount.isFocused();
        b.plate("plate/body", x, y, x + LibraryScreen.AMOUNT_W, y + LibraryScreen.XP_H, 3, 0xE0070A16);
        b.plate("plate/line", x, y, x + LibraryScreen.AMOUNT_W, y + LibraryScreen.XP_H, 3, typing || amount.isHovered() ? SmoothFrame.BRASS_LIT : SmoothFrame.BRASS);
        if (typing && Util.getMillis() / 500 % 2 == 0) {
            float at = x + LibraryScreen.AMOUNT_W / 2f + SmoothText.width(Component.literal(amount.getValue()), 10.4f, true) / 2 + 1;
            b.line(at, y + 3, at, y + LibraryScreen.XP_H - 3, 0.7f, SmoothFrame.PALE, SmoothFrame.PALE);
        }
    }

    private void list(SmoothBatch b, LibraryMenu menu, List<Integer> held, int over) {
        for (int row = 0; row < ROWS && screen.scroll + row < held.size(); row++) {
            int index = held.get(screen.scroll + row);
            float y = LIST_Y + row * ROW_H;
            boolean chosen = menu.isSelected(index);
            boolean can = menu.canPick(index);
            float right = LIST_X + LIST_W - (held.size() > ROWS ? 5 : 0);
            if (chosen) {
                b.plate("plate/body", LIST_X, y + 0.5f, right, y + ROW_H - 0.5f, 3, 0xFF4A2F7C);
                b.light("glow", LIST_X + 8, y + ROW_H / 2f, 0.5f, 0x80C9A2FF);
                b.plate("plate/line", LIST_X, y + 0.5f, right, y + ROW_H - 0.5f, 3, SmoothFrame.BRASS_LIT);
            } else if (screen.scroll + row == over) {
                b.plate("plate/body", LIST_X, y + 0.5f, right, y + ROW_H - 0.5f, 3, can ? 0x38C8D8FF : 0x18C8D8FF);
            }
            b.at(chosen ? "picked" : can ? "unpicked" : "unpicked_barred", LIST_X + 8, y + ROW_H / 2f);
            if (menu.share(index) > 0) {                 // how far it is to the next level
                float from = LIST_X + 16;
                float to = right - 5;
                b.line(from, y + ROW_H - 1.4f, to, y + ROW_H - 1.4f, 0.9f, 0x38FFFFFF, 0x38FFFFFF);
                b.line(from, y + ROW_H - 1.4f, from + (to - from) * menu.share(index) / 1000f, y + ROW_H - 1.4f, 0.9f, VIOLET, VIOLET);
            }
        }
        if (held.size() > ROWS) {                        // how far down the list this is
            float whole = ROWS * ROW_H - 2;
            float shown = whole * ROWS / held.size();
            float at = LIST_Y + 1 + (whole - shown) * screen.scroll / (held.size() - ROWS);
            float x = LIST_X + LIST_W - 1.5f;
            b.line(x, LIST_Y + 1, x, LIST_Y + 1 + whole, 2.4f, 0x40FFFFFF, 0x40FFFFFF);
            b.line(x, at, x, at + shown, 2.4f, SmoothFrame.BRASS_LIT, SmoothFrame.BRASS_LIT);
        }
    }

    /** One of the three places for a book, with a picture of what belongs in it while it is empty; it glows when it is wanted. */
    private static void stand(SmoothBatch b, Slot slot, String belongs, boolean wanted) {
        float x = slot.x + 8;
        float y = slot.y + 8;
        if (wanted) {
            b.light("glow", x, y, 0.9f, 0xA0000000 | (belongs.equals("tome") ? VIOLET : SmoothFrame.GOLD) & 0xFFFFFF);
        }
        b.at("stand", x, y, 24 / 26f, 0xFFFFFFFF);
        if (!slot.hasItem()) {
            b.at(belongs + "_barred", x, y, 1, wanted ? 0xFFFFFFFF : 0xA0FFFFFF);
        }
    }

    // ------------------------------------------------------------------------------------- words

    private void listWords(GuiGraphics g, LibraryMenu menu, List<Integer> held, int over, float strength) {
        SmoothText.write(g, words("stored"), LIST_X + 4, 33, 9, false, SmoothText.faded(SmoothFrame.DIM, strength), 0);
        SmoothText.write(g, Component.literal(Integer.toString(held.size())), LIST_X + LIST_W - 4, 33, 9, false, SmoothText.faded(SmoothFrame.DIM, strength), 1);
        if (held.isEmpty()) {
            SmoothFrame.words(g, words("empty"), LIST_X + 4, 48, 10.4f, LIST_W - 8, SmoothText.faded(SmoothFrame.PLAIN, strength), 12, HEIGHT);
        }
        for (int row = 0; row < ROWS && screen.scroll + row < held.size(); row++) {
            int index = held.get(screen.scroll + row);
            float y = LIST_Y + (row + 0.5f) * ROW_H;
            boolean chosen = menu.isSelected(index);
            boolean can = menu.canPick(index);
            int colour = chosen ? SmoothFrame.PALE : !can ? SmoothFrame.FAINT & 0xB0FFFFFF : menu.catalog().get(index).is(EnchantmentTags.CURSE) ? SmoothFrame.BAD
                    : screen.scroll + row == over ? SmoothFrame.PALE : SmoothFrame.PLAIN;
            float right = LIST_X + LIST_W - (held.size() > ROWS ? 9 : 5);
            Component level = Component.translatable("enchantment.level." + menu.storedLevel(index));
            boolean one = menu.catalog().get(index).value().getMaxLevel() == 1 && menu.storedLevel(index) == 1;
            float room = right - LIST_X - 16 - (one ? 0 : SmoothText.width(level, 10.4f, true) + 3);
            line(g, menu.catalog().get(index).value().description(), LIST_X + 16, y, 10.4f, chosen, room, SmoothText.faded(colour, strength));
            if (!one) {
                SmoothText.write(g, level, right, y, 10.4f, true, SmoothText.faded(chosen ? SmoothFrame.GOLD_LIT : can ? SmoothFrame.BRASS_LIT : colour, strength), 1);
            }
        }
    }

    private static void pickedWords(GuiGraphics g, LibraryMenu menu, List<Integer> picked, float strength) {
        SmoothText.write(g, words("chosen"), RIGHT + 3, 60, 9, false, SmoothText.faded(SmoothFrame.DIM, strength), 0);
        SmoothText.write(g, words("count", picked.size(), LibraryMenu.SELECT_MAX), RIGHT_END - 2, 60, 9, false, SmoothText.faded(SmoothFrame.DIM, strength), 1);
        if (picked.isEmpty()) {
            SmoothFrame.words(g, words("choose"), RIGHT + 3, 73, 10, RIGHT_END - RIGHT - 6, SmoothText.faded(SmoothFrame.PLAIN, strength), 11, 98);
        }
        for (int i = 0; i < picked.size(); i++) {
            int index = picked.get(i);
            line(g, Enchantment.getFullname(menu.catalog().get(index), menu.storedLevel(index)).copy().withColor(VIOLET & 0xFFFFFF),
                    RIGHT + 3 + i % 2 * 80, 72 + i / 2 * 11, 9.8f, false, 77, SmoothText.faded(VIOLET, strength));
        }
    }

    /** One line, cut short where it runs out of room. */
    private static void line(GuiGraphics g, Component words, float x, float y, float size, boolean bold, float room, int colour) {
        SmoothText.line(g, SmoothText.cut(g, words, size, bold, room), x, y, colour, 0);
    }
}
