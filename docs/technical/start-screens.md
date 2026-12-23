# Our start screens

Status: **three looks drawn, 2026-12-23; waiting for Sanchit to pick one. No mod code exists.** Branch
`claude/start-screens-f9eaf6`. Brief: "Brief 6" in [`plans/next-wave.md`](../../plans/next-wave.md).

The goal: from double-clicking the game to standing in the world, everything a player sees is ours.

How sure each claim is:

- **Seen**: found in a log of a real launch, or in the files of the installed pack.
- **Read**: read in the source or bytecode of what we run (NeoForge 21.1.249, FML 4.0.44, ModLauncher 11.0.5,
  Minecraft 1.21.1). Nobody has run it.
- **Plan**: our own idea. Nobody has built it.

Nothing about *our* window or *our* title screen is **seen** yet. No game was started for this document.

## 1. The three looks

One sheet with everything: [`design/start-screens/three-looks.png`](../../design/start-screens/three-looks.png).

| | Loading | Title | World list | Pause |
|---|---|---|---|---|
| **1 The Gate** | The ring's runes light one by one | The gate opens, with Earth above it | Your worlds seen through gate frames | A pillar of the gate's stone |
| **2 First Light** | The sun comes round Earth | The same morning, a moment later | The planet you left off on, large | The road of worlds, "you are here" |
| **3 The Chart** | An instrument draws its own orbits | The finished instrument, the menu written on it | Worlds pinned under their planet | The menu round the rim of a dial |

The pictures are in `design/start-screens/gate`, `light` and `chart`, four each: `loading`, `title`, `worlds`, `pause`.

What the pictures leave out or invent:

- Realms, language, accessibility and the credits link are not drawn. They must stay reachable (section 6).
- The three icons under "From other mods" are placeholders for whatever buttons other mods add.
- The save names, dates and the line of small print are examples.
- The loading pictures show the half-way point. How each one moves is described above, not shown.

**Drawing them again:** `python tools/start_screens/render.py` (about 35 seconds; needs numpy, Pillow and scipy). Add
`gate`, `light/title` or `sheet` to draw one part, and set `DRAFT=3` for a quick rough of the gate. Everything is
seeded: a second run gave the same 13 files byte for byte. The gate is built from our real `gateway_moon_site` and
`gateway` structure files and block textures; the photographs in `design/start-screens/frames` are our own game.

## 2. What a launch looks like today

The times are **seen**, in the log of a real launch of Ascension Dev on 2026-12-15. What was on screen is **read**.

| Time | What happens | What is on screen |
|---|---|---|
| 0 s | The launcher starts | nothing |
| 1 to 2 s | `Loading ImmediateWindowProvider fmlearlywindow`, OpenGL 4.6 | NeoForge's window |
| 22 s | Minecraft itself starts and takes the window over | the same window |
| 31 s | `Reloading ResourceManager`: textures, models, sounds | the same picture, now with Mojang's logo |
| 39 s | The last pictures are packed | the title screen, soon after (the log does not mark it) |

**About 30 of those 40 seconds are the first window alone.** If we styled only the part that normal mods can reach,
players would see our look for the last 10 seconds or so. The first window is the job.

## 3. How our window replaces NeoForge's

1. `config/fml.toml` has a line `earlyWindowProvider = "fmlearlywindow"` (**seen** in the installed pack).
2. FML looks for an `ImmediateWindowProvider` service whose `name()` equals that line, and uses it (**read**,
   `ImmediateWindowHandler.load`). This is a supported door: no mixin, no patch.
   Two published mods for 1.21.1 use it, Simple Custom Early Loading and Slate Early Window (their web pages; we have run neither).
3. So we ship a class named, say, `ascension`, and set that line to `ascension` in the pack's config (**plan**).

What the class has to do (**read**, `ImmediateWindowProvider`): open the window, keep it drawing while mods load, hand the
window to Minecraft, supply the overlay for the second part of loading, report the OpenGL version, and show a message
if loading fails.

