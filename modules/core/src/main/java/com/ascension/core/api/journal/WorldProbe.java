package com.ascension.core.api.journal;

import java.util.function.BiConsumer;
import net.minecraft.server.level.ServerLevel;

/** Facts about one world that only the mod offering them knows, such as how many ships it holds. */
@FunctionalInterface
public interface WorldProbe {

    /**
     * Called on the server thread, about once a minute for each world and after a long pause. Read what is already counted; do not
     * search the world for it.
     *
     * @param tell takes a short name and a number, a text, or a list or map of those
     */
    void describe(ServerLevel level, BiConsumer<String, Object> tell);
}
