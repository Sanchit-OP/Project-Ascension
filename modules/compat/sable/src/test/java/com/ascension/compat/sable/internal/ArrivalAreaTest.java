package com.ascension.compat.sable.internal;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * The chunks a ship needs ticking before it crosses ({@link ArrivalArea}). The headless test of
 * 2026-12 that found the fault is the evidence the tickets work in game: a ship carried into a place
 * where one chunk was loaded was parked by Sable at once; this keeps the area itself right.
 */
class ArrivalAreaTest {

    @Test
    void aShipInsideOneChunkNeedsTheChunkAndTheMarginAroundIt() {
        // Blocks 4..9 are all in chunk 0; a margin of two chunks makes -2..2 on both axes.
        ArrivalArea area = ArrivalArea.around(4, 9, 4, 9, 0, 0, 2.0, 2);
        assertEquals(new ArrivalArea(-2, 2, -2, 2), area);
        assertEquals(25, area.chunkCount());
    }

    @Test
    void aShipLongerThanAChunkNeedsEveryChunkUnderIt() {
        // 48 blocks wide starting at x -24 covers chunks -2..1: four across, not one.
        ArrivalArea area = ArrivalArea.around(-24, 24, -24, 24, 0, 0, 2.0, 0);
        assertEquals(new ArrivalArea(-2, 1, -2, 1), area);
    }

    @Test
    void theAreaRunsAheadOfTheShipAlongItsMotionOnly() {
        // 60 blocks a second for two seconds is 120 blocks, 7.5 chunks, forward along +x.
        ArrivalArea area = ArrivalArea.around(0, 15, 0, 15, 60, 0, 2.0, 0);
        assertEquals(0, area.minChunkX());
        assertEquals(8, area.maxChunkX());
        assertEquals(0, area.minChunkZ());
        assertEquals(0, area.maxChunkZ());
    }

    @Test
    void motionBackwardsStretchesTheOtherSide() {
        ArrivalArea area = ArrivalArea.around(0, 15, 0, 15, -60, 0, 2.0, 0);
        assertEquals(-8, area.minChunkX());
        assertEquals(0, area.maxChunkX());
    }

    @Test
    void negativeCoordinatesRoundDownNotTowardZero() {
        // Block -1 is in chunk -1, not chunk 0.
        ArrivalArea area = ArrivalArea.around(-1, -1, -1, -1, 0, 0, 0.0, 0);
        assertEquals(new ArrivalArea(-1, -1, -1, -1), area);
    }

    @Test
    void ticketsCoverEveryChunkOfTheArea() {
        // For several shapes, every chunk must lie within TICKET_REACH of some centre, and no centre
        // may lie outside the area.
        int[][] shapes = {{0, 0, 0, 0}, {0, 5, 0, 5}, {-3, 9, 2, 4}, {0, 20, 0, 1}, {-13, 12, -13, 12}};
        for (int[] shape : shapes) {
            ArrivalArea area = new ArrivalArea(shape[0], shape[1], shape[2], shape[3]);
            List<int[]> centres = area.ticketCentres();
            Set<Long> covered = new HashSet<>();
            for (int[] centre : centres) {
                assertTrue(centre[0] >= area.minChunkX() && centre[0] <= area.maxChunkX(), "centre x in the area");
                assertTrue(centre[1] >= area.minChunkZ() && centre[1] <= area.maxChunkZ(), "centre z in the area");
                for (int dx = -ArrivalArea.TICKET_REACH; dx <= ArrivalArea.TICKET_REACH; dx++) {
                    for (int dz = -ArrivalArea.TICKET_REACH; dz <= ArrivalArea.TICKET_REACH; dz++) {
                        covered.add(key(centre[0] + dx, centre[1] + dz));
                    }
                }
            }
            for (int x = area.minChunkX(); x <= area.maxChunkX(); x++) {
                for (int z = area.minChunkZ(); z <= area.maxChunkZ(); z++) {
                    assertTrue(covered.contains(key(x, z)), "chunk " + x + "," + z + " of " + area + " is covered");
                }
            }
        }
    }

    @Test
    void fewTicketsForABigArea() {
        // 25 by 25 chunks need a 5 by 5 grid, not 625 tickets.
        assertEquals(25, new ArrivalArea(0, 24, 0, 24).ticketCentres().size());
    }

    @Test
    void aShipSlowerThanTheLimitKeepsItsVelocity() {
        assertArrayEquals(new double[] {3.0, 4.0, 0.0}, ArrivalArea.capped(3, 4, 0, 64), 1.0E-12);
    }

    @Test
    void aFasterShipKeepsItsDirectionAtTheLimit() {
        double[] slowed = ArrivalArea.capped(300, 0, 400, 100);
        assertEquals(60.0, slowed[0], 1.0E-9);
        assertEquals(0.0, slowed[1], 1.0E-9);
        assertEquals(80.0, slowed[2], 1.0E-9);
    }

    @Test
    void aShipAtRestIsLeftAlone() {
        assertArrayEquals(new double[] {0, 0, 0}, ArrivalArea.capped(0, 0, 0, 64), 0.0);
    }

    private static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
    }
}
