#version 150
// First Light: Earth from orbit, and the light coming round it. The picture is laid out on a 1920 x 1080 sheet
// (tools/start_screens/light.py drew the design) that always fits the window whole and stands on its lower edge, so a
// taller window shows more sky and a wider one more of both sides. Light is added in linear space, as in kit.py.

uniform sampler2D ground;    // Earth's ground without light; village lamps in alpha (tools/start_screens/bake.py)
uniform vec2 window;         // in pixels
uniform float progress;      // how far the light has come round: 0 to 1
uniform float rise;          // 0 while loading, 1 when the sun is up
uniform float up;            // the camera looks up, away from Earth: 0 to 1
uniform float seconds;
uniform float opacity;

out vec4 result;

const float RADIUS = 1500.0;
const vec4 BAKED = vec4(-0.72, 0.72, 0.70, 1.0);        // the part of the disc in `ground`: left, right, low, high
const float FIRST = -52.0;                              // degrees along Earth's edge: out of sight, bottom left
const float LAST = 21.0;                                // where the sun comes up
const vec3 AIR = vec3(0.0916, 0.3489, 1.0);             // (86, 158, 255) in linear light

vec3 lin(float r, float g, float b) {
    return pow(vec3(r, g, b) / 255.0, vec3(2.2));
}

float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

vec3 stars(vec2 at, float scale) {
    const float CELL = 37.0;
    vec2 cell = floor(at / CELL);
    float a = hash(cell + 3.7), b = hash(cell + 91.3), c = hash(cell + 47.1), d = hash(cell + 12.9);
    vec2 away = (at - (cell + 0.1 + 0.8 * vec2(a, b)) * CELL) * scale;
    float strength = (pow(c, 9.0) * 0.9 + 0.05) * (0.86 + 0.14 * sin(seconds * (0.4 + d) + a * 40.0));
    strength *= step(hash(cell + 27.3), 0.72 * min(scale, 1.0) * min(scale, 1.0) + 0.06);     // fewer in a small window
    vec3 tint = d < 0.34 ? vec3(1.0) : d < 0.67 ? lin(190.0, 214.0, 255.0) : lin(255.0, 226.0, 190.0);
    return tint * strength * exp(-dot(away, away) / (0.45 + 0.55 * strength));
}

vec3 glow(vec2 at, vec2 middle, float radius, vec3 colour, float strength, vec2 stretch) {
    return colour * strength * exp(-length((at - middle) / stretch) / radius * 2.2);
}

