# The shoot: how many shots, where, and how (2026-12-13)

The camera tool (`CameraPath`, `tooling.md` section 3d) was seen working in a client on 2026-12-13: the Archive dolly
(shot 16), take 2, judged smooth by Sanchit. This page turns `treatment.md`'s 28 shots into sittings: who is at the
controls, which world, and what is still unknown.

## How many

**31 shots in the cut, about 60 s:** the 28 of `treatment.md` plus three for the ship (S1 to S3 below). Each is
recorded 3 to 5 times longer than it is used, often in two or three takes, so roughly **60 to 80 takes** in all.

| Kind | Shots | Who runs it |
|---|---|---|
| **Scripted camera** (the tool flies it, nobody at the mouse) | 1, 5, 12, 14, 15, **16 (done)**, 18, 19, 20, 21, 26, 27, S1 | the camera session, in the dev client, single player |
| **Gameplay** (first person, a person plays, OBS records) | 2, 3, 6, 7, 9, 13, 17, 22, 23, 24 | Sanchit plays; `obs_record.py` or OBS's hotkey records |
| **Ship** (a pilot flies, the camera watches) | 10, 11, S2, S3 | a pilot plus the camera client (see "Ships") |
| **Machines** | 8 | a Create build in the world, then scripted macro moves |
| **Friends** | 25 | Sanchit and friends on a server |
| **Card** | 28 | `title_card.py end`, no filming |

## Sittings (by place, not by order in the cut)

Every scripted sitting runs in `gallery-world` (a copy of `run/server/runes-test`), as the proof did. Before each, a
**scout run** without recording: `locate`, `probe` and `viewg` stills, so the keys are written from measured
positions, never guessed. The scout plan is `tools/trailer/shots/00-scout.txt`.

| # | Sitting | Shots | Known | To find in the scout |
|---|---|---|---|---|
| 1 | **The Moon** | 14, 15, 16 (done), 26, 27 | Archive corridor mapped (16); ring at -160 0; gallery's gate view from -145 45 facing 170 | ground height round the ring; a ridge for 26 with Earth in frame; the mural for 27 |
| 2 | **Space** | 12, 20 | Earth's sphere at 0 0 (radius 384), the belt's gallery views near -9845 90 29470 facing 61 | the height and distance that frame Earth with the Moon beyond |
| 3 | **The Nether** | 18, 19 | the gate ruin near -224 -240 (gallery) | a lava sea under open sky for the crane up |
| 4 | **The End** | 21 | pillars round 0 0, arrival 224 0 | where the Dragon's circuit passes close; a fresh world each run (she stays dead) |
| 5 | **Earth** | 1, 5 | | a ruined portal (`locate structure minecraft:ruined_portal`); a flat place for the ring (`/ascension worlds gateway build`) |
| 6 | **Gameplay** | 2, 3, 6, 7, 9, 13, 17, 22, 23, 24 | | Sanchit plays each beat in survival, HUD on where the shot is about the HUD |
| 7 | **Ships** | 10, 11, S1 to S3 | | a pilot and a launch site (below) |
| 8 | **Friends** | 25 | friends played alpha.3 on the server | a boss, a time, who comes |

**Two tool additions the sittings need** (dev code, the camera session's area):

1. **Timed commands inside a path:** `at T cmd ...`, so the ring lights at 1.5 s while the camera cranes (shot 5), the
   storm starts mid-shot (15), a mob is summoned on cue.
2. **Follow a player:** `follow NAME` makes the keys offsets from that player's position, read every frame from the
   client's own interpolated copy (plain Minecraft, no Sable or Aeronautics code, so it stays in the dev package and
   Tier 1 keeps no third-party dependency). This is what films a moving ship: the camera follows the pilot.
3. For shots with a second person, the camera client must work **connected to a server** (not only single player): its
   `cmd` lines then go out as chat commands for an operator.

The Warden (shot 4) is open: a summoned Warden does not play its emerging animation. Try a summon with the emerging
state first; otherwise Sanchit triggers the shriekers in survival while the camera client watches.

## Ships: building one, flying it, taking it to space

What the trailer wants to say here is **"you build it yourself, and then you fly it off the planet."** Three kinds of shot:

**S1. The build, as a time-lapse (scripted camera).** Sanchit (or friends) build a ship for real at a launch site.
While they build, the camera client flies one slow orbit round the site on a loop, and the edit speeds it up 8 to 16
times (`assemble.py` `"speed"`). The camera's path is fixed in the world, so it needs nothing new. Plus a few
first-person close-ups from the builder's own OBS: placing the envelope, the burner, the propellers.

**10, S2. Lift-off (scripted camera, the ship moves through the frame).** The ship is parked, the camera's path is fixed
round the pad, and on the count (the plan's `rec start`, then a cue in chat) the pilot fills the envelope and climbs.
Nothing has to follow anything: the ship rises through a camera that moves on its own path.

**11, S3. Flying (the camera follows the pilot).** With `follow NAME`, the keys are offsets from the pilot, so the camera
tracks alongside, swings round the ship, or holds behind it through the clouds. The pilot also records a helm view in
first person.

**Who pilots?** The camera needs its own client in spectator. Three ways, best first:

1. **A friend pilots** on a server the dev client can join (a local `runDevServer` the friend can reach, or our host
   with the dev jars). Best footage; needs a time with a friend.
2. **Sanchit pilots in a second client on this laptop** (the CurseForge instance) on a local `runDevServer`, with the dev
   client as the camera. One machine, no friend needed; two clients share the RTX 4060, so the pilot's client runs at
   a low render distance, and the frame-time line of each path says whether the camera stayed smooth. To be tried.
3. **No second person:** the pilot's own first-person footage only, plus lift-offs filmed from a fixed camera by a
   recording started before the pilot climbs. Works today, but no tracking shots.

**Into space (BLOCKED today).** Another session is fixing ship transfers between dimensions, and nothing from it is in
`main` yet (checked 2026-12-13). Until that fix is seen working in a client, the cut stays as `treatment.md` has it:
the ship climbs into cloud, hard cut to silence in space (12). When it works, two shots join: the ship crossing the top
of the sky (a follow shot that cuts at the moment of transfer, so a loading screen never shows) and the ship arriving
over the Moon (a follow shot from the arrival). Those are filmed last, on a fresh world, once the fix is merged.

## Order

1. Scout runs (all worlds, one sitting, no recording), then keys for every scripted shot.
2. The tool additions (timed commands, follow, multiplayer).
3. Scripted sittings 1 to 5, in one or two client sessions.
4. Gameplay (Sanchit), the Create build (8), the ship build (S1).
5. Ships with a pilot (10, 11, S2, S3), friends (25).
6. When the ship fix is merged and seen: the crossing and the arrival.
7. Cut to the song as each sitting lands; Sanchit watches every draft.
