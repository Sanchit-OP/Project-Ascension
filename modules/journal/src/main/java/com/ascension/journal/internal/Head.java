package com.ascension.journal.internal;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import java.lang.management.ManagementFactory;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dedicated.DedicatedServer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.config.ModConfigs;

/** What a journal begins with: which server this is, on which machine, and how it is set up. */
final class Head {

    private static final String OURS = "ascension";

    private Head() {
    }

    /** Machine and mods. Slow in places (the processor's name), so for the writing thread. */
    static Map<String, Object> machine(boolean dedicated) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("format", 1);
        map.put("clock", ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
        map.put("version", ModList.get().getModContainerById("ascension_core").map(mod -> mod.getModInfo().getVersion().toString()).orElse("?"));
        map.put("minecraft", SharedConstants.getCurrentVersion().getName());
        map.put("dedicated", dedicated);
        map.put("java", System.getProperty("java.vm.name") + " " + System.getProperty("java.runtime.version"));
        // Only the machine's own switches: what stands behind -D can be a path or a password.
        map.put("java_flags", ManagementFactory.getRuntimeMXBean().getInputArguments().stream().filter(each -> each.startsWith("-X")).map(Scrub::text).toList());
        map.put("system", System.getProperty("os.name") + " " + System.getProperty("os.version") + " " + System.getProperty("os.arch"));
        map.put("memory_mb", Runtime.getRuntime().maxMemory() >> 20);
        map.put("threads", Runtime.getRuntime().availableProcessors());
        if (ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean system) {
            map.put("machine_mb", system.getTotalMemorySize() >> 20);
        }
        try {
            map.put("processor", new oshi.SystemInfo().getHardware().getProcessor().getProcessorIdentifier().getName().trim());
        } catch (RuntimeException | LinkageError unknown) {
            map.put("processor", "?");
        }
        Map<String, String> mods = new LinkedHashMap<>();
        ModList.get().getMods().stream().sorted((a, b) -> a.getModId().compareTo(b.getModId()))
                .forEach(each -> mods.put(each.getModId(), each.getVersion().toString()));
        map.put("mods", mods);
        return map;
    }

    /** How the world and our own modules are set. Server thread, once everything is loaded. */
    static Map<String, Object> settings(MinecraftServer server) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("view", server.getPlayerList().getViewDistance());
        map.put("simulation", server.getPlayerList().getSimulationDistance());
        map.put("difficulty", server.getWorldData().getDifficulty().getKey());
        map.put("hardcore", server.getWorldData().isHardcore());
        map.put("max_players", server.getMaxPlayers());
        map.put("online_mode", server.usesAuthentication());
        if (server instanceof DedicatedServer dedicated) {
            map.put("max_tick_ms", dedicated.getMaxTickLength());
        }
        Map<String, Object> configs = new LinkedHashMap<>();
        for (ModConfig.Type type : List.of(ModConfig.Type.SERVER, ModConfig.Type.COMMON)) {
            for (ModConfig config : ModConfigs.getConfigSet(type)) {
                IConfigSpec.ILoadedConfig loaded = config.getLoadedConfig();
                if (loaded != null && config.getModId().startsWith(OURS)) {
                    flatten("", loaded.config(), configs);
                }
            }
        }
        map.put("ours", configs);
        return map;
    }

    private static void flatten(String before, UnmodifiableConfig config, Map<String, Object> into) {
        for (UnmodifiableConfig.Entry each : config.entrySet()) {
            Object value = each.getValue();
            if (value instanceof UnmodifiableConfig inner) {
                flatten(before + each.getKey() + ".", inner, into);
            } else {
                into.put(before + each.getKey(), value instanceof Number || value instanceof Boolean ? value : String.valueOf(value));
            }
        }
    }
}
