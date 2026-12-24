package com.ascension.journal.internal;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What the server's thread was doing, read off its stack: in which part of the tick, on whose behalf, and in which method.
 *
 * <p>Whose behalf: the innermost frame that belongs to a mod, and not to Java, the game or the loader. A mod's own code usually
 * is a frame of its module; code it mixed into the game sits in the game's classes under a name that still carries the mod's id.
 *
 * @param area the part of the tick, one of a few fixed words
 * @param mod the mod's id, or {@code minecraft} when only the game itself is on the stack
 * @param where the class and method, without the package
 */
public record StackReading(String area, String mod, String where) {

    /** Methods that name a part of the tick, looked for from the inside out. Order matters only within one frame. */
    private static final List<Area> AREAS = List.of(
            new Area("ServerChunkCache", "getChunk", "waiting for a chunk"),
            new Area("ServerChunkCache", "getChunkBlocking", "waiting for a chunk"),
            new Area("ServerLevel", "tickNonPassenger", "entities"),
            new Area("ServerLevel", "tickPassenger", "entities"),
            new Area("Level", "tickBlockEntities", "machines and other block entities"),
            new Area("NaturalSpawner", "spawnForChunk", "spawning mobs"),
            new Area("ServerLevel", "tickChunk", "random ticks"),
            new Area("LevelTicks", "tick", "scheduled block ticks"),
            new Area("MinecraftServer", "saveEverything", "saving"),
            new Area("ServerLevel", "save", "saving"),
            new Area("ChunkMap", "processUnloads", "unloading chunks"),
            new Area("ChunkMap", "tick", "tracking entities"),
            new Area("ServerFunctionManager", "tick", "functions"),
            new Area("ServerConnectionListener", "tick", "connections"),
            new Area("PlayerList", "tick", "players"),
            new Area("Commands", "performCommand", "a command"),
            new Area("EventHooks", "fireServerTickPre", "a mod's own work around the tick"),
            new Area("EventHooks", "fireServerTickPost", "a mod's own work around the tick"),
            new Area("EventHooks", "fireLevelTickPre", "a mod's own work around a world's tick"),
            new Area("EventHooks", "fireLevelTickPost", "a mod's own work around a world's tick"),
            new Area("PacketUtils", "lambda$ensureRunningOnSameThread$0", "a packet"),
            new Area("ChunkStatusTasks", "lambda$full$2", "putting a chunk into the world"),
            new Area("ServerChunkCache", "tick", "chunks"),
            new Area("ServerLevel", "tick", "the world"),
            new Area("MinecraftServer", "waitUntilNextTick", "tasks between ticks"));

    private record Area(String type, String method, String name) {
    }

    /** Mixin's names for what it merges: {@code handler$zza000$sable$tick}, {@code wrapOperation$abc$create$x}. */
    private static final Pattern MIXED_IN = Pattern.compile("^(?:\\w+)\\$[a-z0-9]{6}\\$([a-z0-9_]+?)\\$(.+)$");
    private static final Pattern WRAPPED = Pattern.compile("^(?:\\w+)\\$[a-z0-9]{6}\\$(?:\\w+?)\\$.*$");

    /** Not somebody to blame: Java itself, the game, the loader and the libraries they bring. */
    private static final List<String> NOBODY = List.of("java.", "jdk.", "sun.", "com.sun.", "net.minecraft.", "com.mojang.", "net.neoforged.", "org.spongepowered.",
            "com.llamalad7.", "it.unimi.", "com.google.", "io.netty.", "org.apache.", "org.slf4j.", "cpw.mods.", "org.joml.", "oshi.");

    /** @param stack innermost frame first, as Java gives it */
    public static StackReading of(StackTraceElement[] stack) {
        String area = null;
        String mod = null;
        String where = null;
        String game = null;
        for (StackTraceElement frame : stack) {
            String type = frame.getClassName();
            String method = frame.getMethodName();
            boolean minecraft = type.startsWith("net.minecraft.") || type.startsWith("com.mojang.");
            if (area == null && (minecraft || type.startsWith("net.neoforged."))) {
                area = areaOf(simple(type), method);
            }
            if (mod == null) {
                Matcher mixedIn = minecraft ? MIXED_IN.matcher(method) : null;
                if (mixedIn != null && mixedIn.matches()) {
                    mod = mixedIn.group(1);
                    where = simple(type) + "." + mixedIn.group(2);
                } else if (!isNobody(type)) {
                    mod = owner(frame);
                    where = simple(type) + "." + method;
                } else if (minecraft && game == null && !WRAPPED.matcher(method).matches()) {
                    game = simple(type) + "." + method;
                }
            }
            if (area != null && mod != null) {
                break;
            }
        }
        return new StackReading(area == null ? "elsewhere" : area, mod == null ? "minecraft" : mod, plain(where != null ? where : game == null ? "?" : game));
    }

    private static String areaOf(String type, String method) {
        for (Area each : AREAS) {
            if (each.type.equals(type) && each.method.equals(method)) {
                return each.name;
            }
        }
        return null;
    }

    private static boolean isNobody(String type) {
        for (String each : NOBODY) {
            if (type.startsWith(each)) {
                return true;
            }
        }
        return false;
    }

    /** NeoForge gives every mod a Java module with the mod's id; without one, the package has to do. */
    private static String owner(StackTraceElement frame) {
        if (frame.getModuleName() != null) {
            return frame.getModuleName();
        }
        String[] parts = frame.getClassName().split("\\.");
        return parts.length > 2 ? parts[2] : parts[0];
    }

    private static String simple(String type) {
        String name = type.substring(type.lastIndexOf('.') + 1);
        int inner = name.indexOf('$');
        return inner > 0 ? name.substring(0, inner) : name;
    }

    /** {@code lambda$tick$3} is {@code tick}: numbers the compiler gives out differ from build to build. */
    private static String plain(String where) {
        return where.replaceAll("lambda\\$(\\w+)\\$\\d+", "$1");
    }

    /** One frame as it is written down: short, and the same on every start. */
    static String frame(StackTraceElement frame) {
        String owner = frame.getModuleName();
        String line = frame.getLineNumber() >= 0 ? ":" + frame.getLineNumber() : "";
        return (owner == null || owner.startsWith("java.") ? "" : owner + "/") + frame.getClassName() + "." + frame.getMethodName() + line;
    }
}
