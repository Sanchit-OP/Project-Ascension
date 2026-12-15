# The starter ship

A ship drawn for the book, so a pilot is not left to design one. **Status (2026-12-15): delivered by the quest book, checked on a dedicated server, never flown.**
The first thing to do with it is build it and fly it (`journey.md` section 5.1).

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

## Checked, and not

On a dedicated server (`create-checks`, 79 checks, 0 failures; the starter-ship part is `CreateChecks.checkStarterShip`): the file is written, the item is made with its size
(24, 15, 19), the file loads with no block turned to air by a block this install lacks, it holds exactly 17 liquid thrusters and no creative one, the command parses at level 2 and not at level 0,
and giving it puts a schematic in a player's inventory.

**Not seen:** the hologram on a real client (it reads the client's own copy, written at startup), the quest reward being claimed in the real book, a Schematicannon building it, and,
most of all, **the ship flying**. Two client runs of the generator's test harness were stopped by faults in the harness (a bad lever state, fixed; a site fill over the block limit, not yet fixed).
