// The sky seen along a direction, and the air between the camera and a thing. The same function gives both, so distant land
// fades into exactly the sky behind it.

uniform float fogStart;
uniform float fogEnd;
uniform vec3 fogColor;
uniform int isEyeInWater;
uniform ivec2 eyeBrightnessSmooth;

vec3 toLinear(vec3 c) { return pow(max(c, 0.0), vec3(2.2)); }

float hash31(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1130, 0.0973));
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

// Stars as points on a fine grid over a cube: one cell in a few hundred holds one, each its own size and brightness.
vec3 stars(vec3 dir) {
    vec3 a = abs(dir);
    float m = max(a.x, max(a.y, a.z));
    vec3 p = dir / m * 170.0;
    vec3 cell = floor(p + 0.5);
    float pick = hash31(cell);
    if (pick < 0.9965) {
        return vec3(0.0);
    }
    float seed = hash31(cell + 17.0);
    vec3 toCentre = p - cell - (vec3(hash31(cell + 3.0), hash31(cell + 5.0), hash31(cell + 7.0)) - 0.5) * 0.4;
    float d = length(toCentre);
    float shape = smoothstep(0.42, 0.10, d);
    vec3 tint = mix(vec3(1.0, 0.82, 0.66), vec3(0.72, 0.84, 1.0), fract(seed * 7.0));
    return tint * shape * (0.10 + 0.90 * seed * seed * seed);
}

vec3 skyColour(vec3 dir, vec3 sun) {
#if defined WORLD_EARTH
    float day = smoothstep(-0.16, 0.18, sun.y);
    float up = max(dir.y, 0.0);
    float low = exp(-up * 5.5);
    vec3 zenith = mix(vec3(0.0022, 0.0036, 0.0090), vec3(0.115, 0.270, 0.660), day);
    vec3 horizon = mix(vec3(0.0085, 0.0125, 0.0270), vec3(0.520, 0.680, 0.900), day);
    vec3 sky = mix(zenith, horizon, low);
    // Dusk and dawn: a warm band on the sun's side, thinning upward.
    float duskiness = exp(-pow(sun.y / 0.16, 2.0));
    float toward = dot(normalize(dir.xz + 1.0e-5), normalize(sun.xz + 1.0e-5)) * 0.5 + 0.5;
    float warm = duskiness * exp(-up * 6.0) * toward * toward * toward;
    sky = mix(sky, vec3(1.05, 0.40, 0.11), 0.85 * warm);
    float glow = max(dot(dir, sun), 0.0);
    sky += vec3(1.0, 0.72, 0.42) * (0.22 * pow(glow, 24.0) + 0.5 * pow(glow, 420.0)) * smoothstep(-0.10, 0.05, sun.y);
    vec3 grey = vec3(dot(sky, vec3(0.30, 0.55, 0.15))) * 0.75;
    return mix(sky, grey, 0.85 * rainStrength);
#elif defined WORLD_NETHER
    // The haze is the world's own (SkyHaze sets it, so its colour and reach stay data): thick at the horizon, thinner up.
    vec3 haze = toLinear(fogColor);
    float up = max(dir.y, 0.0);
    vec3 sky = mix(haze * 0.35, haze * 1.15, exp(-up * 3.2));
    float glow = max(dot(dir, sun), 0.0);
    return sky + vec3(0.60, 0.13, 0.04) * (0.20 * pow(glow, 6.0) + 0.35 * pow(glow, 40.0));
#elif defined WORLD_END
    float band = exp(-pow(dir.y * 2.6 + 0.25 * dir.x, 2.0));
    return mix(vec3(0.0045, 0.0028, 0.0105), vec3(0.030, 0.017, 0.055), band);
#else
    return vec3(0.0);
#endif
}

// How much of a thing the air hides. The game's own fog numbers are kept, so a dust storm, the Nether's haze, blindness,
// lava and a planet's weather all work here as they do with shaders off.
float airAmount(float distance) {
    float amount = fogEnd > fogStart ? smoothstep(fogStart, fogEnd, distance) : 0.0;
#if defined WORLD_EARTH
    if (isEyeInWater == 0) {
        // Haze is lit by the sky. Where no sky reaches the player there is none, or a long cave would glow grey.
        float open = smoothstep(0.0, 0.5, float(eyeBrightnessSmooth.y) / 240.0);
        amount = max(amount, open * (1.0 - exp(-distance * mix(0.00055, 0.0035, rainStrength))));
    }
#endif
    return amount;
}

vec3 throughAir(vec3 colour, vec3 playerPos, vec3 sun) {
    float distance = length(playerPos);
    vec3 dir = playerPos / max(distance, 1.0e-4);
    if (isEyeInWater == 1) {
        vec3 deep = vec3(0.010, 0.055, 0.085) * (0.15 + skyLight(sun) * 2.0);
        return mix(deep, colour * vec3(0.62, 0.86, 0.95), exp(-distance * 0.045));
    }
    if (isEyeInWater > 1) {
        return mix(colour, toLinear(fogColor), airAmount(distance));
    }
#if defined WORLD_EARTH
    vec3 air = skyColour(normalize(vec3(dir.x, max(dir.y, 0.0), dir.z)), sun);
    // Blindness and darkness turn the game's fog black: follow it.
    air *= smoothstep(0.0, 0.02, dot(fogColor, vec3(1.0)) + 0.02 * float(fogEnd > 40.0));
#elif defined WORLD_NETHER
    vec3 air = skyColour(dir, sun);
#else
    vec3 air = toLinear(fogColor);
#endif
    return mix(colour, air, airAmount(distance));
}
