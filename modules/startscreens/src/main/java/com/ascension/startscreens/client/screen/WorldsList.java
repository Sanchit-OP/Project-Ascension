package com.ascension.startscreens.client.screen;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.worldselection.WorldSelectionList;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.storage.LevelSummary;

/**
 * Minecraft's list of worlds, drawn our way.
 *
 * <p>Loading, searching, choosing, joining and every warning stay Minecraft's: this only draws the rows. A world that
 * needs a warning keeps Minecraft's own picture with its sign and tooltip.
 */
final class WorldsList extends WorldSelectionList {
    private static final int VANILLA_ICON = 32;
    private static final int SCROLLBAR = 6;

    private final WorldsScreen page;
    private final Sheet sheet;

    WorldsList(WorldsScreen page, Minecraft minecraft, Sheet sheet, int left, int top, int width, int height, int row, String filter,
            WorldSelectionList before) {
        super(page, minecraft, width, height, top, row, filter, before);
        this.page = page;
        this.sheet = sheet;
        setX(left);
        clampScrollAmount();
    }

    @Override
    public int getRowWidth() {
        return width - SCROLLBAR - 4;
    }

    @Override
    public int getRowLeft() {
        return getX();
    }

    @Override
    public int getRowRight() {
        return getX() + getRowWidth();
    }

    @Override
    protected int getScrollbarPosition() {
        return getX() + width - SCROLLBAR;
    }

    /** Ours is drawn in {@link #renderDecorations}; dragging it is still Minecraft's. */
    @Override
    protected boolean scrollbarVisible() {
        return false;
    }

    @Override
    protected void renderDecorations(GuiGraphics graphics, int mouseX, int mouseY) {
        if (getMaxScroll() <= 0) {
            return;
        }
        float below = (float) (getMaxScroll() - getScrollAmount());
        float fade = Math.min(itemHeight * 0.4f, below);
        Ink.fall(graphics, getX(), getBottom() - fade, getX() + getRowWidth(), getBottom(), Ink.NIGHT, 0, 0.9f);

        float handle = Math.min(height - 8, Math.max(32, height * (float) height / getMaxPosition()));
        float y = getY() + (float) getScrollAmount() * (height - handle) / getMaxScroll();
        float wide = Math.max(2 * sheet.pixel(), 0.9f * sheet.size());
        float x = getScrollbarPosition() + (SCROLLBAR - wide) / 2f;
        boolean pointed = mouseX >= getScrollbarPosition() && mouseX < getScrollbarPosition() + SCROLLBAR && mouseY >= getY()
                && mouseY < getBottom();
        Ink.bar(graphics, x, getY(), x + wide, getBottom(), Ink.DIM, 0.18f);
        Ink.bar(graphics, x, y, x + wide, y + handle, pointed ? Ink.GOLD : Ink.DIM, pointed ? 1 : 0.75f);
    }

    @Override
    protected void renderListBackground(GuiGraphics graphics) {
    }

    @Override
    protected void renderListSeparators(GuiGraphics graphics) {
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderWidget(graphics, mouseX, mouseY, partialTick);
        if (children().isEmpty()) {
            Ink.write(graphics, Component.translatable("ascension_startscreens.no_worlds_found"), getX() + 4,
                    getY() + itemHeight / 2f, 8 * sheet.size(), false, Ink.DIM, 1, 0);
        } else if (getSelected() == null && getFirstElement() instanceof WorldListEntry first) {
            setSelected(first);                       // so Play works at once
        }
    }

