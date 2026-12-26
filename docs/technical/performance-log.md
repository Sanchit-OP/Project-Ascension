# Performance Log

Required by [ADR-0007](../decisions/0007-performance-contract.md) rule 12: every milestone ends
with a measurement, and a milestone with an unexplained regression is not complete.

## What a baseline can be compared to

**Settled 2026-09-05.** A baseline is only a baseline *for the configuration it was taken in*.
Mod set, single-player versus dedicated server, and heap ceiling are all part of it. Comparing
across configurations produces a number that looks like evidence and is not.

This was decided when optimisation mods were planned for the M2 boundary, and it immediately
exposed a problem in the reading already recorded here: **M0.5 was taken in single-player, on
the integrated server, with no third-party mods.** Since M1.3 the test loop has been a dedicated
server with a separate client, and JEI and Curios are now installed. The M0.5 tick figure is
therefore not comparable to anything we measure today, and was quietly on its way to being cited
as though it were.

### So the primary signal is an A/B, not a historical baseline

**Measure our mod on versus our mod off, in the same session, on the same stack.**

That answers the question ADR-0007 rule 12 actually cares about — *did our code cost anything* —
and it is immune to everything that makes historical baselines rot: mod updates, a new
optimisation mod, a different machine, a changed heap ceiling. Both halves of the comparison
move together.

Absolute baselines are still recorded, for context and for spotting slow drift across
milestones. They are just no longer the thing a milestone is judged on.

### Two configurations, on purpose

| Configuration | What it is for |
|---|---|
| **Clean** — our modules only | One reading per module release. This is the number an adopter installing `ascension-atmosphere` into their own pack cares about, and ADR-0003 makes that priority. |
| **Full stack** — optimisation mods and all | The pack's real performance, which is what a player experiences. Becomes the standing reference from M2 onward. |

Every recorded reading names its configuration and the exact mod versions. Changing the mod set
invalidates the absolute numbers and means retaking them; it does **not** invalidate an A/B.

## Profiling with JFR

Java Flight Recorder is in the JDK the build already pins, so this needs no mod and no
dependency. It is off unless asked for.

```bash
./gradlew runDevServer -Pjfr
```

Play, then **quit the server cleanly** — `dumponexit` is what writes the file, so killing the
process gets you nothing. The recording lands at `run/server/ascension-server.jfr`
(`-Pjfr` works on `runClient` too, writing `run/client/ascension-client.jfr`).

Reading it, with the `jfr` tool that ships alongside `java`:

```bash
jfr summary run/server/ascension-server.jfr
```

```bash
jfr print --events jdk.ObjectAllocationSample run/server/ascension-server.jfr
```

Or open the file in JDK Mission Control for flame graphs and the heap-over-time view.

**This is the tool that closes the gaps listed under M0.5 below.** The F3 method that follows
asks for a sawtooth low point to be eyeballed and three reload cycles to be remembered, which is
exactly why neither was ever captured. JFR gives the live set after GC and allocation attributed
to a call site, which is what ADR-0007 rule 1 and rule 12 are really asking for.

Stack depth is raised to 256 frames deliberately. At the default 64, an allocation inside our
code truncates before the stack reaches a `com.ascension` frame, and "who allocated this" becomes
"something, somewhere in Minecraft".

## How to take a reading

The F3 method below still works for a quick look, and is what the M0.5 row was taken with.
Prefer JFR for anything being recorded as a milestone measurement.

In game, F3. Record:

| Metric | Where on F3 | Notes |
|---|---|---|
| Tick time | `Integrated server @ X/Y ms` | X is tick time, Y is the 50 ms budget |
| FPS | top left | Note any frame cap, or the number is meaningless |
| Memory use | right column | Sawtooths constantly — see below |
| Allocation rate | right column | MB/s of garbage produced |
| Allocated | right column | Committed heap, not live data |
| Packets | `tx / rx` | Watch for per-tick chatter |

### The memory reading that actually matters

`Memory use` climbs continuously and drops when GC runs, so any single reading is close to
meaningless. **The number we track is the low point of the sawtooth** — the value immediately
after it falls. That approximates the live set: memory genuinely still referenced.

A leak shows up as that *low point* climbing over time, not as a high peak.

### Leak check

1. Note the sawtooth low point in a loaded world.
2. Quit to title, rejoin the world. Three times.
3. Read the low point again.

Flat across cycles is healthy. Climbing means something is holding a `Level`, `Player` or
`BlockEntity` past unload — [ADR-0007](../decisions/0007-performance-contract.md) rule 1.

For the client there is a script that counts instead of eyeballing: `WorldLeakChecks` in `ascension-worlds` (dev only, asleep unless
`world-leak.txt` is in the game folder) travels between worlds from a plan file and logs how many old worlds are still alive after a
full collection. Its class comment lists the commands.

---

## Item stats - the stat system's heap and tick reading

**Date:** 2026-10-17
**Configuration:** dedicated server, no player online, the dev stack (`runDevServer`), world `stats-test`
**Method:** `jcmd <pid> GC.class_histogram` (it runs a full GC first, so these are live objects),
everything under `com.ascension`; average tick from `/tick query`. 300 Zombies with netherite
armour and a diamond sword were summoned (every stat modifier and the mob-tier stats applied to
each), then killed. Script: the same shape as the M1.8 reading, no Spark.

