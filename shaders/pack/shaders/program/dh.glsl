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
uniform float far;
uniform float viewWidth;
uniform float viewHeight;
in vec4 tint;
in vec2 lamp;
in vec3 normal;
in vec3 playerPos;
flat in int matter;
/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 result;
void main() {
    // Near land draws itself: the far copy starts just inside its edge.
    if (length(playerPos) < far - 16.0) {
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
        lit = mix(waterBody(linear, lightOn(playerPos, vec3(0.0, 1.0, 0.0), lamp, 0.0, sun)), skyColour(bounced, sun), mirror);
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
