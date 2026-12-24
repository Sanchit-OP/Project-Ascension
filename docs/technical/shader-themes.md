# Five looks for our shader pack

One pack, five themes, chosen in the game: **Video Settings, Shader Packs, Ascension, Shader Pack Settings, Theme**. Complementary stays
a separate pack beside ours. How the pack works and why we have one: [shaders.md](shaders.md).

**Picked (Sanchit, 2026-12-23): Film, with Adventure's water.** Film is what the pack starts in; the other four stay in the menu. The full
look of each world (section 6) is not built. Every picture is from a running client, in the same places with the same settings.

![Film's old water and the new](shaders/film-water.jpg)

![Eight places, five themes](shaders/themes.jpg)

## 1. The five

| Theme | In one line | Its best scene |
|---|---|---|
| **Clear** | The blocks' own colours under honest light: the look of the proof, with better water, leaves and lamps | [the Moon](shaders/theme-clear.jpg) |
| **Film** | Golden sun, cool deep shade, sunlight seen in the air, burning dusks | [dusk](shaders/theme-film.jpg) |
| **Storybook** | Painted: three tones of light, lilac shade, brush strokes, ink outlines, a sky laid down in washes | [the river](shaders/theme-storybook.jpg) |
| **Survival** | Cold, thick, grey air; nights that are black outside a lantern's pool. Only fire, lamps and the Nether keep their colour | [lanterns at night](shaders/theme-survival.jpg) |
| **Adventure** | Holiday light: deep blue sky, turquoise water, white shorelines, every colour turned up | [the river](shaders/theme-adventure.jpg) |

**The same in all five, on purpose:** a black sky and grey ground on the Moon, no haze in space, the red sun in the Nether. A theme
changes light and colour; it cannot give a world air it does not have (`lib/world.glsl` decides that, `lib/theme.glsl` cannot).

**Adventure's water in Film.** Copied number for number it comes out green, because Film's sun is warm: at noon the open river measures
0/160/158 there against 0/161/194 in Adventure. So the water itself was given more blue, and measures 10/150/177: Adventure's turquoise, a
little deeper. The white line at the shore is about half as strong as Adventure's. At dusk and at night it darkens with the light, as the
old water did. The picture of the five above still shows Film's old water.

**Decided in the night for Sanchit (2026-12-24), to be changed in the morning if wished:**

- **The water's blue is raised rather than copied.** The copy was green beside Film's gold, and what Sanchit liked was the turquoise. The
  numbers are the water lines of Film's block in `lib/theme.glsl`.
- **Less white at the shore than Adventure has:** the full line looks drawn on in Film's soft light.
- **Rain and snow are mended in all five themes**, because blue rain was a fault and no theme's style.
- **Sand no longer burns out at noon, in all five.** Under a high sun it was flat white with its texture gone (every pixel at the limit in Film and
  Adventure, 98 % in Storybook, 83 % in Clear). By day the brightest tones now roll off later and lit ground no longer glows; none is at the limit now. At
  dusk nothing changes: Film's dusk is the same picture as before, to the pixel. Older pictures in this document show noon ground a little brighter.

![Sand at noon, before and now](shaders/film-sand.jpg)

## 2. The settings

Four, and they work the same in every theme:

- **Shadow Quality:** Low, Medium, High.
- **Glow:** Off, Soft, The theme's own, Strong. Light that spills round lamps, lava and the sun.
- **Haze on Earth:** None, Light, The theme's own, Thick. Space and the Moon never have any.
- **Night on the Moon:** Off, 500 blocks away, 850 blocks away. The Moon's land is not made beyond some distance, and with no air the cut showed as a cliff against the sky. The ground
  now sinks into the dark before that, measured along the ground, so a ship high up still sees what lies under it. 500 is set (2026-12-24, waiting on Sanchit's nod); at 850 some cuts still
  show. With Distant Horizons off it falls at the render distance instead. The dark is black like the sky, not the fog's dark blue; only a dust storm keeps its own colour. It costs no frames that could be measured (209 and 217 a second against 207). It hides the cut under our shaders only; making more land on the server is the full cure.

Each was switched to its ends in a client (Glow and Haze off and at the top, Shadows low and high): no errors, and each does what it says.

## 3. Frame rates

Frames a second at 1920x1080, render distance 16, Distant Horizons on, RTX 4060 laptop on mains power, the game's window showing
(2026-12-23). Each number is the better of two runs taken in opposite orders (of four in space).

| Scene | Shaders off | Complementary Reimagined | Clear | Film | Storybook | Survival | Adventure |
|---|---|---|---|---|---|---|---|
| Earth, noon forest | 379 | 96 | 226 | 219 | 218 | 218 | 218 |
| Earth, the starter ship | 346 | 113 | 232 | 232 | 231 | 224 | 221 |
| Earth, 1,140 turning Create parts | 342 | 77 | 85 | 85 | 86 | 85 | 83 |
| Water: the river | 332 | 123 | 235 | 243 | 237 | 244 | 240 |
| The Moon | 485 | 232 | 291 | 289 | 290 | 287 | 288 |
| Space, Earth and the ship | 382 | 216 | 252 | 251 | 243 | 238 | 243 |
| The Nether | 466 | 128 | 426 | 427 | 391 | 424 | 426 |
| The End | 464 | 160 | 367 | 369 | 362 | 356 | 358 |

**Every theme is faster than Complementary in every scene: 1.1 to 3.3 times.** The five hardly differ from each other: the new passes are
small, and what a frame costs is mostly the land itself.

**Film's new water costs nothing** (2026-12-24, old, new, new, old at each place): by the river 226 and 241 before, 241 and 242 now; from
above it 254 and 255 before, 258 and 252 now.

Space is the closest race, and in the main run one reading of Storybook there fell to 178, under Complementary. So the two and Clear were timed
again in a fresh client, in turn, five times each: Storybook 239, 256, 255, 246, 255; Clear 251, 244, 245, 261, 258; Complementary 186, 214, 220, 215, 220.
On average that is 250, 252 and 211.

## 4. How it is built

- **A theme is one block of about thirty numbers** in `lib/theme.glsl`: sun, shade, sky by day, night and dusk, haze, lamps, water, glow,
  and how the finished picture is graded. The shared code reads them. A sixth theme would be a sixth block and a line in the menu.
- **New passes, all ours:**
  - *Glow:* bright things are found at a quarter of the size and spread at six widths. Where there is no air, only lamps and the sun
    itself count, or the lit ground would put a haze into the black sky.
  - *Sunlight in the air* (Film, Survival, Adventure; Earth only): twelve looks into the shadow map along each line of sight, at half
    the size.
  - *Water* (Earth): the bottom shows and fades with depth, ripples bend it, and the surface mirrors the land and any planet in the sky.
  - *Brush and ink* (Storybook): of the four corners round a pixel, the calmest gives its colour; ink goes where the depth breaks. The
    sky is skipped, or the stars would be painted over.
- **Leaves and grass** let sunlight through, in every theme. **A torch or lantern in the hand** lights the way.
- **What a theme does not use, it does not pay for:** its passes are switched off in `shaders.properties`.
- Every line is ours. Other packs were read for the format only.

## 5. My ranking, before the pick

1. **Film.** The most beautiful where we were weakest: its dusk and its lantern nights stand beside Complementary's, and it is still
   Minecraft's own blocks.
2. **Storybook.** The one nobody else has, and the best poster for the game. Second because brush strokes hide some of the texture art
   we draw, and a whole playthrough in it is a matter of taste.
3. **Adventure**, then **Clear**, then **Survival.** Adventure is the most cheerful, with the best water. Clear is the safe one. Survival
   has the best nights, but its days are too grey to live in.

The themes differ most on Earth. On the Moon and in space they are close to each other on purpose, because those skies must stay right.

**All five can stay in the pack**, since a theme that is not chosen costs nothing. The choice is which one is the default and gets the full
look; the others would follow along with what is shared.

## 6. What the full look of each world would cost, in Film

About **an hour of my time for each world, five to six hours in all**, best split into three sessions, with the game running for more than
half of it. That is judged from this round: five themes on every world took an hour and a quarter. After each session you would fly and
look. Room is what a frame of Film leaves before it is as slow as Complementary.

| World | What would be built | Room |
|---|---|---|
| **Earth** | Storms: wet ground that shines, lightning that lights the land, snowfall. Mornings with mist in the valleys. Each biome its own air. Nights that follow the Moon's phase in the sky | 5.9 ms, plenty |
| **The Nether** | Shadows and shafts from the red sun, which has none today: the largest single piece. Lava that lights what is near it, heat shimmer, the rot seen in the air | 5.5 ms, plenty |
| **The End** | Light from the void below, dust between the islands, crystals and the Dragon's breath that light the ground | 3.5 ms, enough |
| **The Moon** | Earthlight at night, dust storms lit by the sun, sharper long shadows. Little else: its plainness is the look | 0.9 ms, tight |
| **Space** | The sun's glare, planets that shade a ship behind them, lamps on a hull, the belt lit from one side | 0.6 ms, very tight |

Among many Create machines there is 1.2 ms of room, whatever the theme (Create's fast drawing is off under any pack: shaders.md,
section 4). Colorwheel was not downloaded; that question is still open.

## 7. Not checked yet

**Film was put in motion on 2026-12-24:** three moves of the camera (down the river, over the forest, across the Moon) and two fights,
photographed twenty times a second. Between one picture and the next the brightness of the whole frame never jumps in the camera moves, so
nothing flickers there. Ignis, the Netherite Monstrosity, the Ender Guardian, Harbinger, the Leviathan, a creeper's blast, lightning and a firework all draw as
they should.

**Rain and snow had a fault, in every theme, and it is mended.** The game paints rain dark blue and it was shown as painted; snowflakes took
the blue of the shade. Now a drop is clear and a flake is white, and both take the light round them: the sky by day, the sun at dusk, the
lanterns at night (`WEATHER` in `program/gbuffers.glsl`). Looked at in all five themes, by day, by night and in snow. The small splashes on
the ground were the game's blue until the second half of the night; they are grey now, dimmer than the drops because the game draws them without see-through
(`SPLASHES`). The shader knows them by their three blues, which no other picture of the game's uses; a resource pack that repaints them keeps its own colours.

![Splashes, before and now](shaders/film-splash.jpg)

**What the rain and sand mending costs: nothing that can be measured** (2026-12-24, 6:15 am, render distance 12, without Distant Horizons, six seconds a reading, the
game's window hidden, which makes every number lower than in play, so only the two columns may be compared; the first round, taken while the world was still being built, is left out):

| Scene | Before the mending | Now |
|---|---|---|
| Forest, noon | 183 fps, slowest 1% 8.0 ms | 170 and 175 fps, 8.4 and 8.3 ms |
| Sand and river, high noon | 195 fps, 7.7 ms | 190 and 202 fps, 8.9 and 7.4 ms |
| River in rain | 140 fps, 11.3 ms | 126 and 136 fps, 12.7 and 11.3 ms |
| Lanterns at night | 152 fps, 9.8 ms | 130 and 148 fps, 12.3 and 9.9 ms |

Every scene got faster from round to round, whichever pack was on, so the last two rounds are the pair to compare: they differ by 2 to 4%, three scenes
slower now and one faster.

![Rain and snow, before and now](shaders/film-rain.jpg)

**A ship under way and the last three bosses** (2026-12-24, 7 am). The starter ship was flown by the ship lab (lift 13, main engines 12: 36 blocks a second upward after
nine seconds, 3.6 degrees of tilt) with the camera beside it: hull, flames and smoke draw as they should, and no picture jumps in brightness against the next (at most 1.5 of
255). The Ancient Remnant (summon it with `has_necklace:1b`, or it digs itself in and sleeps), Maledictus and Scylla were called up close, and all three are right.

![In motion](shaders/film-motion.jpg)

![Film in its worlds](shaders/film-worlds.jpg)

Still open:

- No person has played with any theme. The moves were judged picture by picture, not by eye at full speed.
- Our own abilities' effects, and the mark on the hand.
- Motion and fights in the other four themes. Distant Horizons' far land was looked at on Earth only.
- Any other graphics card.
- **A long session.** After some 150 changes of world in 35 minutes the test client ran out of memory. The shaders were not what piled up
  (one pack and one pipeline in memory after 59 reloads): the client had kept 76 of the worlds it had left. Whether shaders play any part
  in that has not been tested, and it needs its own look.

## 8. Where it stands, and what comes next (2026-12-24, 7:15 am)

Done and committed on `claude/own-shaders-dd12f9`, not merged: the five themes, Film as the default with Adventure's water, rain, snow, splashes and noon sand mended, a ship and
every one of Cataclysm's big bosses seen in it, the frame rates after the mending (above) and against Complementary (`shaders.md`, section 3). The textures are on `claude/materials`,
also done and not merged.

**Decided in the night for Sanchit, to be changed if wished:** splashes are grey sparks, a little dimmer than the falling rain.

Next, in this order:

1. Our abilities' effects and the mark on the hand under Film, once the combat branch is merged; a fight in each of the other four themes.
2. The freezes of the graphics driver under any shader pack (`shaders.md`, section 3), with the world leak session.
3. Waits for Sanchit: merging both branches, the full look of each world in Film (section 6), and Colorwheel (a download).
