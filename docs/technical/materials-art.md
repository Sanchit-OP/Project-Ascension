# Materials: helium, and every placeholder redrawn

Written 2026-12-23, on branch `claude/materials`. Sanchit asked for it: helium "looks very bad, because that does not look like helium", and wherever
a texture was only a placeholder we should now have something better.

## 1. Helium: Frost, chosen by Sanchit on 2026-12-23

Real helium is a gas with no colour. It shows itself only when lit, by a pale peach glow that goes to violet at its edges. In our story it is the
ancients' fuel and their light. **Ours is frozen into a pale, rimed metal, still warm in its cracks:** the lump you mine, the grains in the rock and the
tank it is carried in.

- **The ore glows** in a dark cave, as in the pictures Sanchit chose from. It lights nothing.
- **The lump does not.** Raw helium is held like any other raw ore, so it is one flat picture with no layer of its own in the hand.
- Item ids, names, recipes and numbers are what they were.

There were three to choose from. The other two, Crystal (gas sealed in clear crystal) and Vial (gas in a glass vial of the ancients), live only in this picture and
in the branch's history (commit `f7a9f19`).

![The three looks](materials/helium.jpg)

## 2. The audit

![Every texture, sorted](materials/audit.jpg)

Looked at: every texture of ours in `worlds`, `atmosphere` and `compat/create`, and the build-path components and hearts in `combat`.

- **Placeholder, 32:** helium's three, and the 23 components and 6 hearts, which were a dozen stamps in different colours with a coloured square in
  the corner. All redrawn.
- **Weak, 10:** the oxygen tank and the faces of the air machines, mostly squares inside squares. All redrawn.
- **Good, the rest:** the Moon's stones and masonry, titanium, the gateway, the Archive and its 251 mural tiles, the carvings, the mark, the skies, the
  chalk and the tomes. Left alone then; Sanchit named eight of them for a redraw the same night (section 5).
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
  a window and not a smear round the whole body. The oxygen tank's glows in the dark.
- **Colour:** peach to violet is now helium's, in place of amber. Pale metal and a warm middle keep it apart from amethyst.
- `tools/generate-build-paths.py` no longer draws; its recipes, names and models are unchanged.

## 4. Seen and not seen

![Before and now, in the game](materials/in-game.jpg)

**Seen in a client (2026-12-23), old and new from the same spot:** all three heliums in the hand, in the inventory, in a deepslate wall on the Moon with a
light and without one; the tanks in the hand; the 29 components and hearts in item frames and in the inventory; the compressor, dispenser, refill station
and emitter beside Create's andesite casing and fluid tank and a blast furnace.

**Under a shader pack** (Complementary, a dark room): the ore glows.

**Not seen:** items lying on the ground or in another player's hand, the compressor turning, a component being crafted, the pages of JEI and the quest book
that show these items (they use the same pictures).

## 5. The second round: what Sanchit named

After the first sheet Sanchit asked for eight more: the Moon's rocks (regolith, basalt, polished basalt), titanium (ore, lump, bar), the tablet and
the Warden's tendril, the one liked least. The gate, its keystone and gatestones, and all bricks and pillars stay as they are.

| What | Before | Now | Script |
|---|---|---|---|
| Regolith | One noisy picture, laid the same way over a whole world: rows and columns showed from any hill | Six pictures of soft powder, laid at random: three plain ones that may lie any way round, and rarely one with a small crater or a few stones | `generate-moon-materials-art.py` |
| Lunar basalt | One picture with black dots | Four pictures of rock full of frozen bubbles, each hole with a wall in shadow and a lit lip | the same |
| Polished lunar basalt | A dark square with a bright frame | Three pictures of a honed slab: a narrow edge, a soft band of light, the cut holes as faint flecks | the same |
| Titanium ore | A few loose bright pixels | Plates of silver metal, blue and violet where they turn from the light | the same |
| Raw titanium | A smooth pebble | A broken lump of rock with hard metal faces | `generate-worlds-item-art.py`, 32 x 32 |
| Titanium ingot | A plain box | A cast bar with sloping sides and the metal's own rainbow | the same |
| Tablet | A white card | A slab of the Archive's stone, one corner lost, some of its words gone dark | the same |
| Warden's tendril | A curved horn, "a chilli" | What a blind guard hears with: one bent beam like an antler's, points on its outer side only, soul lights in dark hide, cut at the root | the same |

- **Nothing but pictures changed.** Ids, recipes, drops, worldgen and numbers are what they were.
- **No tile of one ground is brighter than another**, or neighbours would show as a chessboard from afar.
- **Light and shade come from a height map** (`relief`), lit from the top left, in a few tones only. That is what turned noise into rock.
- **The ore's own rock is as bright as Earth's deepslate** (measured, 80 of 255), or each ore is a dark square in the wall. It was, until a
  client showed it.

**Seen in a client, 2026-12-24:** the Moon's ground from eye height, looking down and from a hill, in high sun, in low sun and without
shaders. The old rows and columns are gone in all of them, and no new pattern shows. An ore wall with the game's own ores beside ours; both
basalts in a row. Raw titanium, the ingot, the tablet, the tendril and raw helium in the hand by day, and all of them in the inventory.
A plain of lunar basalt 96 blocks wide
(laid by command, since none was found near the test ground) from a hill, in high sun, low sun and without shaders: the old grid shows, the new ground has none.

![The second round, old and new](materials/second-round.jpg)

![The Moon's ground, old and new](materials/moon-ground.jpg)

**Decided in the night for Sanchit (2026-12-24), to be changed in the morning if wished:**

- **The tendril was drawn a second time** (6 am). The first new one, a stem with two rows of barbs, was no longer a chilli but read as a sprig of fern. Of six
  shapes tried (a hand of blunt fingers, a curling feeler, a ribbed fan, a broad palm, two antlers) the antler with points on one side only is the one that still says "Warden"
  at the size of a slot. Seen in the hand under Film, without shaders, and in the inventory.
- **The other seven stay as drawn.** The faults named are gone in a running game: the ground shows no rows, the ores lie in the rock, and the tablet and
  the tendril can be told apart at the size of a slot. To take one back, restore its picture from `main`, or change its drawing in the script.
- **Tiny craters and stones in the regolith are rare** (3 pictures of 6, each seldom laid). More of them would be prettier close by, and would show as
  dots from a hill.
