package com.ascension.compat.sable.internal;

import java.util.ArrayList;
import java.util.List;

/**
 * The chunks a ship needs ticking at the far side before it crosses: everything under the ship where
 * it will come out, a margin around it, and the way ahead of it for the first seconds of its flight.
 * Plain numbers, no Minecraft or Sable classes, so a unit test reaches it ({@code ArrivalAreaTest}).
 *
 * <p><strong>Why a crossing needs this.</strong> Sable keeps a ship loaded only while every chunk
 * under its bounding box is ticking, and parks it (saves it out of the world) the moment one is not.
 * A ship carried into a place where only one chunk was loaded was parked at once, and its crew,
 * teleported onto nothing, fell or drifted off. The bigger the ship, the more chunks it needs; the
 * faster, the sooner it leaves the ones that were ready.
 *
 * @param minChunkX west edge, in chunks, inclusive
 * @param maxChunkX east edge, in chunks, inclusive
 * @param minChunkZ north edge, in chunks, inclusive
 * @param maxChunkZ south edge, in chunks, inclusive
 */
record ArrivalArea(int minChunkX, int maxChunkX, int minChunkZ, int maxChunkZ) {

    /**
     * A region ticket of distance {@code TICKET_REACH + 1} makes the square of chunks within this many
     * of its centre block-ticking (a ticket's own chunk is at level 33 minus its distance, and each
     * chunk out from it is one level higher; 32 is the last that ticks blocks).
     */
    static final int TICKET_REACH = 2;

    /** Ticket centres are this far apart (in chunks) so their squares tile the area. */
    static final int TICKET_SPACING = 2 * TICKET_REACH + 1;

    /**
     * The area for a ship whose world bounds, once moved to the destination, are the given box and
     * which is moving at {@code (vx, vz)} blocks a second: the box, stretched along its motion for
     * {@code lookaheadSeconds}, then widened by {@code marginChunks} on every side.
     */
    static ArrivalArea around(double minX, double maxX, double minZ, double maxZ,
            double vx, double vz, double lookaheadSeconds, int marginChunks) {
        double fromX = Math.min(minX, minX + vx * lookaheadSeconds);
        double toX = Math.max(maxX, maxX + vx * lookaheadSeconds);
        double fromZ = Math.min(minZ, minZ + vz * lookaheadSeconds);
        double toZ = Math.max(maxZ, maxZ + vz * lookaheadSeconds);
        return new ArrivalArea(
                chunk(fromX) - marginChunks, chunk(toX) + marginChunks,
                chunk(fromZ) - marginChunks, chunk(toZ) + marginChunks);
    }

    int width() {
        return maxChunkX - minChunkX + 1;
    }

    int depth() {
        return maxChunkZ - minChunkZ + 1;
    }

    int chunkCount() {
        return width() * depth();
    }

    /**
     * Chunk coordinates {@code [x, z]} to hang a ticket of {@link #TICKET_REACH} on so that every
     * chunk of the area is block-ticking: a grid with {@link #TICKET_SPACING} between its points,
     * starting {@link #TICKET_REACH} in from the north-west corner (or the corner, for a short side).
     */
    List<int[]> ticketCentres() {
        List<int[]> centres = new ArrayList<>();
        for (int x = minChunkX + TICKET_REACH; ; x += TICKET_SPACING) {
            int cx = Math.min(x, maxChunkX);
            for (int z = minChunkZ + TICKET_REACH; ; z += TICKET_SPACING) {
                int cz = Math.min(z, maxChunkZ);
                centres.add(new int[] {cx, cz});
                if (z + TICKET_REACH >= maxChunkZ) {
                    break;
                }
            }
            if (x + TICKET_REACH >= maxChunkX) {
                break;
            }
        }
        return centres;
    }

    /** {@code velocity} scaled down to {@code limit} blocks a second if it is faster. */
    static double[] capped(double vx, double vy, double vz, double limit) {
        double speed = Math.sqrt(vx * vx + vy * vy + vz * vz);
        if (speed <= limit || speed == 0.0) {
            return new double[] {vx, vy, vz};
        }
        double scale = limit / speed;
        return new double[] {vx * scale, vy * scale, vz * scale};
    }

    private static int chunk(double blockCoordinate) {
        return (int) Math.floor(blockCoordinate / 16.0);
    }
}
