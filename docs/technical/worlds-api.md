# `ascension-worlds` API design

> **Status: reviewed 2026-09-06**, against the implementation that shipped in M2.5/M2.6. Two
> sections below were rewritten during that review because the built system diverged from what
> this document originally proposed — see "Where you land" (§3) and "An answer to dying in
> space" (§3) for what actually shipped and why. Everything else in this document matches the
> code as built. Written before code, for the reason M1.1 established: a module's API is the most
> expensive thing in it to change once other modules couple to it.
>
> Settled going in: [ADR-0004](../decisions/0004-fully-custom-dimensions.md) (custom dimensions,
> data-driven planets), [ADR-0010](../decisions/0010-orbit-is-one-shared-space-dimension.md)
> (one shared space dimension), [ADR-0011](../decisions/0011-tier-1-modules-share-contracts-through-core.md)
> (Tier 1 modules share contracts through `core`).

## 1. What this module owns — and what it deliberately does not

**Minecraft already has a data-driven dimension system.** `data/<ns>/dimension/<id>.json` and
`dimension_type` define the dimension, its height, its light, its worldgen. Datapacks do that
well, third-party tooling understands it, and every worldgen mod already integrates with it.

So a **planet does not define a dimension. It references one.**

| Vanilla datapacks own | `ascension-worlds` owns |
|---|---|
| The dimension, its type, its height and light | Which dimension is a planet's *surface* |
| Biomes, noise settings, surface rules, ores | Where that planet sits in interplanetary space |
| Structures and their placement | What the environment there is like |
| | Travel: approach, descent, arrival |

This boundary is the single most important decision in this document. Reinventing dimension
JSON would put us in the worldgen business, competing badly with a system that already works,
and would break every existing tool that reads it.

### The registry describes where a world is and what it is like — not what happens on it

`docs/progression/planets.md` lists *required fields per planet*: orbit purpose, surface
survival mechanic, movement mechanic, resource gate, core structure, boss condition, post-clear
travel improvement.

**That is an authoring checklist, not a JSON schema.** A boss is an entity in a structure. A
resource gate is an ore in a biome and a recipe. Those are content authored *in* the world, and
putting them in the planet registry would turn it into an object that everything depends on and
nothing can change. The checklist stays in `planets.md`, where it belongs, as the thing a world
designer must answer before a world is finished.

## 2. Environment flows through `core`

Per ADR-0011, `worlds` and `atmosphere` do not know about each other. `core` holds the
vocabulary.

```java
// com.ascension.core.api
public record WorldEnvironment(boolean breathable, float drainMultiplier) {
    public static final WorldEnvironment EARTHLIKE = new WorldEnvironment(true, 0.0f);
}

@FunctionalInterface
public interface WorldEnvironmentSource {
    Optional<WorldEnvironment> environmentOf(ResourceKey<Level> dimension);
}

public final class WorldEnvironmentRegistry {
    public static void register(ResourceLocation id, WorldEnvironmentSource source);
    public static Optional<WorldEnvironment> query(ResourceKey<Level> dimension);
}
```

`worlds` registers a source backed by its planet registry. `atmosphere` registers an
`AtmosphereProvider` at the `DIMENSION` band that consults `WorldEnvironmentRegistry` and
translates. Each module works alone:

| Loaded | Result |
|---|---|
| `atmosphere` only | Registry empty, nothing claims, everything breathable. Unchanged from today. |
| `worlds` only | Environments declared, nothing reads them, nobody suffocates. |
| both | The Moon suffocates you. |

**`WorldEnvironment` is not `Atmosphere`**, and the duplication is deliberate. Atmosphere's
`Atmosphere` describes *a position* — it is what sealed volumes and water and conduit power all
answer with. `WorldEnvironment` describes *a whole dimension*. They happen to share two fields
today; conflating them would mean a sealed room and a planet were the same kind of thing, which
is exactly the confusion the priority bands exist to prevent.

### The consequence worth stating plainly

**`ascension-atmosphere` currently depends on nothing but NeoForge.** Under ADR-0011 it gains a
required dependency on `ascension_core`, so an adopter needs two jars instead of one.

ADR-0003 rule 6 always presumed this — *"testable with only `core` present"* — so it is the
intended shape rather than a surprise. But it does slightly raise the cost of adopting the
module, which is the project's stated first priority, and it is worth being honest that the
compatibility argument in ADR-0011 buys third-party *interoperability* at the price of a second
jar.

## 3. What a position actually means

Three places exist. Only one of them is shared.

```
  minecraft:overworld           ascension_worlds:space            ascension_worlds:moon
  (Earth's surface)             ONE shared dimension              (Moon's surface)

    ┌──────────┐              [0,0]             [4000,0]            ┌──────────┐
    │ fly up   │ ─ ascend ─▶   ⬤ Earth ···· 4000 blocks ····▶ ⬤ Moon ─ descend ─▶ │ you land │
    └──────────┘              body_r 384        body_r 192          └──────────┘
                                                approach_r 320
```

**There is no "Earth orbit" and no "Moon orbit".** That is precisely what
[ADR-0010](../decisions/0010-orbit-is-one-shared-space-dimension.md) changed. There is one
space; Earth is at `[0, 0]` in it and the Moon is at `[4000, 0]`, and **4000 is the distance you
fly.**

Ascending from Earth's surface puts you in space just outside Earth's body. From there the Moon
is 4000 blocks away. Reach its `approach_radius` and descent to `ascension_worlds:moon` becomes
possible.

### Why 4000

| Travel method | One way |
|---|---|
| Elytra and rockets, ~35 b/s | ~1.9 min |
| A ship at 60 b/s | ~1.1 min |
| Creative fast flight, ~22 b/s | ~3 min |

A trip you feel, without being a chore. **Settled 2026-09-05 at 8,000; halved to 4,000 by
Sanchit on 2026-10-11.** The road to space is now an airship (ADR-0015), slower than the 60 b/s
assumed here, and test flights no longer need the Moon close because the carry commands move a
ship anywhere (`dev-environment.md`). The Moon had sat at a 1,500 test value since 2026-09-19.
The numbers below are for 4,000; where the 8,000 analysis said something that no longer holds, it
says so. Distances for planets 4–7 should be laid out before any of them is built, because travel
time is pacing and a distance a player has already learned cannot be changed quietly.

### Two consequences worth stating before M2.5

**A planet body in space is rendered, not built.** At 4000 blocks — roughly 250 chunks —
Minecraft will never draw a sphere made of blocks. So a planet in space is a rendered body like
the sun or the moon, and `body_radius` is *its apparent size plus a volume you cannot fly
into*. You never land on it in space; approaching triggers descent to its surface dimension.

This is also what keeps the shared space affordable: there is nothing there to load, which is
what makes seeing across it cheap (ADR-0010).

For scale: a 192-block radius body seen from 4000 blocks subtends about 5.5°, roughly eleven
times the apparent size of the real moon from Earth. Clearly a place, clearly far away.

**Earth needs a `body_radius` too**, now that it is a body in space you can look at and cannot
fly through.

### Space is 3D. Only the *layout* is flat.

Worth correcting a sloppy phrase: "space is a plane" describes **where the planets sit**, not how
you move. `ascension_worlds:space` is an ordinary Minecraft dimension. You can pitch, climb,
dive, and fly perpendicular to the planetary plane — a rocket with angled thrust is meaningless
otherwise.

Y in space is **manoeuvring room, not a navigation axis.** Planets share one altitude, so
climbing away from it takes you somewhere with nothing in it. The dimension should be tall enough
that its ceiling is never the thing that stops you: what limits how far you stray should be air,
not a build limit.

#### Apparent size is the navigation

