# Our own shaders: can we, and should we

**Since this was written** the pack has five looks to choose from, with their own pictures and frame rates:
[shader-themes.md](shader-themes.md). The pictures and numbers below are of the first version, which lives on as the theme Clear; the pack now
starts in Film.

**Verdict (2026-12-23): go, recommended.** Sanchit decides; nothing past this proof is built until then.

| What a go needed | Result |
|---|---|
| Our scenes draw correctly | Yes: Earth, the Moon, space, the End's belt, the Nether, the End and a standing ship, looked at in a running client |
| No shader errors in Iris | None, in any of the five worlds |
| No slower than Complementary | 1.1 to 3.6 times as fast in eight scenes (section 3) |

- **What we get:** a pack in which the Moon, space and the Nether look the way we drew them. Neither Complementary pack does, and their
  licence stops us from fixing them.
- **What we give up:** on Earth Complementary is still the prettier one, and Create's fast drawing is off under any pack (section 4).
- **Kept either way:** the saw-toothed planets were our own renderer's fault, and that fix (commits `e6daad1` and `98eea64`) also mends
  them for everyone who plays with Complementary.
- **Seen by Claude, in pictures and frame times, on one laptop.** No person has played with it yet; section 7 lists what is unseen.

## 1. The same place, three ways

From the top: Earth at noon, at dusk and at night; the Moon; the starter ship in front of Earth; the End's belt; the Nether's forest and
its lava sea; the End.

![Nine places, three ways](shaders/worlds.jpg)

The ship on Earth, on the Moon and in space; 1,140 turning Create parts; a lake.

![A ship, machines and water, three ways](shaders/ships.jpg)

Night by a lantern with an item in hand (the mobs in the first column had burned up or left by the other two; photographed again, they are
right under ours, glowing eyes included); rain; under water in a glass tank; a dust storm on the Moon.

![What a player meets, three ways](shaders/player.jpg)

What I see in them: **the Moon, space and the Nether are right only in ours** (and, plainer, with shaders off). **On Earth
Complementary is still the prettier of the two**: its dusk, its night and its leaves are richer than our first version's.

## 2. What goes wrong under Complementary, and whose fault it is

Read from Iris 1.8.14's and Complementary r5.9.3's code, then matched to the pictures. Reimagined and Unbound fail the same way.

