package com.ascension.worlds.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class LitTexturesTest {

    @Test
    void aFaceIsNoLargerThanItLooks() {
        assertEquals(128, LitTextures.size(30.0F, 0));
        assertEquals(256, LitTextures.size(129.0F, 0));
        assertEquals(1024, LitTextures.size(5000.0F, 0));
    }

    @Test
    void aLargerFaceIsKeptNearItsLimit() {
        assertEquals(512, LitTextures.size(250.0F, 512));
        assertEquals(256, LitTextures.size(200.0F, 512));
    }
}