A planet is drawn at a size derived from its distance, `2 * atan(radius / distance)`, and since 2026-12-24 a far one a little larger
than that ("Easy to find", under Space bodies): never less than 2.4 degrees across, and still growing with every block.

| Distance | Moon, `body_radius` 192 | Earth, `body_radius` 384 |
|---|---|---|
| 320 — the Moon's approach shell | **62 deg**, fills the view | |
| 512 — just launched from Earth | | **74 deg**, Earth behind you |
| 4,000 — the Moon seen from Earth | **5.50 deg**, a clear disc | 11.0 deg |
| 18,000 — Planet 3 | 1.22 deg | |
| 100,000 — Planet 7 | **0.22 deg**, a bright dot | |

For scale: a full moon from Earth is about 0.5 deg, and a hand at arm's length about 10 deg.

This is not decoration. **It is the primary navigation instrument**, and the most legible one
available: distant worlds are points of light, they grow as you close, and they shrink when you
are going the wrong way. A player reads their entire navigational situation out of the window
without a single number.

#### Ascent triggers on altitude, and carries your heading

Crossing the threshold altitude on a surface transitions you to space **whatever your pitch** —
angle does not gate the transition. But **velocity is preserved through it**, so an angled launch
emerges already moving in that direction.

That makes the launch angle the first navigation act of a journey, and it is what connects a
surface to interplanetary space: where on Earth you launched from is irrelevant, but which way
you were pointing is not.

#### Aiming: the disc you can see is the reticle

A heading error does **not** slow your approach in proportion. It converts almost entirely into
*miss distance*, and it does so immediately. For a straight shot at the Moon with no steering,
closest approach is `4000 * sin(error)`:

| Heading error | Closest approach | Arrive? |
|---|---|---|
| 0.5 deg | 35 | yes |
| 1 deg | 70 | yes |
| 2 deg | 140 | yes |
| 4 deg | 279 | yes |
| **4.6 deg** | **321** | **miss** |
| 45 deg | 2,828 | miss |
| 89 deg | 3,999 | miss |

At 89 degrees you come less than a block closer, after 70 blocks of travel, and then leave
forever. "Almost perpendicular but still slowly approaching" is not what happens: the lateral
motion dominates within a few hundred blocks. Ballistic tolerance to the Moon is about
**±4.6 degrees**.

**And that is exactly as wide as it should be**, because of a coincidence in the numbers worth
keeping:

| | Angular radius, seen from Earth |
|---|---|
| The Moon's visible disc | **2.75 deg** |
| The Moon's approach shell | **4.57 deg** |

**Aim anywhere inside the disc you can see and you land inside the shell.** The visible planet is
not merely feedback, it is the aiming reticle — and a conservative one, since the shell is
two-thirds wider than the disc. It also gets easier as you close: the disc grows while the shell
stays 320 blocks, so a course that was marginal at launch becomes comfortable on approach.

If `body_radius` or `approach_radius` are ever retuned, this relationship is the thing to
preserve. A shell narrower than the disc would mean aiming at a planet and missing it, which
would read as broken.

#### What you pass on the way

The spiral (below) means a direct flight is rarely empty. Perpendicular miss distances along
each route, with apparent size at closest approach:

| Flying Earth to | What passes | Distance | When | Apparent size |
|---|---|---|---|---|
| Planet 3 (18,000) | **the Moon** | 3,277 | 13% in | **6.71 deg** |
| Planet 4 (32,000) | Planet 3 | 14,745 | 32% in | 1.49 deg |
| Planet 5 (50,000) | Planet 4 | 26,213 | 37% in | 0.84 deg |
| Planet 6 (72,000) | Planet 5 | 40,958 | 40% in | 0.54 deg |
| Planet 7 (100,000) | **the Moon** | 3,985 | 0.3% in | 5.52 deg |

Flying to Planet 3, the Moon swells to **larger than it ever appears from Earth**, passes to one
side, and shrinks away behind. None of that was arranged; it falls out of the spiral, and it is a
good reason not to flatten the layout onto one axis.

#### What if a player flies perpendicular, or simply the wrong way?

**Nothing special happens, and that is the correct answer.**

Everything shrinks, which is the feedback. And then they run out of air — the same failure as
overreaching in any direction, and the one the entire game is already built around. Bad
navigation and overambition are punished identically, by asphyxiation, and the lesson is the
same: check your air against your distance before committing.

**With steering, though, almost any heading works.** The table above is a *ballistic* shot, held
straight. A player who keeps turning toward the growing disc converges from any initial heading
under 90 degrees — they simply fly further to get there, and further is air. So the punishment
for a bad launch is not failure, it is fuel: an expensive arrival, or an arrival you cannot
return from.

That is the right shape. Precision is rewarded, imprecision is survivable, and carelessness is
fatal — all through one resource that is already on the HUD.

No invisible walls, no corrective nudge, no "you cannot go that way". The plane is a fact about
where things are, not a fence.

Two things this makes non-optional rather than nice to have:

- **A distance readout to the nearest body**, so a player can judge whether they can still get
  home. Air remaining and distance remaining are the two numbers this game is actually about, and
  one of them is already on the HUD.
- **An answer to dying in space.** **Not decided — left to vanilla, deliberately, not by
  oversight.** `SpaceMechanics` cancels only the "fell out of the world" damage type; an ordinary
  death in space (asphyxiation, a rocket accident) still runs vanilla's own respawn, which sends
  the player to their bed or world spawn — on Earth, for anyone who hasn't set one elsewhere. No
  code decides this; it falls out of not writing a special case. Revisit once dying in space with
  cargo or a ship at stake is actually possible (Sable) and "you just respawn, nothing is lost"
  stops being an accurate description of the stakes.

### How space coordinates relate to world coordinates

**They are the same thing.** `position` is not a separate coordinate system — it is literally
where in `ascension_worlds:space` that planet's body sits. Fly to the Moon and F3 reads
`X: 4000, Z: 0`.

What needs care is that **each dimension has its own independent coordinate space**, and a
transition discards the previous one. Walked through, as F3 would show it:

| Where you are | Dimension | F3 |
|---|---|---|
| On Earth, wherever you happen to be | `minecraft:overworld` | `420 / 71 / -1130` |
| Just ascended | `ascension_worlds:space` | `0 / 64 / 512` |
| Arrived at the Moon | `ascension_worlds:space` | `4000 / 64 / 0` |
| Landed | `ascension_worlds:moon` | `0 / 78 / 0` |

Note rows one and two: the Earth coordinates `420 / -1130` have **nothing** to do with the space
position `0 / 512`. Leaving Earth's surface puts you at *Earth's position in space*, which is
the origin, regardless of where on Earth you took off from. Two players launching from opposite
sides of the world arrive in the same place.

`512` is Earth's `approach_radius` — you emerge on the shell where descent is possible, not
inside the body.

**Y is nearly meaningless in space.** Planets sit at one altitude and flying is horizontal, so Y
is a thin slab you move within rather than a dimension of navigation. That is what makes the
layout a plane (§3).

#### The body is a symbol, not a scale model

A planet is 192 blocks across in space. Its surface is an effectively unbounded Minecraft world.
**Those cannot be reconciled and should not be.**

There is no spatial mapping from "which part of the body I touched" to "where on the surface I
land", because the surface is millions of times larger than the thing representing it. Any
scale factor would be a fiction pretending to be arithmetic. The body in space *stands for* the
planet; descent is a transition between two coordinate spaces, and the surface coordinate you
arrive at is **authored, not computed**.

Worth writing down so nobody later tries to "fix" the mismatch. It is not a bug.

#### Where you land — settled, and revised once against this document's own original proposal

**Every arrival returns you near where you last ascended into space from — not where you were
last standing, and not an authored landing site.**

This document originally proposed an authored landing structure for first arrival and "return to
where you departed" after that. Both halves changed once the mechanism was actually built and
tested live:

