package com.ascension.compat.sable.internal;

import com.ascension.core.api.journal.Journal;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Sits a ship's riders down again in the seat they had, after the ship has changed worlds or after they were away.
 *
 * <p>Both stand a rider up: a seat's entity cannot go to another world with its rider, and Sable takes the seat out of the saved data of whoever
 * logs in aboard a ship. So the seat is remembered by its place in the ship ({@link Seat}), and asked for here.
 *
 * <p>Tried at once, then every tick, because the ship may not be there yet (a login after it was put away, a crossing that went ahead unseen), and
 * kept until their client has answered from the new world: until then nobody can have stood up on purpose, afterwards it is up to them.
 *
 * <p>Ids and numbers only, for the few seconds this takes (ADR-0007).
 */
public final class Seating {

    private record Wanted(Seat seat, ResourceKey<Level> level, int until) {
    }

    /** A ship that is not there after ten seconds is not coming; {@link ShipBerths} gives up on it sooner. */
    private static final int PATIENCE_TICKS = 200;
    private static final Map<UUID, Wanted> WANTED = new HashMap<>();
    private static final boolean CREATE = ModList.get().isLoaded("create");

    private Seating() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(Seating::onServerTick);
        gameBus.addListener((ServerStoppedEvent event) -> WANTED.clear());
    }

    /** The seat {@code player} sits in, or is about to be sat down in, or null. */
    @Nullable
    static Seat of(ServerPlayer player) {
        Wanted wanted = WANTED.get(player.getUUID());
        return !CREATE ? null : wanted != null ? wanted.seat() : CreateSeats.of(player);
    }

    /** Sits {@code player}, who is in the seat's world by now, down in it: now, or as soon as the ship is there. */
    static void seat(ServerPlayer player, Seat seat) {
        if (CREATE && !sit(player, seat)) {
            WANTED.put(player.getUUID(), new Wanted(seat, player.level().dimension(), player.server.getTickCount() + PATIENCE_TICKS));
        }
    }

    /** True once there is nothing left to do for them. */
    private static boolean sit(ServerPlayer player, Seat seat) {
        if (!player.isPassenger()) {
            player.setShiftKeyDown(false);
            CreateSeats.sit(player.serverLevel(), player, seat);
            if (player.isPassenger()) {
                Journal.entry(Journal.Mark.GUARD, "seated_again").who(player).write();
            }
        }
        return player.isPassenger() && !player.isChangingDimension();
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        if (WANTED.isEmpty()) {
            return;
        }
        WANTED.entrySet().removeIf(each -> {
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(each.getKey());
            Wanted wanted = each.getValue();
            return player == null || !player.isAlive() || !player.level().dimension().equals(wanted.level())
                    || event.getServer().getTickCount() >= wanted.until() || sit(player, wanted.seat());
        });
    }
}
