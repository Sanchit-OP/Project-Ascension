package com.ascension.combat.client;

import com.ascension.combat.client.spectacle.DashRush;
import com.ascension.combat.internal.CombatClientConfig;
import com.ascension.combat.internal.mechanics.Dash;
import com.ascension.combat.internal.net.DashPayload;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The client half of a dash ({@link Dash}). The dasher's own client carries them along, a share of the way each tick, by the game's own way of moving a
 * body: so walls and steps too high to walk up stop it, stairs and slabs do not, and a sneaking player still stops at an edge. The fall they were in is held
 * for those five ticks and then goes on; what they have already fallen still counts, so a dash saves nobody from the ground. On an elytra it is carried out
 * on top of the glide, which keeps its speed.
 *
 * <p>Every client draws the trail, along the way the dasher really went: from where they were seen a tick ago to where they are seen now. The dasher's
 * own eyes are ahead of it, so for them {@link DashRush} draws the way still to go.
 *
 * <p>Holds ids, places and numbers, never a player (ADR-0007), and nothing once the last trail is out.
 */
public final class Dashes {

    /** How long a trail follows somebody: other players' places arrive late and are smoothed over a few ticks. */
    private static final int TRAIL_TICKS = Dash.TICKS + 5;
    private static final double SEEN_TO = 64.0;
    /** The pull that keeps a walker on the ground; without it they would count as in the air, and stop at every slab. */
    private static final double GROUND_PULL = -0.0784;
    /** Blocks a tick: how fast a dash ends for somebody who was standing, and the most of a run it hands back. */
    private static final double RUN_OUT = 0.2;
    private static final double MOST_KEPT = 0.6;
    /** How much wider the view gets, at the most: a little more than sprinting does. */
    private static final float WIDER = 0.18f;

    private static final class Trail {
        private final DashPayload.Trail kind;
        private int left = TRAIL_TICKS;
        private Vec3 last;

        private Trail(DashPayload.Trail kind, Vec3 last) {
            this.kind = kind;
            this.last = last;
        }
    }

    private static final Map<Integer, Trail> TRAILS = new HashMap<>();
    /** The own dash: which tick of it comes next, or -1 for none. */
    private static int tick = -1;
    private static float yaw;
    private static float blocks;
    /** How fast they were already going that way when it began, in blocks a tick. */
    private static double kept;
    private static float rush;