- **No authored landing site.** Sanchit's call, M2.6: Create Aeronautics is expected to own
  physical landing once it integrates, and `worlds` has no reason to build or place a landing
  structure of its own ahead of that. A planet nobody has ever ascended from yet lands near the
  surface dimension's own ceiling instead — a deliberate placeholder (`SpaceMechanics
  .resolveLandingSpot`), not a structure, so descent reads as falling back through atmosphere
  rather than teleporting onto whatever the ground happens to be.
- **"Where you departed" turned out to be the wrong anchor.** The natural reading — wherever a
  player was last standing — breaks the moment a ship is involved: several players riding the
  same ship into space each stand a block or two apart, and none of those ground positions relate
  to each other once the ship is gone. The moment they all crossed into space together is the
  shared anchor instead, so `PlanetArrivalMemory` records each player's own position at the
  instant they cross into space (`SpaceMechanics.checkAscent`), not while standing around
  beforehand or afterward.
- **Landing is "near", not "on".** `resolveLandingSpot` resolves the remembered point to the
  *nearest actually-standable spot* (`findSafeLandingSpot`, a small bounded ring search), never
  the literal coordinate — which is what keeps several players who ascended a block or two apart
  from being placed a block or two apart on solid ground on the way back, and also covers
  ordinary terrain drift (built over, dug out) since they left.

Persisted state: `PlanetArrivalMemory`, a serialised per-player attachment holding a `BlockPos`
and yaw per surface dimension a player has ascended from — a `ResourceLocation` key, never a
`Level` (ADR-0007 rule 1). Full design and the live crash found in it: `plans/m2-worlds.md`'s
M2.6 section.

### Seamless travel: what is actually possible

**The dimension change cannot be removed.** `ServerPlayer.changeDimension` sends a respawn
packet, the client discards its `ClientLevel` entirely and builds a new one, and
`ReceivingLevelScreen` covers the gap until chunks arrive. There is no flag that turns that off,
and a mod that faked it would be fighting the client's own lifecycle.

So the goal is not "no transition". It is **a transition nobody reads as a loading screen** —
which is a different problem, and a solvable one.

#### What actually costs the time

Not worldgen, if we have pre-generated. Not the server-side move, which is microseconds. It is
**getting chunks to the client**: the screen stays up until the chunk the player is standing in,
plus a small ring, has arrived. Everything else streams in behind.

Which means the levers are: have the chunks ready, make there be fewer of them, and put
something in front of the gap.

#### 1. `approach_radius` earns a second job

The approach shell already exists as the radius where descent becomes possible. It should
**also be the pre-load trigger**: crossing into it force-loads the destination's arrival chunks
server-side, using a chunk ticket around the landing position.

A player then spends the last 320 blocks of the journey closing on the planet — and that flight
time *is* the loading time. By the time they commit to descent, the server is holding hot chunks
and can push them immediately.

This is the single biggest win available, and it costs one radius we already had.

#### 2. Chunky pre-generation removes worldgen from the transition

A landing on ungenerated terrain pays for generation inside the transition, which is by far the
most expensive thing that can happen there. Pre-generating the landing area means arrival is
disk reads, not worldgen. Recorded in
[`optimisation-stack.md`](optimisation-stack.md); this is the other reason it matters.

#### 3. Leaving a surface is nearly free by construction

Space is a void dimension. There is almost nothing to send, so surface-to-space should be fast
without any special handling. The expensive direction is space-to-surface, and that is the one
the two levers above target.

An accidental benefit of [ADR-0010](../decisions/0010-orbit-is-one-shared-space-dimension.md):
choosing a near-empty shared space to make distance cheap also made half of every journey's
transition cheap.

#### 4. Put the fiction in front of the gap

Whatever remains gets covered by something the player expects to see anyway.

Descent through an atmosphere is plasma glow, heat shimmer and shaking. A launch is a burn and a
receding surface. Neither is a loading screen; both are the moment the game is about, and both
are perfectly good masks for a few hundred milliseconds. The trick commercial games use is the
elevator ride and the airlock cycling — the load is real, and nobody minds because they are
watching the thing they came for.

Mechanically: `ScreenEvent.Opening` on the client to substitute our own render for
`ReceivingLevelScreen`, **guarded to transitions between our own dimensions** so that vanilla
nether and end travel is untouched. Client-only code, dist-separated like the HUD.

And **velocity and orientation carry through** (see above), so motion is continuous across the
seam rather than restarting.

#### The genuinely seamless option, and why not

One dimension containing both space and every planet's surface, with a custom chunk generator
producing void almost everywhere and terrain near planet positions. Descent would then be
literally flying downward, with no transition at all.

Rejected. A dimension has **one** `dimension_type` — one height, one light, one sky — so every
planet would share Earth's, which deletes per-planet identity, the thing planets are for. The
chunk generator becomes a single monster that has to know about every world, which is the
opposite of ADR-0004's data-driven promise. And Chunky and Distant Horizons would see one
enormous world rather than several, making pre-generation and LODs harder for the two mods
doing most to help us.

It trades a few hundred milliseconds for the identity of every planet. Not worth it.

#### Measure it, do not assume it

All of the above is a plan, not a result. The transition cost is measurable —
`/spark profiler` across a dimension change, or JFR — and it should be measured at M2.6 before
anyone claims it feels seamless. Compiling is not evidence, and neither is reasoning about
packet sizes.

### Seven planets in one space: range is the gate

Every planet is a coordinate on the same plane. Seven planets is seven `planet.json` files and
no new machinery — the interesting question is not *how* but *where*, because in a shared space
**distance is a gate that needs no code.**

A player can point their ship at Planet 7 on day one. They will die on the way. That is not a
hole in ADR-0010, it is the mechanism: you can go anywhere you can survive the trip to, and what
you can survive is a function of life support, which is progression.

#### The numbers are already coupled

Space is vacuum, so a journey is spent entirely on tank.

| | |
|---|---|
| Tank + lungs at current tuning | `1200 + 80` units ÷ `4`/s = **320 s** |
| Moon at 4000 blocks, ship at 60 b/s | 67 s each way, **133 s** round trip |
| Margin | **187 s** |
| The same trip on an elytra, ~35 b/s | 114 s each way, **229 s** round trip, 91 s to spare |

At the first distance, 8,000, the Moon sat exactly at the edge of a single tank with a fast ship
(267 s of 320) and could not be done round trip on anything slower without a refill station on
arrival. At 4,000 one tank does the round trip with room, so the first journey teaches the
expedition loop gently, and the edge of a single tank moves out to Planet 3.

This is worth knowing before the ladder is set: **the distance to a planet and the air a player
can carry are the same balancing dial seen from two ends.** Changing `TANK_CAPACITY` changes how
far away a planet effectively is.

#### The ladder, and the shape it makes

This is a **plane, not a line.** A planet is any `[x, z]`, negatives included, exactly as if the
system were sketched on paper with Earth at the origin. Distance from home is
`sqrt(x² + z²)`, so a planet at `[-12000, 5300]` sits about 13,100 blocks out.

Radii are chosen so each world demands a real improvement in carried air, ship speed or onboard
life support. **Bearings are chosen so the route graph works**, which turns out to matter as much
as the distances: laid out as an outward spiral, roughly 55° per step.

| Planet | Radius | Bearing | `[x, z]` | Hop from previous | Direct from Earth |
|---|---|---|---|---|---|
| Earth | 0 | — | `[0, 0]` | — | — |
| Moon | 4,000 | 0° | `[4000, 0]` | 4,000 | 4,000 |
| Planet 3 | 18,000 | 55° | `[10324, 14745]` | **16,044** | 18,000 |
| Planet 4 | 32,000 | 110° | `[-10945, 30070]` | **26,215** | 32,000 |
| Planet 5 | 50,000 | 165° | `[-48296, 12941]` | **41,091** | 50,000 |
| Planet 6 | 72,000 | 220° | `[-55155, -46281]` | **59,618** | 72,000 |
| Planet 7 | 100,000 | 275° | `[8716, -99619]` | **83,213** | 100,000 |

**Every outward hop is shorter than flying to that planet from Earth.** That is the property the
spiral buys, and it is worth having on purpose: pushing on from your furthest foothold is always
cheaper than going home and setting out again, so a forward base is rewarded rather than merely
allowed. Home, meanwhile, is always a straight line inward from anywhere.

The failure this avoids: pick bearings carelessly and two consecutive planets end up on opposite
sides of the origin, so the critical path makes a player cross the entire system to advance one
step — while flying home first would have been shorter. That reads as a bug even when it is
geometry.

**Provisional beyond the Moon.** Only the Moon's 4,000 is settled; 4–7 are unbuilt per ADR-0005
and their radii are a shape rather than values. They are written down now because travel time is
pacing, and a distance a player has already learned cannot be changed quietly.

Gateways then have real work to do. A restored gateway to Planet 5 saves a 50,000-block flight,
which is the *"permanent post-clear travel improvement"* from `planets.md` being a genuine reward
rather than a second menu entry.

#### Set the space dimension's world border deliberately

Vanilla's default border is ±29,999,984, and there is no reason for interplanetary space to be
that large. Nothing is out there, and a player who flies to 20 million is well into the range
where floating-point precision and chunk maths misbehave.

Set it to something that comfortably contains all seven — ±150,000 leaves room for later
additions without inviting a trip nothing survives.

#### Space is Earth-centric, on purpose

Earth is at `[0, 0]` and there is no star as a place. That is not astronomy — a real system would
put the sun at the origin and Earth in orbit around it.

It is a choice about whose map this is. The player starts on Earth, so Earth is the origin, and
every coordinate is a distance from home. That is what an early spacefaring civilisation's chart
would actually look like, and it means a position reads as *how far out you are*. The sun stays a
skybox feature.

#### Headings, not just distance

Planets should sit at **different bearings**, not all along +X. All-on-one-axis makes travel
one-dimensional — "keep flying east" — and wastes the navigation problem ADR-0010 deliberately
created.

The cost is that "which way is Planet 4" needs an in-game answer: an instrument, a chart, or
coordinates earned as progression. `docs/gameplay/exploration.md` already asks whether map and
scan data are progression items; this is what makes answering it mandatory.

### Space height — settled 2026-09-06: `min_y: -512`, `height: 1024`

A short world, per this section's own reasoning: cheap, and reinforces that space is wide rather
than tall. The planetary plane sits at `y: 0` — the middle of the symmetric range — giving 512
blocks of manoeuvring room both above and below it (`SpaceDimension.VERTICAL_BOUND` in code),
which is enough headroom for elytra flight without needing to feel tall. Revisit if
Sable/Aeronautics ships later make "feels like a corridor" a real complaint rather than a
hypothetical one; nothing here is load-bearing enough to be expensive to change.

Not to be confused with `approach_radius` (§4) — that is a *horizontal* distance from a planet's
`[x, z]` position within the plane, already settled per-planet in the schema. This section is
about the dimension's own vertical build limit, a separate axis entirely.

**This limit is a warning, not a wall.** Minecraft does not clamp entity movement to a
dimension's declared height — only block placement and worldgen respect it — so a player who
holds "up" can fly straight past `y: 512` with nothing stopping them, and vanilla's own void
damage (keyed off `min_y - 64`, i.e. `y: -576` here) would eventually kill them below it. Both
are handled explicitly by `SpaceMechanics`, on Sanchit's call: a repeating message beyond
`±512`, no forced correction, and void damage suppressed entirely in this dimension — the
player stays in full control in both directions, and only air is a real limiter, same as the
horizontal case this document already argues for. See `plans/m2-worlds.md`'s M2.5 section.

## 4. The planet schema

```
data/ascension_worlds/planet/moon.json
```

```json
{
  "surface": "ascension_worlds:moon",
  "space": {
    "position": [ 4000, 0 ],
    "body_radius": 192,
    "approach_radius": 320
  },
  "environment": {
    "breathable": false,
    "drain_multiplier": 1.0
  },
  "order": 20
}
```

And Earth, which is a planet like any other — that is the point of claiming it:

```
data/ascension_worlds/planet/earth.json
```

```json
{
  "surface": "minecraft:overworld",
  "space": {
    "position": [ 0, 0 ],
    "body_radius": 384,
    "approach_radius": 512
  },
  "order": 10
}
```

No `environment` block: it defaults to `EARTHLIKE`, which is what Earth is. Nothing about the
Overworld changes because of this file — it declares where Earth *is*, so that flying home uses
the same descent every other world uses.

| Field | Type | Required | Meaning |
|---|---|---|---|
| `surface` | dimension id | yes | The dimension a player lands in. Defined by a datapack, not here. |
| `space.position` | `[x, z]` | yes | Where the planet is in the shared space dimension. |
| `space.body_radius` | int | yes | How large the body is — what gets rendered, and what you cannot fly through. |
| `space.approach_radius` | int | yes | Distance within which descent to `surface` is possible. |
| `environment` | object | no | Defaults to `EARTHLIKE`. Published through `core`. |
| `order` | int | no | Sort order for any listing. Defaults to `0`. |
| `hazard` | object | no | Something in the air that harms anyone not warded: the Nether's rot. See "Hazards" below. |

**No `name` field.** The display name is a lang key derived from the id —
`planet.ascension_worlds.moon` — which is the vanilla convention and means translations work
without a field per language.

### Position is two-dimensional, and that is a hard constraint

Y is unusable for interplanetary distance. A dimension's total height caps at a few thousand
blocks; X and Z run to ±29,999,984. Planets are therefore laid out on a **plane**, and space is
wide rather than tall.

This is a limit that happens to be a gift: a plane can be drawn on a chart, which makes
navigation — now a real design problem per ADR-0010 — something a player can reason about
instead of guess at.

**Lay out all seven positions now**, even though three are built. Positions set travel times,
travel times set pacing, and retrofitting a coordinate after players have flown between two
planets changes a distance they have already learned.

### Two design rules for this schema

**1. No field lands here until something reads it.** No `unlocked_by`, no
`post_clear_shortcut`, no `gravity` — those belong to `progression` and `gear`, which do not
exist. A schema field nothing consumes is a promise that has not been tested, and the same
friction argument as ADR-0011 applies: contracts get added when two things genuinely need them.

**2. Be frugal in JSON, generous in Java.** These look contradictory against the M1.1 decision
to ship `drainMultiplier` early, and the difference is real: **adding an optional field to a
codec is not a breaking change** — existing JSON still parses. Adding a component to a Java
record in an `api` package *is* — it changes the canonical constructor for everyone who
implements it. So a data schema can grow safely and a public record cannot, and they get
opposite treatment.

### Sky bodies: what hangs in a planet's sky (added 2026-10-06)

Earth over the Moon is not a `Planet` field. It is pure appearance, so it is a **client
resource**: `assets/<namespace>/ascension_sky/<any>.json`, read on resource reload by
`client/SkyBodies`, drawn by `client/SkyBodyRenderer`. The server never sees it, a resource pack
can restyle or remove it, and the `api` record keeps its shape.

```json
{
  "dimension": "ascension_worlds:moon",
  "bodies": [
    {
      "texture": "ascension_worlds:textures/environment/earth.png",
      "yaw": 170,
      "elevation": 48,
      "angular_size": 12,
      "lit": true,
      "glow": 7320831
    }
  ]
}
```

| Field | Default | Meaning |
|---|---|---|
| `texture` | required | The body's face. The disc inscribed in the square is mapped onto a sphere; draw it flat, with no lighting baked in. |
| `yaw` | 0 | Compass heading, Minecraft's convention: 0 south, 90 west, 180 north, 270 east. |
| `elevation` | 45 | Degrees above the horizon, -90 to 90. |
| `angular_size` | required | Degrees across. Real Earth from the Moon is about 2; vanilla's moon is drawn at about 11. |
| `lit` | true | Shaded into a phase: by the sun's real direction for a fixed body, by the world's moon phase for `vanilla_moon`. `false` for something that glows. |
| `glow` | none | `0xRRGGBB` atmosphere halo, brightest on the lit limb. |
| `motion` | `fixed` | `fixed`: stays at `yaw`/`elevation`, right for a tidally locked moon's view of its planet. `vanilla_moon`: exactly where vanilla draws its moon, opposite the sun, turning with the sky, in the phase `Level.getMoonPhase` reports, so everything that reads the phase still matches the sky. `yaw`/`elevation` are ignored. |
| `additive` | false | Drawn by adding light, as vanilla draws its sun and moon: right under an atmosphere, whose sky shows through the body's dark side. Off, the body covers the stars behind it, right from an airless world. |
| `gate_light` | none | A light on the face that appears with the first lit gate and brightens with each one (45% at one gate, full at seven), unshaded and added on top, so it shines on the night side too. `texture`, `x` and `y` (-1 to 1 across the face, as seen upright), `size` (its width as a fraction of the body's). Our Moon over Earth carries the design's moon signal a little up and left of centre: the Archive's pylon, seen from Earth (2026-10-11). |

**The Moon over Earth (2026-10-10, seen live)** is `ascension_sky/overworld.json`: our Moon texture, riding
vanilla's moon, additive. Vanilla's own moon is hidden by shipping
`minecraft:textures/environment/moon_phases.png` fully transparent; vanilla draws its moon
additively, so a transparent one adds nothing. No mixin, and the sun, stars and sky colours stay
vanilla's. A resource pack that ships its own moon texture over ours gets two moons. Under a
vanilla sky the bodies also fade with rain, as vanilla's moon does.

- **Fixed or riding vanilla's moon.** Any other path across the sky would be a new `motion`.
- **Files add up.** Several files can name the same dimension, from any namespace, so another
  mod can put its planet in our Moon's sky without touching our file.
- **Drawn after the sky and before terrain**, like the vanilla sun: the ground covers it. Hidden
  under blindness, darkness, or in lava; faded by a planet weather event.
- The planets' faces come from `tools/generate-planet-faces.py` (see "Faces" below); the Nether's sun and the blank vanilla moon from
  `tools/generate-sky-art.py`.
- `emissive` and `emissive_by_day` work here as for a space body: Earth's villages show on its night side from the Moon.

**Emissive (added 2026-10-11, for the Nether).** A body can carry `"emissive": <texture>`: a mostly transparent layer of its own light,
added over the lit face, full where it is dark and `emissive_by_day` of it (0 to 1, default 0.15) at noon. The Nether's lava seas are
`nether_glow.png` at 0.55; Earth's villages are `earth_lights.png` at 0, out by day.

**Faces (2026-12-24; Sanchit: "maybe we can actually improve the quality of the planets as well").** `earth`, `moon` and `nether` are 1,024
pixels square, drawn by `tools/generate-planet-faces.py` with the painter of First Light's planets, `design/sky/planets.png` shows them lit.
The light is worked out in the picture, not by a shader, so every shader pack shows it the same (`shaders.md`): `FaceLight` adds light up
as light, with a wide soft edge between day and night (no red line where the sun sets: Sanchit did not like it) and air that glows along
the rim in the `glow` colour.
`LitTextures` works a face out at 128, 256, 512 or 1,024 pixels, the smallest that is as large as the body looks, beside the game on a
background thread, again when the light has turned by half a degree; the game's own thread only uploads it. A face of 64 pixels from
another mod still works.

**Haze (added 2026-10-11, for the Nether).** A sky file can also say how far the dimension's air
lets you see, in place of its own fog. `bodies` is optional, so a file can carry only this:

```json
{ "dimension": "minecraft:the_nether", "haze": { "start": 24, "end": 160, "color": 3346442 } }
```

| Field | Default | Meaning |
|---|---|---|
| `haze.start` | required | Where the haze begins, in blocks. |
| `haze.end` | required | Where nothing shows through it, in blocks; beyond `start`. Never past the render distance. |
| `haze.color` | none | `0xRRGGBB` haze colour, in place of the biome's fog colour. In a world with no sky of its own, like the Nether, it is also the colour overhead. |

Vanilla's Nether fog closes in at about 96 blocks, so a ship coming down at y 216 would see nothing
of the ground. `SkyHaze` applies it (low priority, so a weather event's fog wins), and leaves
vanilla's fog alone under water, in lava or snow, and while blinded or in darkness. The Nether's
file is the design session's: 48 to 192, the biomes' own colours, and a dim sun through the smoke.
The last file loaded with a haze wins, with a warning.

### Space bodies: how a planet looks from space (added 2026-10-11)

In space each planet is drawn at its real place and size (`client/SpaceSkyRenderer`). A planet
with a **space body** is drawn the way it hangs in another world's sky: its texture as a sphere,
lit by the sun into a phase, with its atmosphere's halo, sharing `client/LitSphere` with the sky
bodies. A planet without one is a flat disc in its `Planet.color`. Client resource, like sky
bodies: `assets/<namespace>/ascension_space/<any>.json`, read by `client/SpaceBodies`.

```json
{
  "planet": "ascension_worlds:earth",
  "texture": "ascension_worlds:textures/environment/earth.png",
  "lit": true,
  "glow": 7320831
}
```

| Field | Default | Meaning |
|---|---|---|
| `planet` | required | The planet's id in the `ascension_worlds:planet` registry. One look per planet; a second file for the same planet replaces the first, with a warning. |
| `texture` | required | Same convention as a sky body's: the inscribed disc is mapped onto the sphere, no lighting baked in. Usually the same picture the planet shows in other skies. |
| `lit` | true | Shaded into a phase by the sun's direction (space keeps the day clock). |
| `glow` | none | `0xRRGGBB` atmosphere halo. |

- **Size is the planet's `body_radius`**, not set here. The disc is widened to the sphere's true
  outline when the viewer is close (`SkyBodyGeometry.silhouetteHalfSize`).
- **Covers what is behind it**, never additive: space has no air for anything to show through.
- **Farthest first**, so a nearer planet covers a farther one.
- **Easy to find (2026-12-24;** Sanchit: "too many stars... our planets get hidden... stars are not interactive, our planets are").** A far
  world is drawn a little larger than it is: `sqrt(real² + smallest²)`, the smallest 2.4 degrees, by placing the eye nearer to it on the
  same line (`SpaceView`), so belts and spheres both follow and a world still grows all the way in; at the approach shell the
  difference is under half a percent. Every world has a rim of light in its own colour, its `glow` or else its `Planet.color`, on the
  night side too. Its name and the distance to its approach shell stand under it while one looks at it (`SpaceNames`; the name is the
  translation `planet.<namespace>.<path>`), and go with the rest of the screen on F1.
- **Drawn with the game's own projection,** only its clipping planes moved out (`SpaceView.withFarPlane`), so space sways with the view as
  everything else does and a name stays under its world. A world of which nothing is on the screen is not drawn (`SpaceView.inView`).
- **The stars leave it alone.** 1,100 of them over the whole sky, some 180 in view, most faint and small, a handful bright, none within a degree of a world's edge and all of them
  back at full light six degrees out (`SpaceStarField`). They are laid out again when a world has moved a third of a degree.
- Earth and the Moon reuse their sky textures (Sanchit 2026-10-11: "can we use those models when
  we are in the space as well", replacing the flat discs). The same day, the Moon in Earth's sky
  went from 10 to 8 degrees, so it reads smaller than Earth does from the Moon (12).

### Planet 3: the real Nether, opened to the sky (added 2026-10-11, ADR-0017)

`minecraft:the_nether` is a planet like Earth: `planet/nether.json` names it as its surface, at
`[10324, 14745]` (the design ladder's Planet 3, 18,000 out at 55°), body radius 320, approach 448.
Three vanilla files are overridden from `ascension_worlds`' own data:

| File | What changes from vanilla |
|---|---|
| `data/minecraft/dimension/the_nether.json` | The generator's noise settings become `ascension_worlds:nether`. Biome source unchanged (`multi_noise`, preset `minecraft:nether`). |
| `data/minecraft/dimension_type/the_nether.json` | `has_ceiling` false; `logical_height` 128 → 256 (the whole height, nothing above it is off limits); `coordinate_scale` 8 → 1 (no portals link here, so the Nether's travel shortcut has nothing to scale). Everything else vanilla's: 0 to 256, no skylight, permanent night, ultrawarm, beds explode, piglins safe, the Nether's fog and sky look (`effects`). |
| `data/ascension_worlds/worldgen/noise_settings/nether.json` | Generated by `tools/generate-roofless-nether.py` from vanilla's own file, with two changes: the top slide (y 104 to 128) fades the rock into air instead of into a solid ceiling, and the surface rules that lay the bedrock roof and force netherrack into the top 5 blocks are gone, so exposed tops get their biome's ground. |

**Checked headless, 2026-10-11**, on a fresh world, 144 chunks around the origin:

- Surface (highest rock) from y 31 to 125, never higher: open sky from there to the top at 256.
  About a quarter of columns are open lava sea (y 31 to 39); most of the rest are netherrack
  plateaus at y 100 to 119, caves running under them. Bedrock only at y 0 to 4.
- Every Nether structure and biome still found by `/locate`: fortress, bastion, Nether ruined
  portal and fossil, all five biomes, and Cataclysm's Soul Black Smith and Burning Arena. Ancient
  debris, Nether gold and quartz present; warped nylium and soul sand on the exposed tops.
- A command-built ship flew in from space, came down over the Nether at y 216 with its chest's
  contents, and left again past y 256 into space at `[10324, 15293]`.

Fresh worlds only: a world keeps the Nether it was created with. Ships need its
`dimension_physics` file (`ascension-compat-sable`), as Earth and the Moon do. It has no space look
yet, so from space it is a dark red disc until its art lands. Its sky and fog stay vanilla's
until the art session decides them.

### Hazards: the Nether's rot (added 2026-10-11)

A planet's `hazard` lays an effect on every player on its surface who is not warded against it.
It is the Nether's survival rule (ADR-0017, `docs/lore/the-nether.md`): the air carries the rot,
and gold keeps it off.

```json
"hazard": {
  "effect": "minecraft:wither",
  "amplifier": 0,
  "duration_ticks": 100,
  "ward": {
    "items": "#ascension_worlds:wards_off_the_rot",
    "calms_piglins": true,
    "enchantments": "#ascension_worlds:wards_off_the_rot"
  },
  "message": {"translate": "ascension_worlds.hazard.rot"}
}
```

| Field | Default | Meaning |
|---|---|---|
| `effect` | required | The effect laid on an unwarded player. |
| `amplifier` | `0` | Its level. Wither I takes half a heart every two seconds or so. |
| `duration_ticks` | `100` | One dose, at least 40. Also how long it lingers after the player puts gold on. |
| `ward.items` | none | Armour in this item tag keeps it off. Ours holds gold and netherite armour. |
| `ward.calms_piglins` | `false` | Armour that keeps piglins calm (NeoForge's `makesPiglinsNeutral`) keeps it off too, so another mod's gold armour counts without being tagged. |
| `ward.enchantments` | none | Armour with an enchantment in this tag keeps it off, whatever it is made of (2026-12-26). Ours names `ascension_combat:gilded`, not required. |
| `message` | none | Shown on the action bar when a dose starts: "The rot is in the air here. Wear gold." |

- **One worn piece is enough**, in any armour slot, as it is for piglins.
- **Checked once a second**, on levels with a hazard only, over that level's players and their
  armour: never blocks or chunks (ADR-0007). `PlanetHazardMechanics` does it, and the timing rule
  is `HazardDoses`, unit-tested.
- **A dose is renewed only when it is about to run out.** Wither deals its damage when the time
  left hits a multiple of its period, so resetting it every second would stop it ever biting.
- **Putting gold on lets the rot run out rather than curing it.** Curing it would also cure a
  wither skeleton's hit.
- **Creative and spectator players are never dosed.**
- Adding `hazard` changed `Planet`'s canonical constructor, the second time after `weather`. Only
  the codec builds one.

Not yet: whether a sealed, pressurised room keeps the rot out (it is breathable air, so
`ascension-atmosphere` has no say today).

### Planet 3's gate and keeper (added 2026-10-11)

- **Its air is breathable** (Sanchit, 2026-10-11: "we let the nether have air, there is already a
  lot more to deal with there"). `planet/nether.json` has no `environment`, so it is Earth-like
  air; the rot is the only thing in it.
- **The gate ruin** (`worldgen/structure/gateway_frame_nether.json`) is the same frame as the
  Moon's, built in Nether stone through its site's `frame_palette`, and it **seeks** its ground
  (`gateway-frame-format.md`): the warped-forest chunk nearest the origin with solid ground on top,
  searched up to 1,536 blocks out. The biome is `#ascension_worlds:nether_gate_biomes` (the warped
  forest). Its site (`gateway_nether_site`) is the design session's terrace, gold ring and avenue
  (`nether-art-design.md`). It is placed at step `top_layer_modification`, after every feature:
  on the first test seed the basalt deltas' lava pools beside it had overwritten twelve of its
  frame's slabs, which would have failed attunement. Like every pre-generated gate it cannot be
  broken (`gateway-frame-format.md`).
