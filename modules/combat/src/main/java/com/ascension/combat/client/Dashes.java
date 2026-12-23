package com.ascension.combat.client;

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
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The client half of a dash ({@link Dash}). The dasher's own client carries them along, a share of the way each tick, by the game's own way of moving a
 * body: so walls and steps too high to walk up stop it, stairs and slabs do not, and a sneaking player still stops at an edge. The fall they were in is held
 * for those five ticks and then goes on; what they have already fallen still counts, so a dash saves nobody from the ground. On an elytra it is carried out
 * on top of the glide, which keeps its speed.
 *
 * <p>Every client draws the trail, along the way the dasher really went: from where they were seen a tick ago to where they are seen now.
 *
 * <p>Holds ids, places and numbers, never a player (ADR-0007), and nothing once the last trail is out.
 */
public final class Dashes {

    /** How long a trail follows somebody: other players' places arrive late and are smoothed over a few ticks. */
    private static final int TRAIL_TICKS = Dash.TICKS + 5;
    private static final double SEEN_TO = 64.0;
    /** The pull that keeps a walker on the ground; without it they would count as in the air, and stop at every slab. */
    private static final double GROUND_PULL = -0.0784;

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
    private static float rush;

    private Dashes() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(Dashes::beforePlayerTick);
        bus.addListener(Dashes::onClientTick);
        bus.addListener(Dashes::widenView);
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
        if (dasher != null) {
            TRAILS.put(dash.playerId(), new Trail(dash.trail(), dasher.position()));
        }
        if (dash.playerId() == mc.player.getId()) {
            tick = 0;
            yaw = dash.yaw();
            blocks = dash.blocks();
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
        player.move(MoverType.SELF, way.scale(step));
        player.setOnGround(stood);
        tick++;
        // How far it got along its own way: sliding along a wall is not getting there.
        double got = player.position().subtract(before).dot(way);
        if (got < step * 0.25) {
            stop();
        } else if (tick >= Dash.TICKS) {
            stop();
            if (!gliding) {
                player.setDeltaMovement(way.x * 0.2, player.getDeltaMovement().y, way.z * 0.2); // runs out, and does not stop dead
            }
        }
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        rush = Mth.clamp(rush + (tick >= 0 ? 0.35f : -0.16f), 0.0f, 1.0f);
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

    /** The view widens a little while it lasts, by the game's own setting for that and by ours for moving cameras. */
    private static void widenView(ComputeFovModifierEvent event) {
        if (rush > 0.0f) {
            float setting = Minecraft.getInstance().options.fovEffectScale().get().floatValue() * CombatClientConfig.INSTANCE.cameraMotion.get().floatValue();
            event.setNewFovModifier(event.getNewFovModifier() * (1.0f + 0.12f * rush * setting));
        }
    }
}
