package com.ascension.combat.client;

import com.ascension.combat.api.stat.CombatStat;
import com.ascension.combat.api.stat.CombatStats;
import com.ascension.combat.api.stat.StatBreakdown;
import com.ascension.combat.api.stat.StatReader;
import com.ascension.combat.client.CharacterSheetScreen.Row;
import com.ascension.combat.client.smooth.SmoothBatch;
import com.ascension.combat.client.smooth.SmoothFrame;
import com.ascension.combat.client.smooth.SmoothPages;
import com.ascension.combat.client.smooth.SmoothText;
import com.ascension.combat.internal.stat.StatText;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * Draws the stat sheet in the smooth style, so that it belongs beside the rune and skill pages: the same rows in the same
 * order as {@link CharacterSheetScreen} has them, each with its stat's picture, and the breakdown on a card.
 */
final class SmoothStatPage {

    static final int WIDTH = 236;
    static final int HEIGHT = 208;
    private static final float ROW = 17;
    private static final float GAP = 8;
    private static final float FIRST = 33;
    private static final long OPENING_MS = 140;
    private static final Map<CombatStat, String> ICONS = Map.of(CombatStats.HEALTH, "shard/hp", CombatStats.ATTACK_DAMAGE, "shard/ad",
            CombatStats.ATTACK_SPEED, "shard/as", CombatStats.MOVE_SPEED, "shard/ms", CombatStats.ARMOR, "shard/armor", CombatStats.MAGIC_RESIST,
            "shard/mr", CombatStats.OMNIVAMP, "stat/omni", CombatStats.LETHALITY, "stat/leth", CombatStats.MAGIC_PENETRATION, "stat/pen");

    private final CharacterSheetScreen screen;
    private long openedAt;

    SmoothStatPage(CharacterSheetScreen screen) {
        this.screen = screen;
    }

    int left() {
        return (screen.width - WIDTH) / 2;
    }

    int top() {
        return (screen.height - HEIGHT) / 2;
    }

    /** Draws nothing for the few frames its picture is still being read. */
    void render(GuiGraphics g, int mouseX, int mouseY) {
        Player player = Minecraft.getInstance().player;
        if (player == null || !SmoothPages.SHEET.ready()) {
            return;
        }
        long now = Util.getMillis();
        openedAt = openedAt == 0 ? now : openedAt;
        float opened = 1 - Mth.square(1 - Mth.clamp((now - openedAt) / (float) OPENING_MS, 0, 1));
        float x = mouseX - left();
        float y = mouseY - top();

        g.pose().pushPose();
        g.pose().translate(left(), top(), 0);
        SmoothBatch b = SmoothBatch.begin(g, SmoothPages.SHEET).strength(opened);
        SmoothFrame.page(b, "sky", WIDTH, HEIGHT, 19.5f);
        SmoothFrame.hush(b, WIDTH / 2f - 88, HEIGHT - 20, WIDTH / 2f + 88, HEIGHT + 2);
        SmoothFrame.button(b, WIDTH - 66, 4, 52, 13, true, false, x >= WIDTH - 66 && x < WIDTH - 14 && y >= 4 && y < 17);
        Row hovered = null;
        float at = FIRST;
        for (Row row : CharacterSheetScreen.ROWS) {
            if (row.gapBefore()) {
                b.line(14, at + 0.5f, WIDTH - 14, at + 0.5f, 0.7f, 0x60000000 | SmoothFrame.BRASS & 0xFFFFFF, SmoothFrame.BRASS & 0xFFFFFF);
                at += GAP;
            }
            boolean over = x >= 10 && x < WIDTH - 10 && y >= at - ROW / 2 && y < at + ROW / 2;
            b.plate("plate/body", 10, at - ROW / 2 + 1, WIDTH - 10, at + ROW / 2 - 1, 3, over ? 0x40C8D8FF : 0x50070B18);
            CombatStat first = row.stats().get(0);
            b.light("glow", 20, at, 0.42f, 0x70000000 | first.color() & 0xFFFFFF);
            b.at(ICONS.getOrDefault(first, "stat/pen"), 20, at, 1.1f, 0xFFFFFFFF);
            hovered = over ? row : hovered;
            at += ROW;
        }
        b.end();
        SmoothText.all(g, () -> {
            SmoothText.write(g, screen.getTitle(), 12, 11, 13, true, SmoothText.faded(SmoothFrame.PALE, opened), 0);
            SmoothFrame.buttonWords(g, screen.close.getMessage(), WIDTH - 66, 4, 52, 13, true, false, opened);
            float line = FIRST;
            for (Row row : CharacterSheetScreen.ROWS) {
                line += row.gapBefore() ? GAP : 0;
                SmoothText.write(g, Component.translatable(row.labelKey()), 31, line, 10.6f, false, SmoothText.faded(SmoothFrame.PLAIN, opened), 0);
                SmoothText.write(g, Component.literal(row.value().apply(player)), WIDTH - 16, line, 11.4f, true,
                        SmoothText.faded(0xFF000000 | row.stats().get(0).color(), opened), 1);
                line += ROW;
            }
            SmoothText.write(g, Component.translatable("gui.ascension_combat.stat_sources_hint"), WIDTH / 2f, HEIGHT - 9, 9.2f, false,
                    SmoothText.faded(SmoothFrame.DIM, opened), 0.5f);
        });
        g.pose().popPose();
        if (hovered != null) {
            SmoothFrame.card(g, screen.width, screen.height, mouseX, mouseY, 0.6, cardFor(player, hovered));
        }
    }

    /** For each stat in the row, each source's share; with two stats in a row, each has its own block and total. */
    private static SmoothFrame.Card cardFor(Player player, Row row) {
        List<List<Component>> blocks = new ArrayList<>();
        for (CombatStat stat : row.stats()) {
            List<Component> lines = new ArrayList<>();
            StatBreakdown breakdown = StatReader.breakdown(player, stat);
            if (row.stats().size() > 1) {
                lines.add(stat.displayName().copy().append(" " + StatText.value(stat, breakdown.total())).withColor(stat.color() & 0xFFFFFF));
            }
            for (int i = 0; i < breakdown.parts().size(); i++) {
                StatBreakdown.Part part = breakdown.parts().get(i);
                lines.add(Component.empty().append(part.source()).append(": " + (i == 0 ? StatText.value(stat, part.amount())
                        : StatText.signedValue(stat, part.amount()))));
            }
            blocks.add(lines);
        }
        CombatStat first = row.stats().get(0);
        return new SmoothFrame.Card(Component.translatable(row.labelKey()), Component.literal(row.value().apply(player)), 0xFF000000 | first.color(), blocks);
    }
}
