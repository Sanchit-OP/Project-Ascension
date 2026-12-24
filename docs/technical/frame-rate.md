# Frame rate: how it is measured

**The goal (Sanchit, 2026-12-23):** more frames a second than plain Minecraft gives the same player.

The results are in [`performance-log.md`](performance-log.md). This page is how to take a reading again, for example after drawing
something new or adding a mod.

## What is compared

- **Plain:** NeoForge 21.1.249 with no other mod than the measuring tool. NeoForge changes almost nothing a player's frame rate would show,
  so it stands in for plain Minecraft 1.21.1. It is not Mojang's own launcher and jar, and no number here is claimed for those.
- **The pack:** the same launch files, with the pack's jars in `mods` and `pack/config` in `config`, as somebody who downloads it gets them.

Both run with the same Java, the same memory limit, the same options (picture 1920 x 1080, render distance 12, simulation 12, Fancy, clouds
off as the pack ships them, no frame cap, no VSync, no shaders, sound off) and **the same save**: `bench`, made once by the plain game from
the seed 20261224, so the forest, the village and its people, the Nether and the End are the same blocks in both.

| Scene | Where | In plain too |
|---|---|---|
| forest, village | on the ground, noon; the forest is dark oak | yes |
| nether | the roofed ground plain Minecraft made, 20 70 20 | yes |
| end | the main island, dragon removed | yes |
| fight | the plains at noon, 30 husks and 10 pillagers round the player, two husks hit every quarter second | yes |
| workshop | 90 presses and about 200 shafts, cogwheels and flywheels turning, over the plains | no Create |
| moon | the Moon's ground | no Moon |
| nether_open | the pack's own open Nether, 4000 90 4000 | no |
| space | beside the belt, the most our own drawing does at once | no |
| ship | on the deck of the starter ship, its lift and engine on (`flight-checks.txt` in the game folder: `origin=600,220,-600`, `lab=true`) | no |

In every scene but the ship the camera turns once around at an even speed. A reading is the average, and the average over the slowest 1% of
frames, which is what a stutter feels like.

## Taking a reading

Files: `tools/framerate/` (the mod `framerate_check`, its launcher `play.py`, the scene writer `scenes.py`, the profile reader
`Profile.java`). None of it can reach a release: it lies outside `modules/`, where both pack builders look.

```
./gradlew jar :tools:framerate:prepareClientRun :tools:framerate:createClientLaunchScript
python tools/framerate/scenes.py shared --make --warm > run/framerate/plain/framerate.txt      # --make once, to make the save
python tools/framerate/play.py run/plain.log tools/framerate client run/framerate/plain -Xmx6G
```

Then copy `run/framerate/plain/saves/bench` to the other game folder's `saves`, put the jars in its `mods`, and run the same with that
folder. The results are the `[framerate] SCENE` lines of the log.

- **Nothing else may run.** Take the machine's lock, and look at `<log>.load.csv` beside the log afterwards: it has the graphics card's load
  and what every other program used, second by second. Throw a scene out when the others had more than about a tenth of the processor.
- **Warm it up** (`--warm`): the first visit to a place builds its chunks and Distant Horizons' far view, and that is work of its own.
- **Whose fault is it:** add `-XX:StartFlightRecording=settings=profile,filename=...` after the memory limit, then
  `java tools/framerate/Profile.java <file>` says whose code the drawing thread was in. The recording itself costs a few percent, so
  never compare a run that has it with one that has not.
- **Halves:** move jars out of `mods` and run again. Everything else stays the same by construction.
- **Freezes:** `[framerate] SILENCE of N s` is one frame that took more than two seconds, in a scene or between two. `--windows shown,hidden,vsync,small`
  plays one round for each way of showing the game's window, in one game, so that they can be compared.
- **A planet up close:** `scenes.py near --shots` looks at each from as near as a ship gets, with the camera still, so two builds can be compared dot by dot.
- **Our HUD's own cost** stands at the end of each `SCENE` line, from the meter it carries (`HudFrameCost`).
- `ask COMMAND` in a script writes the command's answer and the player's place to the log: the ship scene asks where the ship is before and after.

## Where this stands (2026-12-24, 03:40) and what comes next

The numbers are in `performance-log.md`, 2026-12-24. In short, average fps: forest 211 plain, 84 to 129 as shipped, 349 to 374 without Distant Horizons.

**Chosen for the night, open to change in the morning:** the shipped Distant Horizons settings stay as they are. Turning far generation off lifts the average above plain but does not stop the
freezes, and it should hide pre-generated land until a player has been near it, which nobody has looked at. A half fix that changes what players see is not worth shipping before Sanchit has chosen.

**Waits for Sanchit:** downloading Distant Horizons 3.0.3 for one measurement (recommended; take the mod out if it still freezes), or taking it out now. Also merging and pushing this branch.

**Next, none of it needs him,** in this order, measured without Distant Horizons unless it says otherwise:

1. What sets off the freezes, with Distant Horizons in: `glUploadMode` `SUB_DATA` and `BUFFER_STORAGE`, `enableInstancedRendering = false`, then `enableRendering = false`, which tells drawing from uploading.
2. The millisecond a frame the End loses to plain: a recording of that one scene (`--profile`, then `Profile.java`).
3. The other mods in halves, the two map mods (Xaero's) first: the recording had them at 5 to 11% of the drawing thread.
4. A planet up close, before and after the `LitSphere` change, and whether the starter ship was moving in its reading.
5. Shaders: ours against Complementary, once a Complementary pack is found on this PC or Sanchit adds one.
