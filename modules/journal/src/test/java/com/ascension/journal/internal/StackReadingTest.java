package com.ascension.journal.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StackReadingTest {

    private static StackTraceElement at(String module, String type, String method) {
        return new StackTraceElement("TRANSFORMER", module, "1", type, method, "X.java", 10);
    }

    private static final StackTraceElement TICK = at("minecraft", "net.minecraft.server.level.ServerLevel", "tick");

    @Test
    void aMachineOfAMod() {
        StackReading reading = StackReading.of(new StackTraceElement[] {
                at("java.base", "java.util.HashMap", "get"),
                at("minecraft", "net.minecraft.world.level.Level", "getBlockState"),
                at("create", "com.simibubi.create.content.kinetics.belt.BeltBlockEntity", "tick"),
                at("minecraft", "net.minecraft.world.level.Level", "tickBlockEntities"), TICK});
        assertEquals(new StackReading("machines and other block entities", "create", "BeltBlockEntity.tick"), reading);
    }

    @Test
    void aModThatMixedItselfIntoTheGame() {
        StackReading reading = StackReading.of(new StackTraceElement[] {
                at("minecraft", "net.minecraft.server.level.ServerLevel", "handler$zfa000$sable$tickPhysics"), TICK});
        assertEquals("sable", reading.mod());
        assertEquals("ServerLevel.tickPhysics", reading.where());
        assertEquals("the world", reading.area());
    }

    @Test
    void waitingForAChunkIsSaidWhoeverAsked() {
        StackReading reading = StackReading.of(new StackTraceElement[] {
                at("java.base", "jdk.internal.misc.Unsafe", "park"),
                at("minecraft", "net.minecraft.util.thread.BlockableEventLoop", "managedBlock"),
                at("minecraft", "net.minecraft.server.level.ServerChunkCache", "getChunk"),
                at("ascension_worlds", "com.ascension.worlds.internal.RingSearch", "lambda$find$3"),
                at("minecraft", "net.minecraft.server.level.ServerLevel", "tickNonPassenger")});
        assertEquals(new StackReading("waiting for a chunk", "ascension_worlds", "RingSearch.find"), reading);
    }

    @Test
    void theGameAloneIsNobodysFault() {
        StackReading reading = StackReading.of(new StackTraceElement[] {
                at("minecraft", "net.minecraft.world.level.pathfinder.PathFinder", "findPath"),
                at("minecraft", "net.minecraft.server.level.ServerLevel", "tickNonPassenger"), TICK});
        assertEquals(new StackReading("entities", "minecraft", "PathFinder.findPath"), reading);
    }

    @Test
    void anEmptyStackIsReadToo() {
        assertEquals(new StackReading("elsewhere", "minecraft", "?"), StackReading.of(new StackTraceElement[0]));
    }

    @Test
    void waitingForTheNextTickIsNoWork() {
        StackTraceElement[] waiting = {
                at("java.base", "jdk.internal.misc.Unsafe", "park"),
                at("java.base", "java.util.concurrent.locks.LockSupport", "parkNanos"),
                at("minecraft", "net.minecraft.server.MinecraftServer", "waitForTasks"),
                at("minecraft", "net.minecraft.util.thread.BlockableEventLoop", "managedBlock"),
                at("minecraft", "net.minecraft.server.MinecraftServer", "waitUntilNextTick")};
        assertTrue(StackWatcher.isIdle(waiting));
        waiting[2] = at("minecraft", "net.minecraft.server.MinecraftServer", "pollTask");
        assertFalse(StackWatcher.isIdle(waiting));
    }
}
