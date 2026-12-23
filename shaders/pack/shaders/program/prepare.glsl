// The sky, painted over the whole picture before anything else is drawn. Planets, land and ships then go on top, and no later
// pass touches a sky pixel again: that is what lets the game's planets stand in it.
#include "/lib/world.glsl"
#include "/lib/sky.glsl"
#ifdef VERTEX
out vec2 at;
void main() {
    gl_Position = ftransform();
    at = gl_MultiTexCoord0.xy;
}
#endif
#ifdef FRAGMENT
uniform mat4 gbufferModelViewInverse;
uniform mat4 gbufferProjectionInverse;
in vec2 at;
/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 result;
void main() {
    vec4 view = gbufferProjectionInverse * vec4(at * 2.0 - 1.0, 1.0, 1.0);
    vec3 dir = normalize(mat3(gbufferModelViewInverse) * (view.xyz / view.w));
    vec3 sun = sunDirection();
    vec3 sky = skyColour(dir, sun);
#if defined WORLD_EARTH
    float disc = smoothstep(0.99965, 0.99985, dot(dir, sun)) * smoothstep(-0.02, 0.01, dir.y);
    sky += vec3(9.0, 7.0, 4.6) * disc * (1.0 - rainStrength);
#elif defined WORLD_MOON
    sky += stars(dir);
    sky += vec3(12.0, 11.6, 11.0) * smoothstep(0.99965, 0.99985, dot(dir, sun));
    sky += vec3(0.30, 0.28, 0.25) * pow(max(dot(dir, sun), 0.0), 1800.0);
    // The dust storm is the game's own fog: when it closes in, it takes the sky too.
    sky = mix(sky, toLinear(fogColor), 1.0 - smoothstep(40.0, 180.0, fogEnd));
#elif defined WORLD_SPACE
    // The stars out here are the game's own (SpaceStarField); this adds the sun they never had.
    sky += vec3(12.0, 11.6, 11.0) * smoothstep(0.99965, 0.99985, dot(dir, sun));
    sky += vec3(0.30, 0.28, 0.25) * pow(max(dot(dir, sun), 0.0), 1800.0);
#elif defined WORLD_END
    sky += stars(dir) * 0.8;
#endif
    if (isEyeInWater == 1) {
        sky = vec3(0.010, 0.055, 0.085) * (0.15 + skyLight(sun) * 2.0);
    } else if (isEyeInWater > 1) {
        sky = toLinear(fogColor);
    }
    result = vec4(sky, 1.0);
}
#endif
