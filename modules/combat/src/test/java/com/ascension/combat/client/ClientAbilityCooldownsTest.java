package com.ascension.combat.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ascension.combat.internal.net.AbilityKey;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** The bows' cooldowns as the client shows them. Pure logic (ADR-0008). */
class ClientAbilityCooldownsTest {

    @AfterEach
    void forget() {
        ClientAbilityCooldowns.clear();
    }

    @Test
    void itRunsDownWithTheClock() {
        ClientAbilityCooldowns.update(AbilityKey.HEARTWOOD, 1_300, 300);
        assertEquals(15, ClientAbilityCooldowns.secondsRemaining(AbilityKey.HEARTWOOD, 1_000));
        assertEquals(0.5f, ClientAbilityCooldowns.fractionRemaining(AbilityKey.HEARTWOOD, 1_150), 1.0e-6f);
        assertEquals(0, ClientAbilityCooldowns.secondsRemaining(AbilityKey.HEARTWOOD, 1_300));
    }

    /** An old world, then a new one: its clock starts at nothing, and the old end would be days away. */
    @Test
    void nothingOfItReachesTheNextWorld() {
        ClientAbilityCooldowns.update(AbilityKey.HEARTWOOD, 5_000_300, 300);
        ClientAbilityCooldowns.clear();
        assertEquals(0, ClientAbilityCooldowns.secondsRemaining(AbilityKey.HEARTWOOD, 100));
        assertEquals(0.0f, ClientAbilityCooldowns.fractionRemaining(AbilityKey.HEARTWOOD, 100));
    }
}
