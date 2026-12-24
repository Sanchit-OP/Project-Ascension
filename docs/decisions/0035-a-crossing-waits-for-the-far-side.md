# ADR-0035: A ship's crossing waits for the far side, the ship crosses before its crew, and no faster than 32 blocks a second

- **Status:** Accepted
- **Date:** 2026-12-15
- **Amends:** ADR-0015 (the airship road to space), ADR-0016 (no change to its mixin)

## Context

Sanchit's alpha.3 test (2026-12): "bigger ships, more than a chunk, get bugged and destroyed in the transfer
between space; high-speed ships get destroyed and removed when changing dimension."

`ShipTransfer.carry` loaded **one** chunk on the far side (`getChunkAt(destination)`), loaded the ship there,
and teleported the crew after it. Read from Sable's jar and then reproduced on a dedicated server:

- Sable keeps a ship loaded only while **every chunk under its bounding box is block-ticking**
  (`PhysicsChunkTicketManager.wouldBeLoaded`, `isChunkLoadedEnough` -> `DistanceManager.inBlockTickingRange`).
  When one is not, the ship is saved out of the level into Sable's holding map (parked) and is no longer
  in the world until the chunks tick again. A chunk loaded by `getChunkAt` has no ticket and does not tick.
- Reproduced on 2026-12-15, throwaway world, no player: a 5x5 ship and a 48x48 ship (9,216 blocks, nine
  chunks, a chest and an item frame) carried with the old move into never-loaded chunks both vanished from
  `sable info @e` at once; the same ships came back, mass and item frame intact, when the chunks were
  force-loaded. So the blocks and entities survive; what fails is the ship being put away with its crew
  standing on nothing (in a planet's sky they fall, in space they drift off), and each reload multiplies
  the ship's velocity by Sable's 0.9 (`sub_level_velocity_retained_on_load` in Sable's config).
- A big ship needs many chunks ticking; a fast one leaves the ones that were ready within seconds, and the
  crew's own chunk tickets, which start only after the teleport, cannot generate new ground that fast.

## Decision

1. **A crossing is two steps** (`ShipCrossings`, in `ascension-compat-sable`): `ShipVoyages` still finds a
   ship over its line once a second, but now only *requests* the crossing. The request works out the chunks
   the ship will need where it comes out (`ArrivalArea`: under every part of it, two chunks of margin, and two
   seconds of its flight ahead of it), asks for them with a short-lived ticket type, and every quarter second
   looks whether they are all ticking. When they are (or after 40 seconds, with a warning in the log) the
   ship is carried exactly as before. The tickets are asked for again at the crossing and live 30 seconds
   more, until the crew's own tickets have taken over. A ship that stops qualifying while it waits (it came
   back under the line) is dropped from the list.
2. **A ship crosses at most 32 blocks a second** (`ShipTransfer.MAX_ARRIVAL_SPEED`; 64 on the first day, lowered the same day at
   Sanchit's word: "we can reduce the speed more than 64"): the saved velocity is
   scaled down in the saved data, keeping its direction, before the ship is loaded on the far side. Its
   engines take it back up. The number is a constant, not a config, until a play test says otherwise.
3. **State is plain** (ADR-0007): a ship id, two dimension keys, numbers and a start tick for each waiting
   ship, emptied when the server stops. The tickets expire on their own, so nothing needs tearing down.
4. **A copy of every crossing is kept on disk** (`ShipLedger`, 2026-12-15, Sanchit's "a ship registry"):
   before a ship is taken out of its level, its saved parts and the entities inside it are written to
   `<world>/ascension/ship-ledger/<ship id>.nbt` (compressed, on the IO pool, one file a ship, the 20 newest
   kept). `/ascension sable ledger` lists them and `/ascension sable restore <ship id>` puts one back into
   the level it left, where it left, with its entities; it refuses when the ship's storage slot is in use in
   any level, so a ship that is only parked is never put in twice. Engines are not turned off on arrival:
   every ship mod owns its own, there is no one place to do it, and the speed cap and the readied chunks
   are what the arrival needed.
5. **The ship crosses first and its crew after** (`CrewFollow`, 2026-12-15, Sanchit: "first get the ship loaded and
   then and only then the player; it can look a little janky, but the error rate will be reduced"). The ship is
   moved alone (`ShipTransfer.moveShip`); its crew stay where they stood, held up by a short slow falling, and each
   one's spot is saved in the ship's own frame. Once the ship has been seen in the new level ten ticks in a row
   (half a second) each is placed on the deck by the ship's pose *then*, not where it was (a ship at 32 blocks a
   second has moved 16 blocks in that half second). If the ship never holds, the crew follows anyway after
   three seconds: the old sky is no place to be left. The raw `carry` still moves everyone in one tick.
6. `/ascension sable cross ship <ship> <dimension> <x y z>` is the real crossing on demand; `carry` stays the
   raw, unprepared move, which is how the old failure is shown.

## Proved

On a dedicated server (throwaway world, no player), 2026-12-15:

| Case | Old move (`carry`) | New (`cross`) |
|---|---|---|
| 48x48 ship, 9,216 blocks, chest + item frame, to space with nothing loaded | gone at once | 18 ticks wait, 64 chunks ticking, crossed, mass 3456.5 unchanged, item frame there, loaded for the 30 s the tickets live |
| ship climbing at 173 blocks a second (cap 64 at the time) | | "slowed from 173 to 64", crossed after 6 ticks, loaded |
| the way back: ship in space over the Moon | | descended by itself, 25 ticks wait, 36 chunks ticking, landed intact on the Moon |
| the ledger | | the crossed 48x48 ship listed, removed in space on purpose, `restore` put it back in the Overworld with the same mass and its item frame; a second `restore` refused (slot in use); an unknown id said so |

**Three crew on one deck (2026-12-15, `CrossingChecks`, 14 checks, 0 failures).** Three stand-in players at three places on a 40-block ship and a fourth on a platform
of their own beside it. The ship crossed into space at tick 180 and the three crew came in the same tick, ten ticks later, each within 1.4 blocks of the spot of the
deck where they had stood (read before the check stands them there again); the ship went on to the Moon by itself and the crew followed in the same way
(0.8 blocks); none was moved before the ship; the fourth was left in the Overworld, where they stood, alive. So a deck with several players crosses as one, and a
bystander outside the ship's bounds (plus a block and a half) is not taken.

**A seated pilot (2026-12-15, `CrossingChecks`, 19 checks, 0 failures).** The first run of this check with a stand-in sitting in a Create seat (by the same
`useItemOn` a right-click makes) showed what the paragraph above only suspected: the crossing stood the pilot up (`moveShip` calls `stopRiding` on the crew), and
they arrived on the deck on their feet, still flying. `moveShip` now records each rider's seat (`Follower.seat`, the seat block's place in the ship's own storage,
which a crossing keeps; a rider is recognised by the `create:seat` entity they ride, named and not linked) and `bringCrew` sits them down again after the
teleport by the same right-click (`ShipTransfer.sitAgain`; a seat entity that crossed with the ship and is empty is cleared first, or the seat counts as taken; nothing
happens if the block there is no longer a Create seat). The pilot was counted as crew, came out in space 0.7 blocks from their seat, was riding a seat there, and the same on the Moon.

**The same with a real client (2026-12-24, `SeatChecks`).** Sanchit reported that everyone is out of their seat after a change of worlds. That is what beta.1 does (13:06 on 2026-12-15); the repair above came
three hours later and is in beta.2. A real client and a stand-in in fixed Create seats went Earth, space, Moon, space, Earth: after each of the four crossings both sat in their own seat on the server and in the client's own view, and
the client could pull the lever before its seat. Between leaving the old world and sitting again pass ten ticks on the server, as designed. The client's log has "Received passengers for unknown entity" at some crossings: a passenger
packet does come too early now and then, but the game sends the passengers again together with the seat itself, so nothing is lost. A client that stands still for five seconds in every new world, on a line
with 150 to 250 ms delay each way, kept its seat too.

What was missing: a seat on a turning Create part (a bearing, a pulley), where the rider rides the part and not a seat, and the seat at login. Both are remembered now (`Seat`), and one class sits riders down (`Seating`), which tries
until their client has answered from the new world. It links Create's seat classes (compile-only, used only when Create is loaded) in place of the imitated right-click, because a right-click seats a leashed animal instead of its owner.
With it, on the slow client and line: 44 checks, 0 failures, the client and two stand-ins, one of them on a turning bearing, through the four crossings and a logout and login; `CrossingChecks` still 19 checks, 0 failures.

**Which seats there are.** Of all the mods in the pack only Create has seats for players: the sixteen coloured seat blocks, fixed to the ship or on a turning part. Aeronautics, Simulated, Offroad, Aeroworks and Create Propulsion bring none.
A boat, a minecart or an animal that merely stands on the deck is not part of the ship, so it stays behind and its rider arrives standing (read from the code, not tried).

Not seen: a real Aeronautics ship with a crew of several people (the others were stand-ins), and a turning seat after a server restart. Likely to matter with several real players:
who counts as aboard is the ship's **axis-aligned bounding box** plus a block and a half, so on a rotated ship a player standing clear of the hull in a corner
of the box is carried along. With nobody near it
a ship parks again once the tickets end (30 seconds), which is Sable's ordinary behaviour for an unattended ship.

## Consequences

- A crossing now takes from a fraction of a second (space is void) to several seconds (terrain to generate under
  a landing ship). The crew is told on the action bar after two seconds.
- A ship is slowed at the line. Ships built for more than 32 blocks a second still reach space; they come out
  slower and speed up again.
- The ship keeps moving while it waits, so what it does in those seconds (an upward velocity, say) it carries
  across. A ship that left Earth going straight up arrives in space still going up, and drag slows it.
- Sable's unload rule is still the rule for flight in general: a ship faster than the chunks around the crew
  load is parked, on any world. This ADR covers the crossing, not that.
