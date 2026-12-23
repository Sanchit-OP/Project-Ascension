// Light to screen: shafts and glow are added, the theme grades the picture, and what is too bright is rolled off to white.
#include "/lib/theme.glsl"
#ifdef VERTEX
#include "/program/screen.glsl"
#endif
#ifdef FRAGMENT
/*
const int colortex0Format = RGBA16F;
const int colortex3Format = R11F_G11F_B10F;
const int colortex4Format = R11F_G11F_B10F;
const int colortex5Format = R11F_G11F_B10F;
const int colortex6Format = R11F_G11F_B10F;
const bool colortex3Clear = false;
const bool colortex4Clear = false;
const bool colortex5Clear = false;
const bool colortex6Clear = false;
*/
uniform sampler2D colortex0;
uniform sampler2D colortex4;
uniform sampler2D colortex6;
#ifdef WORLD_EARTH
uniform float sunAngle;
#endif
in vec2 at;
layout(location = 0) out vec4 result;

float luma(vec3 c) { return dot(c, vec3(0.2126, 0.7152, 0.0722)); }

#ifdef PAINTED
uniform sampler2D depthtex0;
uniform float near;
uniform float far;
#ifdef DISTANT_HORIZONS
uniform sampler2D dhDepthTex0;
#endif

// A brush: of the four corners round a pixel, the one with the least going on gives its colour. Edges stay, detail goes.
vec3 brushed(vec2 texel) {
    vec3 sum[4] = vec3[4](vec3(0.0), vec3(0.0), vec3(0.0), vec3(0.0));
    vec2 spread[4] = vec2[4](vec2(0.0), vec2(0.0), vec2(0.0), vec2(0.0));
    for (int y = -2; y <= 2; y++) {
        for (int x = -2; x <= 2; x++) {
            vec3 c = texture(colortex0, at + vec2(x, y) * 2.3 * texel).rgb;
            float l = luma(c);
            l = l / (0.25 + l);
            vec2 m = vec2(l, l * l);
            if (x <= 0 && y <= 0) { sum[0] += c; spread[0] += m; }
            if (x >= 0 && y <= 0) { sum[1] += c; spread[1] += m; }
            if (x <= 0 && y >= 0) { sum[2] += c; spread[2] += m; }
            if (x >= 0 && y >= 0) { sum[3] += c; spread[3] += m; }
        }
    }
    vec3 best = sum[0];
    float least = 1.0e9;
    for (int i = 0; i < 4; i++) {
        float busy = spread[i].y / 9.0 - spread[i].x * spread[i].x / 81.0;
        if (busy < least) {
            least = busy;
            best = sum[i];
        }
    }
    return best / 9.0;
}

// Ink where the depth breaks. Depth as stored runs straight across any flat face, so only real edges bend it.
float ink(vec2 texel, float here) {
    vec2 w = texel * 1.8;
    float l = texture(depthtex0, at - vec2(w.x, 0.0)).r;
    float r = texture(depthtex0, at + vec2(w.x, 0.0)).r;
    float d = texture(depthtex0, at - vec2(0.0, w.y)).r;
    float u = texture(depthtex0, at + vec2(0.0, w.y)).r;
    float nearest = min(here, min(min(l, r), min(u, d)));
    float bend = (abs(l + r - 2.0 * here) + abs(u + d - 2.0 * here)) / max(1.0 - nearest, 1.0e-6);
    float away = 2.0 * near * far / (far + near - (nearest * 2.0 - 1.0) * (far - near));
    return smoothstep(0.08, 0.36, bend) * (1.0 - smoothstep(70.0, 190.0, away));
}
#endif

void main() {
    vec2 texel = 1.0 / vec2(textureSize(colortex0, 0));
    vec3 light = max(texture(colortex0, at).rgb, 0.0);
#ifdef PAINTED
    float depth = texture(depthtex0, at).r;
    bool sky = depth >= 1.0;
    #ifdef DISTANT_HORIZONS
    sky = sky && texture(dhDepthTex0, at).r >= 1.0;
    #endif
    // The sky is left alone: a brush would wipe the stars out of it.
    if (!sky) {
        light = brushed(texel);
    }
    light *= 1.0 - 0.72 * ink(texel, depth);
#endif
#if defined WORLD_EARTH && defined HAS_SHAFTS && HAZE > 0
    vec2 wide = texel * 2.0;
    light += 0.25 * (texture(colortex6, at + wide * vec2(-1.0, -0.4)).rgb + texture(colortex6, at + wide * vec2(0.4, -1.0)).rgb
            + texture(colortex6, at + wide * vec2(1.0, 0.4)).rgb + texture(colortex6, at + wide * vec2(-0.4, 1.0)).rgb);
#endif
#if GLOW > 0
    light += texture(colortex4, at).rgb * GLOW_AMOUNT * GLOW_SETTING;
#endif
#ifndef NO_GRADE
    light *= GRADE_LIGHT;
    // A theme that drains colour leaves it in fire and lamps, and in the Nether, whose red is the place itself.
    float grey = luma(light);
    float strength = GRADE_COLOUR < 1.0 ? mix(GRADE_COLOUR, 1.0, smoothstep(0.35, 1.1, max(light.r, max(light.g, light.b)))) : GRADE_COLOUR;
    #if defined WORLD_NETHER
    strength = max(strength, 0.92);
    #endif
    light = max(mix(vec3(grey), light, strength), 0.0);
    light = 0.18 * pow(light / 0.18, vec3(GRADE_CONTRAST));
    light *= mix(worldTint(GRADE_LIGHTS), GRADE_DARKS, 1.0 / (1.0 + 7.0 * luma(light)));
    vec2 corner = at - 0.5;
    light *= 1.0 - CORNERS * smoothstep(0.10, 0.52, dot(corner, corner) * 1.05);
#endif
#ifdef PAINTED
    // Few tones: lightness goes in soft steps, colour stays.
    float tone = pow(max(luma(light), 1.0e-5), 1.0 / 2.2) * 9.0;
    float stepped = (floor(tone) + smoothstep(0.20, 0.80, fract(tone))) / 9.0;
    if (!sky) {
        light *= mix(1.0, pow(stepped, 2.2) / pow(tone / 9.0, 2.2), 0.75);
    }
#endif
    vec3 over = max(light - GRADE_KNEE, 0.0) / (1.0 - GRADE_KNEE);
    vec3 rolled = 1.0 - exp(-over);
#ifdef WORLD_EARTH
    // Under a high sun pale ground (sand, snow) is brighter than the short roll-off can hold and would burn to flat white. By day it is longer,
    // and at dusk the short one stays, because it is what sets the sky on fire.
    rolled = mix(rolled, 1.0 - pow(1.0 + over / 0.7, vec3(-0.7)), smoothstep(0.25, 0.60, sin(6.2831853 * sunAngle)));
#endif
    light = min(light, vec3(GRADE_KNEE)) + (1.0 - GRADE_KNEE) * rolled;
    vec3 screen = pow(light, vec3(1.0 / 2.2));
    // Half a step of noise, so a dark sky is a slope and not a staircase.
    float noise = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    result = vec4(screen + (noise - 0.5) / 255.0, 1.0);
}
#endif
