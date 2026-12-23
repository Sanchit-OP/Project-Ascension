// What is different about each world, in one place. Colours are linear light; 1.0 is about white paper at noon on Earth.
// The theme multiplies these (lib/theme.glsl) and never changes which worlds have air, a shadow map or a sun.
#include "/lib/theme.glsl"

#if defined WORLD_EARTH
    #define HAS_AIR
    #define HAS_SHADOWS
    const vec3 SUN_LIGHT = vec3(1.72, 1.56, 1.34);
    const vec3 FLOOR_LIGHT = vec3(0.010, 0.012, 0.017);
    const float SHADOW_SOFTNESS = 1.6;
#elif defined WORLD_MOON
    // No air: nothing scatters, so the sky is black at noon and a shadow gets only the light the ground throws back.
    #define HAS_SHADOWS
    const vec3 SUN_LIGHT = vec3(1.55, 1.50, 1.42);
    const vec3 FLOOR_LIGHT = vec3(0.016, 0.018, 0.024);
    const float SHADOW_SOFTNESS = 0.35;
#elif defined WORLD_SPACE
    #define HAS_SHADOWS
    const vec3 SUN_LIGHT = vec3(2.40, 2.32, 2.20);
    // Nothing out here throws light into a shadow, but a hull nobody can see is no use to a pilot.
    const vec3 FLOOR_LIGHT = vec3(0.120, 0.128, 0.155);
    const float SHADOW_SOFTNESS = 0.35;
#elif defined WORLD_NETHER
    // The red sun hangs still at yaw 165, 32 degrees up (ascension_sky/the_nether.json): a light with a direction, no shadow map.
    const vec3 SUN_LIGHT = vec3(0.62, 0.22, 0.10);
    const vec3 FLOOR_LIGHT = vec3(0.115, 0.066, 0.056);
    const float SHADOW_SOFTNESS = 1.0;
#elif defined WORLD_END
    const vec3 SUN_LIGHT = vec3(0.42, 0.36, 0.58);
    const vec3 FLOOR_LIGHT = vec3(0.105, 0.085, 0.150);
    const float SHADOW_SOFTNESS = 1.0;
#endif

uniform float sunAngle;
uniform float rainStrength;
uniform int moonPhase;

// Toward the sun in world space. The game's sun crosses the sky in the X/Y plane, and our planets are lit from the same
// place (SkyBodyGeometry.sunDirection), so this pack never tilts the sun's path: a phase and a shadow must agree.
vec3 sunDirection() {
#if defined WORLD_NETHER
    return normalize(vec3(-0.2195, 0.5299, -0.8192));
#elif defined WORLD_END
    return normalize(vec3(-0.35, 0.80, -0.30));
#else
    float a = (sunAngle - 0.25) * 6.28318530718;
    return vec3(-sin(a), cos(a), 0.0);
#endif
}

// The light that casts shadows: the sun, or on Earth at night the moon opposite it.
vec3 keyDirection(vec3 sun) {
#if defined WORLD_EARTH
    return sun.y >= 0.0 ? sun : -sun;
#else
    return sun;
#endif
}

vec3 keyLight(vec3 sun) {
#if defined WORLD_EARTH
    float up = smoothstep(0.0, 0.16, sun.y);
    vec3 day = SUN_LIGHT * worldTint(SUN_TONE) * mix(vec3(1.0, 0.46, 0.20), vec3(1.0), smoothstep(0.02, 0.36, sun.y)) * up;
    // Phase 0 is a full moon and 4 a new one.
    float waned = 1.0 - abs(float(moonPhase) - 4.0) / 4.0;
    vec3 night = MOONLIGHT * mix(1.0, 0.35, waned) * smoothstep(0.0, 0.16, -sun.y);
    return (day + night) * (1.0 - 0.85 * rainStrength);
#elif defined WORLD_MOON
    return SUN_LIGHT * worldTint(SUN_TONE) * smoothstep(-0.02, 0.03, sun.y);
#else
    return SUN_LIGHT * worldTint(SUN_TONE);
#endif
}

// Light from everywhere above: the sky on Earth, a little thrown back from the ground or from Earth on the Moon.
vec3 skyLight(vec3 sun) {
#if defined WORLD_EARTH
    vec3 day = mix(vec3(0.42, 0.33, 0.33), vec3(0.58, 0.70, 0.89), smoothstep(0.0, 0.35, sun.y));
    vec3 light = mix(MOONLIGHT * 0.33, day * SHADE_TONE, smoothstep(-0.14, 0.14, sun.y));
    return light * (1.0 - 0.35 * rainStrength);
#elif defined WORLD_MOON
    return mix(vec3(0.016, 0.022, 0.036), vec3(0.210, 0.205, 0.200), smoothstep(-0.05, 0.10, sun.y)) * SHADE_TONE;
#else
    return vec3(0.0);
#endif
}
