package com.ascension.startscreens.client.screen;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

/**
 * The parts of a menu page: Minecraft's buttons found by what they say, and a place for the buttons other mods bring.
 */
final class Menu {
    /** A screen of ours that other mods may add buttons to. */
    interface TakesOthers {
        /** Called after every mod has had its turn, with the widgets this screen did not make. */
        void place(List<AbstractWidget> others);

        /** The widgets this screen made itself. */
        List<? extends GuiEventListener> own();
    }

    private static final Component FROM_OTHERS = Component.translatable("ascension_startscreens.from_other_mods");

    private Menu() {
    }

    /** Minecraft's buttons by the translation key of their words. */
    static Map<String, AbstractWidget> byKey(List<? extends GuiEventListener> children) {
        Map<String, AbstractWidget> found = new LinkedHashMap<>();
        for (GuiEventListener child : children) {
            if (child instanceof AbstractWidget widget && widget.getMessage().getContents() instanceof TranslatableContents words) {
                found.putIfAbsent(words.getKey(), widget);
            }
        }
        return found;
    }

    static List<AbstractWidget> othersThan(List<? extends GuiEventListener> own, List<? extends GuiEventListener> all) {
        List<AbstractWidget> others = new ArrayList<>();
        for (GuiEventListener child : all) {
            if (child instanceof AbstractWidget widget && own.stream().noneMatch(mine -> mine == child) && Essential.keeps(widget)) {
                others.add(widget);
            }
        }
        return others;
    }

    /** Lays them out in rows under a small heading, keeping each at the size its mod gave it. */
    static void flow(List<AbstractWidget> others, float left, float top, float right, float bottom) {
        float x = left;
        float y = top;
        float row = 0;
        for (AbstractWidget widget : others) {
            if (x > left && x + widget.getWidth() > right) {
                x = left;
                y += row + 4;
                row = 0;
            }
            widget.setX(Math.round(x));
            widget.setY(Math.round(Math.min(y, bottom - widget.getHeight())));
            x += widget.getWidth() + 4;
            row = Math.max(row, widget.getHeight());
        }
    }

    static void heading(GuiGraphics graphics, List<AbstractWidget> others, Sheet sheet, float alpha) {
        for (AbstractWidget widget : others) {
            if (widget.visible) {
                float size = sheet.small();
                Ink.write(graphics, FROM_OTHERS, widget.getX(), widget.getY() - size * 0.8f, size, false, Ink.DIM, alpha * 0.8f, 0);
                return;
            }
        }
    }

    /** Marks the first line while the player points at nothing else. */
    static void mark(List<MenuEntry> entries) {
        boolean elsewhere = entries.stream().anyMatch(entry -> !entry.first() && entry.active && entry.isHoveredOrFocused());
        entries.stream().filter(MenuEntry::first).forEach(entry -> entry.mark(!elsewhere));
    }

    static MenuEntry entry(AbstractWidget original, MenuEntry.Look look) {
        return new MenuEntry((Button) original, look);
    }
}
