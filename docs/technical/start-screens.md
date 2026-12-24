# Our start screens

Status: **First Light is built and seen in a running client, also with the whole pack, 2026-12-24** (Sanchit's pick). Not merged, not yet
played by Sanchit in their own game; they have seen its pictures. Branch `claude/start-screens-f9eaf6`. Brief: "Brief 6" in [`plans/next-wave.md`](../../plans/next-wave.md).

The goal: from double-clicking the game to standing in the world, everything a player sees is ours.

How sure each claim is:

- **Seen**: found in a log or a picture of a real launch, or in the files of the installed pack.
- **Read**: read in the source or bytecode of what we run (NeoForge 21.1.249, FML 4.0.44, ModLauncher 11.0.5,
  Minecraft 1.21.1). Nobody has run it.

Everything seen was seen on one laptop (Windows 11, NVIDIA RTX 4060) in a dev client, not in a CurseForge instance.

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
3. So we ship a class named `ascension`, and set that line to `ascension` in the pack's config (**seen**: "Loading ImmediateWindowProvider
   ascension").

What the class has to do (**read**, `ImmediateWindowProvider`): open the window, keep it drawing while mods load, hand the
window to Minecraft, supply the overlay for the second part of loading, report the OpenGL version, and show a message
if loading fails.

**It has to be a jar of its own.** A jar in `mods/` that declares this service is loaded in an early layer and is then
skipped as a normal mod (**read**, `TransformerDiscovererConstants`, `ModDirTransformerDiscoverer`). So: a small service jar for the first
window, and a normal client module for the title screen and the rest. They share only plain Java types (**seen**).

**Why not restyle NeoForge's own window?** It draws into a fixed 854x480 picture and stretches it without smoothing, and
the parts we would change are private (**read**, `DisplayWindow`, `NeoForgeLoadingOverlay`). It would always look blocky, and
reaching in would break on an update. Our own window draws at the real size of the screen (**seen**).

**One continuous picture.** The same drawing code runs in the first window, in the second part of loading and behind the
title screen, so nothing jumps between them (**seen**). FML gives no overall progress number during the first 30 seconds, only messages
(**read**), so the sun moves by how long each step took at the last launch on this computer, and then follows Minecraft's own number.

## 4. What happens if it fails

`prove_first_window.py` breaks our window in each place it can break. The game started every time (**seen**, 2026-12-23).

| Broken on purpose | What the player gets | What the log says (`AscensionFirstWindow`, unless named) |
|---|---|---|
| Nothing | First Light | `Our loading window is open (533 ms)`, `Minecraft takes the window after 13319 ms: 380 frames, 0.16 ms of our thread each` |
| An error at the start | NeoForge's window | `Our loading window failed while starting. NeoForge's takes over.` |
| An error in the first frame, or after a second of drawing | A dark window for up to some seconds, then NeoForge's | `...can no longer draw; it stays dark until the main thread can replace it`, then `...failed while drawing. NeoForge's takes over.` |
| An error as Minecraft takes the window | NeoForge's window from there | `...failed while handing the window to Minecraft. NeoForge's takes over.` |
| An error after that | Minecraft's own red loading screen, then our title | `...failed while drawing. Minecraft already holds the window, so Minecraft's own loading screen shows the rest.` |
| An error in the second part of loading | The same | `...failed while preparing the second part of loading. ...` |
| The process killed while our window opens, as a graphics driver would | That launch dies. The next one uses NeoForge's window; the one after tries ours again | `Not opening our loading window: the last launch ended while it was opening (1 in a row; delete local\ascension\first-window-opening.txt to try again). NeoForge's is used.` |
| Our screens switched off by the player | NeoForge's window, Minecraft's screens | `Not opening our loading window: switched off by the player in config\ascension_startscreens-client.toml. NeoForge's is used.` |
| **Our jar missing** | No window for the first ten seconds, then Minecraft's plain one. **Not NeoForge's**: the code that would call it is in the missing jar | FML: `Failed to find ImmediateWindowProvider ascension, disabling` |

An error in one of the later screens (title, world list, pause) brings Minecraft's own back for that session. Broken on purpose with our title
open (**seen**, 2026-12-24): Minecraft's title stood there at once, its world list opened from it, and the log said `One of our screens
failed. Minecraft's own are used until the game is restarted.`

### What it adds to the start

Nothing that can be measured. From starting java to a title screen that can be pressed, without other mods, four launches each, taking turns
(`measure_start.py`, 2026-12-23): ours 17.4, 22.5, 23.5 and 24.1 seconds; NeoForge's window with Minecraft's screens 24.1, 24.2, 24.4 and 24.5.
Drawing costs our own thread about 0.2 ms a frame.

With the whole pack, two launches each (2026-12-24): ours 60.4 and 53.9 seconds, NeoForge's 60.3 and 57.0. The first window stands after 6.6
seconds against 6.1.

### With the whole pack

Seen with the 69 mods of the pack beside ours, among them Sodium, Iris, Distant Horizons and Create (`prove_pack.sh`, 2026-12-24): our window
opens and hands over, the title and the pause menu pass at every size and scale, and Create's button stands under "From other mods" on both.
Two mods put something of their own over the title: Distant Horizons' "new version" page, which our pack's settings switch off, and a red note
from Euphoria Patches when its shader pack is missing, as it is in a dev client.

## 5. Not tested

- A real CurseForge instance, and another graphics card (AMD, Intel).
- That a pack update replaces the `fml.toml` line of an existing player. If it does not, they keep NeoForge's window, which is safe but not ours.
- macOS, where windows have stricter rules, and Linux.
- The newest letters in windows smaller than 1920 x 1080. In that size they were **seen** at GUI scales 1 to 4 (below).
- A multiplayer pause menu (server links, player reporting) and a Realms notice: we have only been in single-player.

**The letters (2026-12-24).** Every word is shown from a picture made at exactly its height, so the thinnest strokes stay whole; a height that has no
picture takes the nearest one if it is close enough (`Letters`, `tools/make-letters.py`). **Seen with the whole pack's mods**, from the start of the game: our window, the
title, the world list, into a world, the pause menu and back to the game, 4 checks of 10 buttons each on the title and 2 on the pause menu, no
failure, and nothing of ours in an error line. The bar while a world itself loads is still Minecraft's own.

## 6. The title screen and the others

Built as described, and **seen**.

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
lionfishapi, Xaero's minimap and world map, FTB Chunks (pause; leaves the pack after beta.2), Iris, Collective, Entity Culling and Distant Horizons (mixins),
Sodium (world loading, and an early service of its own) and Sparkweave (an early service).

Not shown: Minecraft's yellow splash line, and the small icon NeoForge puts on its Mods button when a mod has an update (the Mods
page still says so).

