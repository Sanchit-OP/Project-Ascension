package com.ascension.combat.client.ultimate;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.api.rune.RunePath;
import com.ascension.combat.client.CombatKeybinds;
import com.ascension.combat.client.hud.NoKey;
import com.ascension.combat.client.rune.RuneKit;
import com.ascension.core.api.client.HudAnchor;
import com.ascension.core.api.client.HudElement;
import com.ascension.core.api.client.HudTheme;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * The ultimate beside the hotbar: the move's own sign in a ring that fills while you fight. Full, it glows and names its key, after a single pulse; while
 * it rests the ring is grey and empties, with the minutes left. Absent for whoever has no ultimate yet (docs/progression/combat-spectacle.md section 4).
 */
public final class UltimateRing implements HudElement {

    private static final ResourceLocation SIGNS = ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "textures/gui/hud/ultimate_signs.png");
    private static final int CELL = 64;
    private static final int SIZE = 24;
    private static final int SIGN = 16;
    private static final int PULSE_TICKS = 16;
    private static final int GREY = 0x8A93A3;

    private Component text = Component.empty();
    private String plain;
    private int shown = Integer.MIN_VALUE;
    private int askedAt;

    @Override
    public HudAnchor anchor() {
        return HudAnchor.HOTBAR_RIGHT;
    }

    /** Next to the hotbar, before the runes. */
    @Override
    public int order() {
        return -10;
    }

    @Override
    public int width() {
        return SIZE;
    }

    @Override
    public int height() {
        return SIZE;
    }

    @Override
    public boolean visible() {
        return ClientUltimate.path() != null && Minecraft.getInstance().player != null;
    }

    @Override
    public boolean themed(HudTheme theme) {
        return theme.smooth();
    }

    @Override
    public void render(GuiGraphics g, HudTheme theme, float partialTick, float opacity) {
        RunePath path = ClientUltimate.path();
        Minecraft mc = Minecraft.getInstance();
        if (path == null || mc.player == null) {
            return;
        }
        boolean ready = ClientUltimate.isReady();
        int rest = ClientUltimate.rest();
        int middle = SIZE / 2;
        int colour = rest > 0 ? GREY : RuneKit.ramp(path, ready ? 3 : 2) & 0xFFFFFF;
        if (ready) {
            float breath = 0.5f + 0.5f * (float) Math.sin((mc.player.tickCount + partialTick) * 0.16f);
            theme.glow(g, middle, middle, SIZE + 12, colour, (0.30f + 0.20f * breath) * opacity);
            float pulse = (ClientUltimate.readyFor() + partialTick) / PULSE_TICKS;
            if (pulse < 1.0f) {
                int size = Math.round(SIZE * (1.0f + 1.4f * pulse));
                theme.ring(g, middle - size / 2, middle - size / 2, size, 1.0f, RuneKit.ramp(path, 4) & 0xFFFFFF, (1.0f - pulse) * opacity);
            }
        }
        theme.ringBadge(g, 0, 0, SIZE, rest > 0 ? (float) rest / ClientUltimate.REST : ClientUltimate.charge(partialTick), colour, (ready ? 1.0f : 0.85f) * opacity);
        int tint = ready ? RuneKit.ramp(path, 4) : colour;
        if (theme.smooth()) {
            float cells = RunePath.values().length;
            theme.sign(g, SIGNS, path.ordinal() / cells, 0, (path.ordinal() + 1) / cells, 1, middle - SIGN / 2, middle - SIGN / 2, SIGN, tint & 0xFFFFFF,
                    (ready ? 1.0f : rest > 0 ? 0.45f : 0.75f) * opacity);
            words(theme, ready, rest, mc.player.tickCount);
            if (plain != null) {
                theme.write(g, plain, SIZE + 1, SIZE - 3.7f, 4.7f, true, 0xFFFFFF, opacity, 1);
            }
            return;
        }
        RenderSystem.enableBlend();
        g.setColor((tint >> 16 & 255) / 255.0f, (tint >> 8 & 255) / 255.0f, (tint & 255) / 255.0f, (ready ? 1.0f : rest > 0 ? 0.45f : 0.75f) * opacity);
        g.blit(SIGNS, middle - SIGN / 2, middle - SIGN / 2, SIGN, SIGN, path.ordinal() * CELL, 0, CELL, CELL, CELL * RunePath.values().length, CELL);
        g.setColor(1.0f, 1.0f, 1.0f, 1.0f);

        Component words = words(theme, ready, rest, mc.player.tickCount);
        if (words != null) {
            int alpha = Math.max(4, Math.min(255, Math.round(opacity * 255.0f)));
            float size = Math.min(1, (SIZE + 2f) / mc.font.width(words));
            g.pose().pushPose();
            g.pose().translate(SIZE + 2 - mc.font.width(words) * size, SIZE + (size < 1 ? -1 : 2) - mc.font.lineHeight * size, 0);
            g.pose().scale(size, size, 1);
            g.drawString(mc.font, words, 0, 0, alpha << 24 | 0xFFFFFF, true);
            g.pose().popPose();
        }
    }

    /** The key while it is ready, and the minutes, then the seconds, while it rests. Made again only when it says something else, or once in two seconds for the key. */
    private Component words(HudTheme theme, boolean ready, int rest, int tick) {
        int now = ready ? -1 : rest > 60 * 20 ? 1000 + (rest + 1199) / 1200 : rest > 0 ? (rest + 19) / 20 : 0;
        if (now != shown || ready && Math.abs(tick - askedAt) >= 40) {
            shown = now;
            askedAt = tick;
            Component key = CombatKeybinds.ultimateKeyName();
            plain = ready ? NoKey.brief(key, Minecraft.getInstance().player) : now > 1000 ? now - 1000 + "m" : now > 0 ? Integer.toString(now) : null;
            text = plain == null ? null : theme.bold(plain);
        }
        return text;
    }
}
