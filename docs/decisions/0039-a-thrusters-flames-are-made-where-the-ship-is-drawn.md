# ADR-0039: A thruster's flames are made where the ship is drawn, with two mixins into Create Propulsion

- **Status:** Accepted
- **Date:** 2026-12-24

## Context

Sanchit, about the film of a climbing ship: "the ship was going up and down a lot, and the ship's rockets... upside, downside... make it
smoother". Two things trembled, and only one of them was the film's.

- **The hull, in the film only.** The lab's camera took the ship's place once a tick while the ship is drawn between ticks. In the game the
  ship is even: in 294 ticks of a climb its height never went down, and its steps differ from one to the next by 0.006 blocks.
- **The flames and the smoke, in the game, for everyone.** Create Propulsion makes every puff on the server, at the place the ship has
  there, and sends it to each player near it. Sable draws a ship some ticks late on each client, so that it moves evenly. A puff therefore
  starts where the ship will be, not where one sees it: at 14 blocks a second 1.2 blocks ahead on average and up to 3.9, a distance that changes
  every time the server and the client do not keep the same pace. A new puff also stands still for its first tick, and then flies along at the ship's speed for the rest of its life,
  so smoke does not stay behind, and overtakes a ship that slows down.

## Decision

`ascension-compat-sable` makes the puffs on the client, with the mod's own method, at the nozzle of the ship as it is drawn.

1. **`ThrusterPlumeMixin`**: the server no longer calls `emitResolvedParticles`; the client calls it in the thruster's own client tick, for a
   nozzle within the range the mod itself uses. Everything a puff needs (power, fuel, the kind of thruster, what blocks the nozzle) is on the
   client already.
2. **`PlumePuffMixin`**: a puff follows its own ship. Each tick it takes the very step its ship is drawn with (`NozzleStep`), a tenth less of
   it for every tick it is old, so it stays behind evenly in the air; in space it takes all of it. When a packet is late the ship is drawn
   standing still for a tick and then jumping, and the puffs now do the same with it (ADR-0041 makes that rare). It is also on its way from
   its first frame, and the puffs of one tick are spread over that tick: all made at its end, they hung together, and behind a fast ship each
   tick's bunch showed as a bead on a string.
3. **Ships leave a puff alone**, by Sable's own switch (`ParticleSubLevelKickable`): Sable carries every particle that touches a hull along
   with it, once for each time the particle moves, and Create Propulsion moves a puff in up to a dozen small steps a tick. A puff that
   brushed the hull shot past a climbing ship, several times as fast.

Tried first and given up: the ship's speed at the moment the puff is made, even as the middle one of the last five ticks. A client knows
that speed only from the last tick's movement, so a stutter would set a puff flying at the wrong speed for its whole life. (The films this
was judged by at the time prove nothing: `PlumePuffMixin` was not in the game then. Mixin had refused it over a `@Shadow` without
`remap = false`, which a mixin with several targets needs, and because this file is not required that was one line in the log. After any
change here, look for `PlumePuff` in the log of a start before judging a film.)

Per ADR-0003 rule 2: Tier 2 only, and this ADR is the justification. The mixins have their own file,
`sable_compat_propulsion.mixins.json`, applied only when Create Propulsion is installed; Sable ships fly without it. If a later version of
the mod changes these methods, the file is not required: the log says so and the mod's own puffs come back.

## Why not without a mixin

- **The mod's other flame** (`renderMode = SHADER` in `createpropulsion-client.toml`) is drawn on the ship, but under our
  shader pack nothing of it is to be seen at all (tried 2026-12-24).
- **Drawing the ship without its delay.** The delay is what makes every ship even for everyone aboard and beside it.
- **Moving the puffs when their packet arrives.** The packet names a place, not a thruster.

## Consequences

- Puffs pass through ships instead of stopping at them.
- One packet for every puff and every player near it is gone from the server: with the mod's limit of four puffs a tick for each thruster, up to 1,360 a second for each
  player near the starter ship and its seventeen.
- A client without this jar sees no flames from a server that has it. Our pack always ships both sides together.
- The version of Create Propulsion is checked by eye after each update: fly the lab ship (`docs/technical/dev-environment.md`).
