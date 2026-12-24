package com.ascension.combat.client;

import static com.ascension.combat.client.rune.OrreryLayout.BLURB_TEXT_X1;
import static com.ascension.combat.client.rune.OrreryLayout.BLURB_X0;
import static com.ascension.combat.client.rune.OrreryLayout.BLURB_X1;
import static com.ascension.combat.client.rune.OrreryLayout.BLURB_Y0;
import static com.ascension.combat.client.rune.OrreryLayout.BLURB_Y1;
import static com.ascension.combat.client.rune.OrreryLayout.PANEL_H;
import static com.ascension.combat.client.rune.OrreryLayout.PANEL_W;
import static com.ascension.combat.client.rune.OrreryLayout.P_CX;
import static com.ascension.combat.client.rune.OrreryLayout.P_CY;
import static com.ascension.combat.client.rune.OrreryLayout.P_KEY;
import static com.ascension.combat.client.rune.OrreryLayout.P_MINOR;
import static com.ascension.combat.client.rune.OrreryLayout.S_CX;
import static com.ascension.combat.client.rune.OrreryLayout.S_CY;
import static com.ascension.combat.client.rune.OrreryLayout.S_MINOR;

import com.ascension.combat.api.rune.RunePath;
import com.ascension.combat.client.RuneScreen.Kind;
import com.ascension.combat.client.RuneScreen.Node;
import com.ascension.combat.client.RuneScreen.Rect;
import com.ascension.combat.client.RuneScreen.State;
import com.ascension.combat.client.rune.OrreryLayout;
import com.ascension.combat.client.rune.OrreryLayout.Point;
import com.ascension.combat.client.rune.RuneCards;
import com.ascension.combat.client.rune.RuneKit;
import com.ascension.combat.client.smooth.SmoothBatch;
import com.ascension.combat.client.smooth.SmoothFrame;
import com.ascension.combat.client.smooth.SmoothPages;
import com.ascension.combat.client.smooth.SmoothText;
import com.ascension.combat.internal.rune.RuneContent;
import com.ascension.combat.internal.rune.RuneDefinition;
import com.ascension.combat.internal.rune.RunePageRules;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Draws the rune page in the smooth style (docs/technical/rune-system.md section 10): the same orrery, sockets and words in
 * the same places as {@link RuneScreen} works them out, from one picture ({@link SmoothPages#SHEET}) and in two passes, all
 * shapes and then all words. It decides nothing; what can be pressed and what a press does is the screen's.
 */
final class SmoothRunePage {

    /** The dial's picture was drawn for the primary dial, whose rim is 88 wide; the secondary's is 52. */
    private static final float SMALL_DIAL = 52f / 88;
    private static final float[][] PRIMARY_ARCS = {{138, 222}, {318, 402}};
    private static final float[][] SECONDARY_ARCS = {{128, 232}, {308, 412}};
    private static final long OPENING_MS = 140;
    private static final long HOVER_MS = 110;
    private static final long MOON_MS = 14_000;
    /** The orbit round the chosen world rune, as the picture has it: half its width and height, and its tilt. */
    private static final float ORBIT_WIDE = 19.5f;
    private static final float ORBIT_HIGH = 6.4f;
    private static final float ORBIT_TILT = -14 * Mth.DEG_TO_RAD;
    /** It was drawn for a keystone's socket; a world rune's is smaller. */
    private static final float ORBIT_SIZE = OrreryLayout.MINOR_SOCKET / (float) OrreryLayout.KEY_SOCKET;

    private final RuneScreen screen;
    private long openedAt;
    private Node hovered;
    private long hoveredAt;

    SmoothRunePage(RuneScreen screen) {
        this.screen = screen;
    }

    /** Draws the page and the card or question over it. Draws nothing for the few frames its picture is still being read. */
    void render(GuiGraphics g, Registry<RuneDefinition> runes, List<Node> nodes, long now, double turn, double x, double y) {
        if (!SmoothPages.SHEET.ready()) {
            return;
        }
        if (openedAt == 0) {
            openedAt = now;
        }
        if (!RuneScreen.sameNode(screen.hovered, hovered)) {
            hovered = screen.hovered;
            hoveredAt = now;
        }
        float opened = eased((now - openedAt) / (float) OPENING_MS);
        RunePath primary = screen.edit.primary().orElse(null);
        RunePath secondary = screen.edit.secondary().orElse(null);
        boolean open = ClientRunePageCache.open().secondary();
        boolean dirty = screen.dirty();
        layButtons();

        g.pose().pushPose();
        g.pose().translate(screen.originX, screen.originY, 0);
        g.pose().scale((float) screen.scale, (float) screen.scale, 1);
        SmoothBatch b = SmoothBatch.begin(g, SmoothPages.SHEET).strength(opened);
        SmoothFrame.page(b, "sky", PANEL_W, PANEL_H, 19.5f);
        button(b, screen.saveRect, dirty, true, x, y);
        button(b, screen.resetRect, dirty, false, x, y);
        boolean costs = dirty && RunePageRules.costsToChange(ClientRunePageCache.page(), screen.edit.toPage());
        int cost = screen.resetRect.x() - 68;
        if (costs) {
            b.at("chalk", cost + 5, 11, 1, 0xFFFFFFFF);
            b.at("xp", cost + 31, 11);
        }
        dial(b, nodes, now, true, primary, (float) turn, true);
        dial(b, nodes, now, false, secondary, 0, open);
        for (Node node : nodes) {
            if (node.kind() == Kind.PRIMARY_TAB || node.kind() == Kind.SECONDARY_TAB || node.kind() == Kind.SHARD
                    || node.kind() == Kind.WORLD && !node.chosen()) {
                node(b, node, now);
            }
        }
        for (Node node : nodes) {                                    // last, so that its orbit passes over its neighbours
            if (node.kind() == Kind.WORLD && node.chosen()) {
                node(b, node, now);
            }
        }
        b.line(BLURB_X0, BLURB_Y0, BLURB_X1, BLURB_Y0, 0.9f, 0xB0000000 | SmoothFrame.BRASS & 0xFFFFFF, SmoothFrame.BRASS & 0xFFFFFF);
        b.end();
        SmoothText.all(g, () -> {
            title(g, dirty, costs, cost, opened);
            pathWords(g, primary, secondary, open, opened);
            blurb(g, runes, now, opened);
            world(g, opened);
        });
        g.pose().popPose();

        if (screen.confirm != null) {
            confirm(g, x, y);
        } else if (screen.hovered != null) {
            Node node = screen.hovered;
            SmoothFrame.card(g, screen.width, screen.height, screen.originX + node.cx() * screen.scale, screen.originY + node.cy() * screen.scale,
                    screen.scale, screen.cardFor(runes, node));
        }
    }

    // ------------------------------------------------------------------------------------- shapes

    private void layButtons() {
        int save = Math.round(SmoothText.width(Component.translatable("gui.ascension_combat.rune_save"), 10, true)) + 16;
        int reset = Math.round(SmoothText.width(Component.translatable("gui.ascension_combat.rune_reset"), 10, false)) + 16;
        screen.saveRect = new Rect(PANEL_W - 14 - save, 4, save, 13);
        screen.resetRect = new Rect(screen.saveRect.x() - 4 - reset, 4, reset, 13);
    }

    private void button(SmoothBatch b, Rect r, boolean enabled, boolean main, double x, double y) {
        SmoothFrame.button(b, r.x(), r.y(), r.w(), r.h(), enabled, main, enabled && screen.confirm == null && r.contains(x, y));
    }

    private void dial(SmoothBatch b, List<Node> nodes, long now, boolean main, RunePath path, float turn, boolean open) {
        float cx = main ? P_CX : S_CX;
        float cy = main ? P_CY : S_CY;
        float size = main ? 1 : SMALL_DIAL;
        if (path != null) {
            b.light("glow", cx, cy, 2.9f * size, strong(path, 2, 0x4A));
        }
        b.turned("dial", cx, cy, size, turn, open ? 0xFFFFFFFF : 0xFF8A8E99);
        for (float[] arc : main ? PRIMARY_ARCS : SECONDARY_ARCS) {
            b.arc(cx, cy, main ? P_MINOR : S_MINOR, 1.5f, arc[0] + turn, arc[1] + turn, strong(open ? path : null, 2, 0xB4));
        }
        if (main) {
            b.arc(cx, cy, P_KEY, 1.1f, 0, 360, 0x78000000 | SmoothFrame.BRASS & 0xFFFFFF);
        }

        Map<ResourceLocation, Float> reach = screen.spokes(nodes, now, main);
        for (Node node : nodes) {
            Float drawn = node.id() == null || !node.chosen() || node.primarySide() != main ? null : reach.get(node.id());
            if (drawn != null && node.kind() != Kind.SHARD) {
                float edge = 1 - (node.size() / 2f - 1) / Mth.sqrt(Mth.square(node.cx() - cx) + Mth.square(node.cy() - cy));
                float tx = cx + (node.cx() - cx) * drawn * edge;
                float ty = cy + (node.cy() - cy) * drawn * edge;
                b.line(cx, cy, tx, ty, 7, strong(path, 3, 0x20), strong(path, 3, 0x50));
                b.line(cx, cy, tx, ty, 1.9f, strong(path, 3, 0xD0), strong(path, 4, 0xFF));
            }
        }
        hub(b, cx, cy, main, path, open);
        for (Node node : nodes) {
            if ((node.kind() == Kind.KEYSTONE || node.kind() == Kind.MINOR) && node.primarySide() == main) {
                node(b, node, now);
            }
        }
    }

    private static void hub(SmoothBatch b, float x, float y, boolean main, RunePath path, boolean open) {
        String kind = main ? "key" : "minor";
        b.at("socket/" + kind + (path != null ? "_lit" : open ? "_open" : "_locked"), x, y, main ? 0.94f : 1, 0xFFFFFFFF);
        if (path != null) {
            b.light("socket/light", x, y, main ? 0.94f : 0.71f, strong(path, 3, 0xC0));
            b.at("path/" + path.getSerializedName(), x, y, main ? 0.95f : 0.75f, 0xFFFFFFFF);
        } else if (!open) {
            b.at("padlock", x, y);
        }
    }

    private void node(SmoothBatch b, Node node, long now) {
        float x = node.cx();
        float y = node.cy();
        String kind = switch (node.kind()) {
            case KEYSTONE -> "key";
            case SHARD -> "shard";
            default -> "minor";
        };
        float size = node.size() / 30f;                              // beside a keystone's socket
        boolean barred = node.state() == State.BARRED || node.state() == State.LOCKED;
        float over = RuneScreen.sameNode(node, hovered) ? eased((now - hoveredAt) / (float) HOVER_MS) : 0;
        int colour = colour(node);
        if (node.chosen()) {
            float breath = node.kind() == Kind.KEYSTONE ? 0.80f + 0.20f * Mth.sin(now % 2800 / 1400f * Mth.PI) : 0.62f;
            b.light("halo", x, y, size, SmoothText.faded(colour, breath));
        }
        if (over > 0) {
            b.light("halo", x, y, size * 1.04f, SmoothText.faded(barred ? 0xFFA4A4AC : 0xFFE8EEFF, over * 0.55f));
        }

        boolean world = node.kind() == Kind.WORLD && node.chosen();
        float moon = now % MOON_MS / (float) MOON_MS * Mth.TWO_PI;
        if (world) {
            b.at("orbit/far", x, y, ORBIT_SIZE, 0xFFFFFFFF);
            moon(b, x, y, moon, Mth.sin(moon) < 0);
        }
        b.at("socket/" + kind + (node.chosen() ? "_lit" : barred ? "_locked" : "_open"), x, y);
        if (node.chosen()) {
            b.light("socket/light", x, y, size, SmoothText.faded(colour, 0.8f));
        }
        icon(b, node, x, y, over);
        if (world) {
            b.at("orbit/near", x, y, ORBIT_SIZE, 0xFFFFFFFF);
            moon(b, x, y, moon, Mth.sin(moon) >= 0);
        }
        if (over > 0) {
            b.arc(x, y, node.size() / 2f + 2.2f, 1.6f, 0, 360, SmoothText.faded(0xFFF6F4EE, over * 0.9f));
        }
        if (node.kind() == Kind.MINOR && node.chosen() && node.rune().grows()) {
            float grown = Math.min(1, ClientRunePageCache.growth(node.id()) / (float) Math.max(1, node.rune().growthCap().orElse(1))) * 360;
            b.arc(x, y, 13.4f, 2.6f, 0, 360, 0xD0060A14);
            if (grown > 0) {
                b.arc(x, y, 13.4f, 1.9f, -90, grown - 90, strong(node.path(), 4, 0xFF));
            }
        }
    }

    /** What stands in a socket. An open one shows its true colours while the pointer is on it. */
    private static void icon(SmoothBatch b, Node node, float x, float y, float over) {
        if (node.state() == State.LOCKED) {
            if (node.kind() == Kind.SHARD) {
                b.at("padlock", x, y, 0.72f, 0xFFFFFFFF);
            }
            return;
        }
        String icon = switch (node.kind()) {
            case PRIMARY_TAB, SECONDARY_TAB -> "path/" + node.path().getSerializedName();
            case SHARD -> "shard/" + lastName(node.rune().icon());
            default -> "rune/" + lastName(node.rune().icon());
        };
        float size = node.kind() == Kind.PRIMARY_TAB || node.kind() == Kind.SECONDARY_TAB ? 0.76f : 1;
        if (!SmoothPages.SHEET.has(icon)) {
            icon = "path/" + (node.path() == null ? RunePath.VANGUARD : node.path()).getSerializedName();       // a rune from a data pack
            size = node.kind() == Kind.KEYSTONE ? 1 : 0.76f;
        }
        if (node.state() == State.BARRED) {
            b.at(icon + "_barred", x, y, size, 0xFFFFFFFF);
            return;
        }
        if (!node.chosen() && over < 1) {
            b.at(icon + "_open", x, y, size, 0xFFFFFFFF);
        }
        if (node.chosen() || over > 0) {
            b.at(icon, x, y, size, node.chosen() ? 0xFFFFFFFF : SmoothText.faded(0xFFFFFFFF, over));
        }
    }

    private static void moon(SmoothBatch b, float x, float y, float angle, boolean here) {
        if (here) {
            float u = ORBIT_SIZE * ORBIT_WIDE * Mth.cos(angle);
            float v = ORBIT_SIZE * ORBIT_HIGH * Mth.sin(angle);
            float c = Mth.cos(ORBIT_TILT);
            float s = Mth.sin(ORBIT_TILT);
            b.at("orbit/moon", x + u * c - v * s, y + u * s + v * c, ORBIT_SIZE, 0xFFFFFFFF);
        }
    }

    // ------------------------------------------------------------------------------------- words

    private void title(GuiGraphics g, boolean dirty, boolean costs, int cost, float strength) {
        SmoothText.write(g, Component.translatable("screen.ascension_combat.rune_page"), 12, 11, 13, true,
                SmoothText.faded(SmoothFrame.PALE, strength), 0);
        Rect save = screen.saveRect;
        Rect reset = screen.resetRect;
        SmoothFrame.buttonWords(g, Component.translatable("gui.ascension_combat.rune_save"), save.x(), save.y(), save.w(), save.h(), dirty, true, strength);
        SmoothFrame.buttonWords(g, Component.translatable("gui.ascension_combat.rune_reset"), reset.x(), reset.y(), reset.w(), reset.h(), dirty, false,
                strength);
        if (!dirty) {
            return;
        }
        if (!costs) {
            SmoothText.write(g, Component.translatable("gui.ascension_combat.free"), reset.x() - 8, 11, 10, false, SmoothFrame.DIM, 1);
            return;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        boolean creative = player != null && player.getAbilities().instabuild;
        int chalk = player == null ? 0 : player.getInventory().countItem(RuneContent.RUNE_CHALK.get());
        int levels = player == null ? 0 : player.experienceLevel;
        SmoothText.write(g, Component.literal("×" + ClientRunePageCache.chalk()), cost + 11, 11, 10, true,
                creative || chalk >= ClientRunePageCache.chalk() ? SmoothFrame.PLAIN : SmoothFrame.BAD, 0);
        SmoothText.write(g, Component.translatable("gui.ascension_combat.levels_short", ClientRunePageCache.levels()), cost + 37, 11, 10, true,
                creative || levels >= ClientRunePageCache.levels() ? SmoothFrame.GOOD : SmoothFrame.BAD, 0);
    }

    private void pathWords(GuiGraphics g, RunePath primary, RunePath secondary, boolean open, float strength) {
        if (primary == null) {
            SmoothText.write(g, Component.translatable("gui.ascension_combat.choose_primary_prompt"), P_CX, 214, 10, false,
                    SmoothText.faded(SmoothFrame.DIM, strength), 0.5f);
        } else {
            SmoothText.write(g, name(primary), P_CX, 214, 12, true, SmoothText.faded(RuneKit.ramp(primary, 3), strength), 0.5f);
        }

        int x = OrreryLayout.SECONDARY_TAB_X;
        float room = PANEL_W - 9 - x;
        SmoothText.write(g, Component.translatable("gui.ascension_combat.secondary_path_label"), x, 29.5f, 9, false,
                SmoothText.faded(SmoothFrame.DIM, strength), 0);
        if (!open) {
            SmoothText.write(g, Component.literal(I18n.get("gui.ascension_combat.locked").toUpperCase(Locale.ROOT)), x, 40.5f, 12, true,
                    SmoothText.faded(SmoothFrame.FAINT, strength), 0);
            SmoothFrame.words(g, screen.milestone(1), x, 81, 10, room, SmoothText.faded(SmoothFrame.DIM, strength), 11, 118);
        } else if (secondary != null) {
            SmoothText.write(g, name(secondary), x, 40.5f, 12, true, SmoothText.faded(RuneKit.ramp(secondary, 3), strength), 0);
            float y = SmoothFrame.words(g, Component.translatable("rune_path.ascension_combat." + secondary.getSerializedName() + ".promise"),
                    x, 81, 10, room, SmoothText.faded(SmoothFrame.PLAIN, strength), 11, 124);
            SmoothFrame.words(g, Component.translatable("gui.ascension_combat.one_from_each_half"), x, y + 3, 9, room,
                    SmoothText.faded(SmoothFrame.FAINT, strength), 10, 124);
        } else {
            SmoothFrame.words(g, Component.translatable(primary != null ? "gui.ascension_combat.choose_secondary"
                    : "gui.ascension_combat.choose_primary_first"), x, 81, 10, room, SmoothText.faded(SmoothFrame.DIM, strength), 11, 118);
        }

        SmoothText.write(g, Component.translatable("gui.ascension_combat.rune_shards_label"), OrreryLayout.SHARD_LABEL_X, 137.5f, 9, false,
                SmoothText.faded(SmoothFrame.DIM, strength), 0);
        for (int row = 0; row < RuneDefinition.SHARD_ROWS; row++) {
            Point at = OrreryLayout.shardRowLabel(row);
            SmoothText.write(g, Component.translatable("gui.ascension_combat.shard_row." + row), at.x(), at.y() + 4, 9, false,
                    SmoothText.faded(SmoothFrame.FAINT, strength), 0.5f);
        }
    }

    private void blurb(GuiGraphics g, Registry<RuneDefinition> runes, long now, float strength) {
        float x = BLURB_X0 + 4;
        float room = BLURB_TEXT_X1 - x;
        float top = BLURB_Y0 + 8.5f;
        if (now < screen.statusUntil) {
            SmoothFrame.words(g, screen.status, x, top, 10, room, screen.statusBad ? SmoothFrame.BAD : SmoothFrame.GOOD, 11, BLURB_Y1);
            return;
        }
        ResourceLocation id = screen.edit.keystone().orElse(null);
        RuneDefinition rune = id == null ? null : runes.get(id);
        if (rune == null) {
            SmoothFrame.words(g, Component.translatable(screen.edit.primary().isPresent() ? "gui.ascension_combat.pick_keystone"
                    : "gui.ascension_combat.pick_path_first"), x, top, 10, room, SmoothText.faded(SmoothFrame.DIM, strength), 11, BLURB_Y1);
            return;
        }
        Component name = Component.translatable(RuneCards.nameKey(id));
        SmoothText.write(g, name, x, top, 12, true, SmoothText.faded(RuneKit.ramp(rune.path().orElse(null), 4), strength), 0);
        float after = x + 5 + SmoothText.width(name, 12, true);
        Component tag = Component.translatable("gui.ascension_combat.blurb_keystone");
        if (after + SmoothText.width(tag, 9, false) <= x + room) {
            SmoothText.write(g, tag, after, top + 0.8f, 9, false, SmoothText.faded(SmoothFrame.FAINT, strength), 0);
        }
        String blurb = RuneCards.nameKey(id) + ".blurb";
        SmoothFrame.words(g, Component.translatable(I18n.exists(blurb) ? blurb : RuneCards.nameKey(id) + ".desc"), x, top + 12, 9, room,
                SmoothText.faded(SmoothFrame.PLAIN, strength), 9.5f, BLURB_Y1);
    }

    private void world(GuiGraphics g, float strength) {
        SmoothText.write(g, Component.translatable("gui.ascension_combat.rune_world_label"), OrreryLayout.WORLD_X, BLURB_Y0 + 5.5f, 8, false,
                SmoothText.faded(SmoothFrame.DIM, strength), 0.5f);
        ResourceLocation id = screen.edit.world().orElse(null);
        SmoothText.write(g, id == null ? Component.translatable("gui.ascension_combat.pick_world") : Component.translatable(RuneCards.nameKey(id)),
                OrreryLayout.WORLD_X, OrreryLayout.WORLD_Y + 16.5f, 9, false,
                SmoothText.faded(id == null ? SmoothFrame.FAINT : RuneKit.world(3), strength), 0.5f);
    }

    // ------------------------------------------------------------------------------------- the question before growth is lost

    private void confirm(GuiGraphics g, double x, double y) {
        g.pose().pushPose();
        g.pose().translate(screen.originX, screen.originY, 300);
        g.pose().scale((float) screen.scale, (float) screen.scale, 1);
        float w = 236;
        var lines = screen.confirm.stream().flatMap(words -> SmoothText.split(g, words, 10, false, w - 20).stream()).toList();
        float h = 16 + lines.size() * 11 + 10 + 13 + 8;
        float left = (PANEL_W - w) / 2;
        float top = (PANEL_H - h) / 2;
        Component keep = Component.translatable("gui.ascension_combat.keep_it");
        Component swap = Component.translatable("gui.ascension_combat.swap_anyway");
        int keepW = Math.round(SmoothText.width(keep, 10, true)) + 16;
        int swapW = Math.round(SmoothText.width(swap, 10, false)) + 16;
        int row = Math.round(top + h - 21);
        screen.yesRect = new Rect(Math.round(left + w - 10) - swapW, row, swapW, 13);
        screen.noRect = new Rect(screen.yesRect.x() - 6 - keepW, row, keepW, 13);
        Rect yes = screen.yesRect;
        Rect no = screen.noRect;
        RunePath path = screen.edit.primary().orElse(null);
        SmoothBatch b = SmoothBatch.begin(g, SmoothPages.SHEET);
        b.plate("plate/body", 0, 0, PANEL_W, PANEL_H, 4, 0xB4000000);
        b.plate("plate/shadow", left - 5, top - 3, left + w + 5, top + h + 7, 10, 0xD0000000);
        b.plate("plate/body", left, top, left + w, top + h, 4, SmoothFrame.GLASS);
        b.plate("plate/line", left, top, left + w, top + h, 4, RuneKit.ramp(path, 3));
        SmoothFrame.button(b, no.x(), no.y(), no.w(), no.h(), true, true, no.contains(x, y));
        SmoothFrame.button(b, yes.x(), yes.y(), yes.w(), yes.h(), true, false, yes.contains(x, y));
        b.end();
        SmoothText.all(g, () -> {
            float at = top + 13;
            for (var line : lines) {
                SmoothText.line(g, line, left + 10, at, SmoothFrame.PLAIN, 0);
                at += 11;
            }
            SmoothFrame.buttonWords(g, keep, no.x(), no.y(), no.w(), no.h(), true, true, 1);
            SmoothFrame.buttonWords(g, swap, yes.x(), yes.y(), yes.w(), yes.h(), true, false, 1);
        });
        g.pose().popPose();
    }

    // ------------------------------------------------------------------------------------- colours and names

    private static int colour(Node node) {
        if (node.kind() != Kind.SHARD || node.rune() == null) {
            return node.ramp(3);
        }
        return switch (lastName(node.rune().icon())) {              // as tools/smooth_screens colours the shards
            case "ad" -> 0xFFF0903C;
            case "as" -> 0xFFF0D850;
            case "ms" -> 0xFFDCE4EC;
            case "armor" -> 0xFFD8B070;
            case "mr" -> 0xFF9C90F8;
            case "hp" -> 0xFF62C86A;
            default -> 0xFFDCDCE2;
        };
    }

    private static int strong(RunePath path, int index, int alpha) {
        return RuneKit.withAlpha(RuneKit.ramp(path, index), alpha);
    }

    private static Component name(RunePath path) {
        return Component.literal(I18n.get("rune_path.ascension_combat." + path.getSerializedName()).toUpperCase(Locale.ROOT));
    }

    private static String lastName(ResourceLocation icon) {
        return icon.getPath().substring(icon.getPath().lastIndexOf('/') + 1);
    }

    private static float eased(float t) {
        float c = Mth.clamp(t, 0, 1);
        return c * c * (3 - 2 * c);
    }
}
