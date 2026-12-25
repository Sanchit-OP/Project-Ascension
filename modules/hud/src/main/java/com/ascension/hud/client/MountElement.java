package com.ascension.hud.client;

import com.ascension.core.api.client.HudAnchor;
import com.ascension.core.api.client.HudElement;
import com.ascension.core.api.client.HudTheme;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * The animal one rides, on a row of its own over the health row: its health, and under it a thread that fills while its jump is held.
 * In place of vanilla's second set of hearts and its jump bar, which lie under our row; hunger and level stay where they are.
 *
 * <p>Only the smooth looks have it. Without their pictures vanilla shows its own. Holds numbers only, never the animal (ADR-0007).
 */
@OnlyIn(Dist.CLIENT)
final class MountElement implements HudElement {

    private static final int WIDTH = 182;
    private static final int HEIGHT = 12;
    private static final int COAT = 0xF0A860;
    private static final int LOST = 0xFFE8D8;
    private static final int CHARGE = 0xFFE2B0;
    private static final int RESTS = 0x5C6678;

    private int animal = -1;
    private float trail;
    private long drawnAt;

    @Override
    public HudAnchor anchor() {
        return HudAnchor.ABOVE_HOTBAR;
    }

    /** Next to the health row, under whatever else stands there. */
    @Override
    public int order() {
        return 5;
    }

    @Override
    public int width() {
        return WIDTH;
    }

    @Override
    public int height() {
        return HEIGHT;
    }

    @Override
    public boolean visible() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && !player.isSpectator() && SmoothHud.sheet() != null && (animal(player) != null || player.jumpableVehicle() != null);
    }

    private static LivingEntity animal(LocalPlayer player) {
        return player.getVehicle() instanceof LivingEntity living && living.showVehicleHealth() ? living : null;
    }

    @Override
    public boolean themed(HudTheme theme) {
        return theme instanceof SmoothTheme;
    }

    @Override
    public void render(GuiGraphics graphics, HudTheme theme, float partialTick, float opacity) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !(theme instanceof SmoothTheme smooth)) {
            return;
        }
        HudPen pen = smooth.pen;
        HudSheet sheet = pen.sheet();
        pen.from(graphics);
        pen.lower();
        pen.put(sheet.piece("mount/under"), 0, 0);
        float[] sign = sheet.spot("mount.sign");
        pen.put(sheet.piece("mount/sign"), sign[0], sign[1]);
        LivingEntity living = animal(player);
        if (living != null) {
            health(pen, sheet, living);
        }
        PlayerRideableJumping jumps = player.jumpableVehicle();
        if (jumps != null) {
            float[] jump = sheet.spot("mount.jump");
            float held = Mth.clamp(player.getJumpRidingScale(), 0, 1);
            if (jumps.getJumpCooldown() > 0) {
                pen.crop(sheet.piece("mount/jump"), 0, 0, jump[0], jump[0] + jump[2], RESTS, 1, 1);
            } else if (held > 0) {                                                     // white at its best, a moment before it falls off again
                pen.crop(sheet.piece("mount/jump"), 0, 0, jump[0], jump[0] + jump[2] * held, held > 0.995f ? HudPen.WHITE : CHARGE, 1, 1);
            }
        }
    }

    private void health(HudPen pen, HudSheet sheet, LivingEntity living) {
        float share = Mth.clamp(living.getHealth() / Math.max(1, living.getMaxHealth()), 0, 1);
        long now = Util.getMillis();
        if (animal != living.getId() || share >= trail) {
            animal = living.getId();
            trail = share;
        } else {                                                                       // what a blow took stays pale for a moment, as on every bar
            trail += (share - trail) * (1 - (float) Math.exp(-Math.min(200, now - drawnAt) / 350f));
        }
        drawnAt = now;
        float[] bar = sheet.spot("mount.bar");
        HudSheet.Piece fill = sheet.piece("mount/fill");
        pen.crop(fill, 0, 0, bar[0] + bar[2] * share, bar[0] + bar[2] * trail, LOST, 0.7f, 1);
        pen.crop(fill, 0, 0, bar[0], bar[0] + bar[2] * share, COAT, 1, 1);
        float[] number = sheet.spot("mount.number");
        pen.write(sheet.small, HudNumbers.of(Mth.ceil(living.getHealth())), number[0], number[1], HudPen.WHITE, 1, 1);
    }
}
