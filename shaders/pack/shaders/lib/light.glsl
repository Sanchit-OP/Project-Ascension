// How a surface is lit: the sun or moon with its shadow, the sky, lamps, and a floor so nothing is ever a hole.
uniform int heldBlockLightValue;
uniform int heldBlockLightValue2;

// Lamplight for a light level (0 to 1): a wide weak part and a strong one close to the lamp.
vec3 lampLight(float level) {
    float near = pow(level, 2.0 / LAMP_REACH);
    return LAMP_TONE * (0.55 * near * near + 0.55 * pow(level, 9.0));
}

// leaf: 0 for anything solid, up to 1 for a leaf or a blade of grass, which sunlight comes through.
vec3 lightOn(vec3 playerPos, vec3 normal, vec2 lamp, float leaf, vec3 sun) {
    vec3 key = keyDirection(sun);
    float facing = max(dot(normal, key), 0.0);
    if (leaf > 0.0) {
        float against = max(dot(normalize(playerPos), key), 0.0);
        facing = max(facing, leaf * (0.42 + 0.75 * against * against * against));
    }
    vec3 direct = keyLight(sun);
    float reach = 1.0;
#if defined FRAGMENT && defined HAS_SHADOWS
    if (facing > 0.0) {
    #if defined WORLD_SPACE
        // Below the horizon the shadow map looks from the wrong side; out here the sun is up all the same.
        reach = sun.y > 0.0 ? sunReaches(playerPos, normal, facing) : 1.0;
    #else
        reach = sunReaches(playerPos, leaf > 0.0 ? key : normal, min(facing, 1.0));
        // Far past the shadow map, a cave must not be sunlit: the game's own sky light says what is under a roof.
        reach *= smoothstep(0.05, 0.60, lamp.y);
    #endif
    }
#endif
    float lit = facing * reach;
#ifdef PAINTED
    // Shade, half light, light: three tones with soft edges.
    lit = 0.52 * smoothstep(0.10, 0.20, lit) + 0.48 * smoothstep(0.50, 0.62, lit);
#endif
    float sky = lamp.y * lamp.y;
    float dome = 0.78 + 0.22 * normal.y;
    vec3 light = direct * lit + skyLight(sun) * sky * dome;
    light += FLOOR_LIGHT * FLOOR_GAIN * (0.72 + 0.28 * normal.y);
    // A torch or a lantern in the hand lights the way.
    float held = float(max(heldBlockLightValue, heldBlockLightValue2)) / 15.0 - length(playerPos) / 15.0;
    return light + lampLight(clamp(max(lamp.x, held), 0.0, 1.0));
}
