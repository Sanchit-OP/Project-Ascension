# The starter ship

A ship drawn for the book, so a pilot is not left to design one. **Status (2026-12-24): delivered by the quest book, and flown on a dedicated server by a stand-in pilot
(`FlightChecks`) from Earth to the Moon and home again, with a soft landing on both. Not yet flown by a person in a client.** The first flights (2026-12-15) found three faults in
the file itself, all fixed (below).

## What it is

24 blocks long, 15 high, 19 wide with the wings out. A white hull, a glass canopy, delta wings, a tail fin and four legs. 17 liquid thrusters of Create Propulsion
(`createpropulsion:thruster`, each with its own 1,000 mB tank, filled by bucket of kerosene), a Create Aeroworks gyroscope turned by a Simulated portable engine, two of our own Gravity
Sensors, and one physics assembler. **Nothing in it is creative-only**: the ship the trailer was filmed with used 17 creative thrusters, which cannot be made in survival, and is not this one.

| Where | Thrusters | Lever |
|---|---|---|
| Belly | 12, for lift | the throttle: an analog lever, through a Gravity Sensor on either side, carried by comparators |
| Stern | 3, main engines | a second lever |
| Nose | 2, jets | a lever each, port and starboard |

The generator (`tools/generate-starter-spaceship.py`, seeded) writes the schematic `pack/schematics/starter-spaceship.nbt`, the pictures in `design/starter-spaceship/`
and `design/starter-spaceship/build-commands.txt`, a `/setblock` and `/fill` list for building it by command to test. It checks its own exhausts, comparator lines, balance and
thrust-to-weight (1.26 on its legs) before writing. Its block list is printed when it runs.

**The Gravity Sensors (2026-12-24)** lie in the floor on either side of the throttle, in place of two comparators, one for each row of lift thrusters. They pass the throttle on in the measure of the world's gravity: all of it
on Earth, a fifth on the Moon, and in space no more than their floor, which is 0: nothing. So one position of the lever means about the same on every world, and in space the lift neither drives the ship away nor burns fuel. (It was 1 for the first flights below.) They cost two compasses, two
chains, some redstone, iron nuggets and stone, and 1.5 of weight. Their setting is printed by a Schematicannon because `data/create/tags/block/safe_nbt.json` in `ascension-compat-sable` allows it; without that Create drops it.

**One gyroscope is enough**, though it says Underpowered. At the 128 rpm of one Portable Engine it has 12 % of what the ship would need to be held firmly (three at 256 rpm). It is slow, not weak: see the flights below.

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
| Lift 15 (before the legs joined the ship, mass 346; before the Gravity Sensors) | leaves the ground in 2 s, 14 blocks a second after 3 s, past the build limit (y 320) and into space in 7 s; level to within 1 degree; 193 blocks a second after 25 s in space |
| Lift 9 | 0.3 blocks a second at 2 s, 10 b/s at 15 s, reaches the line near 20 s; tilt 1.4 degrees |
| Lift 9 and main engines 15 | 39 blocks a second in the air (drag limits it), 127 b/s after 40 s in space; tilt 3 degrees |
| Fuel | 12 lift thrusters burn about 190 mB a second at lift 15 and 110 at lift 9; 17 buckets last well over 100 seconds. Going to space costs about 1,500 mB |

**Space does hold a ship back a little** (this page said otherwise until 2026-12-24): every world takes 9 % of its speed a second. A steady push therefore levels off, at 55 blocks a second on the main engines alone, and
a ship whose engines go off coasts about 11 times its speed before it lies still.

### The round trip, leg by leg (2026-12-24)

One flight, `trip=true` in `flight-checks.txt`, 13 checks, none failed. Mass 367, lift lever at 9 on both worlds, the gravity sensors' floor at 1. The stand-in pilot only touched the four levers. Tilt is in degrees, turning in degrees a second.

| Leg | Time | Tilt, average / most | Fastest turn | Kerosene |
|---|---|---|---|---|
| Up from Earth, lift 9 | 21 s | 1.2 / 2.1 | 1.5 | 2,262 mB |
| A minute in space, hands off, lift still at 9 | 60 s | 0.2 / 1.7 | 3.1 at first, then 0 | 792 |
| Over to the Moon, main engines 15, lift 0 | 78 s | 1.3 / 2.1 | 1.4 | 2,976 |
| Hovering over the Moon | 50 s | 0.4 / 1.4 | 1.2 | 1,048 |
| Landing on the Moon, from y 280 | 73 s | 0.4 / 1.2 | 1.5 | 1,322 |
| Standing on the Moon | 10 s | 5.1 / 5.8, the slope of the ground | 2.9 | |
| Up from the Moon, lift 9 | 69 s | 0.5 / 5.7 | 5.2 | 1,730 |
| Half a turn in space on the nose jets | 9 s | 0.3 / 0.7 | 39.5, wanted | 143 |
| Over to Earth, main engines 15 | 74 s | 1.3 / 2.0 | 9.9 | 3,692 |
| Landing on Earth, from y 280 | 60 s | 1.3 / 6.4 | 8.8 | 6,203 |
| Standing on Earth | 10 s | 0.0 / 0.3 | 2.7 | |

- **Hovering on the Moon** worked within 4.1 blocks for 30 seconds: 7 on the lever sinks slowly, 8 or more rises slowly. Both landings came down with 0.3 blocks a second.
- **The lever answers late.** Create's analog lever sends its new signal three quarters of a second after your *last* click on it. A pilot who never lets go of it steers with old signals (the first hover swung over 21 blocks that way). Click,
  wait, look, click again.
- **Look where you want to come out.** A ship that hardly moves sideways as it leaves a planet comes out in space on the side its pilot is looking to; from 4 blocks a second its own course decides. Height in space does not matter for finding a planet.
- **Turn the lift to 0 before you reach a planet.** You come out 40 blocks under its ceiling. With the lift left at 9 the ship was carried back to space after 3.3 seconds with the sensors' floor at 1, and after 21.5 with the floor at 0 (one flight each).

### Fuel for the way home (2026-12-24)

**Bring three more buckets of kerosene, and do not hover for long.** The three main engines burn a whole tank each on the way to the Moon, so they need one bucket each before the ship can fly home. A thruster takes a bucket only when its
tank is quite empty (read in Create Propulsion's code), so leave the main lever on until they go out. The lift thrusters are half full on the Moon, so buckets cannot top them up: their first twelve must last there and back.

One flight like that (`thrifty=true`: 20 buckets in all, no hover, no waiting, quicker down) came home with 233 mB left in the emptiest lift thruster, about 25 seconds of hovering on Earth. The trip in the table above, with its hover, its
minute in space and its slower landing, burned about 13,400 mB of lift fuel, more than the 12,000 aboard; there the check had poured part-buckets in on the Moon.
**That thrifty flight failed one check of 13:** it came down softly, but on a mountainside, and stood there leaning 30 degrees. The stand-in pilot does not choose its ground; a person must.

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
space, flies to the Moon, hovers and lands there, turns round on its nose jets, and comes home, with a stand-in player kept on its deck.

**Not seen:** the hologram on a real client (it reads the client's own copy, written at startup), the quest reward being claimed in the real book, **a Schematicannon building it** (the check places the same file
with the game's own structure code, which does not order the blocks as the cannon does, and does not spend glue; so the printed setting of the Gravity Sensors is read from Create's code, not seen), a person sitting in a seat and working the levers,
and what any of it looks like.
