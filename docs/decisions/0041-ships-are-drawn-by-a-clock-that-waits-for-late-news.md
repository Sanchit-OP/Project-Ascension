# ADR-0041: Ships are drawn by a clock that waits for late news, with one mixin into Sable

- **Status:** Accepted
- **Date:** 2026-12-24

## Context

Sanchit, about the film of a climbing ship: "the ship was going up and down a lot, and the ship's rockets... upside, downside... make it
smoother". ADR-0039 took care of the rockets. This is about the ship itself.

- **On the server a ship flies evenly.** In a climb its steps grow by at most 0.017 blocks from one tick to the next and its height never
  goes down; in level flight and in a turn its height changes by at most 0.04 blocks a tick and its tilt by 0.07 degrees.
- **On the screen it stops now and then for a tick.** At 26 blocks a second that is a jolt of more than a block, for everyone aboard and
  everyone watching.

Sable sends each ship's place once a tick and draws the ship as it was a moment ago. Its clock may run between one and a half ticks behind
the newest news and one and a half ahead of it. Each tick it moves on by its guess of the server's pace, and that guess is an average of
50 ms divided by the time between packets, which comes out a little over one whenever that time varies at all. So the clock creeps to its
front end and stays there, with nothing in hand: the next packet that misses its tick makes the ship stand still until it comes. The more
uneven the connection, the more often.

## Decision

**One `@ModifyArg` in `ClientSableInterpolationState.tick`** (`ShipPaceMixin`, client only): before Sable holds the clock inside its bounds, it
is pulled 0.15 of the way towards a point 0.7 of a tick behind the newest news (`ShipPace`). There a packet may come two ticks late before anyone
sees it. The pull itself changes a ship's drawn speed by a few hundredths.

The two numbers come from playing the clock through, packets and all, for four kinds of connection. Ticks a minute in which a ship stood still:

| Connection | Sable's clock | Ours |
|---|---|---|
| Client and server in one program | 7.4 | 1.7 |
| A good network | 8.1 | 2.0 |
| A server that hiccups seven times a minute | 26.1 | 9.3 |
| An uneven network (packets spread over 25 ms and more) | 62.0 | 26.7 |

Then in the game (one program, 2026-12-24, the starter ship in level flight, four rides of 18 seconds seated in it, at 1.5 blocks a tick): Sable's clock
drew it standing still in 41 and 23 ticks, ours in 7 and 4.

A stronger pull (0.3) stops fewer still, but makes the speed waver by itself. Resting in the very middle, tried first, was worse in all four.

It has its own file, `sable_compat_pace.mixins.json`, which is not required: if Sable changes that method, the log says so and ships are drawn
by its own clock again. It changes only what is seen; nothing in the world or on the server depends on it.

## Why not without a mixin

- **Sable's setting for the delay** (`sub_level_snapshot_interpolation_delay_ticks`, 1.5) moves both ends together. The clock still creeps to the
  front one, and a longer delay shows every ship further behind where it is.

## Consequences

@@
- Ships are drawn one to two ticks later than before, 50 to 90 ms. Whoever steers feels the ship answer that much later; a person has still to say whether
  that can be noticed at all.
- `ascension lab pace <sable|held>` in the ship lab switches between the two clocks, and `ShipPaceTest` plays both with late packets.
