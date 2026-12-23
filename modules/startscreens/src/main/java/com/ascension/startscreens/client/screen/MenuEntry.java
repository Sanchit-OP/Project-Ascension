package com.ascension.startscreens.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * One of Minecraft's own buttons in our clothes.
 *
 * <p>It stays a {@link Button} with the same message, so a mod that looks for "Singleplayer" still finds it, and pressing
 * it presses the original. Whether it can be pressed follows the original, unless somebody else changes this one.
 */
final class MenuEntry extends Button {
    enum Look {
        /** The first line of a menu: larger, and marked while nothing else is. */
        FIRST,
        ROW,
        /** Small print that can be clicked. */
        SMALL,
        /** The one gold button of a page. */
        GOLD
    }

    private static final double QUICKNESS = 16;

    /** Whose state this shows. */
    private Button original;
    private final Look look;
    private boolean lastActive;
    private float textSize;
    private float exactX;
    private float exactY;
    private boolean marked;
    private float lit;
    private long lastFrame;

    MenuEntry(Button original, Look look) {
        super(0, 0, 0, 0, original.getMessage(), pressed -> original.onPress(), DEFAULT_NARRATION);
        this.original = original;
        this.look = look;
        this.lastActive = original.active;
        this.active = original.active;
        setTooltip(original.getTooltip());
    }

    /** Takes its words and whether it can be pressed from another button than the one it presses. */
    MenuEntry follow(Button leader) {
        original = leader;
        lastActive = leader.active;
        active = lastActive;
        setTooltip(leader.getTooltip());
        return this;
    }

    boolean first() {
        return look == Look.FIRST;
    }

    /** Marks the first line while the player points at nothing. */
    void mark(boolean marked) {
        this.marked = marked;
    }

    /** How wide the words are at a size. */
    float widthAt(float size) {
        return Ink.width(getMessage(), size, look == Look.FIRST || look == Look.GOLD);
    }

    /**
     * @param x the left end of the words
     * @param y the middle of the line
     */
    MenuEntry place(float x, float y, float textSize, float rowHeight, float extraWidth) {
        this.textSize = textSize;
        exactX = x;
        exactY = y;
        setX((int) Math.floor(x));
        setY(Math.round(y - rowHeight / 2));
        setWidth((int) Math.ceil(widthAt(textSize) + extraWidth) + 1);
        setHeight(Math.max(1, (int) Math.floor(rowHeight)));
        return this;
    }

    /** Where the words end, for what stands beside them. */
    float end() {
        return exactX + widthAt(textSize) + textSize * 0.75f;
    }

    float middle() {
        return exactY;
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (original.active != lastActive) {
            lastActive = original.active;
            active = lastActive;
        }
        if (!original.getMessage().equals(getMessage()) && look == Look.GOLD) {
            setMessage(original.getMessage());
        }
        long now = System.nanoTime();
        double passed = Math.min(0.1, (now - lastFrame) / 1e9);
        lastFrame = now;
        float target = active && (isHoveredOrFocused() || marked) ? 1 : 0;
        lit += (target - lit) * (float) (1 - Math.exp(-passed * QUICKNESS));

        switch (look) {
            case FIRST, ROW -> {
                float slide = lit * textSize * 0.62f;
                float half = textSize * 0.56f * lit;
                if (half > 0.2f) {
                    Ink.bar(graphics, exactX - 0.5f, exactY - half, exactX + textSize * 0.1f, exactY + half, Ink.GOLD, alpha * lit);
                }
                int colour = active ? Ink.mix(Ink.PLAIN, Ink.WHITE, look == Look.FIRST ? 1 : lit) : Ink.OFF;
                Ink.write(graphics, getMessage(), exactX + slide, exactY, textSize, look == Look.FIRST, colour, alpha, 0);
            }
            case SMALL -> {
                int colour = active ? Ink.mix(Ink.DIM, Ink.WHITE, lit) : Ink.OFF;
                Ink.write(graphics, getMessage(), exactX, exactY, textSize, false, colour, alpha, 0);
                if (lit > 0.05f) {
                    float under = exactY + textSize * 0.62f;
                    Ink.bar(graphics, exactX, under, exactX + widthAt(textSize) * lit, under + textSize * 0.07f, Ink.GOLD, alpha * lit);
                }
            }
            case GOLD -> {
                Ink.panel(graphics, active ? "gold" : "gold_off", getX(), getY(), getWidth(), getHeight(), alpha);
                if (active && lit > 0.02f) {
                    Ink.panel(graphics, "gold_lit", getX(), getY(), getWidth(), getHeight(), alpha * lit);
                }
                Ink.write(graphics, getMessage(), getX() + getWidth() / 2f, getY() + getHeight() / 2f, textSize, true,
                        active ? Ink.DARK : Ink.OFF, alpha, 0.5f);
            }
        }
    }
}
