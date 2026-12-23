// Everything the game draws into the world goes through here. The file that includes this says what it is drawing:
//   TEXTURED  it has a texture            LIT      light falls on it (else it is its own light: a planet, a beam, eyes)
//   BLOCKS    it is made of blocks        ENTITY   it can flash red when hurt
//   GLINT     an enchantment's shimmer    NO_AIR   distance does not fade it (a planet is behind all the air there is)
#include "/lib/world.glsl"
#include "/lib/sky.glsl"
#include "/lib/shadow.glsl"
#include "/lib/light.glsl"

uniform mat4 gbufferModelViewInverse;
uniform vec3 cameraPosition;
uniform float frameTimeCounter;

#ifdef VERTEX
#ifdef BLOCKS
in vec2 mc_Entity;
flat out float kind;
#endif
out vec4 tint;
out vec2 uv;
out vec2 lamp;
out vec3 normal;
out vec3 playerPos;

void main() {
    vec4 view = gl_ModelViewMatrix * gl_Vertex;
    playerPos = (gbufferModelViewInverse * view).xyz;
    gl_Position = ftransform();
    tint = gl_Color;
    uv = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
#ifdef LIT
    lamp = clamp(((gl_TextureMatrix[1] * gl_MultiTexCoord1).xy - 1.0 / 32.0) * 16.0 / 15.0, 0.0, 1.0);
    normal = mat3(gbufferModelViewInverse) * (gl_NormalMatrix * gl_Normal);
#else
    lamp = vec2(0.0);
    normal = vec3(0.0, 1.0, 0.0);
#endif
#ifdef BLOCKS
    kind = mc_Entity.x;
    // Grass and flowers are two crossed sheets, the only faces that point between the axes. Lit as sheets they are darker
    // than the ground they grow from, so they are lit as the ground is. The model's own normal is asked, not the turned one:
    // a ship flying at a slant is no flower.
    if (abs(gl_Normal.x) > 0.3 && abs(gl_Normal.z) > 0.3 && abs(gl_Normal.y) < 0.3) {
        normal = vec3(0.0, 1.0, 0.0);
    }
#endif
}
#endif

#ifdef FRAGMENT
uniform sampler2D gtexture;
uniform float alphaTestRef;
#ifdef ENTITY
uniform vec4 entityColor;
#endif
#ifdef BLOCKS
flat in float kind;
#endif
in vec4 tint;
in vec2 uv;
in vec2 lamp;
in vec3 normal;
in vec3 playerPos;

/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 result;

#ifdef WATER
// Ripples from four moving waves, as a slope rather than a height.
vec3 waterNormal(vec2 p) {
    float t = frameTimeCounter;
    vec2 slope = vec2(0.0);
    slope += vec2(0.80, 0.60) * cos(dot(p, vec2(0.80, 0.60)) * 0.9 + t * 1.1) * 0.030;
    slope += vec2(-0.55, 0.83) * cos(dot(p, vec2(-0.55, 0.83)) * 1.7 + t * 1.5) * 0.026;
    slope += vec2(0.25, -0.97) * cos(dot(p, vec2(0.25, -0.97)) * 3.1 - t * 2.1) * 0.020;
    slope += vec2(-0.93, -0.36) * cos(dot(p, vec2(-0.93, -0.36)) * 5.3 + t * 2.9) * 0.014;
    return normalize(vec3(-slope.x, 1.0, -slope.y));
}
#endif

void main() {
    vec4 colour = tint;
#ifdef TEXTURED
    colour *= texture(gtexture, uv);
#endif
#ifdef ENTITY
    colour.rgb = mix(colour.rgb, entityColor.rgb, entityColor.a);
#endif
#ifndef NO_AIR
    // The holes in a leaf or a spark. Iris adds this test only to packs that write gl_FragData, so it is ours to do. What
    // stands in the sky (NO_AIR) is let through however faint: a halo ends in nothing, not in an edge.
    if (colour.a < alphaTestRef) {
        discard;
    }
#endif
    vec3 linear = toLinear(colour.rgb);
    vec3 sun = sunDirection();

#ifdef GLINT
    result = vec4(linear * 0.8, colour.a);
    return;
#endif

#ifdef LIT
    vec3 n = normalize(normal);
    #ifdef WATER
    if (kind > 0.5 && kind < 1.5) {
        vec3 dir = normalize(playerPos);
        vec3 ripple = n.y > 0.5 ? waterNormal(playerPos.xz + cameraPosition.xz) : n;
        if (dot(ripple, dir) > 0.0) {
            ripple = -ripple;
        }
        float facingUs = max(dot(-dir, ripple), 0.0);
        float mirror = 0.03 + 0.97 * pow(1.0 - facingUs, 5.0);
        vec3 bounced = reflect(dir, ripple);
        bounced.y = abs(bounced.y);
        vec3 body = toLinear(tint.rgb) * vec3(0.30, 0.42, 0.46) * lightOn(playerPos, vec3(0.0, 1.0, 0.0), lamp, sun) * 0.55;
        vec3 mirrored = skyColour(bounced, sun) * lamp.y * lamp.y;
        vec3 key = keyDirection(sun);
        float glitter = pow(max(dot(bounced, key), 0.0), 260.0);
        #ifdef HAS_SHADOWS
        if (glitter > 0.002) {
            mirrored += keyLight(sun) * glitter * 6.0 * sunReaches(playerPos, vec3(0.0, 1.0, 0.0), 1.0) * lamp.y;
        }
        #endif
        vec3 water = mix(body, mirrored, mirror);
        float solid = isEyeInWater == 1 ? 0.35 : mix(0.68, 0.98, mirror);
        result = vec4(throughAir(water, playerPos, sun), solid);
        return;
    }
    #endif
    #ifdef BLOCKS
    if (kind > 1.5 && kind < 2.5) {
        // Lava lights itself.
        result = vec4(throughAir(linear * 1.25, playerPos, sun), colour.a);
        return;
    }
    #endif
    linear *= lightOn(playerPos, n, lamp, sun);
#endif
#ifndef NO_AIR
    linear = throughAir(linear, playerPos, sun);
#endif
    result = vec4(linear, colour.a);
}
#endif
