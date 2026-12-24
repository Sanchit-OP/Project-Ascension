package com.ascension.combat.client.smooth;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/** What the smooth pages share: their colours, the page itself, its buttons and the card beside whatever is hovered. */
public final class SmoothFrame {

    public static final int PALE = 0xFFF6F4EE;
    public static final int PLAIN = 0xFFD6DCE8;
    public static final int DIM = 0xFFAAB4C6;
    public static final int FAINT = 0xFF7E879A;
    public static final int GOLD = 0xFFFFBE70;
    public static final int GOLD_LIT = 0xFFFFD49A;
    public static final int DARK = 0xFF1A120A;
    public static final int BRASS = 0xFFA88A50;
    public static final int BRASS_LIT = 0xFFDCC48C;
    public static final int GLASS = 0xFF070B18;
    public static final int BAD = 0xFFFF7A70;
    public static final int GOOD = 0xFFA6E86A;

    /** The card's width, and what its words may take of it. */
    public static final int CARD = 172;
    private static final int INNER = CARD - 18;

    /** What a card says: a name, what kind of thing it is, and blocks of words, the last of three or more being fine print. */
    public record Card(Component title, Component tag, int colour, List<List<Component>> blocks) {
    }

    private SmoothFrame() {
    }

    /** What lies behind a page: the game, darkened. Minecraft would also blur it, which costs more than the whole page. */
    public static void behind(Screen screen, GuiGraphics g) {
        g.fillGradient(0, 0, screen.width, screen.height, 0xA0060912, 0xB8060912);
        NeoForge.EVENT_BUS.post(new ScreenEvent.BackgroundRendered(screen, g));
    }

    /** A page: its picture ({@code sky} or {@code hall}) in a brass frame, with a line under the title. */
    public static void page(SmoothBatch b, String ground, float width, float height, float rule) {
        b.plate("plate/shadow", -5, -3, width + 5, height + 7, 10, 0xB0000000);
        b.cover(ground, 1, 1, width - 1, height - 1);
        b.plate("frame", 0, 0, width, height, 22, 0xFFFFFFFF);
        int clear = BRASS & 0xFFFFFF;
        b.line(9, rule, width / 2, rule, 0.9f, clear, 0xB0000000 | clear);
        b.line(width / 2, rule, width - 9, rule, 0.9f, 0xB0000000 | clear, clear);
    }

    /** Takes the light out of the picture behind some words. */
    public static void hush(SmoothBatch b, float left, float top, float right, float bottom) {
        b.plate("plate/shadow", left, top, right, bottom, 8, 0xC0000000);
    }

    /** A button's plate: gold for the page's main act, an outline for any other, a faint one when it can't be pressed. */
    public static void button(SmoothBatch b, float x, float y, float w, float h, boolean enabled, boolean main, boolean over) {
        if (enabled && main) {
            b.plate("plate/body", x, y, x + w, y + h, 4, over ? GOLD_LIT : GOLD);
            return;
        }
        if (over) {
            b.plate("plate/body", x, y, x + w, y + h, 4, 0x40C8D8FF);
        }
        b.plate("plate/line", x, y, x + w, y + h, 4, !enabled ? 0x50A4A4AC : over ? BRASS_LIT : BRASS);
    }

    public static void buttonWords(GuiGraphics g, Component words, float x, float y, float w, float h, boolean enabled, boolean main,
            float strength) {
        int colour = !enabled ? FAINT : main ? DARK : PLAIN;
        SmoothText.write(g, words, x + w / 2, y + h / 2, 10, enabled && main, SmoothText.faded(colour, strength), 0.5f);
    }

    /** Several lines; gives back where the next one would go. Stops before {@code lowest}. */
    public static float words(GuiGraphics g, Component text, float x, float y, float size, float room, int colour, float step, float lowest) {
        for (SmoothText.Line line : SmoothText.split(g, text, size, false, room)) {
            if (y > lowest) {
                break;
            }
            SmoothText.line(g, line, x, y, colour, 0);
            y += step;
        }
        return y;
    }

    /**
     * The card beside {@code x, y} (the middle of what is hovered, in screen pixels): to its right, or to its left where the
     * window ends, and always whole.
     *
     * @param scale how large the page is drawn, so that the card keeps its distance
     */
    public static void card(GuiGraphics g, int screenWidth, int screenHeight, double x, double y, double scale, Card card) {
        List<List<SmoothText.Line>> blocks = card.blocks().stream()
                .map(block -> block.stream().flatMap(words -> SmoothText.split(g, words, 9.6f, false, INNER).stream()).toList())
                .filter(block -> !block.isEmpty()).toList();
        List<SmoothText.Line> title = SmoothText.split(g, card.title(), 12, true, INNER);
        boolean tagged = !card.tag().getString().isEmpty();
        float high = 13 + title.size() * 13 + (tagged ? 12 : 0);
        for (List<SmoothText.Line> block : blocks) {
            high += block.size() * 11 + 4;
        }
        float left = (float) (x + 20 * scale);
        if (left + CARD + 4 > screenWidth) {
            left = (float) (x - 20 * scale) - CARD;
        }
        left = Math.max(4, left);
        float top = Math.max(4, Math.min(screenHeight - high - 4, (float) (y - 10 * scale)));

        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        SmoothBatch b = SmoothBatch.begin(g, SmoothPages.SHEET);
        b.plate("plate/shadow", left - 5, top - 3, left + CARD + 5, top + high + 7, 10, 0xC0000000);
        b.plate("plate/body", left, top, left + CARD, top + high, 4, GLASS);
        b.light("glow", left + 26, top + 6, 1.1f, 0x30000000 | card.colour() & 0xFFFFFF);
        b.plate("plate/line", left, top, left + CARD, top + high, 4, 0xC0000000 | card.colour() & 0xFFFFFF);
        b.end();
        float in = left + 9;
        float from = top;
        SmoothText.all(g, () -> {
            float at = from + 11;
            for (SmoothText.Line line : title) {
                SmoothText.line(g, line, in, at, PALE, 0);
                at += 13;
            }
            if (tagged) {
                SmoothText.write(g, card.tag(), in, at - 1, 9.2f, false, card.colour(), 0);
                at += 12;
            }
            for (int i = 0; i < blocks.size(); i++) {
                boolean fine = i == blocks.size() - 1 && blocks.size() > 2;
                for (SmoothText.Line line : blocks.get(i)) {
                    SmoothText.line(g, line, in, at, fine ? FAINT : PLAIN, 0);
                    at += 11;
                }
                at += 4;
            }
        });
        g.pose().popPose();
    }
}
