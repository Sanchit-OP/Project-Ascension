// Water: what it hides by its depth, what it mirrors, and how it moves.

// Light the water itself gives back, by its biome's tint.
vec3 waterBody(vec3 linearTint, vec3 light) {
    return mix(linearTint, WATER_OWN.rgb, WATER_OWN.a) * vec3(0.165, 0.231, 0.253) * WATER_GAIN * light;
}

// How much still comes through from behind so much water, red going first, and how much of its own light so much of it gives back.
vec3 seenThrough(float thick) {
    return exp(-thick * WATER_CLEAR * vec3(0.40, 0.125, 0.105));
}

float ownLight(float thick) {
    return 1.0 - exp(-thick * WATER_CLEAR * 0.26);
}

float mirrorAmount(float facingUs) {
    return 0.03 + 0.97 * pow(1.0 - facingUs, 5.0);
}

// Ripples from four moving waves, as a slope rather than a height. Far away they are smaller than a pixel and lie down.
vec3 waterNormal(vec2 p, float t, float distance) {
    vec2 slope = vec2(0.0);
    slope += vec2(0.80, 0.60) * cos(dot(p, vec2(0.80, 0.60)) * 0.9 + t * 1.1) * 0.030;
    slope += vec2(-0.55, 0.83) * cos(dot(p, vec2(-0.55, 0.83)) * 1.7 + t * 1.5) * 0.026;
    slope += vec2(0.25, -0.97) * cos(dot(p, vec2(0.25, -0.97)) * 3.1 - t * 2.1) * 0.020;
    slope += vec2(-0.93, -0.36) * cos(dot(p, vec2(-0.93, -0.36)) * 5.3 + t * 2.9) * 0.014;
    slope *= mix(1.0, 0.35, smoothstep(20.0, 120.0, distance));
    return normalize(vec3(-slope.x, 1.0, -slope.y));
}

#ifdef SEES_SCENE
// The picture as it stood before anything clear was drawn (program/deferred.glsl), and its depth.
uniform sampler2D colortex5;
uniform sampler2D depthtex1;
uniform mat4 gbufferModelView;
uniform mat4 gbufferProjection;
uniform mat4 gbufferProjectionInverse;
uniform float viewWidth;
uniform float viewHeight;

vec3 viewAt(vec2 screen, float depth) {
    vec4 v = gbufferProjectionInverse * vec4(vec3(screen, depth) * 2.0 - 1.0, 1.0);
    return v.xyz / v.w;
}

vec3 toScreen(vec3 view) {
    vec4 clip = gbufferProjection * vec4(view, 1.0);
    return clip.xyz / clip.w * 0.5 + 0.5;
}

// What lies along a mirrored ray, if the picture holds it: rgb, and how sure (a).
vec4 mirroredScene(vec3 playerPos, vec3 dir) {
    vec3 at = (gbufferModelView * vec4(playerPos, 1.0)).xyz;
    vec3 along = mat3(gbufferModelView) * dir;
    float stride = 0.4 + 0.02 * length(playerPos);
    vec3 before = at;
    for (int i = 0; i < 18; i++) {
        before = at;
        at += along * stride;
        if (at.z > -0.05) {
            return vec4(0.0);
        }
        vec3 s = toScreen(at);
        if (any(lessThan(s.xy, vec2(0.0))) || any(greaterThan(s.xy, vec2(1.0)))) {
            return vec4(0.0);
        }
        float depth = texture(depthtex1, s.xy).r;
        if (depth < 1.0 && depth < s.z) {
            // Behind something: only a hit if it is not far behind, or a post would mirror as a wall.
            if (viewAt(s.xy, depth).z - at.z > stride * 2.0 + 1.0) {
                return vec4(0.0);
            }
            vec3 a = before;
            vec3 b = at;
            for (int k = 0; k < 5; k++) {
                vec3 middle = (a + b) * 0.5;
                s = toScreen(middle);
                if (texture(depthtex1, s.xy).r < s.z) {
                    b = middle;
                } else {
                    a = middle;
                }
            }
            vec2 margin = smoothstep(vec2(0.0), vec2(0.08), s.xy) * smoothstep(vec2(0.0), vec2(0.08), 1.0 - s.xy);
            return vec4(texture(colortex5, s.xy).rgb, margin.x * margin.y);
        }
        stride *= 1.33;
    }
    // Nothing in the way: the sky, with whatever planet stands in it.
    vec3 s = toScreen(along * 4000.0);
    if (along.z < -0.02 && all(greaterThan(s.xy, vec2(0.0))) && all(lessThan(s.xy, vec2(1.0)))
            && texture(depthtex1, s.xy).r >= 1.0) {
        vec2 margin = smoothstep(vec2(0.0), vec2(0.12), s.xy) * smoothstep(vec2(0.0), vec2(0.12), 1.0 - s.xy);
        return vec4(texture(colortex5, s.xy).rgb, margin.x * margin.y);
    }
    return vec4(0.0);
}
#endif
