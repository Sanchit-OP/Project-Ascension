package com.ascension.combat.client.ultimate;

import com.ascension.combat.internal.CombatClientConfig;
import com.ascension.combat.client.spectacle.SpectacleClient;
import com.ascension.combat.client.weapon.WeaponShape;
import com.ascension.combat.internal.net.SpectaclePayload;
import com.ascension.combat.internal.spectacle.SpectacleContent;
import com.ascension.combat.internal.ultimate.UltimateMove;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * The ultimates that can be seen now (docs/progression/combat-spectacle.md section 4). The server says that one began and, for Nobody Saw, when each cut
 * comes; everything between runs on this client's own clock. At most six at once, all dropped with the level.
 */
public final class UltimateView {

    private static final int MOST = 6;
    private static final double SEEN_FROM_SQR = 96.0 * 96.0;

    private static final List<Show> SHOWS = new ArrayList<>();

    private UltimateView() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(UltimateView::moveCamera);
        gameBus.addListener(UltimateView::hidePlayer);
        gameBus.addListener(UltimateView::hideHand);
        gameBus.addListener(UltimateView::moveMob);
        gameBus.addListener(EventPriority.LOWEST, UltimateView::leanIn);
        ClientFinisher.register(gameBus);
    }

    public static boolean isEmpty() {
        return SHOWS.isEmpty() && ClientFinisher.isEmpty();
    }

    public static void clear() {
        SHOWS.clear();
        ClientFinisher.clear();
    }

    public static void begin(ClientLevel level, SpectaclePayload cue) {
        Minecraft mc = Minecraft.getInstance();
        Entity caster = level.getEntity(cue.subjectId());
        UltimateMove[] moves = UltimateMove.values();
        if (caster == null || cue.count() < 0 || cue.count() >= moves.length) {
            return;
        }
        end(cue.subjectId());
        if (SHOWS.size() >= MOST) {
            SHOWS.removeFirst().end(level);
        }
        UltimateMove move = moves[cue.count()];
        ItemStack held = caster instanceof LivingEntity living ? living.getMainHandItem() : ItemStack.EMPTY;
        WeaponShape shape = WeaponShape.of(held.isEmpty() ? new ItemStack(Items.IRON_SWORD) : held, move == UltimateMove.NOBODY_SAW || move == UltimateMove.HOLD_HERE);
        boolean mine = caster == mc.player;
        float amount = mine ? 1.0f : CombatClientConfig.INSTANCE.otherPlayersEffects.get().floatValue();
        SHOWS.add(switch (move) {
            case LAST_WORD -> new LastWord(cue.subjectId(), cue.otherId(), mine, amount, shape, caster.position(), cue.position(), cue.direction());
            case NOBODY_SAW -> new NobodySaw(cue.subjectId(), cue.otherId(), mine, amount, shape, caster.position(), cue.position(), cue.direction());
            case FALLING_SKY -> new FallingSky(cue.subjectId(), cue.otherId(), mine, amount, shape, caster.position(), cue.position(), cue.direction());
            case HOLD_HERE -> new HoldHere(cue.subjectId(), cue.otherId(), mine, amount, shape, caster.position(), cue.position(), cue.direction());
        });
    }

    /** A mob can be finished by this player. */
    public static void finishable(ClientLevel level, SpectaclePayload cue) {
        ClientFinisher.mark(level, cue);
    }

    public static void finish(ClientLevel level, SpectaclePayload cue) {
        Minecraft mc = Minecraft.getInstance();
        Entity mob = level.getEntity(cue.subjectId());
        Entity by = level.getEntity(cue.otherId());
        boolean mine = by != null && by == mc.player;
        ClientFinisher.taken(cue.subjectId(), mine);
        if (mob == null || by == null) {
            return;
        }
        end(cue.otherId());
        if (SHOWS.size() >= MOST) {
            SHOWS.removeFirst().end(level);
        }
        ItemStack held = by instanceof LivingEntity living ? living.getMainHandItem() : ItemStack.EMPTY;
        float amount = mine ? 1.0f : CombatClientConfig.INSTANCE.otherPlayersEffects.get().floatValue();
        SHOWS.add(new FinishShow(cue.otherId(), mob, mine, amount, WeaponShape.of(held.isEmpty() ? new ItemStack(Items.IRON_SWORD) : held, true), by.position(), cue.direction(),
                cue.count(), Math.round(cue.strength())));
    }

    public static void cut(ClientLevel level, SpectaclePayload cue) {
        Entity foe = level.getEntity(cue.subjectId());
        if (foe != null) {
            SHOWS.stream().filter(show -> show.caster == cue.otherId()).forEach(show -> show.cut(foe, cue.count()));
        }
    }

    public static void end(int caster) {
        ClientLevel level = Minecraft.getInstance().level;
        SHOWS.removeIf(show -> {
            if (show.caster == caster && level != null) {
                show.end(level);
            }
            return show.caster == caster;
        });
    }

    public static void tick(ClientLevel level) {
        if (ClientUltimate.tick() && Minecraft.getInstance().player != null) {
            Minecraft.getInstance().player.playSound(SpectacleContent.ULTIMATE_READY.get(), 0.5f, 1.0f);
        }
        ClientFinisher.tick(level);
        if (SHOWS.isEmpty()) {
            return;
        }
        SHOWS.removeIf(show -> {
            if (++show.age <= show.length()) {
                return false;
            }
            show.end(level);
            return true;
        });
        for (Show show : SHOWS) {
            show.sparks.tick();
            show.tick(level);
        }
    }

    public static void render(ClientLevel level, PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, float partial) {
        if (isEmpty()) {
            return;
        }
        Vec3 eye = camera.getPosition();
        com.ascension.combat.client.dev.Meter.piece("ultimate", buffers);
        ClientFinisher.render(level, pose.last(), buffers, camera, partial);
        for (Show show : SHOWS) {
            if (show.centre.distanceToSqr(eye) < SEEN_FROM_SQR) {
                show.draw(new Show.Frame(level, pose.last(), buffers, camera, eye, partial, show.age + partial));
            }
        }
        buffers.endBatch();
        com.ascension.combat.client.dev.Meter.piece(null, buffers);
    }

    private static boolean isGone(int id) {
        for (Show show : SHOWS) {
            if (show.caster == id && show instanceof NobodySaw saw && saw.isGone()) {
                return true;
            }
        }
        return false;
    }

    /** A mob that is being unmade hangs above the ground, and is gone once it has come apart. */
    private static void moveMob(RenderLivingEvent.Pre<?, ?> event) {
        for (Show show : SHOWS) {
            if (show instanceof FinishShow finish) {
                int id = event.getEntity().getId();
                if (finish.hides(id)) {
                    event.setCanceled(true);
                } else if (finish.lifts(id)) {
                    event.getPoseStack().translate(0.0, finish.lift(event.getPartialTick()), 0.0);
                }
            }
        }
    }

    private static void hidePlayer(RenderPlayerEvent.Pre event) {
        if (!SHOWS.isEmpty() && isGone(event.getEntity().getId())) {
            event.setCanceled(true);
        }
    }

    private static void hideHand(RenderHandEvent event) {
        if (!SHOWS.isEmpty() && Minecraft.getInstance().player != null && isGone(Minecraft.getInstance().player.getId())) {
            event.setCanceled(true);
        }
    }

    /** Standing still by force would zoom the view to half, since the game takes it for a great slowness. While finishing it only leans in a little. */
    private static void leanIn(ComputeFovModifierEvent event) {
        for (Show show : SHOWS) {
            if (show.mine && show instanceof FinishShow finish && finish.holds()) {
                float setting = Minecraft.getInstance().options.fovEffectScale().get().floatValue() * CombatClientConfig.INSTANCE.cameraMotion.get().floatValue();
                event.setNewFovModifier(1.0f - 0.12f * setting);
            }
        }
    }

    /** Only for your own, never more than two degrees, and as much as the slider lets it. */
    private static void moveCamera(ViewportEvent.ComputeCameraAngles event) {
        for (Show show : SHOWS) {
            if (show.mine) {
                float kick = Mth.clamp(show.kick(show.age + (float) event.getPartialTick()), -2.0f, 2.0f);
                event.setPitch(event.getPitch() + kick * CombatClientConfig.INSTANCE.cameraMotion.get().floatValue());
            }
        }
    }
}