| Moment | Our instances | Our bytes | Avg tick |
|---|---|---|---|
| idle, no mobs | 6,295 | 195,048 | 2.2 ms |
| 300 geared mobs | 6,297 | 195,080 | 4.3 ms |
| mobs killed | 6,299 | 195,112 | 3.0 ms |
| a second quiet reading | 6,299 | 195,112 | 2.9 ms |

**The stat system holds almost nothing, and what it holds does not grow with mobs.** Its own
classes are `ItemStats` (19 instances, 1,064 bytes: one per data-map entry), `CombatStat` (10, one
per stat), `StatMap` (5, one per mob tier). Three hundred geared mobs added 2 instances (32 bytes)
across all of `com.ascension`, and killing them added 2 more, both of which stay put on the second
quiet reading. That is the shape ADR-0007 rule 1 asks for: modifiers live on the entities
themselves, and nothing of ours keeps a mob, player or level.

Almost all of the 6,29x instances are `ascension_worlds` gateway-frame data (5,544 `GatewayFrame$Cell`
at 177 KB), loaded once and steady; they are not the stat system's.

**Tick time:** 2.2 to 4.3 ms with 300 extra entities in the world, 3.0 once they are gone and
the forced chunks are released. That is the cost of 300 Zombies existing, not of the stat system:
it has no per-tick listener (vanilla re-applies item modifiers only when a slot changes, and
mob stats are applied once on join and again on `/reload`). It has not been measured with players,
so this is not the two-client reading; the joined-and-left leak cycle (three rejoins) is still to do
with a client.

## M2.6 — Dimension transition reading (Earth ↔ Moon round trip)

**Date:** 2026-09-06
**Configuration:** dedicated server (`localhost`) + CurseForge client, generational ZGC
**Mods:** the full 15-mod optimisation stack, plus `ascension_core`/`ascension_atmosphere`/
`ascension_worlds`/`ascension_compat_chunky` 0.1.0
**Test:** Moon → Earth → Moon, two real dimension transitions through `ascension_worlds:space`
(ascent, approach, descent — the full M2.5/M2.6 mechanism), captured with `/spark profiler start`
/ `/spark profiler stop` across both trips
**Report:** https://spark.lucko.me/LKUMbP2xmy

| Metric | Reading |
|---|---|
| TPS | **20.00** flat for the entire ~148s window |
| MSPT | median 3.15 ms, 95th %ile 24.3 ms, max 547 ms |
| CPU (process) | 17.6–18.4% |
| Memory (process) | 1.2 GB / 5.5 GB (21.5%) |

### Our share: below a tenth of a percent

Spark's per-mod time attribution (Server thread):

| Mod | Share |
|---|---|
| `ascension_worlds` | 0.08% |
| `ascension_atmosphere` | 0.02% |
| `ascension_core` | 0.00% |
| `ascension_compat_chunky` | didn't register at all |

For scale: `neoforge` itself is 4.26%, and spark's own profiler overhead is 0.69% — both bigger
than everything we've built combined.

### Where the 547 ms spike and the 24.3 ms tail actually come from

Not from us. The self-time-sorted flat view has no `com.ascension` frame anywhere in it. The real
cost sits in vanilla chunk I/O around the transition: `ChunkMap.processUnloads` (9.60%),
`ChunkSerializer.read`/`write` (4.25% / 1.29%), and the `com.mojang.serialization` codec
decode/encode machinery underneath chunk NBT parsing (roughly 15% combined across several codec
frames). That is the inherent cost of any dimension change touching real chunks, present in
vanilla Minecraft with zero Ascension mods installed — not something M2.5 or M2.6 added.

### Read

**M2.6's own "measured, not asserted" verify step: satisfied for the cost question.** Two real
round trips through `ascension_worlds:space` — the exact mechanism `SpaceMechanics` drives —
held 20 TPS throughout, and the entire Ascension module set never clears a tenth of a percent of
server thread time doing it. The transition-time cost that does exist is vanilla's own chunk
churn, which is precisely what M2.6 lever #1 (pre-loading) and lever #2 (Chunky pre-generation)
exist to get ahead of — this reading doesn't isolate how much they help (see caveat below), only
confirms the cost sitting there isn't something our code is adding on top of vanilla's own.

**Not an A/B, and not yet a "does pre-loading help" measurement.** This is a single reading with
everything on, on a world Chunky had only partly pre-generated at the time — it doesn't isolate
"cost of our code" from "cost of a vanilla dimension change" the rigorous way M1.9's
atmosphere-on/off comparison did, and it doesn't compare against a run with the pre-load ticket
disabled. The per-mod breakdown above is the next best thing to an A/B without a second run, and
answers the question that actually mattered here: is any of this ours.

---

## M1.8 — Full stack, first reading

