package com.ascension.combat.client.ultimate;

import com.ascension.combat.api.rune.RunePath;
import com.ascension.combat.client.rune.RuneKit;
import com.ascension.combat.internal.net.UseUltimatePayload;
import com.ascension.combat.internal.rune.RuneTargets;
import com.ascension.combat.internal.ultimate.Sight;
import com.ascension.combat.internal.ultimate.UltimateMove;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Camera;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The ultimate's key. A short tap uses it at once, at the best place in front. Held down, the view draws back and a mark on the ground shows where it will land
 * and a ring under everybody it will hit; letting go uses it, right-click or Escape lets it be. What is shown here is a guess: the server looks for itself.
 *
 * <p>Keeps numbers of entities and places only, and nothing longer than the key is held.
 */
public final class Aiming {

    /** Held longer than this, in ticks, it is no tap. */
    private static final int TAP = 4;
    /** How long the view waits for the server's word after letting go. */
    private static final int WAITS = 12;

    private static int held = -1;
    private static boolean on;
    /** After it was used or let be: nothing more until the key is up. */
    private static boolean spent;
    private static int waiting;
    private static boolean swallowUse;
    private static int age;

    private static Component how = Component.empty();
    private static UltimateMove move;
    private static Vec3 spot = Vec3.ZERO;
    private static int locked = -1;
    private static final List<Integer> hit = new ArrayList<>();
    private static Ground ground;

    private Aiming() {
    }

    static void register(IEventBus gameBus) {
        gameBus.addListener(EventPriority.HIGHEST, Aiming::onClick);
        gameBus.addListener(EventPriority.HIGHEST, Aiming::onScreen);
        gameBus.addListener(Aiming::write);
    }

    /** Whether the view is drawn back for it, or still waits for the move to begin. */
    static boolean isOn() {
        return on || waiting > 0;
    }

    static void clear() {
        held = -1;
        on = false;
        spent = false;
        waiting = 0;
        ground = null;
        hit.clear();
    }

