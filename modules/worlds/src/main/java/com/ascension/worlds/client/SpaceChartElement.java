package com.ascension.worlds.client;

import com.ascension.core.api.client.HudAnchor;
import com.ascension.core.api.client.HudElement;
import com.ascension.core.api.client.HudIcon;
import com.ascension.core.api.client.HudTheme;
import com.ascension.worlds.api.Planet;
import com.ascension.worlds.api.WorldsRegistries;
import com.ascension.worlds.internal.SpaceDimension;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * The pilot's chart (journey.md 5.3): in the corner of the screen while the player is in space, a small radar with the player at its
 * centre and the way they look at the top, a dot for every world at its bearing, the nearest one named with how far its approach shell is,
 * and a north mark. The chart zooms in as the nearest world is approached ({@link SpaceChartMath#range}), so a pilot sees the gap close,
 * and a world beyond the rim is drawn on it in the right direction, dimmer.
 *
 * <p>Needs no packet and no new contract: the planets are a synced registry, so the client already knows every world's place and colour. Registered
 * with {@code HudRegistry} by {@link SpaceChartClient}; the HUD host decides where it goes and a player can switch it off in the host's config by its
 * id ({@code ascension_worlds:space_chart}). It takes no room outside space.
 *
 * <p>Runs every frame (ADR-0007): the worlds are copied into plain arrays when the player arrives in space and dropped when they leave (or the
 * client disconnects), so nothing holds a level or a registry; the text is rebuilt only when the distance moves by ten blocks.
 */
@OnlyIn(Dist.CLIENT)
final class SpaceChartElement implements HudElement {

    private static final int WIDTH = 104;
    private static final int HEIGHT = 118;
    private static final int RADIUS = 44;
    private static final int CX = WIDTH / 2;
    private static final int CY = 4 + RADIUS + 2;
    private static final int TEXT_Y = CY + RADIUS + 6;
    /** Vanilla draws status effects in the top-right corner, in up to two rows of 26; with any, the chart steps below them. */
    private static final int EFFECTS_ROWS = 54;

    private static final int RING = 0x3C7C86;
    private static final int PLAYER = 0xF0E0B0;
    private static final int TEXT = 0xE8E4D4;
    private static final int GREY = 0x8A92A6;
    private static final int RING_LIGHT = 0x7FC4D0;
    private static final int NORTH_LIGHT = 0xB4BECE;

    private static final Component NORTH = Component.literal("N");

    // The worlds, as plain numbers; null while the player is not in space.
    private double[] x;
    private double[] z;
    private double[] approach;
    private int[] color;
    private Component[] names;
    private String[] plainNames;
    private int count;

    private int pad;
    private final float[] spot = new float[3];
    private int shownDistance = Integer.MIN_VALUE;
    private int shownWorld = -1;
    private Component line = Component.empty();
    private String plainLine = "";
    private final NumberFormat grouping = NumberFormat.getIntegerInstance(Locale.ROOT);

    @Override
    public HudAnchor anchor() {
        return HudAnchor.TOP_RIGHT;
    }

    @Override
    public int width() {
        return WIDTH;
    }

    @Override
    public int height() {
        return HEIGHT + pad;
    }

    @Override
    public boolean visible() {
        Minecraft minecraft = Minecraft.getInstance();
        boolean inSpace = minecraft.player != null && minecraft.level != null
                && minecraft.level.dimension().equals(SpaceDimension.KEY);
        if (inSpace && x == null) {
            load(minecraft);
        } else if (!inSpace && x != null) {
            clear();
        }
        pad = inSpace && !minecraft.player.getActiveEffectsMap().isEmpty() ? EFFECTS_ROWS : 0;
        return inSpace && count > 0;
    }

    /** Forgets the worlds; called when the player leaves space or the client disconnects. */
    void clear() {
        x = null;
        z = null;
        approach = null;
        color = null;
        names = null;
        plainNames = null;
        count = 0;
        shownDistance = Integer.MIN_VALUE;
        shownWorld = -1;
    }

    private void load(Minecraft minecraft) {
        Registry<Planet> planets = minecraft.level.registryAccess().registryOrThrow(WorldsRegistries.PLANET);
        int n = planets.size();
        x = new double[n];
        z = new double[n];
        approach = new double[n];
        color = new int[n];
        names = new Component[n];
        plainNames = new String[n];
        count = 0;
        for (Map.Entry<ResourceKey<Planet>, Planet> entry : planets.entrySet()) {
            Planet planet = entry.getValue();
            var id = entry.getKey().location();
            x[count] = planet.space().x();
            z[count] = planet.space().z();
            approach[count] = planet.space().approachRadius();
            color[count] = planet.color();
            names[count] = Component.translatable("planet." + id.getNamespace() + "." + id.getPath());
            plainNames[count] = names[count].getString();
            count++;
        }
    }

    @Override
    public void render(GuiGraphics graphics, HudTheme theme, float partialTick, float opacity) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || x == null) {
            return;
        }
        double px = Mth.lerp(partialTick, player.xo, player.getX());
        double pz = Mth.lerp(partialTick, player.zo, player.getZ());
        float yaw = player.getViewYRot(partialTick);

        int nearest = SpaceChartMath.nearest(x, z, approach, count, px, pz);
        double nearestEdge = 0;
        float range = SpaceChartMath.MIN_RANGE;
        if (nearest >= 0) {
            double dx = x[nearest] - px;
            double dz = z[nearest] - pz;
            nearestEdge = SpaceChartMath.edgeDistance(dx, dz, approach[nearest]);
            // The rim stands for a little more than the nearest world's centre, so that world is never pushed to the rim on its way in.
            range = SpaceChartMath.range(Math.sqrt(dx * dx + dz * dz));
        }

        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, pad, 0.0F);
        theme.panel(graphics, 0, 0, WIDTH, HEIGHT, opacity);
        boolean smooth = theme.smooth();
        if (smooth) {
            theme.circle(graphics, CX, CY, RADIUS, RING_LIGHT, opacity * 0.7F, false);
            theme.circle(graphics, CX, CY, RADIUS / 2.0F, RING_LIGHT, opacity * 0.35F, true);
        } else {
            circle(graphics, CX, CY, RADIUS, alpha(opacity * 0.9F) | RING, false);
            circle(graphics, CX, CY, RADIUS / 2, alpha(opacity * 0.45F) | RING, true);
        }

        for (int i = 0; i < count; i++) {
            if (i != nearest) {
                dot(graphics, theme, i, px, pz, yaw, range, opacity, false);
            }
        }
        if (nearest >= 0) {
            dot(graphics, theme, nearest, px, pz, yaw, range, opacity, true);
            shell(graphics, theme, nearest, px, pz, yaw, range, opacity);
        }

        if (smooth) {
            words(graphics, theme, nearest, nearestEdge, yaw, opacity);
            graphics.pose().popPose();
            return;
        }

        // The player: a small arrowhead, always pointing up, the way they look.
        int alpha = alpha(opacity);
        int rgb = alpha | PLAYER;
        graphics.fill(CX, CY - 3, CX + 1, CY - 2, rgb);
        graphics.fill(CX - 1, CY - 2, CX + 2, CY - 1, rgb);
        graphics.fill(CX - 2, CY - 1, CX + 3, CY, rgb);
        graphics.fill(CX - 3, CY, CX + 4, CY + 1, rgb);

        SpaceChartMath.north(yaw, RADIUS - 5, spot);
        Font font = Minecraft.getInstance().font;
        graphics.drawString(font, NORTH, CX + Math.round(spot[0]) - font.width(NORTH) / 2, CY + Math.round(spot[1]) - 4,
                alpha | GREY, false);

        if (nearest >= 0) {
            distance(theme, nearest, nearestEdge);
            graphics.drawString(font, names[nearest], 6, TEXT_Y, alpha | TEXT, false);
            graphics.drawString(font, line, WIDTH - 6 - font.width(line), TEXT_Y, alpha | TEXT, false);
        }
        graphics.pose().popPose();
    }

    @Override
    public boolean themed(HudTheme theme) {
        return theme.smooth();
    }

    /** The arrowhead, the north mark, and the nearest world's name and distance, in the host's own letters. */
    private void words(GuiGraphics graphics, HudTheme theme, int nearest, double nearestEdge, float yaw, float opacity) {
        theme.icon(graphics, HudIcon.HEADING, CX - 4, CY - 4, 8, PLAYER, opacity);
        SpaceChartMath.north(yaw, RADIUS - 6, spot);
        theme.write(graphics, "N", CX + spot[0], CY + spot[1], 4.7F, true, NORTH_LIGHT, opacity, 0.5F);
        if (nearest >= 0) {
            distance(theme, nearest, nearestEdge);
            theme.write(graphics, plainNames[nearest], 7, TEXT_Y + 4, 5.6F, true, TEXT, opacity, 0);
            theme.write(graphics, plainLine, WIDTH - 7, TEXT_Y + 4, 5.6F, true, TEXT, opacity, 1);
        }
    }

    private void distance(HudTheme theme, int nearest, double nearestEdge) {
        int tens = (int) Math.min(Integer.MAX_VALUE / 2, Math.round(nearestEdge / 10.0));
        if (tens != shownDistance || nearest != shownWorld) {
            shownDistance = tens;
            shownWorld = nearest;
            plainLine = grouping.format(tens * 10L);
            line = theme.bold(plainLine);
        }
    }

    private void dot(GuiGraphics graphics, HudTheme theme, int i, double px, double pz, float yaw, float range, float opacity, boolean target) {
        SpaceChartMath.place(x[i] - px, z[i] - pz, yaw, range, RADIUS - 3, spot);
        if (theme.smooth()) {
            boolean inside = spot[2] <= 0.5F;
            if (target && inside) {
                theme.glow(graphics, CX + Math.round(spot[0]), CY + Math.round(spot[1]), 22, color[i], 0.7F * opacity);
            }
            theme.dot(graphics, CX + spot[0], CY + spot[1], target ? 2.6F : 1.8F, color[i], opacity * (inside ? 1.0F : 0.6F));
            return;
        }
        int sx = CX + Math.round(spot[0]);
        int sy = CY + Math.round(spot[1]);
        boolean clamped = spot[2] > 0.5F;
        float strength = clamped ? 0.6F : 1.0F;
        int half = target ? 2 : 1;
        if (target && !clamped) {
            theme.glow(graphics, sx, sy, 22, color[i], 0.7F * opacity);
        }
        graphics.fill(sx - half, sy - half, sx + half + 1, sy + half + 1, alpha(opacity * strength) | color[i]);
    }

    /** A faint circle round the nearest world: its approach shell, the line a ship crosses to come down to it. Left out when too small to read or too big for the chart. */
    private void shell(GuiGraphics graphics, HudTheme theme, int i, double px, double pz, float yaw, float range, float opacity) {
        int r = Math.round((float) (approach[i] / range * (RADIUS - 3)));
        if (r < 4 || r > RADIUS - 3) {
            return;
        }
        SpaceChartMath.place(x[i] - px, z[i] - pz, yaw, range, RADIUS - 3, spot);
        if (spot[2] > 0.5F) {
            return;
        }
        if (theme.smooth()) {
            theme.circle(graphics, CX + spot[0], CY + spot[1], r, color[i], opacity * 0.55F, true);
            return;
        }
        circle(graphics, CX + Math.round(spot[0]), CY + Math.round(spot[1]), r, alpha(opacity * 0.55F) | color[i], true);
    }

    /**
     * A one-pixel circle (the midpoint algorithm), every other pixel if {@code dotted}. Drawn as one batch: a {@code fill} on its own goes to
     * the graphics card on its own, which made every pixel of every circle a draw call.
     */
    private static void circle(GuiGraphics graphics, int cx, int cy, int r, int argb, boolean dotted) {
        graphics.drawManaged(() -> plotCircle(graphics, cx, cy, r, argb, dotted));
    }

    private static void plotCircle(GuiGraphics graphics, int cx, int cy, int r, int argb, boolean dotted) {
        int px = r;
        int py = 0;
        int err = 1 - r;
        while (px >= py) {
            if (!dotted || ((px + py) & 1) == 0) {
                plot(graphics, cx + px, cy + py, argb);
                plot(graphics, cx - px, cy + py, argb);
                plot(graphics, cx + px, cy - py, argb);
                plot(graphics, cx - px, cy - py, argb);
                plot(graphics, cx + py, cy + px, argb);
                plot(graphics, cx - py, cy + px, argb);
                plot(graphics, cx + py, cy - px, argb);
                plot(graphics, cx - py, cy - px, argb);
            }
            py++;
            if (err < 0) {
                err += 2 * py + 1;
            } else {
                px--;
                err += 2 * (py - px) + 1;
            }
        }
    }

    private static void plot(GuiGraphics graphics, int x, int y, int argb) {
        graphics.fill(x, y, x + 1, y + 1, argb);
    }

    private static int alpha(float opacity) {
        return (Mth.clamp(Math.round(opacity * 255.0F), 0, 255)) << 24;
    }
}
