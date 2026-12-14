package com.ascension.soundtrack.client;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.warden.Warden;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * Whether a Warden is near enough for its boss music (ADR-0034).
 *
 * <p>Event-driven, with no world scan (ADR-0007): the ids of Wardens are kept as they join and leave the
 * client level, as plain ints, never the entities. A lookup resolves the few ids there are; one whose entity
 * is gone, or is no longer a Warden (ids are reused across levels), is dropped. Emptied on logout and
 * when the client level unloads (a change of dimension).
 *
 * <p>Hysteresis: the music starts inside {@code start_distance} and stops only outside {@code stop_distance},
 * so circling the Warden at the edge does not flick it on and off.
 */
public final class WardenWatch {

    private static final Set<Integer> WARDEN_IDS = new HashSet<>();
    private static boolean fighting;

    private WardenWatch() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(WardenWatch::onJoin);
        gameBus.addListener(WardenWatch::onLeave);
        gameBus.addListener(WardenWatch::onLogout);
        gameBus.addListener(WardenWatch::onLevelUnload);
    }

    private static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof Warden) {
            WARDEN_IDS.add(event.getEntity().getId());
        }
    }

    private static void onLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof Warden) {
            WARDEN_IDS.remove(event.getEntity().getId());
        }
    }

    private static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
    }

    /** A change of dimension replaces the client level; the new level's Wardens join it afresh. */
    private static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            clear();
        }
    }

    private static void clear() {
        WARDEN_IDS.clear();
        fighting = false;
    }

    /** Whether the Warden's music should be playing now. Called once a tick, from music selection. */
    static boolean fighting(double startDistance, double stopDistance) {
        Minecraft minecraft = Minecraft.getInstance();
        if (WARDEN_IDS.isEmpty() || minecraft.level == null || minecraft.player == null) {
            fighting = false;
            return false;
        }
        double nearest = Double.MAX_VALUE;
        Iterator<Integer> ids = WARDEN_IDS.iterator();
        while (ids.hasNext()) {
            Entity entity = minecraft.level.getEntity(ids.next());
            if (!(entity instanceof Warden warden) || entity.isRemoved()) {
                ids.remove();
                continue;
            }
            if (!warden.isAlive()) {
                continue; // dying: the fight is won, though the body lingers a second
            }
            nearest = Math.min(nearest, entity.distanceToSqr(minecraft.player));
        }
        double limit = fighting ? stopDistance : startDistance;
        fighting = nearest <= limit * limit;
        return fighting;
    }
}