    private Dashes() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(Dashes::beforePlayerTick);
        bus.addListener(Dashes::onClientTick);
        bus.addListener(Dashes::widenView);
        bus.addListener(EventPriority.HIGHEST, false, RenderLivingEvent.Pre.class, Dashes::notFromInside); // before anything is set up for a statue
        bus.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> clear());
        bus.addListener((LevelEvent.Unload event) -> {
            if (event.getLevel().isClientSide()) {
                clear();
            }
        });
    }

    private static void clear() {
        TRAILS.clear();
        stop();
    }

    /** Ends the own dash where it is. */
    public static void stop() {
        tick = -1;
    }

    public static void begin(DashPayload dash) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        Entity dasher = mc.level.getEntity(dash.playerId());
        if (dasher != null && dash.trail() != DashPayload.Trail.NONE) {
            TRAILS.put(dash.playerId(), new Trail(dash.trail(), dasher.position()));
        }
        if (dash.playerId() == mc.player.getId()) {
            tick = 0;
            yaw = dash.yaw();
            blocks = dash.blocks();
            kept = Mth.clamp(mc.player.getDeltaMovement().dot(Vec3.directionFromRotation(0.0f, yaw)), RUN_OUT, MOST_KEPT);
        }
    }

    private static void beforePlayerTick(PlayerTickEvent.Pre event) {
        if (tick < 0 || !(event.getEntity() instanceof LocalPlayer player) || player != Minecraft.getInstance().player) {
            return;
        }
        if (!player.isAlive() || player.isPassenger() || player.isSpectator()) {
            stop();
            return;
        }
        Vec3 way = Vec3.directionFromRotation(0.0f, yaw);
        double step = blocks * Dash.share(tick);
        Vec3 before = player.position();
        boolean gliding = player.isFallFlying();
        if (!gliding) {
            player.setDeltaMovement(0.0, player.onGround() ? GROUND_PULL : 0.0, 0.0);
        }
        boolean stood = player.onGround();
        float walked = player.walkDist;
        float paced = player.moveDist;
        player.move(MoverType.SELF, way.scale(step));
        player.setOnGround(stood);
        // No strides are taken: counted as walked, a block and a half in one tick shook the view up and down with every tick and ran five footsteps together.
        player.walkDist = walked;
        player.moveDist = paced;
        tick++;
        // How far it got along its own way: sliding along a wall is not getting there.
        double got = player.position().subtract(before).dot(way);
        if (got < step * 0.25) {
            stop();
        } else if (tick >= Dash.TICKS) {
            stop();
            if (!gliding) {
                player.setDeltaMovement(way.x * kept, player.getDeltaMovement().y, way.z * kept); // runs out into the run it came from, and does not stop dead
            }
        }
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        rush = tick >= 0 ? 1.0f : Math.max(0.0f, rush - 0.16f); // the game itself eases the view into it
        ClientLevel level = Minecraft.getInstance().level;
        if (TRAILS.isEmpty() || level == null || Minecraft.getInstance().isPaused()) {
            return;
        }
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        for (Iterator<Map.Entry<Integer, Trail>> it = TRAILS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Trail> entry = it.next();
            Trail trail = entry.getValue();
            Entity dasher = level.getEntity(entry.getKey());
            if (dasher == null || trail.left-- <= 0) {
                it.remove();
                continue;
            }
            Vec3 now = dasher.position();
            if (now.distanceToSqr(eye) < SEEN_TO * SEEN_TO) {
                boolean own = dasher == Minecraft.getInstance().player;
                draw(level, trail, now, dasher.getBbHeight(), own ? 1.0f : CombatClientConfig.INSTANCE.otherPlayersEffects.get().floatValue());
                if (own && tick > 0 && Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
                    DashRush.stream(trail.kind, now, dasher.getBbHeight(), Vec3.directionFromRotation(0.0f, yaw), blocks * Dash.share(tick), level.random);
                }
            }
            trail.last = now;
        }
    }

    private static void draw(ClientLevel level, Trail trail, Vec3 now, float height, float amount) {
        Vec3 gone = now.subtract(trail.last);
        double length = gone.length();
        if (length < 0.3 || length > 12.0) {
            return; // walking on, or taken somewhere else
        }
        RandomSource random = level.random;
        int count = Math.round((float) length * (trail.kind == DashPayload.Trail.FIRE ? 7.0f : 5.0f) * amount);
        Vec3 back = gone.scale(-0.06 / length);
        for (int i = 0; i < count; i++) {
            Vec3 at = trail.last.add(gone.scale(random.nextDouble()));
            double aside = (random.nextDouble() - 0.5) * 0.5;
            double x = at.x + aside * gone.z / length;
            double z = at.z - aside * gone.x / length;
            if (trail.kind == DashPayload.Trail.FIRE) {
                boolean flame = random.nextInt(3) != 0;
                level.addParticle(flame ? ParticleTypes.FLAME : ParticleTypes.SMOKE, x, at.y + 0.1 + 0.75 * random.nextDouble(), z, back.x, 0.01, back.z);
            } else {
                level.addParticle(ParticleTypes.CLOUD, x, at.y + height * (0.1 + 0.8 * random.nextDouble()), z, back.x, 0.0, back.z);
            }
        }
    }

    /** A dash goes through a mob, as walking does; this quickly, all one would see of it is the red inside of its head, right before the eyes. */
    private static void notFromInside(RenderLivingEvent.Pre<?, ?> event) {
        Minecraft mc = Minecraft.getInstance();
        if (rush > 0.0f && event.getEntity() != mc.player && mc.options.getCameraType().isFirstPerson()
                && event.getEntity().getBoundingBox().inflate(0.2).contains(mc.gameRenderer.getMainCamera().getPosition())) {
            event.setCanceled(true);
        }
    }

    /** The view widens while it lasts, by the game's own setting for that and by ours for moving cameras. */
    private static void widenView(ComputeFovModifierEvent event) {
        if (rush > 0.0f) {
            float setting = Minecraft.getInstance().options.fovEffectScale().get().floatValue() * CombatClientConfig.INSTANCE.cameraMotion.get().floatValue();
            event.setNewFovModifier(event.getNewFovModifier() * (1.0f + WIDER * rush * setting));
        }
    }
}
