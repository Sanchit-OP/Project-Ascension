# Review before version 1.0

Read on 2026-12-25, `main` at `c230dc05`: what came into `modules/` since the tag `v0.1.0-beta.2`, with one question. **What could spoil an evening for four players on one server?**
The measurement that goes with it comes from the first play test; a first look is at the end of [`performance-log.md`](performance-log.md).

## Repaired

| What a player would have seen | Where | Now |
|---|---|---|
| Killed while Guardian's Wing or Zonia's Hourglass held them (the void and `/kill` go through both), they came back at their bed and **could not move until they left the server and joined again**: nobody had told their game that it was over | `Stasis.java` | Everybody who comes back is told |
| The time left on a bow's ability stayed on the screen after a death, and after joining a younger world it could say hours, though the ability was ready | `ClientAbilityCooldowns.java`, `CombatHudClient.java` | Emptied at a death and on leaving a world |
| Nothing. While somebody was held, their speed was taken off and put on again every tick, and each time went to everybody who saw them | `Stasis.java` | Put on once |

## Found, not changed

None of them stops an evening. Lines are those of this review's commit.

| What happens | Where | What a repair needs |
|---|---|---|
| Whoever leaves within five seconds of joining, before their ship has loaded after a restart, loses their place on it, and joins next time where they stood in the world | `ShipBerths.java:81` (`WAITING` is not looked at) | To know whether Sable takes the same login point twice |
| A second life is ready again after leaving and joining: Guardian's Wing's five minutes and Second Wind's wait are not saved. Older than beta.2 | `CombatAttachments.java:260`, `RuneAttachments.java:156` | **Nothing: it stays so** (Sanchit, 2026-12-25: "leave it be") |
| The Ambush rune sends its wearer a small packet every second tick for the six seconds it fills. Older than beta.2 | `RuneHudProbes.java:76` | To send when it starts to fill and let the client count |

**Repaired for the update after 1.0** (2026-12-25; written while the first play test ran, so not built and not tested yet): a star of Starfall that is still falling is forgotten when its owner changes world (an ultimate already was,
`UltimateState.Cast.level`), and the journal forgets the oldest of 64 names that knock, so that it goes on noting how long a login takes.

**Added with them, as untested:** Fortune on titanium and lunar helium ore, and `/ascension ultimate fill [players]` (operators), which fills an ultimate and ends its rest but does not unlock it.

## Looked for and not there

- Nothing static or long-lived holds a level, a player, an entity or a block entity. Every map by player is emptied at logout, when the world unloads or when the server stops, or prunes itself.
- No work every tick over a whole world. The journal counts one world a tick, once a minute.
- No class of the client that a dedicated server would load: everything that uses one is on the client side only.
- No missing optional mod that would stop the game: each is asked for by name and answered for when it is not there, or its own small jar requires it.
- Pictures and buffers on the graphics card are given back when they are replaced or their world is left.
- The checks for development do nothing without their file in the game's folder.

**Read quickly, not line by line:** the looks of the golden statues and the Wild Hunt's bolts, a few parts of the HUD (mount, health row, item name), the movement of the arms, and the sky's drawing. `compat/cataclysm` changed only in data.
**Not part of it:** code older than beta.2, unless the new code uses it; the generators in `tools/`.
