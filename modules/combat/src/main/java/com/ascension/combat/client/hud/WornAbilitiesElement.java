package com.ascension.combat.client.hud;

import com.ascension.combat.AscensionCombat;
import com.ascension.combat.api.WornStacks;
import com.ascension.combat.client.CombatKeybinds;
import com.ascension.combat.internal.CombatContent;
import com.ascension.combat.internal.net.AbilitySlot;
import com.ascension.core.api.client.HudAnchor;
import com.ascension.core.api.client.HudElement;
import com.ascension.core.api.client.HudTheme;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * The actives of what the player wears: a chip for each, its key while it is ready, the seconds while it rests. Without this nothing on
 * the screen tells whether the stoneplate or the hourglass can be used again, for neither lies on the hotbar. The bow's own active is not
 * here: it rests on its slot, in the hand.
 *
 * <p>Drawn like a rune's chip, whose ring fills up again until it is ready. What is worn is looked up once a tick ({@link #tick}); holds
 * numbers and words only, never the player (ADR-0007).
 */
@OnlyIn(Dist.CLIENT)
public final class WornAbilitiesElement implements HudElement {

    private static final ResourceLocation SIGNS =
            ResourceLocation.fromNamespaceAndPath(AscensionCombat.MOD_ID, "textures/gui/hud/ability_signs.png");
    /** In the order of the signs (tools/hud_looks/abilities.py). */
    private static final AbilitySlot[] PLACES = {AbilitySlot.CHEST, AbilitySlot.LEGS, AbilitySlot.OFF_HAND};
    private static final int KINDS = PLACES.length;
    private static final int CELL = 64;
    private static final int CHIP = 20;
    private static final int GAP = 4;
    private static final int SIGN = 12;
    private static final int PULSE_TICKS = 12;
    private static final int KEY_TICKS = 40;
    private static final int GOLD = 0xF2C25A;
    private static final int GREY = 0x8A93A3;

    private final boolean[] worn = new boolean[KINDS];
    private final RestClock[] clocks = new RestClock[KINDS];
    private final int[] seconds = new int[KINDS];
    private final boolean[] rests = new boolean[KINDS];
    /** Ticks since it was ready again, for the ring that opens then; large when that was long ago. */
    private final int[] readyFor = new int[KINDS];
    private final String[] keys = new String[KINDS];
    private int keysAge = KEY_TICKS;
    private int count;

    public WornAbilitiesElement() {
        reset();
    }

    /** Forget everything, on leaving a world. */
    public void reset() {
        for (int i = 0; i < KINDS; i++) {
            worn[i] = false;
            clocks[i] = new RestClock();
            seconds[i] = 0;
            rests[i] = false;
        }
        Arrays.fill(readyFor, PULSE_TICKS);
        count = 0;
    }

    private static Item item(int i) {
        return switch (PLACES[i]) {
            case CHEST -> CombatContent.GARGOYLE_STONEPLATE.get();
            case LEGS -> CombatContent.ROCKETBELT.get();
            default -> CombatContent.ZONIAS_HOURGLASS.get();
        };
    }

    private static boolean wears(LocalPlayer player, int i) {
        return switch (PLACES[i]) {
            case CHEST -> player.getItemBySlot(EquipmentSlot.CHEST).is(item(i));
            case LEGS -> player.getItemBySlot(EquipmentSlot.LEGS).is(item(i));
            default -> WornStacks.isWorn(player, item(i));
        };
    }

    /** Once a client tick: what is worn, what of it rests, and now and then which keys they are on. */
    public void tick(LocalPlayer player) {
        count = 0;
        for (int i = 0; i < KINDS; i++) {
            boolean before = worn[i];
            worn[i] = wears(player, i);
            if (worn[i] && !before) {
                keysAge = KEY_TICKS;
            }
            float share = player.getCooldowns().getCooldownPercent(item(i), 0);
            seconds[i] = clocks[i].seconds(share, player.tickCount);
            if (rests[i] && share <= 0) {
                readyFor[i] = 0;
            } else if (readyFor[i] < PULSE_TICKS) {
                readyFor[i]++;
            }
            rests[i] = share > 0;
            if (worn[i]) {
                count++;
            }
        }
        if (count > 0 && ++keysAge >= KEY_TICKS) {
            keysAge = 0;
            for (int i = 0; i < KINDS; i++) {
                if (worn[i]) {
                    keys[i] = NoKey.brief(CombatKeybinds.abilityKeyName(PLACES[i]), player);
                }
            }
        }
    }

