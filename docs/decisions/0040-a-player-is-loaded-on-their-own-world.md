# ADR-0040: A second mixin in `ascension-compat-sable`: whoever logs in aboard a ship is loaded on their own world

- **Status:** Accepted (main session, 2026-12-24, as a repair for 1.0)
- **Date:** 2026-12-24

## Context

On 2026-12-15 a pilot logged out in a ship in space and was found on Earth at the next login. The server's log of that afternoon says why:

- Sable remembers a player's place aboard in a list that each world keeps for itself, one entry for each player, written whenever the player is saved.
- The game reads a player's saved data while they stand on the Overworld, and moves them to their own world a moment later. Sable looks up the place aboard in between, so it always reads **the Overworld's** list.
- The pilot had an old entry there, from an autosave while the ship was still on Earth: 16, 209, 9. In space that point lies inside Earth (its body has a radius of 384 blocks round 0, 0), so our own rule for falling into a planet took them down.

Without an old entry the lookup finds nothing. Somebody in a seat then came back in it, but somebody standing on the deck came back where the ship had been when they left, and a ship goes on moving for about twelve seconds after its last player has gone.

## Decision

**One `@Inject` at the head of `Entity.load`** (`EntityMixin`): a player who is logging in (no connection yet) and has a place aboard saved is put on the world they are saved in before the rest is read. Sable then finds the right entry by itself.

**And our own list of who is away aboard what** (`ShipBerths`, Sanchit's question the same day: "what happens when someone disconnects when they are on a moving ship"). At logout it keeps the ship, the spot on it and its world; when the ship crosses to
another world the entry goes along; at login the player is sent to the world the ship is in now, and Sable loads the ship and holds them on it. Sable's own list only knows somebody who touches the deck and forgets the ship when it leaves
a world. If the ship is gone and there is no ground below, the player goes to their bed.

## Why not without a mixin

NeoForge's event for a loaded player comes after the position was read and the entry was taken. Clearing old entries when a player is saved would need Sable's private map, and would leave the one on the deck behind their ship.

## Consequences

- A ship with nobody left near it flies on for about twelve seconds, then waits where it is.
- Somebody who logged out in a seat sits in it again at the next login (added the same day, `Seating`): the list keeps the seat too. If somebody else has taken it or it is gone, they stand beside it.
- It is in the Tier 2 jar, so it is only there with Sable. If Sable mends this itself, the mixin goes; nothing else depends on it.
- `login-checks.txt` on a dedicated server repeats the fault: logged out and in at once, after the ship was put away, after a restart, after the ship
  went to the Moon without them, and after the ship was destroyed. With "is seated" added to it (2026-12-24): 16 checks before the restart and 13 after, 0 failures.