- **The colonists' ruins and the Sealers' carving** (`worldgen/structure/nether_colony.json`,
  `sealer_carving.json`): the design's templates as single-piece jigsaws (`start_height` -1
  projected to `WORLD_SURFACE_WG`, `beard_thin`), wrapped in `ascension_worlds:on_dry_ground`
  (`DryGroundStructure`), which refuses a start with lava or water on top at its centre or
  `check_radius` blocks out. The three halls share one pool in the nether wastes and crimson forest,
  `random_spread` 24/8; the carving is in soul sand valleys, 32/12; both keep 4 chunks from
  fortresses and bastions.
- **The key:** the Netherite Monstrosity drops a gateway key naming `minecraft:the_nether`, added to
  Cataclysm's own loot by a global loot modifier in `ascension-compat-cataclysm`, so Cataclysm's
  table is left whole. Attuning the ruin with it lights the Nether's gate.
- **Checked headless, 2026-10-11**, on a fresh world: `/locate` put the ruin at chunk (1, 20), about
  330 blocks south of the origin, with its keystone at y 107 on a plateau in the warped forest; no
  Moon stone anywhere in it, the frame in blackstone and quartz. A summoned Monstrosity's loot,
  rolled with `/loot ... kill`, held its four usual items plus the key with
  `gateway_key_for_planet: minecraft:the_nether`. The Monstrosity and Ignis read 100 Armor and 40
  Magic Resist (`ascension-combat`'s boss tier). After a restart with the tablets in, the same roll
  also held the Forge Record (an archive tablet naming `ascension_worlds:nether/the_forge_record`),
  and a `colony_plinth` set by command kept its `entry`.
- **Checked headless after the art merge, 2026-10-11**, on a fresh world on the first test seed
  (-4091187734703303684), where the design session had found the gate's frame overwritten: all 418
  frame cells as attunement wants them. In a 1,024-block square: four colony ruins and two carvings,
  every template cell in place apart from fungi, vines and two ancient debris grown in afterwards,
  none on lava, the ruins' ground a block below their floors.

## 5. Registry mechanism

A **datapack registry**, via NeoForge's `DataPackRegistryEvent.NewRegistry`, with a codec and
network sync.

- Codec validation means a malformed planet fails at datapack load with a real message, rather
  than at some later moment when something reads a null.
- Datapack-overridable, which is what makes ADR-0004's "adding a world is authoring" true for
  other people and not just for us.
- **Synced to clients**, because the client needs positions and names to render a planet in the
  sky and to draw any chart. That is not optional under ADR-0010 — a planet you cannot see from
  space makes the shared space dimension an empty void with invisible waypoints.

Held as a registry, resolved on demand, never cached in a static map keyed by dimension
(ADR-0007 rule 1 and rule 3).

## 6. Open for review

1. ~~**Distances.**~~ **Settled 2026-09-05: Earth `[0, 0]`, Moon `[8000, 0]`; the Moon moved to
   `[4000, 0]` on 2026-10-11.** See §3.
   Planets 4–7 still need laying out, and should be laid out before any of them is built.
2. **Does `body_radius` do two jobs badly?** It is both the rendered size and the collision
   volume, and stays that way through M2 — the renderer exists now (`SpaceSkyRenderer`) and
   `body_radius` still drives both without visible trouble at two planets. Left open rather than
   resolved: worth revisiting once a planet's real rendered size and its "cannot fly into" volume
   actually need to differ (an atmosphere entry effect keyed to a radius wider than the body, say),
   not before.
3. ~~**Is Earth a planet in this registry?**~~ **Settled 2026-09-05: yes.** Earth is
   `surface: minecraft:overworld` at `[0, 0]`. "Fly home" then falls out of the same mechanism
   as every other descent, with no special case for the one world that matters most.

   The cost is that our registry claims a vanilla dimension, which an adopter might not expect.
   Mitigated by it being *data*: the Earth entry is a JSON file in our datapack, so anyone who
   wants `minecraft:overworld` left alone deletes one file.
4. ~~**How does a player reach the space dimension from Earth's surface?**~~ **Settled
   2026-09-06: vanilla elytra + firework rockets, no new gear.** No `gear` module exists yet and
   ships (Sable, ADR-0006) are explicitly out of M2 v0.1's scope, so the ascent mechanism has to
   work with what already exists in the base game. Crossing `y: 320` — the Overworld's own build
   height, chosen so Earth's `dimension_type` needs no override — while airborne on Earth
   transitions the player to `ascension_worlds:space` at Earth's `SpacePosition` (`[0, 0]`,
   `y: 256`, the plane), velocity and heading preserved, per the "ascent triggers on altitude"
   behaviour already described above.

   **Superseded 2026-10-11 by ADR-0015: the road to space is by airship.** Elytra became
   unobtainable when the End went dormant (ADR-0014), and Sanchit chose Create Aeronautics ships
   as the only way up. Ships cross the same threshold through `ascension-compat-sable`, and the
   on-foot route closes once a vehicle exists. See "Vehicles crossing the line" below.