    /** The picture is as wide as the row is high; Minecraft counts a click on its first 32 units as "play". */
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double across = mouseX - getRowLeft();
        double asMinecraftCounts = across < 0 || across > getRowWidth() ? mouseX
                : getRowLeft() + (across <= itemHeight ? Math.min(across, VANILLA_ICON) : Math.max(across, VANILLA_ICON + 1));
        return super.mouseClicked(asMinecraftCounts, mouseY, button);
    }

    @Override
    protected void renderItem(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, int index, int left, int top, int width,
            int height) {
        WorldSelectionList.Entry entry = getEntry(index);
        if (!(entry instanceof WorldListEntry world)) {
            Ink.write(graphics, entry.getNarration(), left + 4, top + height / 2f, 8 * sheet.size(), false, Ink.DIM, 1, 0);
            return;
        }
        boolean chosen = getSelected() == entry;
        boolean pointed = getHovered() == entry;
        if (chosen) {
            Ink.panel(graphics, isFocused() ? "row_focused" : "row_chosen", left, top, width, height, 1);
        } else if (pointed) {
            Ink.panel(graphics, "row_pointed", left, top, width, height, 1);
        }

        LevelSummary summary = page.summaryOf(world);
        float ball = height * 0.72f;
        float middle = top + height / 2f;
        float ballLeft = left + (height - ball) / 2;
        var stop = page.stopOf(summary);
        if (stop == null || warned(summary)) {
            minecraftsPicture(graphics, world, index, ballLeft, middle - ball / 2, ball, mouseX, mouseY, pointed, partialTick);
        } else {
            Ink.picture(graphics, stop.ball(), ballLeft, middle - ball / 2, ball, ball, 1);
        }
        if (pointed && mouseX <= left + itemHeight && summary.primaryActionActive() && !warned(summary) && stop != null) {
            Ink.panel(graphics, "play", ballLeft + ball * 0.26f, middle - ball * 0.24f, ball * 0.48f, ball * 0.48f, 1);
        }

        float textLeft = left + height * 1.08f;
        float room = left + width - textLeft - 4;
        float large = height * 0.275f;
        float small = Math.max(height * 0.175f, Math.min(sheet.small(), height * 0.22f));
        String name = summary.getLevelName().isEmpty() ? summary.getLevelId() : summary.getLevelName();
        Ink.writeWithin(graphics, Component.literal(name), textLeft, middle - height * 0.15f, large, true,
                chosen || pointed ? Ink.WHITE : Ink.PLAIN, room);
        Component line = warned(summary) ? summary.getInfo() : about(summary, stop);
        Ink.writeWithin(graphics, line, textLeft, middle + height * 0.18f, small, false, chosen ? Ink.GOLD : Ink.DIM, room);
    }

    /** Minecraft's own icon with its warning sign and tooltip, cut out of the row it would draw. */
    private void minecraftsPicture(GuiGraphics graphics, WorldListEntry world, int index, float x, float y, float size, int mouseX,
            int mouseY, boolean pointed, float partialTick) {
        float scale = size / VANILLA_ICON;
        graphics.enableScissor((int) x, Math.max(getY(), (int) y), Math.round(x + size), Math.min(getBottom(), Math.round(y + size)));
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(scale, scale, 1);
        world.render(graphics, index, 0, 0, 200, VANILLA_ICON, Math.round((mouseX - x) / scale), Math.round((mouseY - y) / scale), pointed,
                partialTick);
        graphics.pose().popPose();
        graphics.disableScissor();
    }

    private static boolean warned(LevelSummary summary) {
        return summary instanceof LevelSummary.SymlinkLevelSummary || summary instanceof LevelSummary.CorruptedLevelSummary
                || summary.isLocked() || summary.requiresManualConversion() || !summary.isCompatible() || summary.shouldBackup();
    }

    /** "The Moon · Survival, Cheats · yesterday" */
    private static Component about(LevelSummary summary, World stop) {
        MutableComponent line = Component.empty();
        if (stop != null) {
            line.append(stop.name()).append("  ·  ");
        }
        line.append(summary.isHardcore() ? Component.translatable("gameMode.hardcore") : summary.getGameMode().getLongDisplayName());
        if (summary.hasCommands()) {
            line.append(", ").append(Component.translatable("selectWorld.commands"));
        }
        return line.append("  ·  ").append(when(summary.getLastPlayed()));
    }

    private static Component when(long lastPlayed) {
        if (lastPlayed <= 0) {
            return Component.empty();
        }
        Instant then = Instant.ofEpochMilli(lastPlayed);
        long days = ChronoUnit.DAYS.between(then.atZone(ZoneId.systemDefault()).toLocalDate(), LocalDate.now());
        if (days <= 0) {
            return Component.translatable("ascension_startscreens.when.today");
        }
        if (days == 1) {
            return Component.translatable("ascension_startscreens.when.yesterday");
        }
        return days <= 30 ? Component.translatable("ascension_startscreens.when.days", days)
                : Component.literal(DATE_FORMAT.format(then).replace('\u202f', ' '));   // Java's narrow space before "pm": our font has none, and the line would fall to the pixel one
    }
}
