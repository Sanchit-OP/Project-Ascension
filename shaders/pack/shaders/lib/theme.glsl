// Every theme is one block of numbers; the code that reads them is the same for all. Colours are linear light. What must hold
// in all of them is not here but in the worlds (lib/world.glsl): no air over the Moon or in space, a red sun in the Nether.
//
//   SUN_TONE, SHADE_TONE   multiply direct light, and light from everywhere (the sky, the ground, the floor)
//   FLOOR_GAIN             how much is seen where no light reaches
//   DAY_, NIGHT_, DUSK_    Earth's sky: overhead and at the horizon; DUSK_HIGH is the sky over the sunset's band
//   HAZE_AMOUNT            how fast Earth's air hides things, a block; MIST is what gathers low and in the evening
//   SHAFTS                 sunlight seen in the air between shadows
//   WATER_*, FOAM         the theme's own water colour and how far it takes over from the biome's (the fourth number), how much
//                          light it gives back, how soon depth hides the bottom (more is murkier), and white at the shore
//   LAMP_*                 lamplight: its colour, how far it spreads, how bright a lamp itself is
//   GLOW_*                 light that spills round bright things: how much, how wide (0 tight, 1 wide)
//   GRADE_*                the finished picture: exposure, colour strength, contrast round middle grey, tint of darks and lights
#include "/lib/options.glsl"

// Where there is no air nothing colours sunlight: a theme may make it stronger or weaker there, hardly warmer. A warm sun on
// the grey Moon is the amber ground other packs give it.
#if defined WORLD_MOON || defined WORLD_SPACE
    #define TINT_KEPT 0.12
#elif defined WORLD_END
    #define TINT_KEPT 0.40
#else
    #define TINT_KEPT 1.0
#endif
vec3 worldTint(vec3 tone) {
    float strength = dot(tone, vec3(0.30, 0.55, 0.15));
    // Pale ground under a black sky is close to white already, so a strong sun is held back there.
    return mix(vec3(mix(1.0, strength, 0.4 + 0.6 * TINT_KEPT)), tone, TINT_KEPT);
}

#if THEME == THEME_FILM
    // Late sun and long shadows: strong warm light, cool shade, light seen in the air.
    const vec3 SUN_TONE = vec3(1.72, 1.26, 0.74);
    const vec3 SHADE_TONE = vec3(0.36, 0.52, 0.70);
    const float FLOOR_GAIN = 0.8;
    const vec3 DAY_HIGH = vec3(0.030, 0.150, 0.330);
    const vec3 DAY_LOW = vec3(0.860, 0.700, 0.480);
    const vec3 NIGHT_HIGH = vec3(0.0016, 0.0036, 0.0095);
    const vec3 NIGHT_LOW = vec3(0.0080, 0.0165, 0.0330);
    const vec3 DUSK_LOW = vec3(1.90, 0.56, 0.09);
    const vec3 DUSK_HIGH = vec3(0.360, 0.150, 0.210);
    const vec3 MOONLIGHT = vec3(0.070, 0.115, 0.185);
    const float HAZE_AMOUNT = 0.00105;
    const float MIST = 1.0;
    #define HAS_SHAFTS
    const float SHAFTS = 1.0;
    const vec3 LAMP_TONE = vec3(1.30, 0.62, 0.22);
    const float LAMP_REACH = 1.0;
    const float LAMP_SELF = 3.4;
    const float GLOW_AMOUNT = 0.85;
    const float GLOW_WIDTH = 0.55;
    const float GRADE_LIGHT = 0.94;
    const float GRADE_COLOUR = 1.12;
    const float GRADE_CONTRAST = 1.24;
    const vec3 GRADE_DARKS = vec3(0.84, 1.00, 1.10);
    const vec3 GRADE_LIGHTS = vec3(1.10, 1.00, 0.82);
    const float GRADE_KNEE = 0.30;
    const float CORNERS = 0.34;
    // Adventure's turquoise. Its numbers copied straight come out green here, because this sun is warm: more blue in the water gives the same
    // colour on screen. Less white at the shore than Adventure has.
    const float WATER_GAIN = 1.5;
    const vec4 WATER_OWN = vec4(0.020, 0.450, 0.740, 0.80);
    const float WATER_CLEAR = 0.45;
    const float FOAM = 0.3;
