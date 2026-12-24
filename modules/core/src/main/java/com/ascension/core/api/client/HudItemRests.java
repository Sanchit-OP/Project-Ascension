package com.ascension.core.api.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;

/**
 * Which items rest after they were used, for a host that draws the hotbar itself (ADR-0024). Vanilla's own item cooldowns are
 * known to every host; a module that keeps its cooldowns elsewhere says so here once, during client setup.
 *
 * <p><strong>Client only</strong>, and asked every frame for every slot: an answer is a lookup and a subtraction (ADR-0007).
 */
public final class HudItemRests {

    /** What one module knows. */
    public interface Source {

        /** How much of the rest is left, 1 to 0; 0 for an item that does not rest or that is not this module's. */
        float remaining(ItemStack stack);

        /** The whole seconds left, rounded up; asked only while {@link #remaining} is above 0. */
        int seconds(ItemStack stack);
    }

    private static final List<Source> SOURCES = new ArrayList<>();

    private HudItemRests() {
    }

    /** Adds a source; from client setup only. */
    public static synchronized void register(Source source) {
        SOURCES.add(source);
    }

    private static Source of(ItemStack stack) {
        for (int i = 0; i < SOURCES.size(); i++) {
            if (SOURCES.get(i).remaining(stack) > 0) {
                return SOURCES.get(i);
            }
        }
        return null;
    }

    public static float remaining(ItemStack stack) {
        Source source = of(stack);
        return source == null ? 0 : source.remaining(stack);
    }

    public static int seconds(ItemStack stack) {
        Source source = of(stack);
        return source == null ? 0 : source.seconds(stack);
    }
}
