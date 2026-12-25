package com.ascension.combat.client;

import com.ascension.combat.client.GrowthScreen.Edge;
import com.ascension.combat.client.GrowthScreen.Source;
import com.ascension.combat.client.GrowthScreen.StatLine;
import com.ascension.combat.client.GrowthScreen.View;
import com.ascension.combat.client.smooth.SmoothBatch;
import com.ascension.combat.client.smooth.SmoothFrame;
import com.ascension.combat.client.smooth.SmoothPages;
import com.ascension.combat.client.smooth.SmoothText;
import com.ascension.combat.internal.growth.GrowthNode.Arm;
import com.ascension.combat.internal.growth.GrowthRules;
import com.ascension.combat.internal.growth.GrowthStat;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Draws the skill page in the smooth style (docs/progression/growth.md section 10): the same web, panel and words in the
 * same places as {@link GrowthScreen} works them out, on the face of a brass astrolabe, from one picture
 * ({@link SmoothPages#SHEET}) and in two passes, all shapes and then all words. It decides nothing; what can be pressed
 * and what a press does is the screen's.
 */
final class SmoothSkillPage {

    /** The picture of a stat, in the order of {@link GrowthDisplay#glyph}. */
    private static final String[] ICONS = {"shard/hp", "shard/armor", "shard/mr", "shard/ad", "stat/leth", "stat/pen", "shard/as", "stat/omni",
            "shard/ms", "stat/dig", "stat/reach", "stat/fall", "stat/step", "stat/power"};
    private static final float SIDE = 272;
    private static final float SIDE_END = GrowthScreen.W - 9;
    private static final float ROW = 10;
    private static final long OPENING_MS = 140;
    private static final long HOVER_MS = 110;
    /** How long light runs along a new link, and a new skill flares. */
    private static final long TAKEN_MS = 650;

    private final GrowthScreen screen;
    private long openedAt;
    private View hovered;
    private long hoveredAt;
    private Set<ResourceLocation> known;
    private Set<ResourceLocation> fresh = Set.of();
    private long freshAt;
    /** Of this frame: where the points came from, as far as there is room, a long name on two lines; and how many lines that is. */
    private List<List<SmoothText.Line>> titles = List.of();
    private int titleLines;

    SmoothSkillPage(GrowthScreen screen) {
        this.screen = screen;
    }

    /** Draws the page and the card over it. Draws nothing for the few frames its picture is still being read. */
    void render(GuiGraphics g, double x, double y) {
        if (!SmoothPages.SHEET.ready()) {
            return;
        }
        long now = Util.getMillis();
        openedAt = openedAt == 0 ? now : openedAt;
        if (screen.hovered != hovered) {
            hovered = screen.hovered;
            hoveredAt = now;
        }
        if (known != screen.taken) {                     // the screen replaces the set whole
            fresh = new HashSet<>(screen.taken);
            fresh.removeAll(known == null ? screen.taken : known);
            freshAt = now;
            known = screen.taken;
        }
        float opened = eased((now - openedAt) / (float) OPENING_MS);
        Set<ResourceLocation> marked = new HashSet<>(screen.selection.marked());
        layButtons();
        Component cost = Component.translatable("growth.ascension_combat.screen.respec_cost", GrowthRules.RESPEC_LEVELS);
        float costX = screen.respecX - 8 - SmoothText.width(cost, 10, true);

        g.pose().pushPose();
        g.pose().translate(screen.originX, screen.originY, 0);
        g.pose().scale(screen.scale, screen.scale, 1);
        layTitles(g);
        SmoothBatch b = SmoothBatch.begin(g, SmoothPages.SHEET).strength(opened);
        SmoothFrame.page(b, "sky", GrowthScreen.W, GrowthScreen.H, 19.5f);
        button(b, screen.confirmX, screen.confirmW, !marked.isEmpty(), true, x, y);
        button(b, screen.respecX, screen.respecW, screen.canRespec(), false, x, y);
        b.at("xp", costX - 6, 11);
        List<StatLine> stats = screen.stats;
        if (!screen.views.isEmpty()) {
            web(b, now, marked);
            float top = statsTop();
            for (int i = 0; i < Math.min(stats.size(), GrowthScreen.MAX_STAT_LINES); i++) {
                if (stats.get(i).glyph() != GrowthDisplay.NO_GLYPH) {
                    b.at(ICONS[stats.get(i).glyph()], SIDE + 4, top + ROW * (i + 1), 0.86f, 0xFFFFFFFF);
                }
            }
        }
        for (float at : new float[] {54, statsTop() - 8}) {
            b.line(SIDE, at, SIDE_END, at, 0.8f, 0x70000000 | SmoothFrame.BRASS & 0xFFFFFF, SmoothFrame.BRASS & 0xFFFFFF);
        }
        b.end();
        SmoothText.all(g, () -> {
            titleWords(g, marked.size(), cost, costX, opened);
            if (screen.views.isEmpty()) {
                SmoothText.write(g, Component.translatable("growth.ascension_combat.screen.empty"), GrowthScreen.W / 2f, GrowthScreen.H / 2f, 10, false,
                        SmoothFrame.DIM, 0.5f);
                return;
            }
            theme(g, Arm.values()[0], 11, 29, 0, opened);
            theme(g, Arm.values()[1], 260, 29, 1, opened);
            theme(g, Arm.values()[2], 260, GrowthScreen.H - 13, 1, opened);
            theme(g, Arm.values()[3], 11, GrowthScreen.H - 13, 0, opened);
            sideWords(g, marked.size(), now, opened);
        });
        g.pose().popPose();
        if (hovered != null) {
            card(g, hovered);
        }
    }

    // ------------------------------------------------------------------------------------- shapes

    private void layButtons() {
        screen.confirmW = Math.round(SmoothText.width(confirmWords(), 10, true)) + 16;
        screen.respecW = Math.round(SmoothText.width(respecWords(), 10, false)) + 16;
        screen.confirmX = GrowthScreen.W - 14 - screen.confirmW;
        screen.respecX = screen.confirmX - 4 - screen.respecW;
    }

    private static Component confirmWords() {
        return Component.translatable("growth.ascension_combat.screen.confirm");
    }

    private Component respecWords() {
        return Component.translatable(screen.respecArmed() ? "growth.ascension_combat.screen.respec_sure" : "growth.ascension_combat.screen.respec");
    }

    private static void button(SmoothBatch b, int left, int wide, boolean enabled, boolean main, double x, double y) {
        SmoothFrame.button(b, left, GrowthScreen.BUTTON_Y + 1, wide, 13, enabled, main,
                enabled && x >= left && x < left + wide && y >= GrowthScreen.BUTTON_Y && y < GrowthScreen.BUTTON_Y + GrowthScreen.BUTTON_H + 2);
    }

    private void web(SmoothBatch b, long now, Set<ResourceLocation> marked) {
        float cx = GrowthScreen.CENTRE_X;
        float cy = GrowthScreen.CENTRE_Y;
        for (Arm arm : Arm.values()) {                   // each theme's light in its corner
            float side = arm.ordinal() == 1 || arm.ordinal() == 2 ? 1 : -1;
            float down = arm.ordinal() >= 2 ? 1 : -1;
            b.light("glow", cx + side * 50, cy + down * 50, 2.3f, GrowthDisplay.alpha(GrowthDisplay.ramp(arm)[2], 0x58));
        }
        b.at("web/chart", cx, cy);

        float run = Mth.clamp((now - freshAt) / (float) TAKEN_MS, 0, 1);
        for (Edge edge : screen.edges) {
            link(b, edge.a(), edge.b(), marked, run);
        }
        for (View view : screen.views) {
            if (view.node().start()) {
                boolean has = screen.taken.contains(view.id());
                int[] ramp = view.ramp();
                if (has) {
                    beam(b, cx, cy, (float) view.x(), (float) view.y(), GrowthDisplay.BRASS[3], ramp[3], fresh.contains(view.id()) ? run : 1);
                } else {
                    b.line(cx, cy, (float) view.x(), (float) view.y(), 1.1f, GrowthDisplay.alpha(GrowthDisplay.BRASS[2], 0xA0),
                            GrowthDisplay.alpha(ramp[2], 0xA0));
                }
            }
        }

        b.light("halo", cx, cy, 1.06f, GrowthDisplay.alpha(GrowthDisplay.BRASS[2], 0xA0));
        b.at("socket/key_lit", cx, cy, 0.90f, 0xFFFFFFFF);
        b.at("web/star", cx, cy);
        for (View view : screen.views) {
            node(b, view, marked, now, fresh.contains(view.id()) ? 1 - run : 0);
        }
    }

    private void link(SmoothBatch b, View a, View c, Set<ResourceLocation> marked, float run) {
        boolean hasA = screen.taken.contains(a.id());
        boolean hasC = screen.taken.contains(c.id());
        if (hasA && hasC) {
            boolean fromC = fresh.contains(a.id()) && !fresh.contains(c.id());
            View from = fromC ? c : a;
            View to = fromC ? a : c;
            beam(b, (float) from.x(), (float) from.y(), (float) to.x(), (float) to.y(), from.ramp()[3], to.ramp()[3],
                    fresh.contains(to.id()) ? run : 1);
        } else if (hasA || hasC || marked.contains(a.id()) || marked.contains(c.id())) {
            b.line((float) a.x(), (float) a.y(), (float) c.x(), (float) c.y(), 1.2f, GrowthDisplay.alpha(a.ramp()[2], 0xB4),
                    GrowthDisplay.alpha(c.ramp()[2], 0xB4));
        } else {
            b.line((float) a.x(), (float) a.y(), (float) c.x(), (float) c.y(), 0.8f, 0x60606A84, 0x60606A84);
        }
    }

    private static void beam(SmoothBatch b, float x0, float y0, float x1, float y1, int from, int to, float share) {
        float x = x0 + (x1 - x0) * share;
        float y = y0 + (y1 - y0) * share;
        b.line(x0, y0, x, y, 6.5f, GrowthDisplay.alpha(from, 0x34), GrowthDisplay.alpha(to, 0x34));
        b.line(x0, y0, x, y, 1.9f, GrowthDisplay.alpha(from, 0xFF), GrowthDisplay.alpha(to, 0xFF));
    }

    /** @param flare how brightly a skill just taken still shines, 1 to 0 */
    private void node(SmoothBatch b, View view, Set<ResourceLocation> marked, long now, float flare) {
        float x = (float) view.x();
        float y = (float) view.y();
        GrowthSelection.State state = screen.stateOf(view);
        boolean lit = state == GrowthSelection.State.TAKEN || state == GrowthSelection.State.MARKED;
        boolean locked = state == GrowthSelection.State.LOCKED;
        float over = view == hovered ? eased((now - hoveredAt) / (float) HOVER_MS) : 0;
        float size = view.notable() ? 9.6f : 6.7f;       // the setting's outer edge, as the pictures have it
        int colour = view.ramp()[3];
        if (lit) {
            b.light("halo", x, y, size / 15.6f, SmoothText.faded(colour, view.notable() ? 0.95f : 0.75f));
        }
        if (flare > 0) {
            b.light("glow", x, y, size / 14 * (1.6f - 0.4f * flare), SmoothText.faded(GrowthDisplay.ramp(view.node().arm())[4], flare));
        }
        if (over > 0) {
            b.light("halo", x, y, size / 15, SmoothText.faded(locked ? 0xFFA4A4AC : 0xFFE8EEFF, over * 0.55f));
        }
        b.at((view.notable() ? "web/notable_" : "web/small_") + (lit ? "lit" : locked ? "locked" : "open"), x, y);
        if (!locked) {                                   // what can be taken breathes softly; what is taken shines
            float glow = lit ? 0.85f : 0.34f + 0.16f * Mth.sin(now % 2600 / 1300f * Mth.PI);
            b.light("socket/light", x, y, size / 15.2f, SmoothText.faded(colour, glow));
        }
        if (view.glyph() != GrowthDisplay.NO_GLYPH) {
            String icon = ICONS[view.glyph()];
            float wide = view.notable() ? 1.22f : 0.88f;
            if (!lit && over < 1) {
                b.at(icon + (locked ? "_barred" : "_open"), x, y, wide, 0xFFFFFFFF);
            }
            if (lit || over > 0) {
                b.at(icon, x, y, wide, lit ? 0xFFFFFFFF : SmoothText.faded(0xFFFFFFFF, over * (locked ? 0.6f : 1)));
            }
        }
        if (state == GrowthSelection.State.MARKED) {
            float turn = now % 9000 / 9000f * 360;
            for (int i = 0; i < 6; i++) {
                b.arc(x, y, size + (view.notable() ? 6.3f : 2.6f), 1.7f, turn + i * 60, turn + i * 60 + 36, 0xFFFFFFFF);
            }
        } else if (over > 0) {
            b.arc(x, y, size + (view.notable() ? 6.3f : 2.2f), 1.5f, 0, 360, SmoothText.faded(0xFFF6F4EE, over * 0.9f));
        }
    }

    // ------------------------------------------------------------------------------------- words

    private void titleWords(GuiGraphics g, int marked, Component cost, float costX, float strength) {
        SmoothText.write(g, screen.getTitle(), 12, 11, 13, true, SmoothText.faded(SmoothFrame.PALE, strength), 0);
        float y = GrowthScreen.BUTTON_Y + 1;
        SmoothFrame.buttonWords(g, confirmWords(), screen.confirmX, y, screen.confirmW, 13, marked > 0, true, strength);
        SmoothFrame.buttonWords(g, respecWords(), screen.respecX, y, screen.respecW, 13, screen.canRespec(), false, strength);
        SmoothText.write(g, cost, costX, 11, 10, true, SmoothText.faded(SmoothFrame.GOOD, strength), 0);
        SmoothText.write(g, Component.translatable("growth.ascension_combat.screen.marked", marked), costX - 18, 11, 10, false,
                SmoothText.faded(marked > 0 ? SmoothFrame.PLAIN : SmoothFrame.FAINT, strength), 1);
    }

    private static void theme(GuiGraphics g, Arm arm, float x, float y, float from, float strength) {
        String name = Component.translatable("growth.ascension_combat.theme." + arm.getSerializedName()).getString().toUpperCase(Locale.ROOT);
        SmoothText.write(g, Component.literal(name), x, y, 12, true, SmoothText.faded(GrowthDisplay.ramp(arm)[3], strength), from);
    }

    private static Component gave(Source source) {
        return Component.literal("+" + source.points());
    }

    private void layTitles(GuiGraphics g) {
        List<List<SmoothText.Line>> all = screen.sources.stream().map(source -> SmoothText.split(g, source.title(), 10, false,
                SIDE_END - SIDE - SmoothText.width(gave(source), 10, true) - 4)).toList();
        int room = GrowthScreen.LIST_LINES - Math.min(screen.stats.size(), GrowthScreen.MAX_STAT_LINES);
        titles = all.subList(0, GrowthDisplay.fitting(all.stream().mapToInt(List::size).toArray(), room));
        titleLines = titles.stream().mapToInt(List::size).sum();
    }

    /** The middle of the heading over the stats: under as many sources as there are. */
    private float statsTop() {
        int lines = titleLines + (screen.sources.size() > titles.size() ? 1 : 0) + 1;
        return 63 + ROW * lines + 17;
    }

    private void sideWords(GuiGraphics g, int marked, long now, float strength) {
        int available = screen.shown.available();
        int dim = SmoothText.faded(SmoothFrame.DIM, strength);
        int plain = SmoothText.faded(SmoothFrame.PLAIN, strength);
        int faint = SmoothText.faded(SmoothFrame.FAINT, strength);
        Component points = Component.literal(Integer.toString(available));
        SmoothText.write(g, points, SIDE, 32, 22, true, SmoothText.faded(available > 0 ? SmoothFrame.PALE : SmoothFrame.FAINT, strength), 0);
        float after = SIDE + SmoothText.width(points, 22, true) + 5;
        SmoothText.write(g, Component.translatable("growth.ascension_combat.screen.to_spend"), after, 28, 10, false, plain, 0);
        SmoothText.write(g, Component.translatable("growth.ascension_combat.screen.marked_left", marked, available - marked), after, 39, 9.4f, false,
                marked > 0 ? plain : faint, 0);

        float y = 63;
        SmoothText.write(g, Component.translatable("growth.ascension_combat.screen.sources"), SIDE, y, 9, false, dim, 0);
        for (int i = 0; i < titles.size(); i++) {
            SmoothText.write(g, gave(screen.sources.get(i)), SIDE_END, y + ROW, 10, true, SmoothText.faded(SmoothFrame.BRASS_LIT, strength), 1);
            float indent = 0;
            for (SmoothText.Line line : titles.get(i)) {
                y += ROW;
                SmoothText.line(g, line, SIDE + indent, y, plain, 0);
                indent = 6;
            }
        }
        if (screen.sources.size() > titles.size()) {
            y += ROW;
            SmoothText.write(g, Component.translatable("growth.ascension_combat.screen.sources_more", screen.sources.size() - titles.size()), SIDE, y, 10,
                    false, dim, 0);
        }
        int toFind = Math.max(0, screen.allMilestonePoints - screen.shown.earned());
        SmoothText.write(g, Component.translatable("growth.ascension_combat.screen.to_find", toFind), SIDE, y + ROW, 9.4f, false, faint, 0);

        y = statsTop();
        SmoothText.write(g, Component.translatable("growth.ascension_combat.screen.stats"), SIDE, y, 9, false, dim, 0);
        for (StatLine line : screen.stats.subList(0, Math.min(screen.stats.size(), GrowthScreen.MAX_STAT_LINES))) {
            y += ROW;
            Component number = Component.literal(line.number());
            SmoothText.write(g, number, SIDE + 12, y, 10, true, SmoothText.faded(line.colour(), strength), 0);
            SmoothText.write(g, line.name(), SIDE + 16 + SmoothText.width(number, 10, true), y, 10, false, plain, 0);
        }

        float foot = GrowthScreen.H - 23;
        if (now - screen.statusAt < GrowthScreen.STATUS_MS && !screen.status.getString().isEmpty()) {
            SmoothFrame.words(g, screen.status, SIDE, foot, 10, SIDE_END - SIDE, SmoothFrame.BAD, 10, GrowthScreen.H - 8);
        } else {
            SmoothText.write(g, Component.translatable("growth.ascension_combat.screen.hint_mark"), SIDE, foot, 9.4f, false, faint, 0);
            SmoothText.write(g, Component.translatable("growth.ascension_combat.screen.hint_confirm"), SIDE, foot + 10, 9.4f, false, faint, 0);
        }
    }

    private void card(GuiGraphics g, View view) {
        List<Component> numbers = new ArrayList<>();
        List<Component> plain = screen.numbersOf(view);
        List<GrowthStat> stats = view.node().stats();
        for (int i = 0; i < plain.size(); i++) {
            numbers.add(plain.get(i).copy().withColor(GrowthDisplay.colour(stats.get(i).attribute()) & 0xFFFFFF));
        }
        SmoothFrame.card(g, screen.width, screen.height, screen.originX + view.x() * screen.scale, screen.originY + view.y() * screen.scale,
                screen.scale * (view.notable() ? 1 : 0.7), new SmoothFrame.Card(view.node().displayName(view.id()), screen.tagOf(view), view.ramp()[3],
                        List.of(numbers, List.of(Component.translatable(screen.noteOf(view))))));
    }

    private static float eased(float t) {
        float c = 1 - Mth.clamp(t, 0, 1);
        return 1 - c * c * c;
    }
}
