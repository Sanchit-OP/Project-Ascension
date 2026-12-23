# Materials: helium in three looks, and every placeholder redrawn

Written 2026-12-23, on branch `claude/materials`. Sanchit asked for it: helium "looks very bad, because that does not look like helium", and wherever
a texture was only a placeholder we should now have something better.

## 1. Helium: choose one

Real helium is a gas with no colour. It shows itself only when lit, by a pale peach glow that goes to violet at its edges. In our story it is the
ancients' fuel and their light. All three looks keep that glow; what differs is what holds the gas.

![The three looks](materials/helium.jpg)

| Look | The idea | A name that would fit it better |
|---|---|---|
| **Crystal** | Gas sealed in clear crystal, its glow drifting up and down inside | Raw Helium Crystal, as it is called today |
| **Frost** | Helium frozen into a pale, rimed metal, still warm in its cracks | Frozen Helium |
| **Vial** (in the branch now, my pick) | Round pockets of gas in the rock; you carry it home in a glass vial of the ancients | Vial of Helium, from a Helium Pocket |

**My pick is the vial, then the crystal, then the frost.** In the vial the glow is plainly a gas, its ore shines warmest in a dark cave, its tank shows the
gas all round, and the ancients' glass ties it to the story. The crystal is the most natural thing to dig out of rock. The frost is handsome, but a lump
of pale metal says "gas" least.

Item ids, recipes and numbers are the same in all three. The names are proposals; nothing was renamed.

**To see another look in a client:** copy a folder from `design/materials/packs/` into `resourcepacks/` and switch it on in the game's own menu. There are
three: `helium-crystal`, `helium-frost`, and `old-look`, which brings back everything as it was before. **To make another look the real one:** change
`CHOSEN` in `tools/generate-helium-art.py` and run it.

## 2. The audit

![Every texture, sorted](materials/audit.jpg)

Looked at: every texture of ours in `worlds`, `atmosphere` and `compat/create`, and the build-path components and hearts in `combat`.

- **Placeholder, 32:** helium's three, and the 23 components and 6 hearts, which were a dozen stamps in different colours with a coloured square in
  the corner. All redrawn.
- **Weak, 10:** the oxygen tank and the faces of the air machines, mostly squares inside squares. All redrawn.
- **Good, the rest:** the Moon's stones and masonry, titanium, the gateway, the Archive and its 251 mural tiles, the carvings, the mark, the skies, the
  chalk and the tomes. Left alone.
- **Seen in passing, not touched:** the top of the Enchantment Library (a violet square on violet) is weak too. It belongs to `combat`'s blocks, outside
  this brief.

## 3. What was made, and by which script

| What | Script | Size |
|---|---|---|
| Raw helium, helium ore, both tanks (model and picture) | `tools/generate-helium-art.py` | items 32, ore 16, tanks one 64 x 64 sheet |
| 23 components, 6 hearts | `tools/generate-component-art.py` | 64 |
| Compressor, dispenser, refill station, emitter, liquid O2 | `tools/generate-atmosphere-art.py` | 16 |
| The painter the items share | `tools/painted_icon.py` | |

- **Blocks stay at 16 x 16.** They stand beside vanilla's and Create's; what they needed was better drawing, not more pixels.
- **The components are 64 x 64**, the size and manner of the combat items' new icons, so that a part looks related to what it builds into.
- **Each heart is made of its boss:** sculk and its light, charred ribs, an eye in violet flesh, cracked end stone, netherite plates over lava, a fire in
  an iron basket.
- **The tank is now a bottle** with a shoulder, a neck, a handle and a spout, and each of its eight sides has its own strip of the picture, so a window is
  a window and not a smear round the whole body. The gas in it glows in the dark.
- **Colour:** peach to violet is now helium's, in place of amber. Clear glass and a warm middle keep it apart from amethyst.
- `tools/generate-build-paths.py` no longer draws; its recipes, names and models are unchanged.

## 4. Seen and not seen

![Before and now, in the game](materials/in-game.jpg)

**Seen in a client (2026-12-23), old and new from the same spot:** all three heliums in the hand, in the inventory, in a deepslate wall on the Moon with a
light and without one; the tanks in the hand; the 29 components and hearts in item frames and in the inventory; the compressor, dispenser, refill station
and emitter beside Create's andesite casing and fluid tank and a blast furnace.

**Under a shader pack** (Complementary, a dark room): the ore and the tank glow. The item's glow did not at first: the game's unlit item layer is not drawn
by a shader pack. The item now carries its glow twice, unlit and plain. Seen glowing both with shaders off and under Complementary.

**Not seen:** items lying on the ground or in another player's hand, the compressor turning, a component being crafted, the pages of JEI and the quest book
that show these items (they use the same pictures).