#elif THEME == THEME_STORYBOOK
    // Painted: three steps of light, lilac shade, cream air, and brush and ink in the final pass.
    #define PAINTED
    const vec3 SUN_TONE = vec3(1.14, 1.05, 0.83);
    const vec3 SHADE_TONE = vec3(1.12, 0.98, 1.52);
    const float FLOOR_GAIN = 1.8;
    const vec3 DAY_HIGH = vec3(0.190, 0.540, 0.780);
    const vec3 DAY_LOW = vec3(1.200, 1.020, 0.740);
    const vec3 NIGHT_HIGH = vec3(0.0110, 0.0120, 0.0420);
    const vec3 NIGHT_LOW = vec3(0.0420, 0.0380, 0.1050);
    const vec3 DUSK_LOW = vec3(1.70, 0.66, 0.34);
    const vec3 DUSK_HIGH = vec3(0.640, 0.300, 0.560);
    const vec3 MOONLIGHT = vec3(0.110, 0.115, 0.230);
    const float HAZE_AMOUNT = 0.00105;
    const float MIST = 0.4;
    const float SHAFTS = 0.0;
    const vec3 LAMP_TONE = vec3(1.20, 0.72, 0.34);
    const float LAMP_REACH = 1.1;
    const float LAMP_SELF = 2.0;
    const float GLOW_AMOUNT = 0.55;
    const float GLOW_WIDTH = 0.75;
    const float GRADE_LIGHT = 0.98;
    const float GRADE_COLOUR = 1.14;
    const float GRADE_CONTRAST = 0.94;
    const vec3 GRADE_DARKS = vec3(1.06, 0.96, 1.10);
    const vec3 GRADE_LIGHTS = vec3(1.04, 1.00, 0.93);
    const float GRADE_KNEE = 0.45;
    const float CORNERS = 0.0;
    const float WATER_GAIN = 1.2;
    const vec4 WATER_OWN = vec4(0.050, 0.330, 0.480, 0.55);
    const float WATER_CLEAR = 0.7;
    const float FOAM = 0.7;
#elif THEME == THEME_SURVIVAL
    // Cold, thick air; nights you need a lantern for.
    const vec3 SUN_TONE = vec3(0.62, 0.60, 0.55);
    const vec3 SHADE_TONE = vec3(0.50, 0.54, 0.55);
    const float FLOOR_GAIN = 0.30;
    const vec3 DAY_HIGH = vec3(0.150, 0.185, 0.205);
    const vec3 DAY_LOW = vec3(0.270, 0.300, 0.295);
    const vec3 NIGHT_HIGH = vec3(0.0005, 0.0008, 0.0014);
    const vec3 NIGHT_LOW = vec3(0.0016, 0.0024, 0.0034);
    const vec3 DUSK_LOW = vec3(0.620, 0.190, 0.060);
    const vec3 DUSK_HIGH = vec3(0.120, 0.085, 0.085);
    const vec3 MOONLIGHT = vec3(0.016, 0.024, 0.034);
    const float HAZE_AMOUNT = 0.00550;
    const float MIST = 1.8;
    #define HAS_SHAFTS
    const float SHAFTS = 0.32;
    const vec3 LAMP_TONE = vec3(1.80, 0.66, 0.14);
    const float LAMP_REACH = 0.55;
    const float LAMP_SELF = 2.6;
    const float GLOW_AMOUNT = 1.0;
    const float GLOW_WIDTH = 0.9;
    const float GRADE_LIGHT = 1.0;
    const float GRADE_COLOUR = 0.62;
    const float GRADE_CONTRAST = 1.12;
    const vec3 GRADE_DARKS = vec3(0.92, 1.02, 1.04);
    const vec3 GRADE_LIGHTS = vec3(1.04, 1.00, 0.90);
    const float GRADE_KNEE = 0.50;
    const float CORNERS = 0.42;
    const float WATER_GAIN = 0.8;
    const vec4 WATER_OWN = vec4(0.050, 0.085, 0.075, 0.65);
    const float WATER_CLEAR = 1.9;
    const float FOAM = 0.0;
