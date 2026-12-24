// Sunlight seen in the air: along each line of sight, how much of the air is out of shadow. Half size; Earth only, since only
// Earth has both air and a shadow map.
#include "/lib/world.glsl"
#include "/lib/sky.glsl"
#include "/lib/shadow.glsl"
#ifdef VERTEX
#include "/program/screen.glsl"
#endif
#ifdef FRAGMENT
uniform mat4 gbufferModelViewInverse;
uniform mat4 gbufferProjectionInverse;
uniform vec3 cameraPosition;
uniform sampler2D depthtex0;
in vec2 at;
/* RENDERTARGETS: 6 */
layout(location = 0) out vec4 result;
void main() {
    vec3 sun = sunDirection();
    vec3 light = keyLight(sun);
    if (isEyeInWater > 1 || dot(light, vec3(1.0)) < 0.002) {
        result = vec4(0.0);
        return;
    }
    vec4 view = gbufferProjectionInverse * vec4(vec3(at, texture(depthtex0, at).r) * 2.0 - 1.0, 1.0);
    vec3 ray = mat3(gbufferModelViewInverse) * (view.xyz / view.w);
    float reach = min(length(ray), shadowDistance * 0.92);
    vec3 dir = normalize(ray);
    vec3 key = keyDirection(sun);

    const int STEPS = 12;
    float noise = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    float evening = exp(-pow(sun.y / 0.30, 2.0));
    float sum = 0.0;
    for (int i = 0; i < STEPS; i++) {
        // More steps near the eye, where a shaft's edge is seen best.
        float a = (float(i) + noise) / float(STEPS);
        float distance = reach * a * a;
        float width = reach * 2.0 * a / float(STEPS);
        vec3 p = dir * distance;
        vec3 clip = bendShadow((shadowProjection * (shadowModelView * vec4(p, 1.0))).xyz) * 0.5 + 0.5;
        float height = p.y + cameraPosition.y - 63.0;
        float low = MIST * (0.35 + 1.65 * evening) * exp(-max(height, 0.0) / 28.0);
        // Under water light is lost within a few blocks.
        float left = isEyeInWater == 1 ? exp(-distance * 0.07) : 1.0 + low;
        sum += texture(shadowtex1, clip) * width * left;
    }
    // Haze throws light mostly onward: bright toward the sun, faint with it behind you.
    float toward = max(dot(dir, key), 0.0);
    float phase = 0.10 + 0.40 * toward * toward + 0.9 * pow(toward, 26.0);
    float open = smoothstep(0.0, 0.4, float(eyeBrightnessSmooth.y) / 240.0);
    float thick = isEyeInWater == 1 ? 0.007 : 0.0021 * SHAFTS * HAZE_SETTING * mix(0.35, 1.0, open);
    vec3 tone = isEyeInWater == 1 ? vec3(0.25, 0.65, 0.80) : vec3(1.0);
    result = vec4(light * tone * phase * (1.0 - exp(-sum * thick)), 1.0);
}
#endif
