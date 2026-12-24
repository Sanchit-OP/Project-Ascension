package com.ascension.combat.internal.growth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import java.util.List;

import net.minecraft.resources.ResourceLocation;

import org.junit.jupiter.api.Test;

/** The points of an older web go back once, and only once. */
class GrowthStateTest {

    private static GrowthState read(String json) {
        return GrowthState.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    @Test
    void nodesSavedByAnEarlierBuildAreReadAndGivenBackOnce() {
        GrowthState state = read("[\"ascension_combat:web/r1_n\", \"ascension_combat:web/r2_n\"]");
        assertEquals(2, state.taken().size());
        assertTrue(state.handBack());
        assertTrue(state.taken().isEmpty());

        state.take(ResourceLocation.parse("ascension_combat:web/r1_e"));
        JsonElement saved = GrowthState.CODEC.encodeStart(JsonOps.INSTANCE, state).getOrThrow();
        GrowthState again = GrowthState.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();
        assertFalse(again.handBack());
        assertEquals(List.of(ResourceLocation.parse("ascension_combat:web/r1_e")), again.takenInOrder());
    }

    @Test
    void somebodyWhoHadTakenNothingIsNotToldAnything() {
        assertFalse(read("[]").handBack());
        assertFalse(new GrowthState().handBack());
    }
}
