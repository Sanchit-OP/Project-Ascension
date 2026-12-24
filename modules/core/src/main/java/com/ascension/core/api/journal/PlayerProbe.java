package com.ascension.core.api.journal;

import java.util.function.BiConsumer;
import net.minecraft.server.level.ServerPlayer;

/** Facts about one player that only the mod offering them knows, such as how their ships' positions reach them. */
@FunctionalInterface
public interface PlayerProbe {

    /**
     * Called on the server thread, once a minute for each player.
     *
     * @param tell takes a short name and a number, a text, or a list or map of those
     */
    void describe(ServerPlayer player, BiConsumer<String, Object> tell);
}