## 7. Mojang's rules

Read on 2026-12-22 in the [usage guidelines](https://www.minecraft.net/en-us/usage-guidelines) and the
[EULA](https://www.minecraft.net/en-us/eula). This is our reading, not legal advice.

- Nothing of ours may look official. "Minecraft" may describe the pack but may not be the main name, and no part of their
  logo may be in ours. Our lettering is drawn from scratch.
- A notice that this is not an official product, and not approved by or associated with Mojang or Microsoft, must be easy to find. It is on every title picture.
- We found no rule that the Minecraft logo must stay on the title screen.
- Their section on servers says not to hide or change Minecraft's own dialogs, warnings and error messages. We hold ourselves to it everywhere.

What we keep by choice: the copyright line and its credits link, the version line, every warning, and the Mojang Studios logo.

**The logo** (Sanchit's yes, 2026-12-24; `StudioLogo`). It comes up low on the night side of Earth shortly after Minecraft can draw, stands for
two seconds and goes, white and unchanged, as Minecraft draws it. It is small and away from our name, so that it does not read as "by Mojang".

- **We ship no copy.** Minecraft loads it from the player's own game files before its first loading frame, for its own overlay. We draw that one,
  so there is nothing more to read and nothing to wait for. If loading ends first, the title comes as always and can be pressed while the logo fades on
  it for 0.6 seconds (`Frame.credit`, tested; not seen, because with the pack loading outlasts the logo).
- **Without it.** If Minecraft could not read the file, or another mod has put a picture of its own in that place, or drawing fails, one line in the
  log says so and First Light goes on as before. Not tried in a game: that path is the one every frame takes before and after the logo's moment.
- A resource pack cannot change it: Minecraft reads the logo past them.
- **No picture of it goes into this repository.** `launch.py --every` films the window into `run/checks`, which Git ignores.

**Seen** on 2026-12-24 with the pack's mods, 1280 x 720 and 3 GB of memory: it stood from 33.8 to 38.3 seconds after starting java, the title
followed at about 41, and its layout check passed. Two of those seconds were one frozen frame, Minecraft's own work on the pack: such a frame counts as a tenth of a second, so that it cannot
swallow the logo. The first try tied the logo to the light's place and it never showed, because the light is nearly round by then. Other window
sizes: only calculated.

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
sh tools/start_screens/prove_pack.sh
```

`launch.py --behind` keeps the game under the other windows, for when somebody is at the machine.

The last one plays the title and the pause menu with the whole pack and times the start; `with_lock.py` holds the machine for a batch.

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

## 10. Merging the three branches

Rehearsed on 2026-12-24 against `main` at `b27e24ca`, in Git's object store only: nothing is merged. This order, though the reverse gave the
same files to the byte:

1. **`claude/start-screens-f9eaf6`** (this work, with both pack builders). **One conflict,** in `docs/decisions/README.md`: `main` added the row
   of ADR-0036 where this branch adds ADR-0037. Keep both rows, 0036 first, and take out Git's three marker lines.
2. **`claude/hd-screens`** (the rune, skill, stat and library pages). No conflict. `tools/make-letters.py` is changed by both and joins by itself.
3. **`claude/no-ftb-chunks`**, with the release it is for. No conflict. `tools/build-server-pack.py` and `tools/build-curseforge-pack.py` are
   changed by both and join by themselves; run from the joined files they name 22 jars of ours for players, 15 for the server, and no FTB Chunks.

If `main` moves on first, look again at the decision list and at `tools/build-server-pack.py`. Not rehearsed: the branches of the other sessions.
Afterwards: one full `gradlew build`, and the changelog lines for the start screens and the pages, which no branch has yet (`claude/no-ftb-chunks`
brings the heading for the next version).