![Earth and the End's belt under Complementary: before our fix, and after it](shaders/teeth.jpg)

| Fault | Cause | Whose | Fixed for Complementary? |
|---|---|---|---|
| Saw teeth round a planet, a face cut like a pinwheel | The pack gives a whole triangle one corner's colour (`flat in vec4 glColor` in its `gbuffers_textured`). We shaded planets and halos by the colours of the corners, so each triangle became one flat colour | Ours: we relied on something a pack is free to change | **Yes** (commit `e6daad1`): the light is in the texture |
| The glow round the belt's core is a hard-edged disc | Texels with alpha under 0.1 are dropped, by the game's own shader as well as by the pack, so this one showed **with shaders off too** | Ours | **Yes** (`e6daad1` and `98eea64`): the glow's strength is in its colour, its alpha is one, and empty texels stay empty |
| The Moon's ground is amber | The pack's sunlight is warm (0.65, 0.55, 0.375) and is balanced by blue light it takes from the biome's sky colour. The Moon's sky is black, so only the warm half is left | The pack's | No. A blue sky colour would balance the ground and turn the Moon's sky blue |
| A grey haze over the Moon's horizon and across space | `dimension.world0=*`: any dimension the pack does not know gets the Overworld's sky and air | The pack's | No |
| The Nether's red sun is missing | Its `deferred1` pass repaints every pixel with no depth in plain Nether colour, and a sky body has no depth. The same rule erased Earth from the Moon's sky in the trailer's patched copy, which used the End's program | The pack's | No |

We may not ship a changed copy of Complementary: its licence forbids it. So the last three can only be right in a pack of ours.

**How a pack sees what we draw.** Our planets, halos and the belt use the game's plain "coloured picture" shader. With a pack on,
Iris swaps it for the pack's `gbuffers_textured`, the program packs write for odds and ends, and the pack is never told "this is a
planet". So anything we draw in the sky must be right as a plain picture: one colour a draw, light in the texture, alpha
one where it shows and nothing at all where it does not. Anything between is guesswork: a half-clear, dim picture is taken for campfire
smoke by Complementary and halved, and a solid black one picks up its haze as a faint square. Both were tried and photographed. `LitTextures` says so in the code.

## 3. Frame rates

Frames a second at 1920x1080, render distance 16, Distant Horizons on, RTX 4060 laptop on mains power (2026-12-23), with the pack as
committed. Every mode ran twice in the order off, Complementary, ours, ours, Complementary, off; the table shows the better run of each.

| Scene | Shaders off | Complementary Reimagined | Ours | Ours against Complementary |
|---|---|---|---|---|
| Earth, noon forest | 332, slowest 1% 6 ms | 93, slowest 1% 14 ms | 248, slowest 1% 7 ms | 2.7 times |
| Earth, the starter ship | 341, slowest 1% 5 ms | 113, slowest 1% 13 ms | 240, slowest 1% 7 ms | 2.1 times |
| Earth, 1,140 turning Create parts | 349, slowest 1% 5 ms | 70, slowest 1% 19 ms | 79, slowest 1% 16 ms | 1.1 times |
| Moon | 468, slowest 1% 4 ms | 217, slowest 1% 7 ms | 318, slowest 1% 5 ms | 1.5 times |
| Space, Earth ahead | 307, slowest 1% 8 ms | 168, slowest 1% 10 ms | 225, slowest 1% 8 ms | 1.3 times |
| Space, with the ship | 382, slowest 1% 4 ms | 228, slowest 1% 6 ms | 274, slowest 1% 5 ms | 1.2 times |
| Nether | 456, slowest 1% 4 ms | 127, slowest 1% 10 ms | 461, slowest 1% 4 ms | 3.6 times |
| End | 456, slowest 1% 4 ms | 160, slowest 1% 10 ms | 381, slowest 1% 4 ms | 2.4 times |

**Ours is faster in every scene: 1.1 to 3.6 times.** Against shaders off it keeps 68 % of the frames or more, except among many turning
Create parts, where it keeps 23 % (Complementary 20 %), because Create loses its fast drawing under any pack (section 4).
The timings were taken just before the last glow fix (`98eea64`), which only changes what is in a few small textures.
Arriving in space is slow for about ten seconds while the world loads, with shaders off too; that was let pass before timing.

### The same comparison in the world leak session's scenes (2026-12-24)

Its tool, its save and its way of measuring (`frame-rate.md` on `claude/relaxed-hopper-69cf69`): 1920 x 1080, render distance 12, **without Distant Horizons**, the camera
turning once around, 12 seconds a scene, two rounds. Average fps / average of the slowest 1%, round one and round two. "Shaders off" is that session's own reading of the
pack; the last column compares the median frame, because a freeze ruins an average.

| Scene | Shaders off | Complementary Reimagined | Ours, Film | Ours against Complementary |
|---|---|---|---|---|
| Forest | 349/150, 374/176 | 198/112, 203/109 | 75/1 (freeze), 190/7 (freeze) | 1.21 times |
| Village | 275/106, 307/141 | 168/89, 169/91 | 187/88, 200/100 | 1.15 times |
| Nether, plain Minecraft's roofed ground | 368/155, 368/152 | 247/117, 251/119 | 262/131, 311/156 | 1.13 times |
| End | 429/208, 429/207 | 194/119, 191/146 | 293/154, 204/5 (freeze) | 1.65 times |
| Fight, 40 mobs round the player | 281/128, 333/135 | 142/72, 170/91 | 199/91, 187/95 | 1.26 times |
| Create workshop | 318/145, 405/195 | 128/75, 131/93 | 135/76, 139/89 | 1.06 times |
| Moon | 299/121, 521/259 | 266/141, 263/161 | 334/191, 318/181 | 1.22 times |

- **Ours is faster in all seven scenes, but by 1.06 to 1.65 times, not by up to 3.6.** The table above this one was taken at render distance 16 with Distant Horizons, which our
  pack draws far more cheaply than Complementary does, and before Film with its mirrors in the water was the default.
- **The freezes** (4.1, 4.1 and 6.1 seconds, in three of our fourteen readings) are not our pack's: the graphics driver stops answering everybody for 3 to 8 seconds, and it did
  so 14 times in Complementary's 12 minutes too, each time between two scenes. It never happened in 352 readings of the shader lab, which runs another memory collector (ZGC, not G1); whether that is why is not known. See `freezes-not-only-distant-horizons.md`
  in the sessions' notes; the world leak session is looking for the cause.
- **Against plain Minecraft without shaders** (that session's plain readings): with our pack on, the game is ahead in the Nether (262 and 311 against 241 and 260) and in the forest
  (255 with the freeze left out, against 211), level in the village (187 and 200 against 190 and 195) and in the fight (199 and 187 against 224 and 187), and far behind in
  the End (293 against 789), where plain Minecraft has almost nothing to draw. All of this holds only without Distant Horizons.
- Both ran with this branch's modules, one launch each. A different order of the two was not tried.

## 4. Flywheel, Distant Horizons and ships

- **Flywheel turns itself off under any pack**, ours and Complementary alike: the log says `fell back from 'flywheel:indirect' to
  'flywheel:off'`, and the lab read its state in each mode. Create then draws moving parts one by one, the slow way. They look right
  and still turn, but 1,140 turning shafts, cogs and motors take our pack from 240 to 79 frames.
  **Colorwheel**, a separate mod, gives Flywheel a way to draw under Iris; it exists for 1.21.1 NeoForge and for the Flywheel we run
  (1.0.6), and a pack supports it by adding `clrwl_*` programs, which Complementary has.
- **Colorwheel tried under Film (2026-12-24, 1.3.3, in a test copy of the pack only).** Create's machinery looks as it does today, by day and at dusk, and
  throws shadows, which it does not today. 1,140 turning parts: 114 and 125 frames a second against 72 and 72; a floor of 800 cogwheels: 94 and 144 against 70 and 71
  (1920 x 1080, render distance 12, no Distant Horizons, each measured twice in turn). It needs sixteen small files and one guard in `lib/light.glsl`
  (`#if defined FRAGMENT && defined HAS_SHADOWS`): Colorwheel compiles functions a program never calls, Iris drops them. **Without them, whoever adds Colorwheel to our pack sees no
  moving machinery at all, only its shadows.** Looked at the same day on
  the Moon, in space, in the Nether, in the End and on the deck of a Sable ship, at rest and tumbling through the air: the wheels stay on the deck, and it looks as today everywhere, with shadows wherever our pack throws them (not in the Nether or the
  End). One small machine gains no frames (129 against 133). A hall of cogwheels about 100 blocks away was drawn too, which it is not today. Not tried: a second graphics card. **In the player pack since 2026-12-26** (Sanchit: "add colorwheel", after the lag at the base in the first
  evening of play): `pack/curseforge-extras.json`, players only; its two programs a world are written by `tools/build-shader-pack.py` like all the others.
- **Distant Horizons works with ours.** The pack has its own `dh_terrain` and `dh_water`, so the far land has the same light and haze as
  the near land and no seam showed on land. The sea had one: near a ship high up the near water was bluer, with a jagged edge, because the far water was one flat colour. Since 2026-12-24
  it is as clear as the near water, by the depth of its own bottom, at no cost that could be measured (135 frames a second against 137). With it off and on:
  ours 286 and 240 frames, Complementary 148 and 113, shaders off 721 and 341.
- **Far land stands in for near land that has not come yet (2026-12-24).** It used to cut itself away inside the render distance whether or not near land was there. A ship at 60 blocks a second
  100 blocks up flew behind a hole all the time: bare seabed and, inside that, the sky; at 200 blocks up only a sliver showed. It was so before the far sea was made clear too. Far land now stays where near
  land is sure to cover it later (`standsIn` in `program/dh.glsl`), and the sea is whole in both flights and right after a teleport. The Moon and the Nether are mended by the same rule and were flown over
  low; the End is left alone, its islands hang over nothing. Right after a teleport into the Nether some gaps still show. From the ground, before and after differ only in flames, lava and what walks about, so
  no boxy far tree sticks out. It costs at most 3 frames in 100 (sea looking down 138 and 142 against 141 and 145, standing on the Moon 168 against 174; the Nether shows no loss). A first
  reading of 139 against 213 on the Moon was the game still loading behind the camera: measure such things in both orders.
- **Ships.** The starter ship (4,275 blocks) was built, assembled by Sable and sent to the Moon and to space by our own crossing. It is lit
  with the world and casts a shadow on Earth and the Moon, under both packs. No fault of its own was found. It was standing still
  then; since 2026-12-24 a ship in full climb and its flames have been photographed too (`shader-themes.md`, section 7). Ropes have not.

## 5. The pack

`shaders/pack/` is ours, every line; other packs were read for the format only. About 1,250 lines do the work (`lib/`, `program/`), and
`tools/build-shader-pack.py` writes the 210 five-line files Iris wants, one set a world (`--check` fails if they are stale, `--zip OUT`
makes the file a player drops in).

- **Each thing is lit as it is drawn**, then a last step turns light into screen colours. The proof stopped there; glow, light in the air and
  mirroring water came with the themes.
- **The sky is painted first** and no later pass touches a sky pixel. That one choice is why planets, the Nether's sun and Earth
  over the Moon are simply there.
- **A folder a world** (`dimension.properties` names them by id): Earth has blue air, a warm dusk and moonlight; the Moon and space
  have no air, so black skies and hard shadows; the Nether's light comes from where its red sun hangs; the End is lit violet. What
  differs between worlds is the block of numbers at the top of `lib/world.glsl`.
- **The game's own fog still counts**, so a dust storm, the Nether's haze, blindness and lava work without the pack knowing them.
- **Traps found:** Iris adds its transparency test only to packs that write `gl_FragData`; with named outputs the pack must
  `discard` by `alphaTestRef` itself, or leaves have black holes. A world's folder never falls back to the root, so every world needs
  every file. The sun's path must not be tilted (`sunPathRotation` 0), or the planets' phases and the shadows disagree.

## 6. How it was measured

`ShaderLab` (`modules/worlds/.../client/dev/`) is dev-only and asleep unless `shader-lab.txt` is in the game folder. It opens the world
`shader-world`, plays `shader-lab/plan.txt` (stand here, use this pack, photograph, time the frames) and plays it again whenever the
file changes, so a pack can be edited while the game runs: our pack reloads in one to two seconds, Complementary in three to thirteen.
A film of something on the move (`chase`) places the camera in every frame since 2026-12-24; before that it did so once a tick, and the ship
in the first flight film shook by a block because of it. A file named `stop` in its folder ends the game from outside.
Photographs were taken with the game's window hidden, so that it was in nobody's way. **Frame times were not: a hidden window halves the
frame rate** (125, 232 and 125 for the same view hidden, shown and hidden again), so a first round of timings was thrown away and
everything in section 3 was timed again with the window showing.

## 7. Not checked yet

- A ship under way with a person at the helm: burner flames, ropes, the crossing itself, a cannon. Sable, Aeronautics and Simulated
  bring shaders of their own (through Veil) for some of these. They gave no errors with our pack on, but nobody has looked at them.
- The mark on the hand, our bosses, spell and ability effects, item beams, and the gateway's surface up close.
- Another graphics card. Everything here is one NVIDIA laptop; AMD, Intel and a weak machine are untried.
- The Nether's rot, thunderstorms, and Complementary with the Euphoria patches.
- A long session: memory over an hour with the pack on.

## 8. Questions for Sanchit

1. **Go or no-go?** Recommended: go. Next would be the full look of each world, then a test by you with a real flight.
2. **How should it ship?** Recommended: our zip beside the Complementary packs, named first in the notes as the one made for this pack,
   and still off until a player turns it on, since shaders cost frames on a weak machine.
3. **How far from vanilla should the look go?** This version keeps the blocks' own colours and adds light, shadow and air. Recommended:
   stay there and spend the effort on what makes each world itself, instead of glow and lens effects.
4. **May we add Colorwheel?** **Answered 2026-12-26: yes.** It is a small third-party mod that gives Create its fast drawing back while a pack is on (section 4). It
   would be a download and a new mod, so it waits for you. Our pack works without it; big factories run slower. Tried on 2026-12-24 (section 4): it looks right and big
   factories run 1.3 to 2 times as fast.