### Vehicles crossing the line (added 2026-10-11, ADR-0015)

The line between a planet's sky and space is this module's; moving a vehicle across it is the
vehicle mod's. `api.SpaceTravel` is the meeting point:

| Call | Answers |
|---|---|
| `planetWithSurface(server, dimension)` | the planet whose surface a world is |
| `arrivalInSpace(planet, yaw)` | where something rising out of that planet's sky comes out: past its approach shell, along `yaw`, at height 0. The same point a player on foot reaches. |
| `planetUnder(server, x, z)` | the planet whose body holds a point in space, i.e. where a vehicle there should go down to |
| `arrivalAbove(surface, pilot)` | where a vehicle coming down arrives: 40 blocks below the build height, over the spot the pilot last rose from, or over the world's centre |
| `noteDeparture(player)` | remembers a rider's departure point, as a player rising on foot is remembered |
| `registerCarrier(id, carrier)` | an `AscentCarrier` claims the players riding its vehicles. Worlds leaves a claimed player for the vehicle to carry, instead of moving them alone a moment before their ship. |

**`ascent.vehicleOnly`** (server config, default on): once any carrier is registered, a survival
player rising past the build height without a vehicle goes nowhere and is told "The sky ends
here. Only a ship can carry you further." With no carrier registered it does nothing, so this
module alone never makes space unreachable. Creative and spectator players are never stopped.

