# Our own shaders: can we, and should we

<!--VERDICT-->

## 1. The same place, three ways

<!--PICTURES-->

## 2. What goes wrong under Complementary, and whose fault it is

Read from Iris 1.8.14's and Complementary r5.9.3's code, then matched to the pictures. Reimagined and Unbound fail the same way.

![Earth from space under Complementary: before our fix, and after it](shaders/teeth.jpg)

| Fault | Cause | Whose | Fixed for Complementary? |
|---|---|---|---|
| Saw teeth round a planet, a face cut like a pinwheel | The pack gives a whole triangle one corner's colour (`flat in vec4 glColor` in its `gbuffers_textured`). We shaded planets and halos by the colours of the corners, so each triangle became one flat colour | Ours: we relied on something a pack is free to change | **Yes** (commit `e6daad1`): the light is in the texture |
| The belt's dust and the halos end in a hard edge | Iris drops texels with alpha under 0.1 in that program, and ours were faint | Ours | **Yes**, same commit: the faintness is in the colour, not the alpha |
| The Moon's ground is amber | The pack's sunlight is warm (0.65, 0.55, 0.375) and is balanced by blue light it takes from the biome's sky colour. The Moon's sky is black, so only the warm half is left | The pack's | No. A blue sky colour would balance the ground and turn the Moon's sky blue |
| A grey haze over the Moon's horizon and across space | `dimension.world0=*`: any dimension the pack does not know gets the Overworld's sky and air | The pack's | No |
| The Nether's red sun is missing | Its `deferred1` pass repaints every pixel with no depth in plain Nether colour, and a sky body has no depth. The same rule erased Earth from the Moon's sky in the trailer's patched copy, which used the End's program | The pack's | No |

We may not ship a changed copy of Complementary: its licence forbids it. So the last three can only be right in a pack of ours.

**How a pack sees what we draw.** Our planets, halos and the belt use the game's plain "coloured picture" shader. With a pack on,
Iris swaps it for the pack's `gbuffers_textured`, the program packs write for odds and ends, and the pack is never told "this is a
planet". So anything we draw in the sky must be right as a plain picture: one colour a draw, light in the texture, alpha one where
it shows. `LitTextures` says so in the code.

## 3. Frame rates

<!--FPS-->

## 4. Flywheel, Distant Horizons and ships

<!--OTHERS-->

## 5. The pack

`shaders/pack/` is ours, every line; other packs were read for the format only. About 600 lines do the work (`lib/`, `program/`), and
`tools/build-shader-pack.py` writes the 186 five-line files Iris wants, one set a world (`--check` fails if they are stale, `--zip OUT`
makes the file a player drops in).

- **One pass.** Each thing is lit as it is drawn, then one last step turns light into screen colours. No bloom, no reflections of
  the land, no volumetric light.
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
<!--METHOD-->

## 7. Not checked yet

<!--UNSEEN-->

## 8. Questions for Sanchit

1. **Go or no-go?** Recommended: go. Next would be the full look of each world, then a test by you with a real flight.
2. **How should it ship?** Recommended: our zip beside the Complementary packs, named first in the notes as the one made for this pack,
   and still off until a player turns it on, since shaders cost frames on a weak machine.
3. **How far from vanilla should the look go?** This version keeps the blocks' own colours and adds light, shadow and air. Recommended:
   stay there and spend the effort on what makes each world itself, instead of glow and lens effects.
4. **May we add Colorwheel?** It is a small third-party mod that gives Create its fast drawing back while a pack is on (section 4). It
   would be a download and a new mod, so it waits for you. Our pack works without it; big factories run slower.
