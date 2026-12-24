// What the player chooses in Iris's menu (Video Settings, Shader Packs, Shader Pack Settings). A theme is a whole look; the
// settings below it work the same in every theme.
#define THEME 2 // [1 2 3 4 5]
#define SHADOWS 2 // [1 2 3]
#define GLOW 2 // [0 1 2 3]
#define HAZE 2 // [0 1 2 3]
#define MOON_NIGHT 500 // [0 500 850]

#define THEME_CLEAR 1
#define THEME_FILM 2
#define THEME_STORYBOOK 3
#define THEME_SURVIVAL 4
#define THEME_ADVENTURE 5

#if GLOW == 1
    const float GLOW_SETTING = 0.5;
#elif GLOW == 2
    const float GLOW_SETTING = 1.0;
#else
    const float GLOW_SETTING = 1.9;
#endif
#if HAZE == 0
    const float HAZE_SETTING = 0.0;
#elif HAZE == 1
    const float HAZE_SETTING = 0.5;
#elif HAZE == 2
    const float HAZE_SETTING = 1.0;
#else
    const float HAZE_SETTING = 2.0;
#endif
