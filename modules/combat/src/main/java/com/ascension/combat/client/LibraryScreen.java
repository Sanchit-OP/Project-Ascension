package com.ascension.combat.client;

import com.ascension.combat.client.smooth.SmoothPages;
import com.ascension.combat.internal.enchanting.library.LibraryMenu;
import com.ascension.combat.internal.enchanting.library.StoredExperience;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.IntSupplier;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.enchantment.Enchantment;
import org.lwjgl.glfw.GLFW;

/**
 * The Enchantment Library's page: what it holds as a list on the left (click one to pick it for the new book, again to drop
 * it; scroll for more), and on the right the way in for enchanted books, what is picked, and the blank book, the cost and the
 * finished book in a row. Clicks are vanilla menu-button presses (see {@link LibraryMenu}). {@link SmoothLibraryPage} draws
 * it; the flat drawing here is what is left if that fails.
 */
public final class LibraryScreen extends AbstractContainerScreen<LibraryMenu> {

    static final int LIST_X = 9;
    static final int LIST_Y = 41;
    static final int LIST_W = 124;
    static final int ROW_H = 14;
    static final int ROWS = 13;
    static final int TAKE_X = 249;
    static final int TAKE_Y = 108;
    static final int TAKE_W = 54;
    static final int TAKE_H = 14;
    /** How many levels, and the two buttons that move them, in the title's row. */
    static final int XP_Y = 5;
    static final int XP_W = 52;
    static final int XP_H = 13;
    static final int XP_IN_X = 195;
    static final int XP_OUT_X = 251;
    static final int AMOUNT_X = 155;
    static final int AMOUNT_W = 36;
    /** Where the words for what the library keeps begin. */
    static final int KEPT_X = 88;

    /** How long the mouse has to rest on a row before its hint covers the page beside it: whoever only picks never sees it. */
    private static final long REST_MS = 700;
    private int restingRow = -1;
    private long restingSince;
    /** Where the mouse was when the page opened or a row was clicked: no hint until it has moved from there. */
    private int quietX = Integer.MIN_VALUE;
    private int quietY;
    private static final int PANEL = 0xFFC6C6C6;
    private static final int DARK = 0xFF373737;
    private static final int LIGHT = 0xFFFFFFFF;
    private static final int WELL = 0xFF8B8B8B;
    private static final int PICKED = 0xFF7B5BB8;

    private final SmoothLibraryPage smooth = new SmoothLibraryPage(this);
    int scroll;
    Button take;
    Button xpIn;
    Button xpOut;
    /** The number of levels the two buttons move. Empty is all. */
    EditBox amount;
    /** What the two buttons' tooltips were last written for. */
    private long told = -1;