`ascension-compat-sable` is the one vehicle mod so far: Sable ships, checked once a second, carried
by their centre's position. **A planet a ship should leave needs air up to its build height**:
Sable's default sky fades air pressure to zero at a world's top, which no balloon or propeller can
climb through. The compat jar ships `dimension_physics` for Earth and the Moon that keeps the air
thin but present there; a new planet needs the same file (`data/<ns>/dimension_physics/`, Sable's
format). Details: ADR-0015, and the airship road section of `plans/m3-vertical-slice.md`.

### Distant Horizons: tested when orbit exists, and it does not get a vote

**Resolved 2026-09-06.** The compatibility check this section calls for happened at M2.5/M2.6 and
found DH repeatedly corrupting already-generated chunks against this module's custom worldgen.
Root cause turned out to be specific and fixable: DH's `distantGeneratorMode` was set to
`FEATURES`, a mode DH's own config explicitly warns can misbehave against non-vanilla world
generators — exactly what this module is. Switched to `PRE_EXISTING_ONLY` (DH renders only real,
already-generated terrain — Chunky's or a player's own — rather than guessing at unexplored
terrain with a generator it wasn't built to approximate). See
`docs/technical/optimisation-stack.md`'s "Distant Horizons: dropped, then fixed, same day" for the
full story, including the brief same-day period where it was dropped entirely before this fix was
found.

Deliberately **not** answered with an early throwaway dimension, which is what this document
originally proposed.

The reason is better than the proposal was: *DH is not the game.* It is an optional third-party
optimisation mod, and letting one constrain our dimension design would invert
[ADR-0002](../decisions/0002-custom-mods-not-curated-modpack.md) and
[ADR-0003](../decisions/0003-modular-architecture-and-compatibility-policy.md) — the whole
posture of this project is that third-party mods are things we work *with*, never things our
Tier 1 design answers to. A negative result would be DH's problem to route around, not a reason
to reshape a planet.

So it is a compatibility check at M2.5, against the real thing, not a design input beforehand.


### Planet 4: the End, an asteroid belt (planned 2026-10-20, ADR-0028)

Not built yet. `minecraft:the_end` becomes `planet/end.json` at `[-10945, 30070]`, order 40, breathable.
Its gate is the Dragon's exit portal: on the fight's end the portal's front spot is stored with
`GatewayNetworkState.activate`, so the destination screen and arrival work as for any gate. Open for P1:
where a ship lands (the default is over the arena), Sable `dimension_physics/the_end.json`, and whether the
End's dimension type needs an override. Built and checked entries are added below as increments land.


**Built (P1, P2; compiled and unit-tested only, not run on a server):**

- `planet/end.json` has `arrival_point: [224, 0]`, a new optional planet field: the column that arrivals with no
  remembered spot land over (players and ships), instead of the world's centre. The End uses it so a ship does not
  come down on the Dragon's arena. Sable's `dimension_physics/the_end.json` is the Nether's curve (same height).
- `EndGate` (Tier 1): once a second while the End is loaded and dark it reads `EndDragonFight.hasPreviouslyKilledDragon()`;
  when true it finds the exit portal block in the podium's column, calls `GatewayNetworkState.activate(the_end,
  ground 6 blocks east)` and fires `GateProgress.networkChanged` (mark, advancement `gates/the_end`, growth
  milestones). Stepping into the exit portal opens the destination screen (`EntityTravelToDimensionEvent` cancelled
  and routed to `GatewayDestinations.onStepIn`); players in the End are marked as having seen the credits so they never
  play. All of it follows `disableVanillaPortals`.
- Advancements `gates/the_end`, `discovery/the_end`, with growth milestones (2 shared points, 1 personal).
- Not checked: that the Dragon's death really lights the gate and the portal opens the screen, the arrival spot on
  the podium island, the ship landing at [224, 0], a world reload.

**P4 findings (2026-10-20; from the 1.21.1 source and the files, not from a running game):**

- **What a ship can do.** Players cannot leave a planet on foot (`checkAscent`), so an Elytra flight stops at the End's
  build height of 256 with the message "The sky ends here"; the Elytra is not a way to space (ADR-0015). Caelus and Icarus
  are in the stack; neither changes this. The pack has no fall-damage rules of its own, so the Elytra's own crash damage
  applies (vanilla's, with the kit's armour).
- **No dormant-portal effect.** ADR-0014's rule cancels only portal-driven trips *into* the End; `EndGate` cancels the
  exit portal's trip *out* and offers the gate. Vanilla gateways (the small bedrock-and-beam blocks) teleport within the
  End and are not portals. They appear one per Dragon kill (up to 20) on a ring of radius 96 and take a player to the
  outer islands, so the first kill is what opens a short road to the End cities.
- **The cost.** The outer islands always exist (they are terrain, not a reward), so ships can reach the End cities
  without killing the Dragon. They generate on demand; see `serverpack/README.md` for the pre-generation advice.
  The `spark` measurement is still owed (batched server check).
- **Compat jars.** `endermanoverhaul`: only the Moon uses its End Islands Enderman (a biome modifier on
  `moon_biomes`); the End already has its own mobs, so nothing is needed. `distanthorizons` (`DimensionClouds`), `chunky`
  and `cataclysm` hold nothing for the End yet; to be confirmed by the batched check.
- **Recipe debt.** The End half of ADR-0014's debt is paid on paper; recorded in `todo.md` and `resource-economy.md`.
  The ledger covers only our items, so it has nothing to change.

**P5: survival rule and the void (2026-10-20, Sanchit):**

- **The rule is none, as data.** `planet/end.json` has no `environment` (so earthlike, breathable) and no `hazard`. Oxygen v2
  is not involved.
- **The void is not death.** `planet/end.json` carries `falls_to_space: true` (new optional planet field). `VoidFall`
  (`ascension-worlds`): a player below the world's floor (y 0) gets Slow Falling, refreshed; 12 blocks under the floor they are
  carried into space beside the planet (`SpaceMechanics.arrivalInSpace`, outside the approach shell, facing away from it),
  stopped, with Slow Falling for 30 s and the message "There is no floor under the belt. It hands you back to the dark."
  Vanilla's void damage (under y -64) is never reached. Not handled: a ship that falls out of the bottom (ships only climb);
  items and mobs. Compiled and unit-tested only; not seen on a server or in a client.

**P8: checked on a dedicated server (2026-10-20, `end-checks.txt`, 18 checks, 0 failures; `damage-checks.txt`, 77 checks, 0 failures):**

- **Dragon:** spawns with 4,550 of 4,550 health on Normal (`DamageChecks` also proves the other six totals).
- **Gate:** dark until she dies; `dragon.kill()` makes the fight place the exit portal and the gate lights; the arrival spot is
  `[6, 62, 0]` with ground under it. Stepping into the portal is held back and opens the destination screen; travel to Earth and back
  to the End by the gate works, landing at `(6.5, 62, 0.5)`; players in the End are marked as having seen the credits.
- **Fall:** below y 0 the player gets Slow Falling and stays in the End; at y -20 they are in space, 548 blocks (448 + 100) from the
  End's centre, still with Slow Falling.
- **Ship:** a command-built ship (a chest of diamonds, planks) climbed past 256 in the End and came out in space at
  `[-10945, 30618]` (548 south of the End); moved into the End's body it came down at `(224.5, y, 0.5)`, the `arrival_point`. Its cargo
  was not read back. A ship that is not held up keeps falling through the void (no lift in this test); `VoidFall` is for players only.
- **End city:** `/locate structure minecraft:end_city` finds one at `[-912, ~, -592]`, 1,087 blocks from the middle.
- **Reload:** after `save-all`, stop and start on the same world: the End's gate is still lit, the portal block is still there, the Dragon
  is not back.

Two real bugs the checks found, both fixed before this commit: `EndGate` looked for the exit portal in the podium's centre column
(bedrock and torches; the portal is a ring around it), so the gate would never have lit; and the gate's own trip out of the End was
cancelled by `EndGate`'s hold on portal trips while the player was still standing in the portal (`tryTravel` now clears the portal
process first).

**Not checked:** a spark reading (RCON does not return spark's output; run `/spark tps` and a profiler by hand), the Elytra in an End city
ship, a pre-generation cost, a real client of anything, two clients, a ship with a real survival build and a pilot, a ship falling out of
the bottom, items falling out of the bottom, and the Dragon's part damage on real weapons.

**The batched client run for Planet 4 is [`planet-4-client-checklist.md`](planet-4-client-checklist.md).**

**The End is a belt, not a sphere (2026-10-20, Sanchit; redone 2026-10-21 after "it is not an asteroid belt at all"):** a space body can
carry a `belt` (`ascension_space/end.json`): instead of one lit sphere the planet is a flat ring of irregular tumbling rocks, a dust band and a
bright core, drawn by `BeltRenderer`.

```json
{ "planet": "ascension_worlds:end", "texture": "ascension_worlds:textures/environment/end_rock.png", "lit": true,
  "belt": { "count": 1400, "seed": 4, "thickness": 0.07, "min_radius": 1.5, "max_radius": 30, "inner": 0.2, "sprites": 8,
            "central": 1.4, "dust": "ascension_worlds:textures/environment/end_dust.png", "dust_colour": 9074872,
            "core_texture": "ascension_worlds:textures/environment/end_glow.png", "core_colour": 13148400 } }
