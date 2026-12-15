# The starter ship

A ship drawn for the book, so a pilot is not left to design one. **Status (2026-12-15): delivered by the quest book, and flown on a dedicated server by a stand-in pilot
(`FlightChecks`): it assembles, climbs level, and is carried to space. Not yet flown by a person in a client.** It was never flown before that, and the first flights found three faults in
the file itself, all fixed (below).

## What it is

24 blocks long, 15 high, 19 wide with the wings out. A white hull, a glass canopy, delta wings, a tail fin and four legs. 17 liquid thrusters of Create Propulsion
(`createpropulsion:thruster`, each with its own 1,000 mB tank, filled by bucket of kerosene), a Create Aeroworks gyroscope turned by a Simulated portable engine, and one physics
assembler. **Nothing in it is creative-only**: the ship the trailer was filmed with used 17 creative thrusters, which cannot be made in survival, and is not this one.

| Where | Thrusters | Lever |
|---|---|---|
| Belly | 12, for lift | the throttle: an analog lever carried by comparators |
| Stern | 3, main engines | a second lever |
| Nose | 2, jets | a lever each, port and starboard |

The generator (`tools/generate-starter-spaceship.py`, seeded) writes the schematic `pack/schematics/starter-spaceship.nbt`, the pictures in `design/starter-spaceship/`
and `design/starter-spaceship/build-commands.txt`, a `/setblock` and `/fill` list for building it by command to test. It checks its own exhausts, comparator lines, balance and
thrust-to-weight (1.33 on its legs) before writing. Its block list is printed when it runs.

## How a player gets it

The Wings page's optional quest **The starter ship** (after a thruster, a gyroscope and a portable engine) pays a command reward, `/ascension starter_ship`. FTB Quests runs it as the
player at operator level 2, only for that line; typing it at level 0 does nothing.
A command, not an item reward, because a Create schematic is an item that names a file and has the ship's size written into it, and only Create can write the size.

Create reads a schematic from two places, and the item names only a file and an owner:

| Reads | From |
|---|---|
| the client's ghost (the hologram when you hold it) | `schematics/<file>` in the game folder |
| the server (a Schematicannon, and the size written into the item) | `schematics/uploaded/<owner>/<file>` |

`ascension-compat-create` (`StarterShip`) carries the ship's file inside its jar and, at startup, writes it to both places (the second only on a client) when the file there differs, so a new
build of the ship replaces the old one. The owner is the fixed name `ascension`, so no player's own upload can collide with it. Nothing is shipped beside the jar.

## Building and flying it (as proved on a server)

1. Claim the quest. Print the schematic with a Schematicannon (it needs a **Super Glue** in its glue slot as well as the blocks) or place it by hand.
2. **Fill each of the 17 thrusters with a bucket of kerosene** (1,000 mB each) and put **coal in the Portable Engine**. The engine turns the gyroscope (128 rpm); without coal the gyroscope is off
   and the ship tumbles (first flight: 148 degrees of tilt in 15 seconds).
3. **Pull the lever on the Physics Assembler.** It takes every block glued to the one it stands on, and the schematic carries one Super Glue over the whole ship, so all 612 blocks (legs included) become one ship.
4. The first analog lever (the one nearer the nose) is the **lift**, the second the **main engines**; the two plain levers by the nose are the jets. Lift 9 of 15 climbs gently, 15 climbs hard.

What the flights measured (throwaway Overworld world, kerosene, 2026-12-15; mass 366 with the legs):

| Setting | Result |
|---|---|
| Lift 15 (before the legs joined the ship, mass 346) | leaves the ground in 2 s, 14 blocks a second after 3 s, past the build limit (y 320) and into space in 7 s; level to within 1 degree; speeds up without limit (no drag in space, 193 blocks a second after 25 s) |
| Lift 9 | 0.3 blocks a second at 2 s, 10 b/s at 15 s, reaches the line near 20 s; tilt 1.4 degrees |
| Lift 9 and main engines 15 | 39 blocks a second in the air (drag limits it), 127 b/s after 40 s in space; tilt 3 degrees |
| Fuel | 12 lift thrusters burn about 190 mB a second at lift 15 and 110 at lift 9; 17 buckets last well over 100 seconds. Going to space costs about 1,500 mB |

In space nothing holds the ship back (it kept speeding up at every setting), so the lift lever pushes it on without end: turn it to 0 once you are across.

## Faults the first flights found, fixed in the generator

- **Eighteen comparators and the assembler vanished** when the schematic was placed block by block. A comparator, like a lever, needs a full block under it; in the first design they stood over air,
  and the assembler stood on a comparator. Now every comparator has a grey block under it, the assembler stands on a floor slab, and the generator **refuses to write a ship** with a floor-mounted block that
  has nothing sturdy under it. Without them no thruster ever had a signal (the first flight sat on the pad with 17 buckets aboard).
- **The Physics Assembler made a ship of two blocks.** It takes only the blocks glued to its own (its ponder text says so). The schematic now carries one Super Glue entity over the ship's whole box.
  A glue entity's position is the **bottom** middle of its box: put at the middle, the box came out 7.5 blocks too high and left out the four legs.
- **No engine fuel, no gyroscope.** The Portable Engine needs coal in it (above).

## Checked, and not

On a dedicated server (`create-checks`, `CreateChecks.checkStarterShip`): the file is written, the item is made with its size (24, 15, 19), the file loads with no block turned to air by a block this install
lacks, it holds exactly 17 liquid thrusters and no creative one, it carries one Super Glue, the command parses at level 2 and not at level 0, and giving it puts a schematic in a player's inventory.

On a dedicated server (`flight-checks`, `FlightChecks`, `dev-environment.md`): the schematic is placed from the real file, every tank filled, the assembler's own lever is pulled, and the ship climbs level, crosses to
space and flies on the main engines, with a stand-in player kept on its deck.

**Not seen:** the hologram on a real client (it reads the client's own copy, written at startup), the quest reward being claimed in the real book, **a Schematicannon building it** (the check places the same file
with the game's own structure code, which does not order the blocks as the cannon does, and does not spend glue), a person sitting in a seat and working the levers, landing on a planet, steering with the nose jets,
and what any of it looks like.