void main() {
    float scale = min(window.x / 1920.0, window.y / 1080.0);
    vec2 at = vec2((gl_FragCoord.x - window.x * 0.5) / scale + 960.0, 1080.0 - gl_FragCoord.y / scale);

    vec2 EARTH = vec2(1190.0, 2150.0 + 900.0 * up);

    vec3 light = lin(2.0, 3.0, 7.0) + glow(at, vec2(1500.0, 420.0), 900.0, lin(30.0, 44.0, 86.0), 0.20, vec2(1.3, 0.8));

    vec2 p = vec2(at.x - EARTH.x, EARTH.y - at.y) / RADIUS;
    float far = length(p);
    float outside = (far - 1.0) * RADIUS;                // sheet pixels above Earth's edge
    float height = 0.10 + 0.50 * rise;
    vec3 sun = vec3(sin(radians(LAST)) * height, cos(radians(LAST)) * height, -sqrt(1.0 - height * height));
    float cover = clamp(0.5 - outside * scale, 0.0, 1.0);

    if (cover < 1.0) {
        light += stars(at - vec2(0.0, 90.0 * up), scale) * (1.0 - cover);
        float facing = dot(p / far, sun.xy);
        float day = smoothstep(-0.30, 0.42, facing);
        float above = max(far - 1.0, 0.0);
        float air = exp(-above / 0.01033) * 0.62 + exp(-above / 0.042) * 0.15;
        light += (AIR * day + lin(255.0, 128.0, 58.0) * smoothstep(-0.42, -0.08, facing) * (1.0 - day) * 0.5) * air;
    }
    if (cover > 0.0) {
        float r = min(far, 0.9999);
        vec3 d = vec3(p * (r / far), sqrt(1.0 - r * r));
        vec4 map = texture(ground, vec2((d.x - BAKED.x) / (BAKED.y - BAKED.x), (BAKED.w - d.y) / (BAKED.w - BAKED.z)));
        float facing = dot(d, sun);
        float day = smoothstep(-0.06, 0.55, facing) * clamp(facing * 1.15 + 0.12, 0.0, 1.0);
        float rim = pow(1.0 - d.z, 7.3);
        vec3 body = pow(map.rgb, vec3(2.2)) * (0.006 + day * 1.7) * (1.0 - 0.6 * rim);
        body += AIR * rim * smoothstep(-0.12, 0.5, facing) * 0.171;
        float dusk = (facing - 0.02) / 0.075;
        body += lin(255.0, 116.0, 52.0) * exp(-dusk * dusk) * 0.0306 * (0.35 + rim);
        body += lin(255.0, 186.0, 96.0) * map.a * 0.8 * (1.0 - smoothstep(-0.12, 0.10, facing));
        light = mix(light, body, cover);
    }

    // The thread of light along the edge, ending in the sun.
    float end = mix(FIRST, LAST, progress);
    float along = degrees(atan(p.x, p.y));
    float begun = smoothstep(FIRST - 4.0, FIRST + 16.0, along);
    float thread = begun * (1.0 - smoothstep(end - 0.25, end + 0.05, along));
    float haze = begun * (1.0 - smoothstep(end - 9.0, end + 1.5, along));
    float line = outside / max(2.2, 1.3 / scale);
    vec3 edge = mix(lin(104.0, 168.0, 255.0), lin(255.0, 206.0, 146.0), smoothstep(end - 34.0, end, along));
    light += edge * (1.0 - rise) * (thread * exp(-line * line) * 1.5
            + haze * (exp(-abs(outside) / 13.0) * 0.42 + exp(-abs(outside) / 60.0) * 0.10));

    vec2 head = EARTH + RADIUS * vec2(sin(radians(end)), -cos(radians(end)));
    float size = mix(0.52, 1.15, rise) * (1.0 + 0.025 * sin(seconds * 1.7));   // it breathes, so a long wait never looks frozen
    light += glow(at, head, 30.0 * size, lin(255.0, 250.0, 236.0), 2.6, vec2(1.0));
    light += glow(at, head, 120.0 * size, lin(255.0, 196.0, 120.0), 0.9, vec2(1.0));
    light += glow(at, head, 420.0 * size, lin(255.0, 132.0, 66.0), 0.17, vec2(1.5, 0.75));
    light += glow(at, head, 900.0 * size, lin(120.0, 150.0, 255.0), 0.10, vec2(1.8, 0.35));

    // From light to a picture: a soft shoulder for the sun, then a little noise so the dark sky does not band.
    light = mix(light, 1.0 - 0.3 * exp(-(light - 0.7) / 0.3), step(0.7, light));
    vec3 picture = pow(clamp(light, 0.0, 1.0), vec3(1.0 / 2.2));
    float side = 0.55 * (1.0 - smoothstep(0.0, 0.52, gl_FragCoord.x / window.x)) * rise;   // so words stay readable
    picture = mix(picture, vec3(2.0, 4.0, 9.0) / 255.0, side);
    float foot = 0.78 * (1.0 - up) * (1.0 - smoothstep(20.0, 170.0, gl_FragCoord.y / scale)) * rise;
    picture = mix(picture, vec3(2.0, 3.0, 6.0) / 255.0, foot);
    picture += (hash(gl_FragCoord.xy) - 0.5) / 255.0;
    result = vec4(picture * opacity, opacity);
}
