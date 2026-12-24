// The sky seen along a direction, and the air between the camera and a thing. The same function gives both, so distant land
// fades into exactly the sky behind it.

uniform float fogStart;
uniform float fogEnd;
uniform vec3 fogColor;
uniform int isEyeInWater;
uniform ivec2 eyeBrightnessSmooth;
uniform float far;
#if defined WORLD_MOON && defined DISTANT_HORIZONS
uniform int dhRenderDistance;
#endif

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
#ifdef PAINTED
    // A brush lays the sky down in washes, not in a slope.
    float wash = low * 5.0;
    low = (floor(wash) + smoothstep(0.25, 0.75, fract(wash))) / 5.0;
#endif
    vec3 zenith = mix(NIGHT_HIGH, DAY_HIGH, day);
    vec3 horizon = mix(NIGHT_LOW, DAY_LOW, day);
    vec3 sky = mix(zenith, horizon, low);
    // Dusk and dawn: a warm band on the sun's side thinning upward, the whole sky turning over it, and opposite the sun the
    // world's own shadow with a rosy edge.
    float duskiness = exp(-pow((sun.y + 0.01) / 0.17, 2.0));
    float toward = dot(normalize(dir.xz + 1.0e-5), normalize(sun.xz + 1.0e-5)) * 0.5 + 0.5;
    sky = mix(sky, DUSK_HIGH * (0.45 + 0.55 * toward), duskiness * exp(-up * 1.7) * (0.35 + 0.45 * toward));
    float warm = duskiness * exp(-up * mix(13.0, 5.0, toward)) * toward * toward * toward;
    sky = mix(sky, DUSK_LOW, 0.88 * warm);
    float glow = max(dot(dir, sun), 0.0);
    sky += vec3(1.0, 0.72, 0.42) * (0.22 * pow(glow, 24.0) + 0.5 * pow(glow, 420.0)) * smoothstep(-0.10, 0.05, sun.y);
    // The moon stands opposite the sun and lights the air round it.
    sky += MOONLIGHT * (0.30 * pow(max(-dot(dir, sun), 0.0), 40.0) + 0.9 * pow(max(-dot(dir, sun), 0.0), 700.0)) * (1.0 - day);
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

#if defined WORLD_MOON && MOON_NIGHT > 0
// The Moon's land is not made beyond some distance, and there is no air to hide where it ends. So night falls before that, by the way
// along the ground: a ship high up still sees what lies under it.
float moonNight(vec3 playerPos) {
    float away = length(playerPos.xz);
    #ifdef DISTANT_HORIZONS
    return smoothstep(0.35, 0.95, away / min(float(MOON_NIGHT), float(dhRenderDistance)));
    #else
    return smoothstep(0.60, 0.97, away / far);
    #endif
}
#endif

// How much of a thing the air hides. The game's own fog numbers are kept, so a dust storm, the Nether's haze, blindness,
// lava and a planet's weather all work here as they do with shaders off.
float airAmount(float distance) {
    float amount = fogEnd > fogStart ? smoothstep(fogStart, fogEnd, distance) : 0.0;
#if defined WORLD_EARTH
    if (isEyeInWater == 0) {
        // Haze is lit by the sky. Where no sky reaches the player there is none, or a long cave would glow grey.
        float open = smoothstep(0.0, 0.5, float(eyeBrightnessSmooth.y) / 240.0);
        amount = max(amount, open * (1.0 - exp(-distance * HAZE_SETTING * mix(HAZE_AMOUNT, max(HAZE_AMOUNT * 1.6, 0.0035), rainStrength))));
    }
#endif
    return amount;
}

vec3 underwater(vec3 sun) {
    return mix(vec3(0.010, 0.055, 0.085), WATER_OWN.rgb * 0.17, WATER_OWN.a) * (0.15 + skyLight(sun) * 2.0);
}

// The air between the camera and a thing: its colour, and how much of the thing it hides.
vec4 airAlong(vec3 playerPos, vec3 sun) {
    float distance = length(playerPos);
    vec3 dir = playerPos / max(distance, 1.0e-4);
    if (isEyeInWater > 1) {
        return vec4(toLinear(fogColor), airAmount(distance));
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
    float amount = airAmount(distance);
#if defined WORLD_MOON && MOON_NIGHT > 0
    // Night is as black as the sky it stands against; only a dust storm in front of it has the fog's own colour.
    float dark = max(amount, moonNight(playerPos));
    air *= amount / max(dark, 1.0e-4);
    amount = dark;
#endif
    return vec4(air, amount);
}

vec3 throughAir(vec3 colour, vec3 playerPos, vec3 sun) {
    if (isEyeInWater == 1) {
        float distance = length(playerPos);
        return mix(underwater(sun), colour * vec3(0.62, 0.86, 0.95), exp(-distance * 0.045));
    }
    vec4 air = airAlong(playerPos, sun);
    return mix(colour, air.rgb, air.a);
}