```

| `belt` field | Default | Meaning |
|---|---|---|
| `count` | 140 | Rocks, 1 to 3000, the central one included. One sprite each, drawn farthest first in one buffer. |
| `seed` | 1 | The same seed gives the same belt on every client (`BeltRocks`, unit-tested). |
| `thickness` | 0.15 | Half the belt's height, as a fraction of `body_radius`; thinnest where the rocks are densest. |
| `min_radius`, `max_radius` | 6, 34 | Rock sizes in blocks: most near the minimum, a few great ones near the maximum. |
| `inner` | 0 | The fraction of the radius left empty at the middle. |
| `sprites` | 1 | How many rock shapes the `texture` atlas holds (four to a row, 32 x 32 cells). |
| `central` | 0 | The middle rock's radius as a multiple of `max_radius`; 0 for none. |
| `dust`, `dust_colour` | none | A soft ring texture added in three thin sheets at the plane (v runs inner to outer, u round and tiles). |
| `core_texture`, `core_colour` | none | A soft round glow at the middle, added to the sky. |

The rocks keep to a broad inner band and a narrow outer band with a gap between (`BeltRocks.density`); all inside the planet's `body_radius`
disc, the same volume that carries a ship down when entered, so flying into the belt is landing on the End. A rock is never drawn under about two
pixels. Cost: three draw calls, no per-frame allocation (a reused sort buffer), a few thousand vertices. **Not yet seen in a client.** The sphere path
is unchanged for every other planet.