**Date:** 2026-09-05
**Configuration:** dedicated server (`localhost`) + CurseForge client, `view-distance=8`,
`simulation-distance=6`, G1 (this reading predates the switch to ZGC)
**Mods:** 15 third-party — Sodium, Distant Horizons, EntityCulling, MoreCulling,
ImmediatelyFast, BadOptimizations, Lithium, FerriteCore, ModernFix, Chunky, Alternate Current,
Spark, Curios, JEI, Cloth Config — plus `ascension_atmosphere` 0.1.0 and `ascension_core` 0.1.0
**Chunky pre-generation:** not yet run
**Tools:** Spark `/spark health`, `/spark profiler`, `/spark heapsummary`

| Metric | Reading | Read |
|---|---|---|
| TPS | **20** | At cap. |
| Server tick | 4, 6, 8, **28**, 3, 6, 19, **118** ms | Median around 6 ms — better than the 5 ms M0.5 figure suggests, given fifteen more mods. The spikes are the story, see below. |
| CPU (system) | 70–89% | High, and consistent with DH generating LODs for three dimensions at once. |
| CPU (process) | 42–49% | |
| Memory | 1.1 GB | |
| Client FPS | **200** | Cap lifted, so this number finally means something. |
| Heap (Spark) | **535 MB** across 17,368 classes | |

### Our share of the heap: 1,408 bytes

Parsed out of the Spark heap report rather than eyeballed:

| Class | Instances | Bytes |
|---|---|---|
| `ProviderRegistry$Entry` | 3 | 72 |
| `OxygenEmitterBlock` | 1 | 72 |
| `OxygenRefillStationBlock` | 1 | 72 |
| `OxygenState` | **1** | 40 |
| `SealedVolumeIndex` | **1** | 24 |
| `OxygenSyncPayload` | **1** | 32 |
| ...59 more, all singletons or lambdas | | |
| **total** | **68** | **1,408** |

**0.00026% of the heap.** More to the point, the counts are all **one**: one `OxygenState` for
one player online, one `SealedVolumeIndex` for one level with emitters, one in-flight
`OxygenSyncPayload`. Nothing accumulating anywhere — which is precisely what
[ADR-0007](../decisions/0007-performance-contract.md) rule 1 exists to catch, and the first
direct evidence we have that it holds.

### Where the heap actually goes

`long[]` 104 MB, `int[]` 98 MB, `byte[]` 89 MB, `BlockPos` 541,190 instances / 13 MB,
structure templates 518,241 instances, `PalettedContainer` 170,689 instances.

170,689 chunk sections is roughly 7,000 chunks resident, far more than `view-distance=8` needs
on its own. That is Distant Horizons holding chunk data to build LODs from, and it accounts for
the memory and the CPU together.

### The tick spikes

118 ms is more than twice the tick budget, and it appeared while flying on an elytra — visible
as the world "changing a lot" while moving fast. Two causes, stacked:

1. **Chunk generation.** Chunky has not been run, so flying generates terrain in the hot path.
2. **DH building LODs** for three dimensions concurrently, on first run.

Neither is ours: nothing from `com.ascension` appears in the profile. The fix for the first is
Chunky pre-generation; the second is a one-time cost that settles.

**This is not the M1.9 signal.** It is an absolute reading on a stack that is still warming up,
recorded for context. M1.9 takes the A/B.

---

## M0.5 — Baseline: vanilla + NeoForge + empty `ascension_core`

**Date:** 2026-09-05
**Instance:** `Ascension Dev` (CurseForge), MC 1.21.1 / neoforge-21.1.249
**Mods:** `ascension_core` 0.1.0 only — no gameplay code
**Heap ceiling:** 4 GB (CurseForge allocation)

| Metric | Reading | Read |
|---|---|---|
| Integrated server tick | **5 ms / 50 ms** | 10% of the tick budget. Healthy headroom. |
| FPS | **118** (capped ~120) | Effectively at cap; FPS is not a useful signal until the cap is lifted. |
| Memory use | 1150 MB / 4 GB | Instantaneous, mid-sawtooth. **Not yet the tracked figure.** |
| Allocated (committed) | 1408 MB (34%) | Heap the JVM has claimed, not live data. |
| Allocation rate | 60 MB/s | Normal vanilla-ish churn. |
| Packets | 1 tx / 380 rx | Single-player integrated server. |

### What this baseline is good for

**Tick time is the number that matters most**, and 5 ms is the figure every later milestone gets
compared against. `ascension-atmosphere` must not move it meaningfully — it is event-driven and
recomputes only on block change, so any measurable rise means a rule in ADR-0007 has been
broken somewhere.

Allocation rate is the second signal. Oxygen accounting runs every 10 ticks; if allocation rate
climbs noticeably after M1, something is allocating per-tick that should not be.

### Gaps — still outstanding

- **Sawtooth low point not captured.** `1150 MB` is a mid-cycle reading, so it cannot serve as
  the leak reference. Needs the low-point method above.
- **Reload cycles not run.** Without the three unload/reload readings there is no leak baseline,
  and leak detection is the entire point of tracking memory here.
- **Sable + Aeronautics not profiled.** Required by ADR-0006 before anything depends on them.
  Deferred — nothing depends on them yet.

**Superseded 2026-09-05.** These gaps are no longer closed by retaking this row. M0.5 was
single-player with no third-party mods, and neither is true of how we test now — so the row is
kept as history and is not a comparison target. See *What a baseline can be compared to* above.