**It has to be a jar of its own.** A jar in `mods/` that declares this service is loaded in an early layer and is then
skipped as a normal mod (**read**, `TransformerDiscovererConstants`, `ModDirTransformerDiscoverer`). So: a small service jar for the first
window, and a normal client module for the title screen and the rest. They can only share plain Java types (**plan**).

**Why not restyle NeoForge's own window?** It draws into a fixed 854x480 picture and stretches it without smoothing, and
the parts we would change are private (**read**, `DisplayWindow`, `NeoForgeLoadingOverlay`). It would always look blocky, and
reaching in would break on an update. Our own window can draw at the real size of the screen (**plan**).

**One continuous picture.** The same drawing code runs in the first window, in the second part of loading and behind the
title screen, so nothing jumps between them (**plan**). FML gives no overall progress number during the first 30 seconds, only messages
(**read**), so that part would move by how long the last launch took on this computer, and then follow the real number
(**plan**).

## 4. What happens if it fails

| What goes wrong | What the player gets | How sure |
|---|---|---|
| Our jar is missing, or the name in the config is wrong | FML logs "Failed to find ImmediateWindowProvider", then Minecraft opens a plain window with its own loading screen | **read** |
| Early windows are switched off in the config | The same plain start | **read** |
| **Our code throws an error while starting** | **The game does not start.** Neither FML nor ModLauncher catches it | **read** |

The third row is the danger, so catching it is our job. The ladder we would build (**plan**):

1. Everything ours sits inside a catch for every kind of error.
2. If our window cannot open, hand every call to NeoForge's own window instead.
3. If drawing fails later, stop drawing, keep the window, and use Minecraft's own loading screen.
4. A crash inside a graphics driver cannot be caught. So we leave a small marker file before opening the window and remove it when
   the title screen appears. If a launch finds the marker still there, it uses NeoForge's window.

## 5. Not tested

Each of these needs the game, and comes after the pick:

- That our provider is found and used from a jar in `mods/`, in a dev run and in a real CurseForge instance.
- That the window passes to Minecraft cleanly beside Sodium, Iris and Distant Horizons, on NVIDIA, AMD and Intel.
- That drawing between Minecraft's own frames leaves its OpenGL state as we found it.
- That a small `fml.toml` shipped in the pack is filled in with the missing lines (**read**), and that a pack update replaces an
  existing player's line. If it does not, they keep NeoForge's window, which is safe but not ours.
- Each step of the ladder, by breaking it on purpose: no jar, wrong name, an error at the start, an error half way,
  a killed launch.
- macOS, where windows have stricter rules. We have no Mac to try it on.

## 6. The title screen and the others

All of this is **read** for how the game works and **plan** for what we do.

- **Swapping it in.** NeoForge announces every screen before it opens (`ScreenEvent.Opening`). We swap the title screen for ours,
  written as a subclass of Minecraft's `TitleScreen`, so mods that ask "is this the title screen?" still get a yes. No mixin.
- **Other mods' buttons.** After every mod has added its buttons we collect the ones we do not know into the "From other mods" row,
  so nothing is lost.
- **What must stay reachable:** Realms, language, accessibility, the credits link, NeoForge's Mods button and its update notice,
  and every warning or question Minecraft shows.
- **The world list.** Minecraft's list does not say which planet a save was left on. That is in each save's `level.dat`, read in
  the background. A save we cannot read is shown without a planet.
- **Pause, death, disconnect, world loading** follow the same route. Settings screens keep their layout.
- **Switching it off.** One client setting gives Minecraft's own screens back, as the HUD has.

Mods in the pack that touch these screens (**seen**, by scanning the installed jars): Create (title and pause buttons), Jade,
lionfishapi, Xaero's minimap and world map, FTB Chunks (pause), Iris, Collective, Entity Culling and Distant Horizons (mixins),
Sodium (world loading, and an early service of its own) and Sparkweave (an early service).

