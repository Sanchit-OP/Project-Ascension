# Our own shaders: can we, and should we

**Status (2026-12-22): being measured.** The verdict, the pictures and the frame rates go here when the runs are done.

## 1. How a shader pack sees what we draw

Read from Iris 1.8.14's own code, and then confirmed in the pictures below.

- Our planets, halos and the belt are drawn with the game's plain "coloured picture" shader. With a pack on, Iris swaps
  that shader for the pack's `gbuffers_textured` program, the one packs write for particles and other odds and ends. The
  pack is never told "this is a planet".
- Iris throws away any texel whose alpha is under 0.1 in that program, unless the pack asks it not to.
- Each world can have its own programs (`dimension.properties`), picked by the dimension's id, so ours can be named.
- A pack with no `dh_*` programs turns Distant Horizons off while it is on.
- Flywheel (Create's fast drawing of moving parts) turns itself off while any pack is on, whoever wrote the pack.

## 2. What goes wrong under Complementary, and whose fault it is

| Fault | Cause | Whose | Can we fix it for Complementary? |
|---|---|---|---|
| Saw teeth round a planet, a face cut like a pinwheel | The pack gives a whole triangle one corner's colour (`flat in vec4 glColor` in its `gbuffers_textured`). We shaded planets and halos by the colours of the corners, so each triangle became one flat colour | Ours: we relied on something a pack is free to change | Yes: put the light in the texture |
| The belt's dust and the halos end in a hard edge | Iris drops texels with alpha under 0.1 in that program, and ours were faint | Ours | Yes: put the faintness in the colour, not the alpha |
| The Moon's ground is amber | The pack's sunlight is warm (0.65, 0.55, 0.375) and is balanced by blue light it takes from the biome's sky colour. The Moon's sky is black, so only the warm half is left | The pack's | No. A blue sky colour would balance the ground and turn the Moon's sky blue |
| A grey haze over the Moon's horizon and across space | `dimension.world0=*`: any dimension the pack does not know gets the Overworld's sky and air | The pack's | No |
| The Nether's red sun is missing | Its `deferred1` pass repaints every pixel with no depth in plain Nether colour, and a sky body has no depth. The same rule erased Earth from the Moon's sky in the trailer's patched copy, which used the End's program | The pack's | No |

We may not ship a changed copy of Complementary: its licence forbids it.

## 3. The pack

`shaders/pack/` is ours, every line. `tools/build-shader-pack.py` writes the small per-world files from the shared
programs, checks they are up to date (`--check`) and zips the pack (`--zip OUT`).

## 4. How it was measured

`modules/worlds/.../client/dev/ShaderLab.java` is a dev-only script player: with a file `shader-lab.txt` in the game folder
it opens the world `shader-world`, plays `shader-lab/plan.txt` and photographs each scene from the same spot under each pack.
