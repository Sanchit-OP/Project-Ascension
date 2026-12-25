// Everything the game draws into the world goes through here. The file that includes this says what it is drawing:
//   TEXTURED  it has a texture            LIT      light falls on it (else it is its own light: a planet, a beam, eyes)
//   BLOCKS    it is made of blocks        ENTITY   it can flash red when hurt
//   GLINT     an enchantment's shimmer    NO_AIR   distance does not fade it (a planet is behind all the air there is)
//   WEATHER   rain and snow             SPLASHES a drop of rain may burst here
#include "/lib/world.glsl"
#include "/lib/sky.glsl"
#include "/lib/shadow.glsl"
#include "/lib/light.glsl"

#ifdef WATER
    #ifdef WORLD_EARTH
        #define SEES_SCENE
    #endif
    #ifdef FRAGMENT
        #include "/lib/water.glsl"
    #endif
#endif

uniform mat4 gbufferModelViewInverse;
uniform vec3 cameraPosition;
uniform float frameTimeCounter;

#ifdef VERTEX
#ifdef BLOCKS
in vec2 mc_Entity;
in vec4 at_midBlock;
flat out float kind;
flat out float shine;
flat out float leaf;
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
#ifdef IRIS_FEATURE_BLOCK_EMISSION_ATTRIBUTE
    shine = clamp(at_midBlock.w / 15.0, 0.0, 1.0);
#else
    shine = 0.0;