    public LibraryScreen(LibraryMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, words("title"));      // the block's whole name crowded the row, and who opened it knows it (Sanchit, 2026-12-26)
        this.imageWidth = 312;
        this.imageHeight = 232;
        this.titleLabelX = 9;
        this.inventoryLabelX = 142;
        this.inventoryLabelY = 133;
    }

    private static boolean isSmooth() {
        return SmoothPages.smooth(SmoothPages.Page.LIBRARY);
    }

    @Override
    protected void init() {
        super.init();
        take = add("take", () -> menu.catalog().size(), TAKE_X, TAKE_Y, TAKE_W, TAKE_H);
        String typed = amount == null ? "" : amount.getValue();     // the window was resized
        amount = addRenderableWidget(new EditBox(font, leftPos + AMOUNT_X, topPos + XP_Y, AMOUNT_W, XP_H, words("amount")) {
            @Override
            public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
                if (!isSmooth()) {
                    super.renderWidget(graphics, mouseX, mouseY, partialTick);
                }
            }
        });
        amount.setMaxLength(4);
        amount.setFilter(text -> text.chars().allMatch(c -> c >= '0' && c <= '9'));
        amount.setHint(words("all"));
        amount.setValue(typed);
        amount.setTooltip(Tooltip.create(words("amount.about")));
        xpIn = add("xp_in", () -> LibraryMenu.storeButton(levels()), XP_IN_X, XP_Y, XP_W, XP_H);
        xpOut = add("xp_out", () -> LibraryMenu.takeButton(levels()), XP_OUT_X, XP_Y, XP_W, XP_H);
        told = -1;
    }

    static Component words(String key, Object... with) {
        return Component.translatable("container.ascension_combat.enchantment_library." + key, with);
    }

    /** The number of levels to move; 0 is all. */
    int levels() {
        return amount.getValue().isEmpty() ? 0 : Integer.parseInt(amount.getValue());
    }

    /** What the two buttons would do right now, said before they are pressed. */
    private void tell(int level, float filled) {
        int kept = menu.storedExperience();
        int levels = levels();
        long now = Objects.hash(level, filled, kept, levels);
        if (now == told) {
            return;
        }
        told = now;
        long has = StoredExperience.pointsOf(level, filled);
        long in = StoredExperience.putIn(level, filled, levels);
        long out = StoredExperience.takeOut(level, filled, levels, kept);
        int up = StoredExperience.levelOf(has + out);
        xpIn.setTooltip(Tooltip.create(words(levels == 0 || levels > level ? "xp_in.all" : "xp_in.some",
                level, StoredExperience.levelOf(has - in), number(in))));
        xpOut.setTooltip(Tooltip.create(words(levels == 0 ? "xp_out.all" : up - level < levels ? "xp_out.less" : "xp_out.some", level, up, number(out))));
    }

    static String number(long points) {
        return String.format(Locale.ROOT, "%,d", points);
    }

    /** A button that presses the menu's own button of the number this gives. */
    private Button add(String words, IntSupplier number, int x, int y, int w, int h) {
        return addRenderableWidget(new Button(Button.builder(words(words),
                        button -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, number.getAsInt()))
                .bounds(leftPos + x, topPos + y, w, h)) {
            @Override
            protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
                if (!isSmooth()) {                       // the smooth page draws it with everything else
                    super.renderWidget(graphics, mouseX, mouseY, partialTick);
                }
            }
        });
    }

    /** Indexes (into the catalog) of the enchantments the library holds, in the menu's order. */
    List<Integer> held() {
        List<Integer> held = new ArrayList<>();
        for (int i = 0; i < menu.catalog().size(); i++) {
            if (menu.storedLevel(i) > 0) {
                held.add(i);
            }
        }
        return held;
    }

    /** The place in {@code held} of the row under the pointer, or -1. */
    int rowAt(double mouseX, double mouseY, int held) {
        double x = mouseX - leftPos - LIST_X;
        double y = mouseY - topPos - LIST_Y;
        int row = scroll + (int) Math.floor(y / ROW_H);
        return x >= 0 && x < LIST_W && y >= 0 && y < ROWS * ROW_H && row < held ? row : -1;
    }

    int left() {
        return leftPos;
    }

    int top() {
        return topPos;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        List<Integer> held = held();
        scroll = Math.max(0, Math.min(scroll, Math.max(0, held.size() - ROWS)));
        int cost = menu.selectedCost();
        take.active = cost > 0;
        xpIn.active = minecraft.player != null && (minecraft.player.experienceLevel > 0 || minecraft.player.experienceProgress > 0);
        xpOut.active = menu.storedExperience() > 0;
        if (minecraft.player != null) {
            tell(minecraft.player.experienceLevel, minecraft.player.experienceProgress);
        }
        if (isSmooth()) {
            try {
                smooth.render(graphics, menu, held, cost, mouseX, mouseY);
                return;
            } catch (RuntimeException e) {
                SmoothPages.failed(SmoothPages.Page.LIBRARY, e);
            }
        }

        int x = leftPos;
        int y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, PANEL);
        graphics.fill(x, y, x + imageWidth, y + 1, LIGHT);
        graphics.fill(x, y, x + 1, y + imageHeight, LIGHT);
        graphics.fill(x, y + imageHeight - 1, x + imageWidth, y + imageHeight, DARK);
        graphics.fill(x + imageWidth - 1, y, x + imageWidth, y + imageHeight, DARK);
        graphics.fill(x + LIST_X, y + LIST_Y, x + LIST_X + LIST_W, y + LIST_Y + ROWS * ROW_H, DARK);
        for (int row = 0; row < ROWS && scroll + row < held.size(); row++) {
            int index = held.get(scroll + row);
            int rowY = y + LIST_Y + row * ROW_H;
            if (menu.isSelected(index)) {
                graphics.fill(x + LIST_X + 1, rowY, x + LIST_X + LIST_W - 1, rowY + ROW_H, PICKED);
            }
            Component name = Enchantment.getFullname(menu.catalog().get(index), menu.storedLevel(index));
            graphics.drawString(font, font.plainSubstrByWidth(name.getString(), LIST_W - 6), x + LIST_X + 3, rowY + 3, 0xFFFFFF, false);
        }
        if (held.isEmpty()) {
            graphics.drawWordWrap(font, Component.translatable("container.ascension_combat.enchantment_library.empty"),
                    x + LIST_X + 3, y + LIST_Y + 3, LIST_W - 6, 0xA0A0A0);
        }
        for (Slot slot : menu.slots) {
            graphics.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, WELL);
            graphics.fill(x + slot.x, y + slot.y, x + slot.x + 16, y + slot.y + 16, DARK);
        }
        Component kept = Component.translatable("container.ascension_combat.enchantment_library.xp", StoredExperience.levelOf(menu.storedExperience()));
        graphics.drawString(font, kept, x + AMOUNT_X - 4 - font.width(kept), y + 8, 0x404040, false);
        if (cost > 0) {
            graphics.drawString(font, Component.translatable("container.ascension_combat.enchantment_library.cost", cost), x + 170, y + 111, 0x404040, false);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!isSmooth()) {
            super.renderLabels(graphics, mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (getFocused() == amount && !amount.isMouseOver(mouseX, mouseY)) {
            setFocused(null);
        }
        List<Integer> held = held();
        int row = rowAt(mouseX, mouseY, held.size());
        if (row >= 0) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, held.get(row));
            quietX = (int) mouseX;
            quietY = (int) mouseY;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (!amount.isFocused() || key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_TAB) {
            return super.keyPressed(key, scan, modifiers);
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            setFocused(null);
        } else {
            amount.keyPressed(key, scan, modifiers);
        }
        return true;                                     // a number typed here is not a hotbar key, and E does not close the page
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (amount.isMouseOver(mouseX, mouseY) || xpIn.isMouseOver(mouseX, mouseY) || xpOut.isMouseOver(mouseX, mouseY)) {
            int levels = Math.clamp(levels() + (int) Math.signum(scrollY) * (hasShiftDown() ? 10 : 1), 0, 9999);
            amount.setValue(levels == 0 ? "" : Integer.toString(levels));
            return true;
        }
        scroll = Math.max(0, scroll - (int) Math.signum(scrollY));
        return true;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (isHovering(KEPT_X, XP_Y, AMOUNT_X - 3 - KEPT_X, XP_H, mouseX, mouseY)) {
            int kept = menu.storedExperience();
            graphics.renderTooltip(font, font.split(words("xp.about", number(kept), StoredExperience.levelOf(kept)), 200), mouseX, mouseY);
        }
        List<Integer> held = held();
        int row = rowAt(mouseX, mouseY, held.size());
        if (quietX == Integer.MIN_VALUE) {
            quietX = mouseX;
            quietY = mouseY;
        }
        if (row != restingRow || Math.abs(mouseX - quietX) + Math.abs(mouseY - quietY) < 3) {
            restingRow = row;
            restingSince = Util.getMillis();
        }
        if (row >= 0 && Util.getMillis() - restingSince > REST_MS) {
            graphics.renderTooltip(font, standing(held.get(row)), mouseX, mouseY);
        }
        if (hoveredSlot != null && !hoveredSlot.hasItem() && hoveredSlot.index <= LibraryMenu.OUTPUT && menu.getCarried().isEmpty()) {
            String key = switch (hoveredSlot.index) {
                case LibraryMenu.INPUT -> "in.about";
                case LibraryMenu.BLANK -> "blank";
                default -> "out";
            };
            graphics.renderTooltip(font, font.split(words(key), 200), mouseX, mouseY);
        }
    }

    /** An enchantment's full name, and what further books of it do. */
    private List<FormattedCharSequence> standing(int index) {
        int level = menu.storedLevel(index);
        List<FormattedCharSequence> lines = new ArrayList<>();
        lines.add(Enchantment.getFullname(menu.catalog().get(index), level).getVisualOrderText());
        Component more = level >= menu.catalog().get(index).value().getMaxLevel() ? words("top")
                : words("grows", menu.share(index) / 10, Component.translatable("enchantment.level." + (level + 1)));
        lines.addAll(font.split(more.copy().withStyle(ChatFormatting.GRAY), 200));
        return lines;
    }
}