M1.9 takes a fresh reading on the real configuration (dedicated server, current mod set) and
runs the atmosphere-on / atmosphere-off A/B, which is the measurement that actually signs the
milestone off.

## 2026-10-18: the HUD layer, per frame

Measured inside the client by `HudFrameCost` (two clock reads around the layer, armed only by the dev
script), in the dev stack at GUI scale 3, with the health row, stat block, five rune chips and the
skill points note all showing. This is the HUD's own cost, not total frame time.

| State | Frames | Average | Worst |
|---|---|---|---|
| Everything showing, calm | 1,255 | 147.7 µs | 626.8 µs |
| Oxygen critical (glow and screen-edge tint added) | 873 | 171.8 µs | 4,560.9 µs |

About 0.9% of a 60 fps frame on average. The 4.5 ms worst frame in the second row is a single outlier
(not repeated, probably a garbage collection or first draw of the edge sprite) and has not been
investigated. **Not measured:** a Spark profile with the HUD on and off, and a dedicated server with two
players; the relog check started but was interrupted before its result was read.

## 2026-12-23: worlds the client keeps after leaving them

**Configuration:** dev client, singleplayer, the full mod stack (68 jars: Create Aeronautics 1.3.2, Sable 2.0.5, Distant Horizons 2.4.5-b,
Jade 15.10.6), shaders **off**, render distance 16, world `shader-world`. **Method:** `WorldLeakChecks`: weak references to every
`ClientLevel` and `LocalPlayer` seen, counted after two full collections. 1 is right. The two counts were equal in every row.

| Moment | Worlds alive | Entries in Aeronautics' list | Heap |
|---|---|---|---|
| Start, after 2 trips | 3 | 1 | 1,872 MB |
| 10 trips, no ship in sight (Nether and End) | 5 | 1 | 2,012 MB |
| 10 trips, a ship in sight at every other stop (Earth and Nether) | 8 | 6 | 2,160 MB |
| The same moment, with only Aeronautics' list emptied | 4 | 0 | 1,836 MB |
| 20 more trips, no ship in sight | 5 | 0 | 1,940 MB |
| Separate launch: 2 real ship crossings with the player aboard (Earth, space, Moon) | 3 | 0 | 2,188 MB |

**What grows without end:** `LevititeShaderManager.managers` in Aeronautics 1.3.2, a static map from each ship drawn to its shader state. Every
ship on screen gets an entry, levitite or not. An entry goes only when its ship is marked removed, and nothing in Sable 2.0.5 does that when
the client changes world. Five visits to a ship left five entries; emptying the map freed four worlds, about 80 MB each. In the first
sighting (76 worlds after some 150 trips) the map also held exactly 76 entries. Aeronautics 1.3.3 and its newest public source still have it.

**What is capped** (traced in a heap dump taken after the fifth row, when the map was empty): Sable's `SubLevelRenderer.dispatcher` and Jade's
`ObjectDataCenter` (the last thing looked at) each kept one old world; Distant Horizons kept one through its chunk update queue and one
through a worker thread's cache. That was two to four old worlds over 42 trips, with no steady climb. The last one is kept per thread, so it could be a few more.

**None of the holders is ours,** and no path from a root to an old world went through a `com.ascension` class.

**For players of beta.1 and beta.2** (both ship these versions of Aeronautics and Sable): affected. Each time a player leaves a world while a ship is
drawn there (a gate beside a parked ship, or dying there and waking up in another world), about 80 MB stays until the game is closed. A normal flight does not add to it, because the
ship goes ahead of its crew and is marked removed first.

### 2026-12-24: the fix, and a second holder on servers

**The fix** is ours to make without touching either mod: `ShipsLeftBehind` in `ascension-compat-sable` marks a world's ships removed when the
client drops that world, and Aeronautics then clears its own list on its next tick. Same configuration as above, a fresh launch each,
with the fix taken off and put back inside the launch (`WorldLeakChecks` `off` / `on`). A trip is Nether to Earth or back, with the starter
ship in sight on Earth.

| Moment | Without: worlds alive | Without: list | With: worlds alive | With: list |
|---|---|---|---|---|
| Single-player, 10 trips, 5 of them leaving the ship in sight | 9 | 6 | 5 | 1 |
| Then two more times quitting to the title screen and rejoining | 9 | 8 | 2 | 1 |

**It does not harm travel** (the same launches; one client): the ship left behind was there, drawn, after 10 trips and after quitting and rejoining, in
single-player and on a dedicated server; on the server also after 45 seconds with nobody near it. It then took off from its pad, crossed into space
with the client aboard, came back to Earth with its lift on, climbed past the sky and crossed again, its crew with it each time. The fix only
touches the client's picture of a ship: the ship itself lives on the server, which is not told.

**A second holder, on a dedicated server only:** there the client keeps **every** world it leaves, ship or no ship, with the fix or
without: 23 of 23 after 22 trips, 28 of 28 at the end, and still all of them after quitting to the title screen. It costs about 20 MB a trip (1,806 MB with 13 worlds alive, 2,014 with
23). A heap dump names Distant Horizons 2.4.5-b, in two places:

- `ClientOnlySaveStructure.levelWrapperToFileMap`, a map with the world itself as its key. It gets an entry for every world joined on a server,
  and nothing in that class takes one out. It alone held 4 of the 9 worlds in the dump.
- requests to the server for far terrain (`DhClientLevel$LodRequestState`) still waiting in its work queue: 3 more.

JEI's anvil page (`AnvilHelper.ANVIL_MENU`) kept one, the first world joined, and does not grow. This is Distant Horizons' own fault and has not been touched: the choices are in `todo.md`
under "Pack-level polish". **Players of both betas on our server have it.** Not measured: a client without Distant Horizons on a server, or a newer
Distant Horizons.

## 2026-12-24: the pack against plain Minecraft

**The question** (Sanchit): the pack should give a player more frames than plain Minecraft. **The answer: it does, by half to three quarters, once Distant Horizons is
out of it. With Distant Horizons as we ship it, it gives fewer, and the picture freezes for 4 to 6 seconds at a time.**

**Configuration:** `docs/technical/frame-rate.md` says how. One PC (Ryzen 7 7435HS, RTX 4060 Laptop, 24 GB), 1920 x 1080, render and simulation distance 12, Fancy, no clouds,
no cap, no VSync, no shaders, G1, 6 GB limit. "Plain" is NeoForge 21.1.249 with only the measuring mod. Every version played a fresh copy of one save, one launch each,
12 seconds a scene, two rounds. Average fps / average of the slowest 1%, round one and round two. A slowest 1% of 0 to 5 means a freeze fell in that reading.

| Scene | Plain | Pack as shipped | Pack, no Distant Horizons | Distant Horizons, 2 threads at half time | Distant Horizons, far generation off | Pack without our mods |
|---|---|---|---|---|---|---|
| Forest | 211/99, 211/97 | 129/21, 84/2 | **349/150, 374/176** | 229/96, 111/2 | 255/105, 273/117 | 31/0, 80/1 |
| Village | 190/101, 195/98 | 116/17, 116/19 | **275/106, 307/141** | 192/71, 200/68 | 221/91, 238/109 | 92/2, 70/1 |
| Nether | 241/113, 260/117 | 75/1, 134/24 | **368/155, 368/152** | 261/105, 109/2 | 193/5, 93/1 | 151/24, 149/26 |
| The End | **788/349, 789/347** | not read (see below) | 429/208, 429/207 | 124/2, 253/81 | not read | 169/25, 175/26 |
| Fight | 224/73, 187/87 | 55/1, 123/21 | **281/128, 333/135** | 196/59, 199/64 | 144/4, 232/111 | 139/21, 137/26 |
| Freezes in play | none | in 4 of 10 readings | none in 10 | in 3 of 10 | in 3 of 8 | in 4 of 10 |
| Memory in use, scenes | 0.6 to 1.2 GB | 3.0 to 5.7 GB | 1.4 to 2.3 GB | 1.6 to 2.6 GB | 1.7 to 2.3 GB | 2.3 to 5.4 GB |
| Start to title screen | 18 s, 0.4 GB | 40 s, 1.2 GB | 43 s, 1.5 GB | 38 s | 39 s | 35 s |

- **Why Distant Horizons costs so much:** in "existing chunks only" mode, which we need (`optimisation-stack.md`), it still asks the save for every chunk in a 256-chunk radius, with 8 threads, and
  makes an empty chunk for each. The recording charged those threads with about three quarters of all memory the game asked for, so the collector stops the game 8 to 18 times in 12 seconds.
- **The freezes** are the graphics driver: the drawing thread waits inside it, the card shows 0% use, and the driver does not answer other programs either. It happened
  with every Distant Horizons setting tried, its other upload mode (`glUploadMode = DATA`, with 2 threads) included, and in no reading without it. Which call sets it off was not found. Seen on this one PC and driver.