#endif
    leaf = kind > 2.5 && kind < 3.5 ? 1.0 : 0.0;
    // Grass and flowers are two crossed sheets, the only faces that point between the axes. Lit as sheets they are darker
    // than the ground they grow from, so they are lit as the ground is. The model's own normal is asked, not the turned one:
    // a ship flying at a slant is no flower.
    if (abs(gl_Normal.x) > 0.3 && abs(gl_Normal.z) > 0.3 && abs(gl_Normal.y) < 0.3) {
        normal = vec3(0.0, 1.0, 0.0);
        leaf = shine > 0.0 ? 0.0 : 0.7;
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
flat in float shine;
flat in float leaf;
#else
const float leaf = 0.0;
#endif
in vec4 tint;
in vec2 uv;
in vec2 lamp;
in vec3 normal;
in vec3 playerPos;

/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 result;


#ifdef WATER
vec4 water(vec3 n, vec3 sun) {
    float distance = length(playerPos);
    vec3 dir = playerPos / max(distance, 1.0e-4);
    vec3 ripple = n.y > 0.5 ? waterNormal(playerPos.xz + cameraPosition.xz, frameTimeCounter, distance) : n;
    if (dot(ripple, dir) > 0.0) {
        ripple = -ripple;
    }
    float mirror = mirrorAmount(max(dot(-dir, ripple), 0.0));
    vec3 bounced = reflect(dir, ripple);
    bounced.y = abs(bounced.y);
    vec3 light = lightOn(playerPos, vec3(0.0, 1.0, 0.0), lamp, 0.0, sun);
    vec3 body = waterBody(toLinear(tint.rgb), light);
    vec3 mirrored = skyColour(bounced, sun) * lamp.y * lamp.y;
    vec3 key = keyDirection(sun);
    vec3 sparkle = vec3(0.0);
    #ifdef HAS_SHADOWS
    float glitter = pow(max(dot(bounced, key), 0.0), 260.0);
    if (glitter > 0.002) {
        sparkle = keyLight(sun) * glitter * 6.0 * sunReaches(playerPos, vec3(0.0, 1.0, 0.0), 1.0) * lamp.y;
    }
    #endif
    #ifdef SEES_SCENE
    if (isEyeInWater == 0) {
        vec4 seen = mirroredScene(playerPos, bounced);
        mirrored = mix(mirrored, seen.rgb, seen.a) + sparkle;
        // The bottom, bent by the ripples and hidden by depth. Something standing out of the water must not be bent into it.
        vec2 screen = gl_FragCoord.xy / vec2(viewWidth, viewHeight);
        float depth = texture(depthtex1, screen).r;
        float thick = max(length(viewAt(screen, depth)) - distance, 0.0);
        vec2 bent = screen + ripple.xz * 0.55 * min(thick, 3.0) / (3.0 + distance);
        float bentDepth = texture(depthtex1, bent).r;
        if (bentDepth > gl_FragCoord.z) {
            screen = bent;
            thick = max(length(viewAt(bent, bentDepth)) - distance, 0.0);
        }
        vec3 clear = seenThrough(thick) * (1.0 - mirror);
        vec3 other = body * ownLight(thick) * (1.0 - mirror) + mirrored * mirror;
        float shore = FOAM * step(0.9, n.y) * lamp.y * (1.0 - smoothstep(0.10, 0.55, thick + 0.25 * sin(frameTimeCounter * 1.3 + dot(playerPos.xz + cameraPosition.xz, vec2(1.7, 2.3)))));
        clear *= 1.0 - shore;
        other = mix(other, light * 0.75, shore);
        // The bottom already has its air; only what the water adds still needs some.
        vec4 air = airAlong(playerPos, sun);
        return vec4(texture(colortex5, screen).rgb * clear + mix(other, air.rgb * (1.0 - clear), air.a), 1.0);
    }
    #endif
    float solid = isEyeInWater == 1 ? 0.35 : mix(0.68, 0.98, mirror);
    return vec4(throughAir(mix(body, mirrored + sparkle, mirror), playerPos, sun), solid);
}
#endif

void main() {
    vec4 colour = tint;
#ifdef COLORWHEEL
    vec2 lamps;
    float corners;
    vec4 flash;
    clrwl_computeFragment(texture(gtexture, uv), colour, lamps, corners, flash);
    colour.rgb = mix(colour.rgb, flash.rgb, flash.a);
    vec2 lamp = clamp((lamps - 1.0 / 32.0) * 16.0 / 15.0, 0.0, 1.0);
#elif defined TEXTURED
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

#if defined WEATHER || defined SPLASHES && defined WORLD_EARTH
    // The game paints rain blue, and flakes that have no side to turn to the sun would take the blue of the shade. A drop is clear and a flake
    // is white, and both show the light round them: the sky low down, and lamps near by.
    vec3 dir = normalize(playerPos);
    #ifdef WEATHER
    vec3 round = skyColour(normalize(vec3(dir.x, 0.12, dir.z)), sun);
    result = colour.b > colour.r * 1.3 ? vec4(round * 1.1 + skyLight(sun) * 0.06 + lampLight(lamp.x) * 0.3, colour.a * 0.3)
                                       : vec4(round * 1.5 + skyLight(sun) * 0.12 + lampLight(lamp.x) * 0.5, colour.a * 0.8);
    return;
    #else
    // Where a drop bursts the game draws a spark in one of three blues, 204 of 255 each time. Nothing else is painted in them. It is drawn
    // without see-through, so it is dimmer than the drop instead of clearer.
    if (abs(colour.b - 0.8) < 0.006 && colour.r < 0.29 && abs(colour.g - 0.212 - 0.733 * colour.r) < 0.008) {
        vec3 round = skyColour(normalize(vec3(dir.x, 0.12, dir.z)), sun);
        result = vec4(round * 0.75 + skyLight(sun) * 0.05 + lampLight(lamp.x) * 0.3, colour.a);
        return;
    }
    #endif
#endif

#ifdef LIT
    vec3 n = normalize(normal);
    #ifdef WATER
    if (kind > 0.5 && kind < 1.5) {
        result = water(n, sun);
        return;
    }
    #endif
    #ifdef BLOCKS
    if (kind > 1.5 && kind < 2.5) {
        // Lava lights itself.
        result = vec4(throughAir(linear * (0.9 + 0.2 * LAMP_SELF), playerPos, sun), colour.a);
        return;
    }
    #endif
    vec3 light = lightOn(playerPos, n, lamp, leaf, sun);
    #ifdef BLOCKS
    // A lamp is its own light, where its picture is bright: the flame shines and the iron round it does not.
    light += LAMP_SELF * shine * shine * smoothstep(0.10, 0.75, max(linear.r, max(linear.g, linear.b)));
    #endif
    linear *= light;
#endif
#ifndef NO_AIR
    linear = throughAir(linear, playerPos, sun);
#endif
    result = vec4(linear, colour.a);
}
#endif
