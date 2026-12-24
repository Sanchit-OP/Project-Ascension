package com.ascension.combat.client.ultimate;

import com.ascension.combat.api.rune.RunePath;
import com.ascension.combat.client.rune.RuneKit;
import com.ascension.combat.client.weapon.WeaponShape;
import com.ascension.combat.internal.net.FinishPayload;
import com.ascension.combat.internal.net.SpectaclePayload;
import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.Optional;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The mobs this player can finish now, as the server said when each was hurt: a thin crack of light on them, and sneaking and using the hand on one asks for it.
 * Only this player sees the marks. Numbers of entities only, a handful at most.
 */
public final class ClientFinisher {

    private static final int MOST = 12;
    private static final int LASTS = 400;

    private static final class Mark {
        private final float health;
        private final float reach;
        private final int colour;
        private int age;

        private Mark(float health, float reach, int colour) {
            this.health = health;
            this.reach = reach;
            this.colour = colour;
        }
    }

    private static final Int2ObjectOpenHashMap<Mark> MARKS = new Int2ObjectOpenHashMap<>();
    /** The weapon the marks were given for; another one kills otherwise. */
    private static ItemStack held = ItemStack.EMPTY;
    private static boolean told;

    private ClientFinisher() {
    }

    static void register(IEventBus gameBus) {
        gameBus.addListener(ClientFinisher::onUse);
    }

    static void clear() {
        MARKS.clear();
        held = ItemStack.EMPTY;
    }

    static boolean isEmpty() {
        return MARKS.isEmpty();
    }

    /** The server says this one can be finished. */
    static void mark(ClientLevel level, SpectaclePayload cue) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !(level.getEntity(cue.subjectId()) instanceof LivingEntity mob) || MARKS.size() >= MOST && !MARKS.containsKey(cue.subjectId())) {
            return;
        }
        int path = cue.count() - 1;
        int colour = path < 0 || path >= RunePath.values().length ? 0xDCE4F0 : RuneKit.ramp(RunePath.values()[path], 2) & 0xFFFFFF;
        Mark old = MARKS.put(cue.subjectId(), new Mark(mob.getHealth(), cue.strength(), colour));
        if (old != null) {
            MARKS.get(cue.subjectId()).age = old.age;
        }
        held = player.getMainHandItem().copy();
        if (!told) {
            told = true;
            Minecraft mc = Minecraft.getInstance();
            mc.getToasts().addToast(new SystemToast(new SystemToast.SystemToastId(8000L), Component.translatable("message.ascension_combat.finisher.title"),
                    Component.translatable("message.ascension_combat.finisher.hint", mc.options.keyShift.getTranslatedKeyMessage(), mc.options.keyUse.getTranslatedKeyMessage())));
        }
    }

    static void tick(ClientLevel level) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (MARKS.isEmpty() || player == null) {
            return;
        }
        if (!ItemStack.isSameItem(held, player.getMainHandItem())) {
            MARKS.clear();
            return;
        }
        MARKS.int2ObjectEntrySet().removeIf(entry -> !(level.getEntity(entry.getIntKey()) instanceof LivingEntity mob) || !mob.isAlive()
                || mob.getHealth() > entry.getValue().health + 1.0f && entry.getValue().age > 5 || ++entry.getValue().age > LASTS);
    }

    /** One of them is being finished, by anybody. */
    static void taken(int mob, boolean mine) {
        if (mine) {
            MARKS.clear(); // the next one is a while off
        } else {
            MARKS.remove(mob);
        }
    }

    private static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (!event.isUseItem() || MARKS.isEmpty() || mc.player == null || mc.level == null || !mc.player.isShiftKeyDown()) {
            return;
        }
        int aimed = aimedAt(mc.player, mc.level);
        if (aimed >= 0) {
            PacketDistributor.sendToServer(new FinishPayload(aimed));
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    /** The marked mob under the crosshair, the nearest if there are two, with a little room for a hand that shakes; or -1. */
    public static int aimedAt(LocalPlayer player, ClientLevel level) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        int best = -1;
        double nearest = Double.MAX_VALUE;
        for (var entry : MARKS.int2ObjectEntrySet()) {
            Entity mob = level.getEntity(entry.getIntKey());
            if (mob == null) {
                continue;
            }
            float reach = entry.getValue().reach + 0.5f;
            Optional<Vec3> hit = mob.getBoundingBox().inflate(0.25).contains(eye) ? Optional.of(eye) : mob.getBoundingBox().inflate(0.25).clip(eye, eye.add(look.scale(reach + 1.0)));
            if (hit.isPresent() && mob.getBoundingBox().distanceToSqr(eye) <= reach * reach && hit.get().distanceToSqr(eye) < nearest) {
                nearest = hit.get().distanceToSqr(eye);
                best = entry.getIntKey();
            }
        }
        return best;
    }

    static void render(ClientLevel level, PoseStack.Pose pose, MultiBufferSource buffers, Camera camera, float partial) {
        for (var entry : MARKS.int2ObjectEntrySet()) {
            Entity mob = level.getEntity(entry.getIntKey());
            if (mob == null) {
                continue;
            }
            Mark mark = entry.getValue();
            float age = mark.age + partial;
            float tall = mob.getBbHeight();
            Vec3 heart = mob.getPosition(partial).add(0.0, tall * 0.58, 0.0).subtract(camera.getPosition());
            if (heart.lengthSqr() > 24.0 * 24.0) {
                continue;
            }
            // On its breast, just clear of it, whichever side is looked at.
            Vec3 at = heart.subtract(heart.normalize().scale(mob.getBbWidth() * 0.75));
            float breath = 0.72f + 0.28f * Mth.sin(age * 0.35f);
            float opens = 1.0f + 0.9f * (1.0f - Mth.clamp(age / 5.0f, 0.0f, 1.0f));
            float half = 0.27f * tall * opens;
            Vec3 up = new Vec3(camera.getUpVector());
            Vec3 side = new Vec3(camera.getLeftVector()).scale(-0.5 * half);
            Lights.shade(buffers, pose, Lights.RIFT_SHADE, at, side, up.scale(half), 0x050508, 0.85f);
            Lights.sheet(buffers, pose, Lights.RIFT, at, side, up.scale(half), WeaponShape.hot(mark.colour, 0.80f * breath));
        }
    }
}
