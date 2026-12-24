package com.ascension.journal.internal;

import com.ascension.core.api.journal.Journal;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import java.lang.reflect.Field;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import org.jetbrains.annotations.Nullable;

/**
 * Who is in a world: entities by kind, block entities that tick by kind, and the chunk with the most of them. Once a minute for a
 * world, and after a long pause; it goes through the lists the game keeps of what is loaded, never through chunks or blocks.
 */
final class Census {

    private static final int KINDS = 8;

    /** The list a world ticks its block entities from. The game does not hand it out, and only its length and kinds are read. */
    @Nullable
    private static final Field TICKERS = tickers();

    private Census() {
    }

    @Nullable
    private static Field tickers() {
        try {
            return ObfuscationReflectionHelper.findField(Level.class, "blockEntityTickers");
        } catch (RuntimeException unknown) {
            return null;
        }
    }

    static Map<String, Object> of(ServerLevel level) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("players", level.players().size());
        map.put("chunks", level.getChunkSource().getLoadedChunksCount());

        Reference2IntOpenHashMap<EntityType<?>> kinds = new Reference2IntOpenHashMap<>();
        Long2IntOpenHashMap crowds = new Long2IntOpenHashMap();
        int entities = 0;
        for (Entity each : level.getAllEntities()) {
            entities++;
            kinds.addTo(each.getType(), 1);
            crowds.addTo(each.chunkPosition().toLong(), 1);
        }
        map.put("entities", entities);
        if (entities > 0) {
            Map<String, Integer> named = new HashMap<>();
            kinds.reference2IntEntrySet().forEach(each -> named.put(BuiltInRegistries.ENTITY_TYPE.getKey(each.getKey()).toString(), each.getIntValue()));
            map.put("kinds", most(named));
            crowds.long2IntEntrySet().stream().max(Comparator.comparingInt(Long2IntOpenHashMap.Entry::getIntValue))
                    .filter(each -> each.getIntValue() >= 40)
                    .ifPresent(each -> map.put("crowd", List.of(each.getIntValue(), ChunkPos.getX(each.getLongKey()) * 16 + 8, ChunkPos.getZ(each.getLongKey()) * 16 + 8)));
        }
        blockEntities(level, map);
        Journal.ask(level, map::put);
        return map;
    }

    private static void blockEntities(ServerLevel level, Map<String, Object> map) {
        if (TICKERS == null) {
            return;
        }
        try {
            List<?> tickers = (List<?>) TICKERS.get(level);
            map.put("machines", tickers.size());
            Map<String, Integer> named = new HashMap<>();
            for (Object each : tickers) {
                named.merge(((TickingBlockEntity) each).getType(), 1, Integer::sum);
            }
            if (!named.isEmpty()) {
                map.put("machine_kinds", most(named));
            }
        } catch (IllegalAccessException | RuntimeException changed) {
            // Counting is not worth a failure; the world's other numbers stand.
        }
    }

    static Map<String, Integer> most(Map<String, Integer> named) {
        return named.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(KINDS)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, LinkedHashMap::new));
    }
}
