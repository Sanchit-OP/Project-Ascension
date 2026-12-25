package com.ascension.combat.client.ultimate;

import com.ascension.combat.client.body.Bodies;
import com.ascension.combat.internal.CombatClientConfig;
import com.ascension.combat.client.spectacle.SpectacleClient;
import com.ascension.combat.client.spectacle.Likeness;
import com.ascension.combat.client.weapon.WeaponShape;
import com.ascension.combat.internal.net.SpectaclePayload;
import com.ascension.combat.internal.finisher.FinishStyle;
import com.ascension.combat.internal.spectacle.SpectacleContent;
import com.ascension.combat.internal.ultimate.UltimateMove;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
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
import org.jetbrains.annotations.Nullable;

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
        gameBus.addListener(EventPriority.LOWEST, UltimateView::moveCamera); // after UltimateCamera, which says where to look
        gameBus.addListener(UltimateView::hidePlayer);
        gameBus.addListener(UltimateView::hideHand);
        gameBus.addListener(UltimateView::moveMob);
        gameBus.addListener(EventPriority.LOWEST, UltimateView::leanIn);
        UltimateCamera.register(gameBus);
        Aiming.register(gameBus);
        ClientFinisher.register(gameBus);
    }

    public static boolean isEmpty() {
        return SHOWS.isEmpty() && ClientFinisher.isEmpty() && Blood.isEmpty() && QuietEnd.isEmpty() && !Aiming.isOn();
    }

    /** Whether anybody's move is on this screen now; not what lies about after one. */
    public static boolean isPlaying() {
        return !SHOWS.isEmpty();
    }

    public static void clear() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) { // the game hands a player's looks on to their body in the next world, and one who had vanished would stay so
            SHOWS.forEach(show -> show.end(level));
        }
        SHOWS.clear();
        ClientFinisher.clear();
        Blood.clear();
        QuietEnd.clear();
        Aiming.clear();
        UltimateCamera.clear();
    }

    /** What this client's own player is in the middle of, or null. */
    static @Nullable Show own() {
        for (Show show : SHOWS) {
            if (show.mine) {
                return show;
            }
        }
        return null;
    }

    /** What a player's body does at this moment in one of these, or null. */
    public static Bodies.@Nullable Act act(int player, float partial) {
        for (Show show : SHOWS) {
            if (show.caster == player && show.motion() != null) {
                ClientLevel level = Minecraft.getInstance().level;
                if (level == null || !(level.getEntity(player) instanceof LivingEntity body)) {
                    return null;
                }
                float faces = Mth.rotLerp(partial, body.yBodyRotO, body.yBodyRot);
                return show.act(show.age + partial, Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-show.facing().x, show.facing().z)) - faces));
            }
        }
        return null;
    }

    private static void add(Show show, Entity caster, ItemStack held) {
        show.leftHanded = caster instanceof Player player && player.getMainArm() == HumanoidArm.LEFT;
        if (show.motion() != null && !held.isEmpty()) {
            show.grip = Mth.clamp(WeaponShape.reach(held), 0.5f, 2.4f);
        }
        show.step(Minecraft.getInstance().level);
        SHOWS.add(show);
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
        // An ultimate is rare, and whoever stands near is to feel it: more of it than of anything else others do.
        float amount = mine ? 1.0f : Math.min(1.0f, 1.5f * CombatClientConfig.INSTANCE.otherPlayersEffects.get().floatValue());
        add(switch (move) {
            case LAST_WORD -> new LastWord(cue.subjectId(), cue.otherId(), mine, amount, shape, caster.position(), cue.position(), cue.direction());
            case NOBODY_SAW -> new NobodySaw(cue.subjectId(), cue.otherId(), mine, amount, shape, caster.position(), cue.position(), cue.direction());
            case FALLING_SKY -> new FallingSky(cue.subjectId(), cue.otherId(), mine, amount, shape, caster.position(), cue.position(), cue.direction());
            case HOLD_HERE -> new HoldHere(cue.subjectId(), cue.otherId(), mine, amount, shape, caster.position(), cue.position(), cue.direction());
        }, caster, held);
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
        WeaponShape shape = WeaponShape.of(held.isEmpty() ? new ItemStack(Items.IRON_SWORD) : held, true);
        FinishStyle style = FinishStyle.of(cue.count());
        int path = Math.round(cue.strength());
        add(switch (style) {
            case SWORD, UNMAKE -> new FinishShow(cue.otherId(), mob, mine, amount, shape, by.position(), cue.direction(), style, path);
            case HEADSMAN -> new Headsman(cue.otherId(), mob, mine, amount, shape, held, by.position(), cue.direction(), path);
            case NAIL -> new Nail(cue.otherId(), mob, mine, amount, shape, held, by.position(), cue.direction(), path);
            case WITHOUT_LOOKING -> new WithoutLooking(cue.otherId(), mob, mine, amount, shape, held, by.position(), cue.direction(), path);
            case PINNED -> new Pinned(cue.otherId(), mob, mine, amount, shape, held, by.position(), cue.direction(), path);
            case THREE_STEPS -> new ThreeSteps(cue.otherId(), mob, mine, amount, shape, held, by.position(), cue.direction(), path);
        }, by, held);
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
        UltimateCamera.tick();
        Blood.tick(level);
        QuietEnd.tick(level);
        if (SHOWS.isEmpty()) {
            return;
        }
        SHOWS.removeIf(show -> {
            // Whoever does it may leave, or go to another world: of that nobody is told who stays behind.
            if (++show.age <= show.length() && level.getEntity(show.caster) != null) {
                return false;
            }
            show.end(level);
            return true;
        });
        for (Show show : SHOWS) {
            show.step(level);
            show.sparks.tick();
            show.tick(level);
            show.fells(level);
        }
    }

    public static void render(ClientLevel level, PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, float partial) {
        if (isEmpty()) {
            return;
        }
        Vec3 eye = camera.getPosition();
        com.ascension.combat.client.dev.Meter.piece("ultimate", buffers);
        ClientFinisher.render(level, pose.last(), buffers, camera, partial);
        Aiming.render(level, pose.last(), buffers, camera, partial);
        Show.Frame now = new Show.Frame(level, pose.last(), buffers, camera, eye, partial, 0.0f);
        Blood.draw(now);
        QuietEnd.draw(now);
        for (Show show : SHOWS) {
            if (show.centre.distanceToSqr(eye) < SEEN_FROM_SQR) {
                show.draw(new Show.Frame(level, pose.last(), buffers, camera, eye, partial, show.age + partial));
            }
        }
        buffers.endBatch();
        com.ascension.combat.client.dev.Meter.piece(null, buffers);
    }

    private static boolean isGone(int id, float partial) {
        for (Show show : SHOWS) {
            if (show.caster == id && show instanceof NobodySaw saw && saw.isGone(show.age + partial)) {
                return true;
            }
        }
        return false;
    }

    /** A mob that is being unmade hangs above the ground; one whose body is a finisher's own to draw is not drawn here; one under Last Word is pressed towards the ground. */
    private static void moveMob(RenderLivingEvent.Pre<?, ?> event) {
        if (Likeness.isTaking()) {
            return;
        }
        float depth = QuietEnd.depth(event.getEntity(), event.getPartialTick());
        if (depth > 0.0f) {
            event.getPoseStack().translate(0.0, -depth, 0.0);
        }
        for (Show show : SHOWS) {
            if (show instanceof LastWord word) {
                float down = word.presses(event.getEntity().getId(), event.getPartialTick());
                if (down > 0.0f) {
                    event.getPoseStack().scale(1.0f + 0.09f * down, 1.0f - 0.17f * down, 1.0f + 0.09f * down);
                }
            }
            if (show.hides(event.getEntity().getId(), event.getPartialTick())) {
                event.setCanceled(true);
                if (show instanceof ByHand byHand) {
                    byHand.veil(event.getEntity());
                }
            } else if (show instanceof FinishShow finish && finish.lifts(event.getEntity().getId())) {
                event.getPoseStack().translate(0.0, finish.lift(event.getPartialTick()), 0.0);
            }
        }
    }

    private static void hidePlayer(RenderPlayerEvent.Pre event) {
        if (!SHOWS.isEmpty() && !Likeness.isTaking() && isGone(event.getEntity().getId(), event.getPartialTick())) {
            event.setCanceled(true);
        }
    }

    private static void hideHand(RenderHandEvent event) {
        if (!SHOWS.isEmpty() && Minecraft.getInstance().player != null && isGone(Minecraft.getInstance().player.getId(), event.getPartialTick())) {
            event.setCanceled(true);
        }
    }

    /** Standing still by force would zoom the view to half, since the game takes it for a great slowness. Unmaking from afar only leans in a little. */
    private static void leanIn(ComputeFovModifierEvent event) {
        Show show = own();
        if (show != null && show.holds()) {
            float setting = Minecraft.getInstance().options.fovEffectScale().get().floatValue() * CombatClientConfig.INSTANCE.cameraMotion.get().floatValue();
            event.setNewFovModifier(show.hasShot() ? 1.0f : 1.0f - 0.12f * setting);
        }
    }

    /** Your own, as much as the slider lets it; and of others only an ultimate that is allowed more than a nudge, near by, and half as much. */
    private static void moveCamera(ViewportEvent.ComputeCameraAngles event) {
        float setting = CombatClientConfig.INSTANCE.cameraMotion.get().floatValue();
        LocalPlayer player = Minecraft.getInstance().player;
        if (setting <= 0.0f || player == null) {
            return;
        }
        for (Show show : SHOWS) {
            float most = show.mostKick();
            float share = show.mine ? 1.0f : most <= 2.0f ? 0.0f : 0.5f * (1.0f - Show.ramp((float) player.position().distanceTo(show.centre), 4.0f, 16.0f));
            if (share > 0.0f) {
                float kick = Mth.clamp(show.kick(show.age + (float) event.getPartialTick()), -most, most) * share * setting;
                event.setPitch(event.getPitch() + kick);
                event.setRoll(event.getRoll() + 0.25f * kick);
            }
        }
    }
}