    /** Once a tick, with the key as the player has it bound. */
    public static void tick(KeyMapping key) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        boolean pressed = false;
        while (key.consumeClick()) {
            pressed = true;
        }
        waiting = UltimateView.own() != null ? 0 : Math.max(0, waiting - 1);
        if (swallowUse && !mc.options.keyUse.isDown()) {
            swallowUse = false;
        }
        if (player == null || mc.level == null || !player.isAlive() || mc.screen != null) {
            on = false;
            held = -1;
            return;
        }
        if (pressed && held < 0) {
            held = 0;
            spent = false;
            if (!ClientUltimate.isReady() || player.getMainHandItem().isEmpty() || player.isSpectator()) {
                PacketDistributor.sendToServer(UseUltimatePayload.AT_ONCE); // the server says what is missing
                spent = true;
            }
        }
        if (held < 0) {
            return;
        }
        if (key.isDown()) {
            held++;
            if (!spent && !on && held > TAP) {
                on = true;
                age = 0;
                move = UltimateMove.of(ClientUltimate.path());
                how = Component.translatable("message.ascension_combat.ultimate.aim", key.getTranslatedKeyMessage(), mc.options.keyUse.getTranslatedKeyMessage());
            }
        } else {
            if (!spent) {
                use();
            }
            held = -1;
        }
        if (on) {
            if (!ClientUltimate.isReady()) {
                letBe();
                return;
            }
            age++;
            look(mc, mc.level, player);
        }
    }

    private static void use() {
        if (!on || !move.isPlaced()) {
            PacketDistributor.sendToServer(UseUltimatePayload.AT_ONCE);
        } else {
            PacketDistributor.sendToServer(new UseUltimatePayload(locked, Optional.of(spot)));
        }
        waiting = on ? WAITS : 0;
        on = false;
        spent = true;
    }

    private static void letBe() {
        on = false;
        spent = true;
    }

    /** What the keys do now, under the middle of the screen: where the game writes such things our own bars may be. */
    private static void write(RenderGuiEvent.Post event) {
        if (on && !Minecraft.getInstance().options.hideGui) {
            GuiGraphics screen = event.getGuiGraphics();
            screen.drawCenteredString(Minecraft.getInstance().font, how, screen.guiWidth() / 2, Math.round(screen.guiHeight() * 0.70f), 0xFFF2E6CC);
        }
    }

    /** Right-click lets it be, and does nothing else; a left click does not strike while one aims. */
    private static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        if (on && event.isUseItem()) {
            letBe();
            swallowUse = true;
        } else if (!on && !(swallowUse && event.isUseItem())) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(false);
    }

    /** Escape lets it be instead of opening the menu. Any other screen, or the game losing the keyboard, lets it be too, and never uses it. */
    private static void onScreen(ScreenEvent.Opening event) {
        if (on) {
            letBe();
            if (event.getNewScreen() instanceof PauseScreen && Minecraft.getInstance().isWindowActive()) {
                event.setCanceled(true);
            }
        }
    }

    // --- where it would land ---

    private static void look(Minecraft mc, ClientLevel level, LocalPlayer player) {
        hit.clear();
        locked = -1;
        double sight = UltimateMove.SIGHT;
        if (!move.isPlaced()) {
            spot = player.position();
        } else {
            Camera camera = mc.gameRenderer.getMainCamera();
            Vec3 eye = camera.isInitialized() && camera.getPosition().distanceToSqr(player.getEyePosition()) < 64.0 ? camera.getPosition() : player.getEyePosition();
            Vec3 way = player.getViewVector(1.0f);
            spot = onGround(level, player, eye, way, sight);
            double nearest = Double.MAX_VALUE;
            double wall = spot.distanceTo(eye) + 1.5;
            for (Entity entity : level.entitiesForRendering()) {
                if (entity instanceof LivingEntity foe && RuneTargets.isFoe(player, foe) && foe.distanceToSqr(player) < sight * sight) {
                    Optional<Vec3> at = foe.getBoundingBox().inflate(0.3).clip(eye, eye.add(way.scale(sight + 6.0)));
                    if (at.isPresent() && at.get().distanceTo(eye) < Math.min(nearest, wall) && player.hasLineOfSight(foe)) {
                        nearest = at.get().distanceTo(eye);
                        locked = foe.getId();
                        spot = foe.position();
                    }
                }
            }
        }
        List<LivingEntity> foes = new ArrayList<>();
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof LivingEntity foe && RuneTargets.isFoe(player, foe) && Math.sqrt(foe.getBoundingBox().distanceToSqr(spot)) <= move.reach) {
                foes.add(foe);
            }
        }
        if (move == UltimateMove.NOBODY_SAW) {
            foes.sort(Comparator.comparingDouble(player::distanceToSqr));
            foes = foes.subList(0, Math.min(5, foes.size()));
        }
        foes.forEach(foe -> hit.add(foe.getId()));
        if (ground == null || ground.middle.distanceToSqr(spot) > 0.01) {
            ground = new Ground(level, spot, move.reach + 1.0);
        }
    }

    /** What the middle of the screen looks at, brought down to the ground and within reach. */
    private static Vec3 onGround(ClientLevel level, LocalPlayer player, Vec3 eye, Vec3 way, double sight) {
        Vec3 end = eye.add(way.scale(sight + 6.0));
        Sight seen = Sight.along(level, eye, end, ClipContext.Block.COLLIDER, player);
        Vec3 at;
        if (seen.block() == null) {
            // The sky: the level the player stands on.
            double down = way.y < -0.03 ? (player.getY() - eye.y) / way.y : sight;
            at = eye.add(way.scale(Math.min(down, sight)));
        } else {
            at = eye.lerp(end, seen.share());
        }
        Vec3 from = player.position();
        Vec3 out = new Vec3(at.x - from.x, 0.0, at.z - from.z);
        double most = sight - 1.0;
        if (out.length() > most) {
            at = new Vec3(from.x, at.y, from.z).add(out.normalize().scale(most));
        }
        if (seen.ship()) {
            // Down along what was met, if that was a ship's wall.
            Vec3 before = at.subtract(way.scale(0.15));
            Sight down = Sight.along(level, before, before.add(0.0, -6.0, 0.0), ClipContext.Block.COLLIDER, player);
            return down.block() == null ? at : before.add(0.0, -6.0 * down.share(), 0.0);
        }
        double top = Ground.top(level, new net.minecraft.core.BlockPos.MutableBlockPos(), Mth.floor(at.x), at.y + 0.05, Mth.floor(at.z));
        return new Vec3(at.x, Double.isNaN(top) || Math.abs(top - at.y) > 4.0 ? seen.block() == null ? from.y : at.y : top, at.z);
    }

    // --- shown ---

    static void render(ClientLevel level, PoseStack.Pose pose, MultiBufferSource buffers, Camera camera, float partial) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (!on || ground == null || player == null || ClientUltimate.path() == null) {
            return;
        }
        RunePath path = ClientUltimate.path();
        Vec3 eye = camera.getPosition();
        float seen = Show.smooth(Show.ramp(age + partial, 0.0f, 5.0f));
        boolean any = !hit.isEmpty();
        float strong = seen * (any ? 0.85f + 0.15f * Mth.sin((age + partial) * 0.35f) : 0.30f);
        int colour = any ? RuneKit.ramp(path, 2) & 0xFFFFFF : 0x9AA0AC;
        float reach = (float) move.reach;
        ground.shade(buffers, pose, eye, Lights.MARK_SHADE, reach / 0.95f, 0.55f * seen);
        ground.lay(buffers, pose, eye, Lights.RING, reach / 0.95f, 0.0f, Lights.faint(colour, strong));
        // Tall grass hides what lies on the ground: a low wall of light stands on the edge of it.
        Lights.curtain(buffers, pose, new Vec3(spot.x - eye.x, spot.y - eye.y, spot.z - eye.z), reach, 1.15f, (age + partial) * 0.006f, Lights.faint(colour, 0.75f * strong));
        if (move.isPlaced()) {
            ground.lay(buffers, pose, eye, move == UltimateMove.LAST_WORD ? Lights.FORGE_MARK : Lights.CHART_MARK, reach, (age + partial) * 0.01f, Lights.faint(colour, 0.45f * strong));
        }
        for (int id : hit) {
            if (level.getEntity(id) instanceof LivingEntity foe) {
                Vec3 foot = foe.getPosition(partial).subtract(eye).add(0.0, 0.07, 0.0);
                double wide = foe.getBbWidth() * 0.75 + 0.15;
                Lights.sheet(buffers, pose, Lights.RING, foot, new Vec3(wide, 0.0, 0.0), new Vec3(0.0, 0.0, wide), Lights.faint(0xFF5038, seen));
                Lights.facing(buffers, pose, camera, Lights.STAR, foot.add(0.0, foe.getBbHeight() + 0.45, 0.0), 0.28f, 0.0f, Lights.faint(0xFF7050, seen));
            }
        }
    }
}
