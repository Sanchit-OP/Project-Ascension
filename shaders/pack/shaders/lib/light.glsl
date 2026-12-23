// How a surface is lit: the sun or moon with its shadow, the sky, lamps, and a floor so nothing is ever a hole.

vec3 lightOn(vec3 playerPos, vec3 normal, vec2 lamp, vec3 sun) {
    vec3 key = keyDirection(sun);
    float facing = max(dot(normal, key), 0.0);
    vec3 direct = keyLight(sun);
    float reach = 1.0;
#if defined HAS_SHADOWS
    if (facing > 0.0) {
    #if defined WORLD_SPACE
        // Below the horizon the shadow map looks from the wrong side; out here the sun is up all the same.
        reach = sun.y > 0.0 ? sunReaches(playerPos, normal, facing) : 1.0;
    #else
        reach = sunReaches(playerPos, normal, facing);
        // Far past the shadow map, a cave must not be sunlit: the game's own sky light says what is under a roof.
        reach *= smoothstep(0.05, 0.60, lamp.y);
    #endif
    }
#endif
    float sky = lamp.y * lamp.y;
    float dome = 0.78 + 0.22 * normal.y;
    vec3 light = direct * facing * reach + skyLight(sun) * sky * dome;
    light += FLOOR_LIGHT * (0.72 + 0.28 * normal.y);
    float near = lamp.x * lamp.x;
    light += vec3(1.05, 0.60, 0.29) * (0.55 * near * near + 0.55 * pow(lamp.x, 9.0));
    return light;
}