#elif THEME == THEME_ADVENTURE
    // Holiday light: deep blue sky, turquoise water, every colour turned up, shade that is never dull.
    const vec3 SUN_TONE = vec3(1.22, 1.12, 0.90);
    const vec3 SHADE_TONE = vec3(0.86, 1.04, 1.26);
    const float FLOOR_GAIN = 1.9;
    const vec3 DAY_HIGH = vec3(0.032, 0.210, 0.780);
    const vec3 DAY_LOW = vec3(0.400, 0.780, 1.050);
    const vec3 NIGHT_HIGH = vec3(0.0040, 0.0085, 0.0420);
    const vec3 NIGHT_LOW = vec3(0.0150, 0.0420, 0.1250);
    const vec3 DUSK_LOW = vec3(1.75, 0.52, 0.10);
    const vec3 DUSK_HIGH = vec3(0.620, 0.170, 0.440);
    const vec3 MOONLIGHT = vec3(0.110, 0.190, 0.360);
    const float HAZE_AMOUNT = 0.00042;
    const float MIST = 0.3;
    #define HAS_SHAFTS
    const float SHAFTS = 0.45;
    const vec3 LAMP_TONE = vec3(1.35, 0.74, 0.30);
    const float LAMP_REACH = 1.2;
    const float LAMP_SELF = 2.8;
    const float GLOW_AMOUNT = 0.55;
    const float GLOW_WIDTH = 0.4;
    const float GRADE_LIGHT = 0.98;
    const float GRADE_COLOUR = 1.20;
    const float GRADE_CONTRAST = 1.04;
    const vec3 GRADE_DARKS = vec3(0.96, 1.00, 1.08);
    const vec3 GRADE_LIGHTS = vec3(1.02, 1.00, 0.97);
    const float GRADE_KNEE = 0.42;
    const float CORNERS = 0.0;
    const float WATER_GAIN = 1.5;
    const vec4 WATER_OWN = vec4(0.012, 0.520, 0.560, 0.80);
    const float WATER_CLEAR = 0.45;
    const float FOAM = 0.55;
#else
    // Clear: the blocks' own colours under honest light. The look of the proof.
    const vec3 SUN_TONE = vec3(1.0);
    const vec3 SHADE_TONE = vec3(1.0);
    const float FLOOR_GAIN = 1.0;
    const vec3 DAY_HIGH = vec3(0.115, 0.270, 0.660);
    const vec3 DAY_LOW = vec3(0.520, 0.680, 0.900);
    const vec3 NIGHT_HIGH = vec3(0.0022, 0.0036, 0.0090);
    const vec3 NIGHT_LOW = vec3(0.0085, 0.0125, 0.0270);
    const vec3 DUSK_LOW = vec3(1.25, 0.47, 0.12);
    const vec3 DUSK_HIGH = vec3(0.250, 0.190, 0.300);
    const vec3 MOONLIGHT = vec3(0.075, 0.105, 0.165);
    const float HAZE_AMOUNT = 0.00055;
    const float MIST = 0.0;
    const float SHAFTS = 0.0;
    const vec3 LAMP_TONE = vec3(1.05, 0.60, 0.29);
    const float LAMP_REACH = 1.0;
    const float LAMP_SELF = 1.8;
    const float GLOW_AMOUNT = 0.22;
    const float GLOW_WIDTH = 0.3;
    #define NO_GRADE
    const float GRADE_KNEE = 0.55;
    const float CORNERS = 0.0;
    const float WATER_GAIN = 1.0;
    const vec4 WATER_OWN = vec4(0.0);
    const float WATER_CLEAR = 0.8;
    const float FOAM = 0.0;
#endif
