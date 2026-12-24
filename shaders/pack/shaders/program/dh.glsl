// Distant Horizons' far land: coloured boxes lit and aired like the near land, so the seam between them does not show.
#include "/lib/world.glsl"
#include "/lib/sky.glsl"
#include "/lib/shadow.glsl"
#include "/lib/light.glsl"
#ifdef FRAGMENT
#include "/lib/water.glsl"
#endif
uniform mat4 gbufferModelViewInverse;
#ifdef VERTEX
uniform mat4 dhProjection;
out vec4 tint;
out vec2 lamp;
out vec3 normal;
out vec3 playerPos;
flat out int matter;
void main() {
    vec4 view = gl_ModelViewMatrix * gl_Vertex;
    playerPos = (gbufferModelViewInverse * view).xyz;
    gl_Position = dhProjection * view;
    tint = gl_Color;
    lamp = clamp((gl_MultiTexCoord1.xy - 1.0 / 32.0) * 16.0 / 15.0, 0.0, 1.0);
    normal = mat3(gbufferModelViewInverse) * (gl_NormalMatrix * gl_Normal);
    matter = dhMaterialId;
}
#endif
#ifdef FRAGMENT
uniform sampler2D depthtex0;
uniform float viewWidth;
uniform float viewHeight;
#ifdef WATER
const float WATER_GREY = 0.69;
#ifdef WORLD_EARTH
// The picture as it stood before anything clear was drawn (program/deferred.glsl), and how deep the far land in it lies.
uniform sampler2D colortex5;
uniform sampler2D dhDepthTex1;
uniform mat4 dhProjectionInverse;
#endif
#endif
in vec4 tint;
in vec2 lamp;
in vec3 normal;
in vec3 playerPos;
flat in int matter;
// The height that open ground hardly ever lies below. The End has none: its islands hang over nothing.
#if defined WORLD_EARTH
#define GROUND 62.0
#elif defined WORLD_NETHER
#define GROUND 60.0
#endif
#ifdef WORLD_MOON
// The Moon has no trees to stand out: whatever is seen looking down can stay.
#define STANDS_IN
bool standsIn() {
    return playerPos.y < 0.0;
}
#elif defined GROUND
#define STANDS_IN
uniform vec3 cameraPosition;
// Seen from above: on a way down that meets the ground within the near land's reach, or already below its height. Near land is sure to be
// drawn over such a place, so the far copy can stay until it comes. Anywhere else its boxy trees would stand out against the sky.
bool standsIn() {
    float above = cameraPosition.y - GROUND;
    return isEyeInWater == 0 && above > 0.0 && playerPos.y < 0.0
        && (-playerPos.y > above || length(playerPos.xz) * above < (far - 16.0) * -playerPos.y);
}
#endif
/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 result;
void main() {
    // Near land draws itself: the far copy starts just inside its edge, but fills in where near land has not come yet.
    if (length(playerPos) < far - 16.0) {
    #ifdef STANDS_IN
        if (!standsIn())
    #endif
        discard;
    }
#ifdef WATER
    // Near land drawn already hides far water: the two do not share a depth buffer.
    if (texture(depthtex0, gl_FragCoord.xy / vec2(viewWidth, viewHeight)).r < 1.0) {
        discard;
    }
#endif
    vec3 sun = sunDirection();
    vec3 n = normalize(normal);
    vec3 linear = toLinear(tint.rgb);
    vec3 lit = linear * lightOn(playerPos, n, lamp, matter == DH_BLOCK_LEAVES ? 1.0 : 0.0, sun);
#ifdef WATER
    if (matter == DH_BLOCK_WATER) {
        vec3 dir = normalize(playerPos);
        float mirror = mirrorAmount(max(-dir.y, 0.0));
        vec3 bounced = vec3(dir.x, abs(dir.y), dir.z);
        // Its colour is the biome's tint times the grey of the game's water picture; the near water takes the tint alone.
        vec3 body = waterBody(toLinear(min(tint.rgb / WATER_GREY, 1.0)), lightOn(playerPos, vec3(0.0, 1.0, 0.0), lamp, 0.0, sun));
        #ifdef WORLD_EARTH
        // As clear as the water close by: where the two meet, a flat colour here showed the edge of the near land as a jagged line.
        if (isEyeInWater == 0) {
            vec2 screen = gl_FragCoord.xy / vec2(viewWidth, viewHeight);
            vec4 bottom = dhProjectionInverse * vec4(vec3(screen, texture(dhDepthTex1, screen).r) * 2.0 - 1.0, 1.0);
            float thick = max(length(bottom.xyz / bottom.w) - length(playerPos), 0.0);
            vec3 clear = seenThrough(thick) * (1.0 - mirror);
            vec3 other = body * ownLight(thick) * (1.0 - mirror) + skyColour(bounced, sun) * mirror;
            vec4 air = airAlong(playerPos, sun);
            result = vec4(texture(colortex5, screen).rgb * clear + mix(other, air.rgb * (1.0 - clear), air.a), 1.0);
            return;
        }
        #endif
        lit = mix(body, skyColour(bounced, sun), mirror);
        result = vec4(throughAir(lit, playerPos, sun), mix(0.88, 0.99, mirror));
        return;
    }
#endif
    if (matter == DH_BLOCK_LAVA) {
        lit = linear * (0.9 + 0.2 * LAMP_SELF);
    }
    result = vec4(throughAir(lit, playerPos, sun), tint.a);
}
#endif
