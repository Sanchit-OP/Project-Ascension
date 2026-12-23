// Light to screen. Colours up to about two thirds are left as they are, so a texture and a planet look like themselves;
// only what is brighter is rolled off toward white.
#ifdef VERTEX
out vec2 at;
void main() {
    gl_Position = ftransform();
    at = gl_MultiTexCoord0.xy;
}
#endif
#ifdef FRAGMENT
const int RGBA16F = 1;
/*
const int colortex0Format = RGBA16F;
*/
uniform sampler2D colortex0;
in vec2 at;
layout(location = 0) out vec4 result;
void main() {
    vec3 light = max(texture(colortex0, at).rgb, 0.0);
    const float KNEE = 0.55;
    vec3 over = max(light - KNEE, 0.0) / (1.0 - KNEE);
    light = min(light, vec3(KNEE)) + (1.0 - KNEE) * (1.0 - exp(-over));
    vec3 screen = pow(light, vec3(1.0 / 2.2));
    // Half a step of noise, so a dark sky is a slope and not a staircase.
    float noise = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    result = vec4(screen + (noise - 0.5) / 255.0, 1.0);
}
#endif
