// What is bright enough to glow, a quarter of the size.
#include "/lib/world.glsl"
#ifdef VERTEX
#include "/program/screen.glsl"
#endif
#ifdef FRAGMENT
uniform sampler2D colortex0;
in vec2 at;
/* RENDERTARGETS: 3 */
layout(location = 0) out vec4 result;
void main() {
    vec2 texel = 1.0 / vec2(textureSize(colortex0, 0));
    vec3 c = texture(colortex0, at + texel * vec2(-1.0, -1.0)).rgb + texture(colortex0, at + texel * vec2(1.0, -1.0)).rgb
            + texture(colortex0, at + texel * vec2(-1.0, 1.0)).rgb + texture(colortex0, at + texel * vec2(1.0, 1.0)).rgb;
    c = min(max(c * 0.25, 0.0), 14.0);
    float bright = dot(c, vec3(0.30, 0.55, 0.15));
#if defined WORLD_MOON || defined WORLD_SPACE
    // No air to spread light: only lamps and the sun itself glow, or the lit ground would put a haze into the black sky.
    result = vec4(c * smoothstep(1.4, 2.6, bright), 1.0);
#elif defined WORLD_EARTH
    // Pale ground under a high sun is lit, it is not a lamp.
    float day = smoothstep(0.25, 0.60, sin(6.2831853 * sunAngle));
    result = vec4(c * smoothstep(mix(0.75, 1.7, day), mix(2.4, 3.2, day), bright), 1.0);
#else
    result = vec4(c * smoothstep(0.75, 2.4, bright), 1.0);
#endif
}
#endif
