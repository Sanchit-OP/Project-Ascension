// The shadow map: what the sun sees. Bent so that near the camera a texel is a few centimetres and far away a block.

#if SHADOWS == 1
const int shadowMapResolution = 1024;
const int SHADOW_TAPS = 4;
#elif SHADOWS == 2
const int shadowMapResolution = 2048;
const int SHADOW_TAPS = 6;
#else
const int shadowMapResolution = 4096;
const int SHADOW_TAPS = 12;
#endif
const float shadowDistance = 112.0;
const float shadowDistanceRenderMul = 1.0;
const float sunPathRotation = 0.0;
const bool shadowHardwareFiltering = true;

vec3 bendShadow(vec3 clip) {
    float r = length(clip.xy);
    clip.xy /= 0.12 + 0.88 * r;
    clip.z *= 0.25;
    return clip;
}

#if defined FRAGMENT && defined HAS_SHADOWS
uniform mat4 shadowModelView;
uniform mat4 shadowProjection;
uniform sampler2DShadow shadowtex1;

// 1 in the light, 0 in shadow, fading to lit past the map's edge.
float sunReaches(vec3 playerPos, vec3 normal, float facing) {
    float distance = length(playerPos.xz);
    float edge = smoothstep(shadowDistance * 0.86, shadowDistance * 0.98, distance);
    if (edge >= 1.0) {
        return 1.0;
    }
    // Step off the surface before looking up, more where the light grazes it, or it would shade itself in stripes.
    float r = length((shadowProjection * (shadowModelView * vec4(playerPos, 1.0))).xy);
    vec3 lifted = playerPos + normal * (0.035 + 0.16 * r) * (1.6 - facing);
    vec3 clip = bendShadow((shadowProjection * (shadowModelView * vec4(lifted, 1.0))).xyz);
    vec3 at = clip * 0.5 + 0.5;
    float turn = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) * 6.2831853;
    float sum = 0.0;
    for (int i = 0; i < SHADOW_TAPS; i++) {
        float a = turn + float(i) * 2.3999632;
        vec2 offset = vec2(cos(a), sin(a)) * sqrt((float(i) + 0.5) / float(SHADOW_TAPS)) * SHADOW_SOFTNESS / 2048.0;
        sum += texture(shadowtex1, vec3(at.xy + offset, at.z));
    }
    return mix(sum / float(SHADOW_TAPS), 1.0, edge);
}
#endif
