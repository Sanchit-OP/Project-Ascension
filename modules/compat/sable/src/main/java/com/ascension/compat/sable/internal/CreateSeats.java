package com.ascension.compat.sable.internal;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.actors.seat.SeatBlock;
import com.simibubi.create.content.contraptions.actors.seat.SeatEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * Create's seats, the only ones a player can sit in aboard the pack's ships (Aeronautics, Simulated, Aeroworks and Create Propulsion bring none
 * of their own). Only {@link Seating} calls this, and only when Create is loaded: without it these classes do not exist.
 */
final class CreateSeats {

    private CreateSeats() {
    }

    /** The seat {@code player} sits in, or null if they are on their feet or ride something else. */
    @Nullable
    static Seat of(ServerPlayer player) {
        if (player.getVehicle() instanceof SeatEntity seat) {
            return new Seat(seat.blockPosition(), null);
        }
        if (player.getVehicle() instanceof AbstractContraptionEntity turning && turning.getContraption() != null) {
            BlockPos place = turning.getContraption().getSeatOf(player.getUUID());
            return place == null ? null : new Seat(place, turning.getUUID());
        }
        return null;
    }

    /** Every seat on a turning part, for the checks. */
    static List<BlockPos> on(Entity turning) {
        return turning instanceof AbstractContraptionEntity part && part.getContraption() != null ? part.getContraption().getSeats() : List.of();
    }

    /** Sits {@code player} down there. False if the seat is gone or not there yet, or if another player has taken it. */
    static boolean sit(ServerLevel level, ServerPlayer player, Seat seat) {
        if (seat.turning() != null) {
            if (!(level.getEntity(seat.turning()) instanceof AbstractContraptionEntity turning) || turning.getContraption() == null) {
                return false;
            }
            int place = turning.getContraption().getSeats().indexOf(seat.block());
            if (place >= 0) {
                turning.addSittingPassenger(player, place);
            }
        } else if (level.getBlockState(seat.block()).getBlock() instanceof SeatBlock) {
            for (SeatEntity there : level.getEntitiesOfClass(SeatEntity.class, new AABB(seat.block()))) {
                if (there.getFirstPassenger() instanceof Player) {
                    return false;
                }
                // Empty, and not yet gone by itself; or an animal that was quicker.
                there.ejectPassengers();
                there.discard();
            }
            SeatBlock.sitDown(level, seat.block(), player);
        }
        return seat.equals(of(player));
    }
}
