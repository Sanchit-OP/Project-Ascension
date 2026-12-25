package com.ascension.combat.client;

import com.ascension.combat.client.smooth.SmoothPages;
import com.ascension.combat.internal.enchanting.library.LibraryMenu;
import com.ascension.combat.internal.enchanting.library.StoredExperience;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.enchantment.Enchantment;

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
    /** The two buttons for experience, in the title's row. */
    static final int XP_Y = 5;
    static final int XP_W = 40;
    static final int XP_H = 13;
    static final int XP_IN_X = 219;
    static final int XP_OUT_X = 263;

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

    public LibraryScreen(LibraryMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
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
        take = add("take", menu.catalog().size(), TAKE_X, TAKE_Y, TAKE_W, TAKE_H);
        xpIn = add("xp_in", menu.storeButton(), XP_IN_X, XP_Y, XP_W, XP_H);
        xpOut = add("xp_out", menu.takeButton(), XP_OUT_X, XP_Y, XP_W, XP_H);
        xpIn.setTooltip(Tooltip.create(Component.translatable("container.ascension_combat.enchantment_library.xp_in.about")));
        xpOut.setTooltip(Tooltip.create(Component.translatable("container.ascension_combat.enchantment_library.xp_out.about")));
    }

    /** A button that presses the menu's own button of this number. */
    private Button add(String words, int number, int x, int y, int w, int h) {
        return addRenderableWidget(new Button(Button.builder(Component.translatable("container.ascension_combat.enchantment_library." + words),
                        button -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, number))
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
        graphics.drawString(font, kept, x + XP_IN_X - 4 - font.width(kept), y + 8, 0x404040, false);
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
        List<Integer> held = held();
        int row = rowAt(mouseX, mouseY, held.size());
        if (row >= 0) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, held.get(row));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = Math.max(0, scroll - (int) Math.signum(scrollY));
        return true;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (hoveredSlot != null && !hoveredSlot.hasItem() && hoveredSlot.index <= LibraryMenu.OUTPUT && menu.getCarried().isEmpty()) {
            String key = switch (hoveredSlot.index) {
                case LibraryMenu.INPUT -> "in";
                case LibraryMenu.BLANK -> "blank";
                default -> "out";
            };
            graphics.renderTooltip(font, Component.translatable("container.ascension_combat.enchantment_library." + key), mouseX, mouseY);
        }
    }
}