    @Override
    public HudAnchor anchor() {
        return HudAnchor.HOTBAR_RIGHT;
    }

    /** After the ultimate, before the runes. */
    @Override
    public int order() {
        return -5;
    }

    @Override
    public int width() {
        return count * CHIP + Math.max(0, count - 1) * GAP;
    }

    @Override
    public int height() {
        return CHIP;
    }

    @Override
    public boolean visible() {
        LocalPlayer player = Minecraft.getInstance().player;
        return count > 0 && player != null && !player.isSpectator();
    }

    @Override
    public boolean themed(HudTheme theme) {
        return theme.smooth();
    }

    @Override
    public void render(GuiGraphics g, HudTheme theme, float partialTick, float opacity) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        int x = 0;
        for (int i = 0; i < KINDS; i++) {
            if (worn[i]) {
                chip(g, theme, i, x, rests[i] ? player.getCooldowns().getCooldownPercent(item(i), partialTick) : 0, partialTick, opacity);
                x += CHIP + GAP;
            }
        }
    }

    private void chip(GuiGraphics g, HudTheme theme, int i, int x, float rest, float partialTick, float opacity) {
        boolean ready = rest <= 0;
        int colour = ready ? GOLD : GREY;
        int middle = CHIP / 2;
        float pulse = (readyFor[i] + partialTick) / PULSE_TICKS;
        if (ready && pulse < 1) {
            int size = Math.round(CHIP * (1 + 0.9f * pulse));
            theme.ring(g, x + middle - size / 2, middle - size / 2, size, 1, GOLD, (1 - pulse) * opacity);
        }
        theme.ringBadge(g, x, 0, CHIP, 1 - rest, colour, (ready ? 1 : 0.85f) * opacity);
        float strength = (ready ? 1 : 0.5f) * opacity;
        String words = !ready ? seconds[i] > 0 ? Integer.toString(seconds[i]) : null : keys[i];
        if (theme.smooth()) {
            theme.sign(g, SIGNS, i / (float) KINDS, 0, (i + 1) / (float) KINDS, 1, x + middle - SIGN / 2f, middle - SIGN / 2f, SIGN, colour, strength);
            if (words != null) {
                theme.write(g, words, x + CHIP + 1, CHIP - 3.7f, 4.7f, true, 0xFFFFFF, opacity, 1);
            }
            return;
        }
        RenderSystem.enableBlend();
        g.setColor((colour >> 16 & 255) / 255f, (colour >> 8 & 255) / 255f, (colour & 255) / 255f, strength);
        g.blit(SIGNS, x + middle - SIGN / 2, middle - SIGN / 2, SIGN, SIGN, i * CELL, 0, CELL, CELL, CELL * KINDS, CELL);
        g.setColor(1, 1, 1, 1);
        if (words != null) {
            Font font = Minecraft.getInstance().font;
            int alpha = Math.max(4, Math.min(255, Math.round(opacity * 255)));
            // Vanilla's letters are too wide for more than a key's name on a chip.
            float size = Math.min(1, (CHIP + 1f) / font.width(words));
            g.pose().pushPose();
            g.pose().translate(x + CHIP + 1 - font.width(words) * size, CHIP + (size < 1 ? -1 : 1) - font.lineHeight * size, 0);
            g.pose().scale(size, size, 1);
            g.drawString(font, words, 0, 0, alpha << 24 | 0xFFFFFF, true);
            g.pose().popPose();
        }
    }
}