- **Our own mods** are not what costs: taking all 20 out, with Distant Horizons left in, did not bring the pack back to plain.
- **The End** is the one scene where the pack loses without Distant Horizons, by about a millisecond a frame. Not looked into. In the "as shipped" run the camera ended up in space
  instead (a jump above the End's sky, corrected in `scenes.py`), which is how the next part was found.

**Ours, found and fixed: space.** Without Distant Horizons, beside the belt: **168/85 and 191/98 before, 336/179 and 366/171 after** (5.1 to 5.8 ms a frame, now 2.6 to 2.8).

- `SpaceChartElement` sent every pixel of its circles to the graphics card on its own. A circle is one batch now.
- `LitSphere` worked out every point of a planet's face four times, once for each square that touches it. Now once. This also serves the bodies in every sky (5% of the drawing thread in the fight).

**Scenes plain Minecraft does not have,** pack without Distant Horizons, with the fix: workshop (100 presses and 9 driven rows) 318/145, 405/195; Moon 299/121, 521/259; the opened Nether from
above 294/100, 317/106; the starter ship, from its deck, 214/52 (one reading; whether it was moving was not checked).

**Not measured:** Distant Horizons once it has finished an area (every run here was a first visit), a client on a server, generational ZGC, shaders and Complementary, other graphics cards, and any
other mod taken out on its own. Plain rounds agree within 8%, except the fight (20%). Other programs used about 10% of the processor.

### 2026-12-24, late morning: the same after merging `main`, and our HUD at half its cost

**What changed since the table above:** `main` with the start screens, the redrawn pages, the new materials and our shader pack; and our HUD, which now asks the graphics card for about half as many draws
(a panel's nine pieces and a bar's three go as one, and so do the numbers of the health row and the stat block). Both were measured without Distant Horizons, one after the other in one turn, 12 seconds a
scene after a warm-up round. **One round each, so a few percent either way mean nothing.** Average fps / average of the slowest 1%:

| Scene | Before | Merged | HUD before | HUD merged |
|---|---|---|---|---|
| Forest | 352/184 | **414/180** | 403 µs | **214 µs** |
| Village | 295/131 | **339/133** | 409 µs | **217 µs** |
| The End | 416/210 | **482/221** | 396 µs | **203 µs** |
| Space, beside the belt | 384/190 | **427/190** | 294 µs | **220 µs** |
| Earth from close by, in space | 441/220 | **493/249** | 292 µs | **217 µs** |

- "Before" already has last night's space fix, so space gained on top of it. Most of the gain is the HUD's fifth of a millisecond.
- **With our Film shader:** forest 255/136, Moon 358/196, space 329/180, Earth from close by 335/195, the Nether planet from close by 335/209.
- **Start to title screen:** 37.6 s before, 38.5 s merged. The first launch of the day took 55.7 s, after the laptop had been restarted.
- **The world leak fix still holds:** 3 worlds alive before ten trips past the starter ship and 3 after; with the fix off, six more trips left 3 more. The ship was there and drawn at the end.
- **Looked at:** forest, village, Moon, space, and Earth, the Moon and the Nether from close by, with and without Film. All draw as they should.
- **Thrown out:** a first run's fight, space and planet scenes, because another program was using 6 to 18% of the processor.

### 2026-12-24, noon: render distances 8, 12 and 16, without Distant Horizons

Plain Minecraft and the pack one after the other in one turn, the same save, 12 seconds a scene, no shaders. FTB Chunks is out of the pack here, as in the next version. Average fps / average of the slowest 1%.
In every reading all the land the server owed the player had come (1,021, 609 and 313 chunks).

| Scene | Plain, 8 | Pack, 8 | Plain, 12 | Pack, 12 | Plain, 16 | Pack, 16 |
|---|---|---|---|---|---|---|
| Forest | 386/166 | **533/235** | 213/98 | **467/202** | 111/52 | **406/190** |
| Village | 331/148 | **409/196** | 181/95 | **350/164** | 110/60 | **299/149** |
| Nether | 479/188 | 472/187 | 234/109 | **425/171** | 133/72 | **421/162** |

- **The farther you see, the more the pack wins:** up to 1.4 times plain at 8, about 1.8 to 2.2 at 12, 2.7 to 3.7 at 16. The pack at 16 is faster than plain at 12.
- **The Nether at 8 is a tie.** An hour earlier the same two gave 501 and 488. There is little land to draw at 8, which is where the pack gains; what it adds to every frame (our HUD's 0.05 ms there, the maps) stays.
- An hour earlier 8 and 12 gave the same within 6% in every scene, once with FTB Chunks and once without: it costs no frames that this can see.
- The pack's second Nether reading at 16 is thrown out (another program was busy); the number is its first.
- **A trap:** `options.renderDistance().set(16)` alone draws at 16 but the game's own server goes on sending land for 12. The first readings at 16 were wrong for that reason. Every reading now says how
  much land had come (`land 1021 of 1021`).

### 2026-12-24, 12:30 to 13:05: what a player gets with the settings we ship

**The settings:** render distance 12, Distant Horizons 2.4.5-b as the pack configures it, no FTB Chunks, G1, 6 GB. "New world" is a save Distant Horizons has never seen. "Finished" is read from its own list of land
to bring in (its lines on the F3 screen): empty, and unchanged for ten seconds. One reading each, average fps / average of the slowest 1%.

| Scene | Plain | New world, loading, Film | Finished, Film | Finished, no shaders | For comparison: without Distant Horizons |
|---|---|---|---|---|---|
| Forest | 213/98 | 93/27 | 228/131, 207/80 | 227/105 | 467/202, with Film 255/136 |
| Village | 181/95 | 84/21 | 171/89 | 176/92 | 350/164 |
| Nether | 234/109 | 130/23 | 274/146 | 232/69 | 425/171 |

- **Loading a new world takes about seven and a half minutes** at the first place, with the work of about six of the processor's sixteen threads; then its list is empty (25,084 pieces). New land a few hundred blocks on is a
  shorter load: 40 seconds for the village, 540 blocks away. The Nether loads on its own, once, a minute or more.
- **It remembers.** The same world started a second time was finished within a minute and a half (3,470 pieces), and gave 150/67 and 139/59 meanwhile.
- **Finished, the pack is level with plain Minecraft,** with Film or without: between 6% below and 17% above. It still costs half of what the pack gives without it, about 2 ms a frame, and that is work of the
  processor: Film on top changes little, and the graphics card is at 40 to 56%.
- **The saves here hold little land** (about 33 by 33 chunks round each scene). More land in sight is more for it to draw, so a well-travelled world may be slower: not measured.
- The loading readings of forest and village had other programs at 13% of the processor, a little over the limit; some of that may be Windows looking at the files Distant Horizons writes.

**The freezes have not come back since the laptop was restarted at 07:17.** Before it, 41 silences of the graphics driver in the logs of this night's runs, all with Distant Horizons (and 31 more in the shader session's
two runs without it). Since then none in more than 50 minutes of play, 22 of them with Distant Horizons, 17 with Film. What is different, by the load files and the list of running programs: **Overwolf, Wallpaper Engine,
Discord and Steam ran before the restart and have not run since.** The NVIDIA overlay runs in both. So the cause may be one of those programs, or a graphics driver that a restart put right; neither is proven. The
test is to start them again, one at a time, and play the same scenes. Those are the owner's programs, so it is his to do or allow.

### 2026-12-24, 13:25: the far land with Distant Horizons' drawing on and off

The shader lab's world, render distance 12, the same spots a few seconds apart, Distant Horizons finished and only its drawing switched. HUD hidden, the camera turning once. Average fps / slowest 1%:

| View | Drawing on | Drawing off | Film, on | Film, off |
|---|---|---|---|---|
| Earth, beside the starter ship | 287/123 | 781/306 | 241/100 | 350/162 |
| Earth, 260 blocks up | 369/179 | 824/312 | 283/131 | 375/190 |
| The Moon | 567/209 | 1173/414 | 423/220 | 538/226 |

- **What it gives:** on Earth unbroken land to the horizon from any height. Without it a ship's crew looks at an empty sky all round and a few blocks of sea below.
- **What the drawing costs:** 0.9 to 2.2 ms a frame, with Film 0.6 to 1.3 ms. It is on in the lab too: `enableRendering = false` in its settings belongs to a debug wireframe.
- **Two faults in the far view, both seen in the pictures:** with Film the sea of the nearest 12 chunks is a paler patch with a jagged edge inside the far sea, seen from above; and on the Moon the land ends in a
  cut edge against the black sky, about 900 blocks away, where nobody has made land yet. Earth has haze there, the Moon has none. Neither is damaged land.

## 2026-12-24, afternoon: calmer stars, new planets, and what space costs now

Two starts one after the other in one turn, 1920 x 1080, same places, Distant Horizons not drawing, the same mods; only `ascension-worlds`' own drawing differs (before: `833fc3df`). "Ours" is the
middle of 400 frames of our own space drawing on the processor and on the graphics card (`DrawProbe`), then the whole frame's average over five seconds. One round each.

| Where | Shaders | Ours before | Ours now | Frames a second before | Now |
|---|---|---|---|---|---|
| Leaving Earth | Film | 952 + 147 µs | **242 + 59 µs** | 146 | **186** |
| Earth from close by | Film | 1,585 + 169 µs | **215 + 73 µs** | 105 | **168** |
| The Nether from close by | Film | 1,816 + 168 µs | **273 + 48 µs** | 110 | **135** |
| The End's belt | Film | 1,928 + 167 µs | **1,501 + 109 µs** | 111 | **120** |
| Leaving Earth | off | 1,579 + 74 µs | **270 + 13 µs** | 127 | **193** |
| Earth from close by | off | 1,430 + 79 µs | **230 + 18 µs** | 148 | **211** |
| The Nether from close by | off | 1,497 + 83 µs | **194 + 14 µs** | 156 | **236** |
| The End's belt | off | 1,387 + 77 µs | **1,294 + 70 µs** | 153 | **160** |

- **Why it is faster with pictures sixteen times as wide:** a world that is not on the screen is no longer drawn, and the End's 1,400 rocks were, whichever way one looked. There are also a third as many stars.
- **Not measured:** a first look at a world (its face is worked out in the background for a moment), other graphics cards, and Distant Horizons drawing.

## 2026-12-25: what the server's journal costs

`ascension-journal` (ADR-0045) on a dedicated dev server: 134 mods (135 after main was merged in), view distance 8, simulation distance 6, a Ryzen 7 7435HS, two stand-in players in two worlds, three minutes a run.

| Run | Journal's own time per tick | Middle tick | Lines dropped |
|---|---|---|---|
| Its own branch, looks at the stack not yet counted | 0.0078 ms | 10 to 12 ms | 0 |
| Its own branch, looks counted in full | **0.0095 ms** | | 0 |
| With main merged in, looks counted in full | **0.0093 ms** | | 0 |

- **The rule was 0.05 ms.** The number is the journal's own count (`own_ms`, in every file), not a comparison of a server with it against one without: a difference this small would drown in the spread between two runs.
- **Not counted:** the clock being read twice for each world and each tick. **Not measured:** more than two players, a long evening, its memory.

## 2026-12-25: what the new HUD costs

`HudFrameCost` in a dev client (1920 x 1080, GUI scale 3, Create, Aeronautics, Sable, Sodium and Iris beside our modules): the HUD's own time on the processor, average over about 1,500 frames each.

| Where | The plain drawing (what players had) | Forged | Clean |
|---|---|---|---|
| A fight on snow, everything shown | 580 µs | **269 µs** | **267 µs** |
| Calm (before the mount, worn actives and names were added) | 603 µs | **317 µs** | **297 µs** |
| Space with little air (the same) | 930 µs | **301 µs** | **314 µs** |

- **Why it is faster:** one picture for every piece and letter, collected and drawn in two goes, in place of a draw for each piece and vanilla's font for each word.
- **Memory:** one sheet at a time, of the look and GUI scale in use: its pixels are 6 MB at GUI scale 3, 10 MB at 4 and 24 MB at 6 (worked out from its size, not measured). **In the jar:** 6.9 MB for both looks.
- **Not measured:** the graphics card's time, GUI scales 5 and 6, a screen of 1440 lines.

## 2026-12-25: before version 1.0, a first look; the measurement is the play test's

**The measurement of 1.0 comes from the first evening with real players** (Sanchit: "we will check it ourself"), out of the server's journal: `python tools/read-journal.py <file> -o page.md`, table "How fast the server ran"
([`server-journal.md`](server-journal.md), "Reading one"). Until then there is one run on a dedicated dev server: `main` at `c230dc05` and three small repairs, the whole pack, view distance 8, simulation distance 6, 4 GB, four stand-in
players in five worlds, ten minutes in which one of them changed worlds every five seconds (148 changes).

| | Nobody travelling, 2 min | Travelling, 10 min |
|---|---|---|
| Middle tick | 12.8 ms | 12.0 ms |
| 95 and 99 of 100 under | 15.5 and 18.6 ms | 20.5 and 34.7 ms |
| Slowest; ticks over 50 ms | 51 ms; 1 of 2,300 | 141 ms; 18 of 12,000 |

| After a forced collection | Before | After the ten minutes |
|---|---|---|
| Memory in use | 1,123 MB | 1,145 MB |
| Objects of our own classes | 8,074 (246 KB) | 8,086 (247 KB) |
| Worlds and players in memory | 5 and 4, as many as there are | 5 and 4 |

- **Nothing was kept** of 148 changes of world, by us or by anybody on the server.
- **Not measured:** deaths, leaving and joining again (the stand-ins could do neither), fights, ships, real connections, a whole evening, and any client.

## 2026-12-26: the first evening with players, and frames at their base

**The server, out of its journal** (the machine the owner also plays on; two or three players, five hours in two parts): the middle tick was 5 to 15 ms with everybody at home and 18 to 27 ms while they explored new land
(up to 7,700 chunks made in ten minutes); 95 of 100 ticks under 15 to 51 ms. Ticks over 50 ms: a few in ten minutes at home, 45 to 220 while land was made. Worst: 1.25 s once. So the slow base was not the server's doing.

**Frames.** One spot at the base of a copy of their world, looking at a hall of Create machines, chests and animals behind it. 1920 x 1080, RTX 4060 Laptop and Ryzen 7 7435HS, render distance 12, Ascension Shaders on, a dedicated server on
the same PC, two minutes to settle, ten seconds each. "1.0" is 1.0's shaders and compat jars without Colorwheel; "1.1" is Colorwheel, far land unpacked on its own thread and shadows sixty times a second (ADR-0046).

| | 1.0 | 1.1 | |
|---|---|---|---|
| Standing, clear weather | 13.5 ms, 74 a second | 8.5 ms, **118** | 1.6 times |
| Looking round, 60 degrees a second | 11.9 ms, 84 | 7.8 ms, **128** | 1.5 times |
| Standing, in rain | 14.5 ms, 69 | 9.1 ms, **110** | 1.6 times |
| Across the village, in rain | 9.6 ms, 105 | 7.6 ms, **132** | 1.3 times |
| In the hall, close to the machines, in rain | 10.4 ms, 96 | 9.6 ms, **105** | 1.1 times |
| Standing, no shaders, in rain | 6.2 ms, 160 | 6.5 ms, 155 | the same |
| Slowest frame of a hundred, standing, clear | 17.4 ms | 12.9 ms | |

- **The goal was twice the frames** (Sanchit), and it was not reached. What is left is one processor thread: with half the pixels a frame is only 1 ms shorter, without any shadows 0.5 to 1 ms.
- **What the thread still does**, in a recording: creatures and chests 17%, shadows 10%, small clouds of smoke and flame 13%, the shader pack's own passes 8%, the maps 5%, far land 5%, creatures' movement 5%, our HUD and effects 4%.
- **Tried and left out, no gain:** the mod Better Block Entities (chests, beds, banners as part of the land; on and off four times in one run: 8.2 and 8.1 ms), the minimap sixty times a second (8.1 and 8.2 ms), G1 in place of ZGC.
- **The finished 1.1.0 packs**, the player zip joined to a copy of the real server that was updated by the server zip's own steps: 114 and 117 a second at the same spot, in clear weather.
- **LambDynamicLights** costs nothing that can be measured (6.3 ms with a lantern at night, 6.6 without).
- **Not measured:** a base with several real players in it, other graphics cards, the Moon, the Nether and the End.
