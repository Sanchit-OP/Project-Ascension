package com.ascension.hud.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Holder;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.extensions.common.IClientMobEffectExtensions;

/**
 * Status effects in the corner, where vanilla has them: what helps in the upper row, what harms in the lower. The ring round
 * each is the time it has left, which vanilla never showed; its last ten seconds it breathes.
 */
@OnlyIn(Dist.CLIENT)
final class EffectRings {

    static final int STEP = 25;
    private static final int ROW = 26;
    private static final int SIZE = 24;
    private static final int ENDING = 200;
    private static final int HARM = 0xFF6470;

    /** Newest order first, put together once a tick; numbers beside them by the same place. */
    private final List<MobEffectInstance> shown = new ArrayList<>();
    private final it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap<MobEffect> longest = new it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap<>();
    private final it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap<MobEffect> last = new it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap<>();

    /** Our own signs, looked up once for each sheet. */
    private final it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap<MobEffect, HudSheet.Piece> signs = new it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap<>();
    private HudSheet signsOf;

    void tick(LocalPlayer player) {
        shown.clear();
        if (player.getActiveEffectsMap().isEmpty()) {
            longest.clear();
            last.clear();
            return;
        }
        for (MobEffectInstance effect : player.getActiveEffectsMap().values()) {
            if (effect.showIcon() && IClientMobEffectExtensions.of(effect).isVisibleInGui(effect)) {
                shown.add(effect);
            }
            MobEffect kind = effect.getEffect().value();
            if (effect.getDuration() > last.getInt(kind)) {                            // a new one, or taken again
                longest.put(kind, effect.getDuration());
            }
            last.put(kind, effect.getDuration());
        }
        if (last.size() > player.getActiveEffectsMap().size()) {
            last.keySet().removeIf(kind -> shown.stream().noneMatch(effect -> effect.getEffect().value() == kind));
            longest.keySet().retainAll(last.keySet());
        }
        shown.sort(Collections.reverseOrder());
    }

    void reset() {
        shown.clear();
        longest.clear();
        last.clear();
    }

    private static boolean covered() {
        return Minecraft.getInstance().screen instanceof EffectRenderingInventoryScreen<?> screen && screen.canSeeEffects();
    }

    void draw(HudPen pen, int screenW, float partialTick) {
        if (shown.isEmpty() || covered()) {
            return;
        }
        pen.from(0, 0, 1);
        int good = 0;
        int bad = 0;
        for (int i = 0; i < shown.size(); i++) {
            MobEffectInstance effect = shown.get(i);
            MobEffect kind = effect.getEffect().value();
            boolean helps = kind.isBeneficial();
            float x = screenW - STEP * (helps ? ++good : ++bad) + SIZE / 2f;
            float y = (helps ? 1 : 1 + ROW) + SIZE / 2f;
            int left = effect.getDuration();
            float share = effect.isInfiniteDuration() ? 1 : Mth.clamp((left - partialTick) / Math.max(1, longest.getInt(kind)), 0, 1);
            float breath = !effect.isInfiniteDuration() && left < ENDING ? 0.7f + 0.3f * Mth.cos((left - partialTick) * Mth.PI / 5) : 1;
            int colour = helps ? light(kind.getColor()) : HARM;
            pen.badge(x, y, SIZE, share, colour, effect.isAmbient() ? 0.7f : breath);
            HudSheet.Piece sign = sign(pen.sheet(), effect.getEffect());
            if (sign != null) {
                pen.put(sign, x, y, 1, HudPen.pale(colour), breath, 1);
            } else if (!custom(effect)) {
                TextureAtlasSprite sprite = Minecraft.getInstance().getMobEffectTextures().get(effect.getEffect());
                float size = sheetSize(pen);
                pen.sign(sprite.atlasLocation(), sprite.getU0(), sprite.getV0(), sprite.getU1(), sprite.getV1(), x - size / 2, y - size / 2, size, size,
                        HudPen.WHITE, breath);
            }
        }
    }

    /** Vanilla's pictures are 18 pixels wide: a whole number of the screen's for each of theirs, so that they stay even. */
    private static float sheetSize(HudPen pen) {
        return Math.max(1, Math.round(13f * pen.pixels() / 18)) * 18 / pen.pixels();
    }

    private HudSheet.Piece sign(HudSheet sheet, Holder<MobEffect> effect) {
        if (sheet != signsOf) {
            signsOf = sheet;
            signs.clear();
        }
        MobEffect kind = effect.value();
        if (!signs.containsKey(kind)) {
            signs.put(kind, effect.unwrapKey().map(key -> sheet.effect(key.location())).orElse(null));
        }
        return signs.get(kind);
    }

    private static boolean custom(MobEffectInstance effect) {
        return IClientMobEffectExtensions.of(effect) != IClientMobEffectExtensions.DEFAULT;
    }

    /** The effects whose own mod draws their picture, after ours are down. */
    void customPictures(GuiGraphics graphics, int screenW) {
        if (shown.isEmpty() || covered()) {
            return;
        }
        int good = 0;
        int bad = 0;
        for (int i = 0; i < shown.size(); i++) {
            MobEffectInstance effect = shown.get(i);
            boolean helps = effect.getEffect().value().isBeneficial();
            int x = screenW - STEP * (helps ? ++good : ++bad);
            if (custom(effect) && signs.get(effect.getEffect().value()) == null) {
                int y = helps ? 1 : 1 + ROW;
                if (!IClientMobEffectExtensions.of(effect).renderGuiIcon(effect, Minecraft.getInstance().gui, graphics, x, y, 0, 1)) {
                    graphics.blit(x + 3, y + 3, 0, 18, 18, Minecraft.getInstance().getMobEffectTextures().get(effect.getEffect()));
                }
            }
        }
    }

    /** The effect's own colour, light enough to be seen on the dark round. */
    private static int light(int rgb) {
        int most = Math.max(rgb >> 16 & 255, Math.max(rgb >> 8 & 255, rgb & 255));
        if (most == 0) {
            return HudPen.WHITE;
        }
        float k = 235f / most;
        int pale = Math.round((rgb >> 16 & 255) * k) << 16 | Math.round((rgb >> 8 & 255) * k) << 8 | Math.round((rgb & 255) * k);
        return (pale >> 2 & 0x3F3F3F) * 3 + 0x3F3F3F & 0xFFFFFF;
    }
}
