// The glow itself: the bright picture at six sizes, each smoothed, laid over one another.
#include "/lib/theme.glsl"
#ifdef VERTEX
#include "/program/screen.glsl"
#endif
#ifdef FRAGMENT
const bool colortex3MipmapEnabled = true;
uniform sampler2D colortex3;
in vec2 at;
/* RENDERTARGETS: 4 */
layout(location = 0) out vec4 result;

// A cubic curve through sixteen texels, read as four: without it the small sizes show as squares.
vec3 smooth_(float level) {
    vec2 size = vec2(textureSize(colortex3, int(level)));
    vec2 p = at * size - 0.5;
    vec2 cell = floor(p);
    vec2 f = p - cell;
    vec2 g = 1.0 - f;
    vec2 w0 = g * g * g / 6.0;
    vec2 w1 = (4.0 - 6.0 * f * f + 3.0 * f * f * f) / 6.0;
    vec2 w3 = f * f * f / 6.0;
    vec2 w2 = 1.0 - w0 - w1 - w3;
    vec2 low = w0 + w1;
    vec2 high = w2 + w3;
    vec2 a = (cell - 0.5 + w1 / low) / size;
    vec2 b = (cell + 1.5 + w3 / high) / size;
    return textureLod(colortex3, a, level).rgb * low.x * low.y + textureLod(colortex3, vec2(b.x, a.y), level).rgb * high.x * low.y
            + textureLod(colortex3, vec2(a.x, b.y), level).rgb * low.x * high.y + textureLod(colortex3, b, level).rgb * high.x * high.y;
}

void main() {
    vec3 sum = vec3(0.0);
    float total = 0.0;
    float weight = 1.0;
    for (int i = 0; i < 6; i++) {
        sum += smooth_(float(i)) * weight;
        total += weight;
        weight *= mix(0.45, 0.95, GLOW_WIDTH);
    }
    result = vec4(sum / total, 1.0);
}
#endif