Checks for the build: 1280x720 and 1920x1080, GUI scales 2 to 4, with and without the whole pack.

## 7. Mojang's rules

Read on 2026-12-22 in the [usage guidelines](https://www.minecraft.net/en-us/usage-guidelines) and the
[EULA](https://www.minecraft.net/en-us/eula). This is our reading, not legal advice.

- Nothing of ours may look official. "Minecraft" may describe the pack but may not be the main name, and no part of their
  logo may be in ours. Our lettering is drawn from scratch.
- A notice that this is not an official product, and not approved by or associated with Mojang or Microsoft, must be easy to find. It is on every title picture.
- We found no rule that the Minecraft logo must stay on the title screen.
- Their section on servers says not to hide or change Minecraft's own dialogs, warnings and error messages. We hold ourselves to it everywhere.

What we keep by choice: the copyright line and its credits link, the version line, and every warning. **Recommended:** also show the
Mojang Studios logo briefly while loading, taken from the player's own game files and never shipped in our jar.

## 8. How it is built

[ADR-0037](../decisions/0037-our-own-start-screens-with-a-way-back.md) has the decisions. Where things are:

| Part | Where |
|---|---|
| The guard, our window, the crash note, the pace | `modules/firstwindow` (`FirstWindowProvider`, `SkyWindow`, `Launches`, `Pace`) |
| The sky both parts draw: one shader and baked pictures | `modules/firstwindow/.../firstwindow/sky`, copied into the mod by its build |
| The second part of loading, title, world list, pause | `modules/startscreens` (`FirstLightOverlay`, `FirstLightTitle`, `WorldsScreen`, `PausedScreen`) |
| The worlds on the road, their order and pictures | `assets/ascension_startscreens/worlds.json` |
| The baked pictures | `python tools/start_screens/bake.py`, from the same kit as the design pictures |
| The pack's setting | `pack/config/fml.toml` |

- **Sizes.** Pictures follow the window. Words and rows follow the player's GUI scale too, but never get smaller than they
  are on the design sheet beside the picture (`Sheet`).
- **The camera.** The title looks at Earth. The world list looks up at the stars, and every other screen before a world is open
  (Options, servers, "loading world") looks a little up under a dark veil, so the whole menu is one place.
- **Other mods' buttons** are laid out by `Menu.flow` after every mod has had its turn, at the size their mod gave them.
- **A save with a warning** (locked, from a newer version, damaged) keeps Minecraft's own icon, sign and tooltip.

## 9. Checking it again

Nobody has to sit at the keyboard. Prepare once, then run; both tools take the machine's heavy-job lock.

```
gradlew :modules:startscreens:prepareClientRun :modules:startscreens:createLaunchScripts :modules:firstwindow:installFirstWindow :modules:startscreens:classes -PnoDevMods
python tools/start_screens/prove_first_window.py
python tools/start_screens/prove_screens.py
```

`prove_first_window.py` breaks the first window in every place it can break. `prove_screens.py` walks through every screen at five window
sizes and GUI scales 1 to 4, checks that every widget is whole and none covers another, and presses the buttons. It works by a file
`start-screen-checks.txt` in the game folder, one step a line, which arms one run:

| Step | What it does |
|---|---|
| `title`, `until <screen>`, `inworld`, `wait <ticks>` | wait for something |
| `size <w> <h>`, `gui <scale>` | change the window or the GUI scale (0 is automatic) |
| `click <words>`, `key <names>`, `world <folder>` | press a button, press keys, open a save |
| `inside`, `list`, `focus`, `screen` | check the layout; log the widgets, the focused one, the screen |
| `shot <name>` | a picture in `screenshots/start-<name>.png` |
| `quit` | close the game |

`python tools/start_screens/preview.py <folder> name:1920:1080:0.5:0` draws single frames of the sky without the game, in a second.
