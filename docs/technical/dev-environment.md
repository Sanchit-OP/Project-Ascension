# Development Environment

## Toolchain (pinned from maven, 2026-09-05)

| | Version | Pinned in |
|---|---|---|
| Minecraft | 1.21.1 | `gradle.properties` |
| NeoForge | 21.1.249 (final 21.1 release) | `gradle.properties` |
| Parchment | 2024.11.17 | `gradle.properties` |
| Java | Temurin 21.0.12.1 LTS | `gradle.properties` (`org.gradle.java.home`) |
| Gradle | 8.14.4 | `gradle/wrapper/gradle-wrapper.properties` |
| ModDevGradle | 2.0.146 | `gradle/libs.versions.toml` |

**Why Gradle 8.x and not 9.x:** ModDevGradle documents compatibility with Gradle 8.8 and
states nothing about Gradle 9. 8.14.4 is the final 8.x release. Revisit when MDG declares
Gradle 9 support.

**Why NeoForge 21.1.249:** it is the last release of the 21.1 line — development moved to 26.x
— so our target platform is frozen rather than drifting under us.

### Dependency version ranges: floor, not pin

`neoforge_version` is what we **compile against** (21.1.249).
`neoforge_version_range` is the **compatibility floor** we declare to the loader, and it is
deliberately looser: `[21.1,)`.

Pinning the declared range to the compile version would make our mods refuse to load on any
slightly older 21.1.x build — for example the NeoForge 21.1.227 instance already on this
machine. For a project whose first priority is that other people can actually use these
modules (ADR-0003), that is the wrong default.

**Rule:** the declared floor is the lowest version a module genuinely needs. Raise it only
when a module starts using an API that requires it, and say so in the commit. Never raise it
automatically just because we bumped what we compile against.

### Version single-sourcing

Two files, one rule each. Never duplicate a version across both.

- **`gradle.properties`** — runtime platform versions (Minecraft, NeoForge, Parchment) and mod
  metadata. These live here because they are also interpolated into `neoforge.mods.toml` at
  build time.
- **`gradle/libs.versions.toml`** — Gradle plugin and Java library versions.

## Machine setup (done 2026-09-05)

- **Temurin JDK 21.0.12.1 LTS** — `C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot`
- `JAVA_HOME` set at user scope; `%JAVA_HOME%\bin` is first on the user PATH.
- CurseForge at `C:\Users\sanch\curseforge` — used for production-instance testing.
- Gradle is not installed system-wide and does not need to be; the wrapper provides it.
- **Python 3 on PATH as `python`.** Since 2026-10-12 every module's `check`, and so every `build`,
  runs `tools/resource-ledger.py --check` (standard library only). The art generators in `tools/`
  also need Pillow.

### The Java trap, and what was actually wrong

The user PATH contained `C:\Program Files\Eclipse Adoptium\jdk-17.0.16.8-hotspot\bin`, but that
directory **no longer existed**. PATH fell through to Oracle's `javapath` shim, so `java`
resolved to a **Java 8 JRE** and `javac` was absent entirely.

Fixed by removing the dead entry, setting `JAVA_HOME`, and putting JDK 21 first on PATH.
The previous PATH was backed up to `C:\Users\sanch\user-path-backup-20260905.txt`.

Belt and braces: the build also pins `org.gradle.java.home` in `gradle.properties`, so it uses
the right JDK regardless of PATH or of which shell it is launched from. If you ever see an
"unsupported class file version" error, check that pin first.

### Wrapper distribution check

`validateDistributionUrl=false` in the wrapper properties. The wrapper's URL liveness check
fails behind redirect-restricted networks; `distributionSha256Sum` is retained and is the
stronger integrity guarantee — it was verified against Gradle's published checksum before the
wrapper was generated.

## Commands

Build everything:

```bash
./gradlew build
```

Launch a dev client:

```bash
./gradlew :modules:core:runClient
```

Launch a dedicated server with every module loaded — required before merging anything touching
world state, per ADR-0008:

```bash
./gradlew runDevServer
```

List modules and their tier:

```bash
./gradlew moduleReport
```

Run directories are created under `run/` at the repo root and are gitignored.

## Build structure

Shared configuration lives in `buildSrc` convention plugins, so a module build script is two
lines and conventions cannot drift between modules.

- `ascension.java-conventions` — Java 21 toolchain, UTF-8, lint flags, reproducible jars
- `ascension.mod-conventions` — NeoForge, Parchment, run configs, `mods.toml` interpolation,
  jar manifest
- `ascension.dev-runtime-conventions` — seeds fresh `run/*` directories with dev-friendly
  Minecraft options

#### Dev game options

Minecraft writes `options.txt` only *after* first launch, so every brand-new run directory
shows the accessibility onboarding prompt before the main menu, pauses when it loses focus,
and replays the movement tutorial. We create run directories constantly, so `seedDevGameOptions`
pre-writes four keys:

| Key | Value | Why |
|---|---|---|
| `onboardAccessibility` | `false` | Skips the narrator prompt before the main menu |
| `pauseOnLostFocus` | `false` | Game keeps running while alt-tabbed — pausing mid-test
invalidates timing observations |
| `tutorialStep` | `none` | No movement tutorial toasts |
| `narrator` | `0` | Narrator explicitly off |

It is idempotent and never clobbers existing settings: it creates `options.txt` when missing,
and otherwise appends only keys that are absent. It runs automatically before `runClient`,
`runServer` and `runData`.

This covers *development* only. Shipping the same defaults to players on their first launch
is a separate pack-level task, tracked in `todo.md`.

**Mod ids are derived from the project path, never hand-written:**

| Project path | Mod id |
|---|---|
| `:modules:core` | `ascension_core` |
| `:modules:atmosphere` | `ascension_atmosphere` |
| `:modules:compat:sable` | `ascension_compat_sable` |

This makes the ADR-0003 tier structure visible in the mod id and removes a class of
copy-paste mistakes.

### Configuration cache

Currently **off** (`org.gradle.configuration-cache=false`). ModDevGradle's compatibility with
it is unverified. Enable it, confirm `runClient` still works, and record the result before
leaving it on.

## The test loop we actually use

1. `./gradlew build`
2. Copy the jars into the CurseForge test instance:
   `C:\Users\sanch\curseforge\minecraft\Instances\Ascension Dev\mods\`
3. **`./gradlew runDevServer`** (dev server on `localhost`, port 25565)
4. Join from the **Ascension Dev** CurseForge instance via Multiplayer

### The scripted integration run (combat: stats, runes and growth together)

`client/dev/IntegrationChecks` plays the merged systems against each other in a real client, on the
real server inside it, and prints `PASS` / `FAIL` lines tagged `[integration]`. No one has to click.
It takes about three minutes a part, and opens a game window.

1. Copy a **fresh** test world: `run/server/runes-test` to `run/client/saves/runes-test` (replace the old
   copy; a run leaves its changes in the world, and the next part one then fails on the leftovers).
2. Create an empty file `run/client/integration-checks.txt` (**part one**), then `./gradlew runDevClient`.
   It opens the world by itself, earns milestones, wears netherite, dies and respawns, respecs, takes
   a hit, writes `run/client/integration-state.txt`, and quits (which saves the world).
3. Create `run/client/integration-checks-2.txt` (**part two**) and run it again: the same world is
   loaded from disk and compared with the state file.
4. Read the result with `grep "\[integration\]" <log>`; the last line is `RESULT: N checks, M failures`.

Enchantments are checked in the same run, by their own class (`EnchantmentChecks`): enchanted gear shows its
stat under "Enchantments", the data enchantments are offered by the table, trades and loot, and Respiration
grows the lungs. **Wait for the previous client to close before starting the next run**: two clients at once
starve each other and make timing checks fail for no reason (seen 2026-10-18, 13 false failures).

The trigger file is deleted when it is read, so it arms one run. The screen-link check presses the
character sheet's own default key, not a fixed one, because the pack moves it (`pack/config/defaultoptions`).
A dev client also hides FTB Library's "Hello from FTB Library!" (`client/dev/DevChatFilter`): the mod
sends it only in a development environment, so players of the finished pack never see it. Add a check there whenever two of
the three systems meet somewhere new; a unit test cannot see these (ADR-0008). The checks on 2026-10-18
found two real faults: discovery advancements that gave every player nine free points, and a respawn
that healed before gear's Health was back.

### The scripted team run (a dedicated server with stand-in players)

`ascension-compat-ftbteams`' `TeamChecks` plays the team rules (`docs/progression/teams.md`) on a
dedicated server with three stand-in players, real `ServerPlayer`s with no client behind them (the
connection is `FakeConnection`, which tells NeoForge it can carry any payload). It uses FTB Teams' own
commands, the real advancements and the real damage event, prints `PASS` / `FAIL` lines tagged
`[team-checks]`, and stops the server. No game window opens.

1. In `run/server/server.properties` set `level-name` to a throwaway name (and put it back afterwards),
   and copy a world there, for example `run/server/runes-test` to `run/server/team-test` (delete its
   `playerdata` and `advancements` folders for a clean start). The dev server defaults to creative; the
   stand-ins switch themselves to survival.
2. Create an empty `run/server/team-checks.txt` (**part one**), then `./gradlew runDevServer`. About two
   minutes. It leaves one stand-in missing a milestone his party holds.
3. When the server has stopped, create `run/server/team-checks-2.txt` (**part two**) and run it again:
   the party and the saved team state are read back from disk.
4. `grep "team-checks\]" run/server/logs/latest.log`; the last line is `RESULT: N checks, M failures`.

What it cannot see is anything a client draws or sends: FTB's My Team screen and button, the chat line as
a player reads it, and the HUD's team list when it exists. Those wait for a real client.

### The quest book (`tools/generate-quests.py`, `ascension-compat-ftbquests`)

The book is data, written as readable Python under `pack/quests/` (one module per page, listed in
`book.py`; the rules for writing one are in `docs/progression/quests.md`). Nothing is edited in the game.

1. **Write or change a page**, then `python tools/generate-quests.py`. It checks the whole book (items,
   advancements and dimensions that are ours must exist, no guarded story word from
   `pack/quests/guarded-words.txt`, no dependency loop, no two quests on one spot, pictures and shapes
   present) and writes `pack/config/ftbquests/quests/` (what FTB Quests loads) and
   `modules/compat/ftbquests/.../quests/chart_layout.json` (where everything is on the Planets picture).
   `./gradlew build` runs it with `--check` and fails if the files are stale; its own tests run beside it
   (`python -m unittest discover -s tools/quests/tests -t tools`).
2. **Pictures** (needs Pillow and numpy): `python tools/generate-quest-art.py` redraws the theme, quest
   shapes, chart, planet spheres, rings, halos and icons. Seeded, so a rerun changes nothing. The planets
   are drawn from the planet files' colours; a new planet is its JSON, a rerun of both tools, and a page.
3. **Copy into a game:** `python tools/sync-pack-config.py` puts the quest files into `run/client/config`,
   `run/server/config` and the CurseForge instance, and **removes quest files the pack no longer has**.
   The repo is the truth: anything changed with FTB's in-game editor is overwritten.
4. **Ids come from slugs**, so a page can be edited freely, but **never rename a slug that has shipped**:
   a player's progress follows the id.

Two checks that need a game, both dormant until their trigger file exists in the game directory:

- **`quest-checks.txt`** (a dedicated server, about a minute, no window): the real FTB Quests loads the
  generated files, every id in them must be an object it knows, and every item must be a real item. Prints
  `[quest-checks]` lines. Seen 2026-10-18: 2 chapters, 14 quests, 53 ids, 21 items, 0 failures.
- **`spectacle-shots.txt`** (a client, about five minutes): Heartwood of Pallas in every stage, shot for real at a husk on a platform in the sky, with shaders off and then on, saved as
  `screenshots/spectacle-<off|on>-<stage>.png`. **`spectacle-shots-brief.txt`** takes only the three bows' states and two Hunts, shaders off. The script keeps the mouse free and closes any menu that opens, so leave
  the window alone while it runs. Both need the `runes-test` save.
- **`damage-checks.txt`** (a dedicated server, about a minute, no window): a pig with a known Armor and Magic
  Resist is hurt with the game's own damage sources (a zombie's fist, the Warden's sonic boom, a Creeper's blast,
  lava, Ignis' fireball...) and the damage that lands says whether each was met by Armor or Magic Resist
  (`damage-kinds.md`); a stand-in player checks that only magic hits send the hurt-tint packet, that Endless Hunger cannot swing faster than its ceiling however much Attack Damage it has, and that the six bosses reach their balanced health (ADR-0027). Prints `[damage-checks]` lines. Seen 2026-10-19: 75 checks, 0 failures. **2026-10-22: 307 checks, 0 failures** (adds, for every one of the 26 combat items, whether it can be enchanted and with what; the enchantments in real swings, Collector's Pants and Sweeping Edge; and the eleven legendary weapons' numbers, with both dual-wield pairs, Ragefang's and Endless Hunger's, proved on the stand-in player; the skill tree's raised numbers, which the stand-in earns two boss milestones for, takes six nodes with and reads back; and the reworked runes on a page each: Ambush, Predator, Momentum, Overheal, Arc, a strike inside invulnerability frames, and Vein Breaker on a placed vein). **2026-10-23: 405 checks, 0 failures** (adds the item audit's fixes: the bows' Attack Damage and slow blow, Cataclysm's armour against the netherite it is made from, the 15 boss weapons' damage and speed, the three magic ability entities, and each ability key firing only its own place's item). **2026-12-15: 417 checks, 0 failures** (adds Cloudstep: an Elytra forbids the extra jump, the ground has nothing to double, landing from a jump opens the bonus and puts +20% move speed on, a fixed-size hit from the player is 10% more while it runs and plain after, and taking the rune off ends both; the fade and the ten-second rest are unit-tested in `CloudstepStateTest`, because the checks run inside one server tick). **2026-12-22: 444 checks, 0 failures** (adds what Heartwood of Pallas tells the clients, and Hunt going through a line of mobs with arrows that really fly). **2026-12-24: 737 checks, 0 failures** (adds the shared damage over time with
  every boss, 27 weapons and 36 runes; Magic Power, the World slot, Not Yet, Slow Burn, Heavy Sky, Starfall's ring and Arc's bolt; the growth points given back once). **2026-12-25: 799 checks, 0 failures** (adds how hard mobs
  hit: each boss's share on a fist, a skull and a breath and on no attribute as well, the worlds' shares, the two dials, a tamed wolf left out, the Wither's share of the player's health, the most one hit may take,
  and that what Not Yet owes is not raised twice).
- **`setup-checks.json`** (a dedicated server, two to five minutes at a sprint, no window): whole setups fight real bosses. `python tools/setups.py --server run/server/setup-checks.json` writes the
  file from the same twelve setups that `docs/progression/setups.md` calculates with; the server puts a fresh stand-in in the items, runes and skill points of each and plays three kinds of
  fight: `kill` (the boss stands still), `awake` (it fights back with its own moves) and `row` (clean blows in a row until the stand-in is dead). `--only row,awake` leaves kinds out. Prints
  `[setup-checks]` lines, ending with `RESULT`. It compares and proves nothing by itself: read it beside `python tools/setups.py --blows`. Seen 2026-12-25: 128 fights, results in
  `setups.md`, last section.
- **Films of our effects** (`worn-shots.txt` in `run/client`, one word a line; a client with the `runes-test` save): `lingerfilm` films damage over time on one zombie, with a fast weapon, on ten zombies and on
  the Netherite Monstrosity, `lingerboss` the last alone, `runefilm` Starfall and Arc from the player's eyes and from behind, and four players' Starfall at once. Frames land in `screenshots/film-*`, and the log
  says what each cost. They leave the player with Resistance V: `effect clear @s` before anything that has to hurt.
  For **pictures instead of films** add `stills`: 1920 x 1080, two frames a tick, late afternoon light for `dusk`, the stand-in in plain netherite, a closer camera for the finishers, and the watcher a spectator,
  who throws no shadow into the picture. `film-on` turns our shader pack on, `hidden` keeps the game's window out of the way, `stay` leaves the game running at the end for a second script:
  a `page-checks.txt` whose first line is `after` starts when the last film is in.
- **`two-players.txt`** (a dedicated server and two clients, eight minutes for all of it): what a second player sees of every ultimate and finisher. The file in the server's folder holds the parts, one word each
  (`films breaks shared teams slope night boss`; empty means all), the one in each client's folder the server's address. The server must be offline-mode and bound to this machine only (`server-ip=127.0.0.1`,
  then `127.0.0.1` as the address, not `localhost`), on a flat world, and the two clients start as `--username Caster` and `--username Watcher`, each in a folder of its own. The server tells both what to do
  over the chat, the caster uses the real key, and both answer with what they saw and heard. Prints `[two-players]` lines on the server, ending with `RESULT`; both write `screenshots/film-*`. A part that was
  asked for and looked at nothing fails. Seen 2026-12-25: every part without a failure, but not all in one run: films, shared and teams before the repair of the change of world, the others after it.
- **`page-checks.txt`** (a client, about a minute): opens the rune, skill, library and stat pages step by step, photographs them (`screenshots/page-*`) and times them; the steps are listed in `PageChecks`.
- **`loot-checks.txt`** (a dedicated server, about a minute, no window): fills chest tables the way the game and Lootr do
  (`LootTable.fill` with a stand-in player and a position), 400 chests a table, on Earth, the Moon, the Nether and the End, and
  prints what came out per 100 chests (`docs/progression/loot.md`): no junk on a planet, the bonus there, none of it on Earth or
  in a zombie's drops, and a real chest block opened on the Moon. Prints `[loot-checks]` lines. Seen 2026-10-22: 15 checks.
- **`item-audit.txt`** (a dedicated server, about a minute, no window): asks every registered item for the attribute modifiers the game really
  gives it (so our data, the armour conversions and other mods' own numbers are all in it) and writes `item-audit.csv` (weapons, bows, tools, armour
  and off-hand pieces, with the stats a player ends up with and a flag where one looks wrong), `item-audit-recipes.csv` (recipes that make an item out of a
  stronger one) and `item-audit-others.csv` (every other mod item) into the server folder. It measures and does not fail. Run 2026-10-23; what it found is
  in `docs/progression/item-audit.md`.
- **`end-checks.txt`** (a dedicated server, no window, leaves the server running): a stand-in player plays Planet 4 (ADR-0028): the Dragon's
  health, her death lighting the End's gate, the exit portal holding the player and opening the destination screen, gate travel to Earth and back,
  and falling out of the bottom into space. Prints `[end-checks]` lines. Seen 2026-10-20: 18 checks, 0 failures. Use a new `level-name` for
  each run (the Dragon stays dead in a world she has died in). The stand-in is ticked by hand; its connection is not in the server's list.
- **`explorer-map-checks.txt`** (a dedicated server, about a minute, stops itself): the cartographer's map to the nearest Ancient City (`ExplorerMaps`): the structure tag, the three trade
  levels and no other profession's, a real offer made from a villager's feet (a filled map named for the city with a marker on one, 14 emeralds and a compass, six uses), the same villager
  never offered it twice, and ten new cartographers each leaving with it at most once. Prints `[explorer-map-checks]` lines. Seen 2026-10-25: 13 checks, 0 failures (the first search
  took 5 s). Use a world nobody has explored if you want the first number to be honest.
- **`create-checks.txt`** (a dedicated server, about a minute, no window): proves Create's backtanks and diving gear are gone
  from the loaded game: no recipe makes or uses one, the recipe viewers are told to hide all six, the advancements for earning
  them are gone and nothing in Create's advancement tree is left without a parent. The creative menu is built by a client and
  is not covered. It also proves the oil road's Earth side (the tin recipe; no blaze burner recipe of ours; a mined burner drops the filled burner; Create's quartz routes) and Petrochem's fluids, recipes and Thruster fuels. Prints `[create-checks]` lines. Seen 2026-10-25: 66 checks, 0 failures.
- **`quest-screen-checks.txt`** (a client, about four minutes): opens `runes-test` (copy a fresh one into
  `run/client/saves`, as for the integration run), opens the real quest book at both pages in four states
  (new player, tank done, flying in space over the Moon, standing on the Moon), photographs each to
  `screenshots/quest-book/`, and reads the marker's pixels back. Prints `[quest-screen]` lines. First run
  2026-10-18: about two minutes, 14 checks, 4 failures, all from the check's own space stop landing on the Moon;
  what it found is in `docs/progression/quests.md` section 12, and the pictures are in `design/quest-book/`.

- **The pictures for the pack's page** (`pack/launch/GALLERY.md`; 1.0's are of 2026-12-25): three clients, one after the other, all with their window hidden. The first films the fights with the
  words above and photographs the pages. The second is the shader lab (`docs/technical/shaders.md`, section 6) with the lab ship, for the worlds, space and the title screen. The third is the lab again, but as
  `:modules:hud:runClient`: `runDevClient` does not load the HUD, so its bars and the names of the worlds in space only show there. New in the lab: `hand on` draws the held item and nothing else of
  the HUD, and `menu 700` as the only line of `shader-lab.txt` leaves the title screen up for 700 ticks, long enough for a `start-screen-checks.txt` to photograph it. **Before a picture with the HUD:** toasts only
  run out while the HUD is shown, so wait 500 ticks after `show`; and give the dev client the pack's keys (`pack/config/defaultoptions/keybindings.txt`), or the ring of the ultimate says `?` instead of `G`.
- **`gallery-shots.txt`** (a client, five to ten minutes, a game window opens): `client/dev/GalleryShots` plays the script in `run/client/gallery-plan.txt` in a copy of the test world named `gallery-world` (copy `run/server/runes-test` to `run/client/saves/gallery-world`). One command a line: `size`, `fov`, `dist`, `hide`/`show`, `cmd` (a server command run with full permission), `tp`, `ground`, `wait`, `shot`, `locate`, `bbox` (a structure's boxes, to aim at it), `view` and `viewg` (move, wait for the chunks, photograph), `quit`. Pictures are saved as `screenshots/gallery-<name>.png` at the window's size (1920 x 1080). Start the script with `cmd gamerule doWeatherCycle false` and `cmd gamerule doDaylightCycle false` and set the time per scene, or the Moon's dust storm and the sun's drift spoil the pictures. The CurseForge page's pictures were made this way on 2026-10-22 (`pack/launch/GALLERY.md`).
- **`camera-path.txt`** (a client, as long as the plan, a game window opens): `client/dev/CameraPath` flies the camera along key frames for the trailer, smoothly and the same every take, and starts and stops OBS around it. It plays `run/client/camera-plan.txt` in `gallery-world` (as above; `world NAME` picks another save). Every `gallery-shots` command works, plus: `key T DIM X Y Z YAW PITCH [FOV]` (a key frame T seconds in; **X Y Z is the camera's eye, not the feet a `tp` line names**; a run of keys is one path, flown on a Catmull-Rom curve where it stands in the plan), `ready [TICKS]` (teleport to the next path's first key, take its FOV, and wait, default 200 ticks, for the chunks), `ease` (the next path starts and ends at rest; without it two keys are a steady straight move), `probe X Y Z` (logs the free distance from an eye point along each axis, to map a room before writing keys), `heights X1 Z1 X2 Z2 STEP` (logs a grid of surface heights from the loaded chunks, `-` where none is loaded, to lay a path over open ground), `at T cmd TEXT` and `at T emerge X Y Z` (between a path's keys: a command, or a Warden spawned as a shrieker spawns one so it plays its rise, T seconds into the path), `follow NAME [look]` (the next path's keys are offsets from a player's or custom-named entity's drawn position; `look` adds the keys' yaw and pitch to the angles facing it), `watch NAME` (the keys stay where they are and the camera turns to keep NAME centred; the done line says how close it came), `emerge X Y Z` (a rising Warden, single player), `server HOST[:PORT]` (join a server instead of opening a world; `cmd` lines are then sent as the player's own commands, so the player needs operator rights), `fps N` and `vsync on|off` (for the run), `rec start` (OBS starts recording; the plan waits until OBS says it has) and `rec stop [NAME]` (stops it and, with NAME, copies the file to `run/client/camera-takes/NAME.mkv`). A repeated key holds still; yaw takes the short way, so a turn past 180 degrees needs a key on the way. Before each path the curve is checked against the blocks around it (`[camera] clearance: closest at ... s, ... blocks from <block> at x y z`, a WARNING under 1.5 blocks), and every frame with the eye inside a solid block is logged; the done line says `N frames in 10.00 s (… fps), longest frame X ms, no frame inside a block`. The camera is placed every rendered frame from `RenderFrameEvent.Pre` (position, rotation and their previous-frame copies on the local spectator, no mixin, no server teleports), against real time. **Film with `vsync off` and `fps 260`**: OBS samples at 60 fps, and at about 340 game fps its frames were three times more evenly spaced than at 120 with vsync on a 144 Hz screen (2026-12-13, same path: step spread 0.09 against 0.29). OBS is reached over its WebSocket (port 4455, the password in `%APPDATA%\obs-studio\trailer-ws.txt`, the same as `tools/trailer/obs_record.py`); when OBS cannot be reached the plan says so and flies on. **Seen in a client 2026-12-13** with `tools/trailer/camera-proof-plan.txt` (a 10 s dolly down the Lunar Archive's corridor, recorded by OBS: 3,425 frames, closest approach 1.83 blocks, no frame inside a block); full usage in `plans/trailer/tooling.md` section 3d. The trailer's shot plans are `tools/trailer/shots/NN-name.txt` (eye keys measured by the three `00-scout*.txt` runs); a batch is `00-header.txt`, shot files, then `00-footer.txt`, copied into `run/client/camera-plan.txt`.

### Use `runDevServer`, not a module's own `runServer`

Each module also has its own `runClient` / `runServer`, and **each loads only itself and what it
depends on**. `:modules:atmosphere:runServer` has no idea `ascension-worlds` exists, so a
dimension that module declares is simply absent — and the symptom is

```
Unknown dimension ascension_worlds:moon
```

which points at the datapack rather than at the build, and costs an hour.

`./gradlew runDevServer` and `runDevClient` always launch the whole stack, and do not change as
modules are added. The per-module runs are still the right tool for one job: confirming a module
works alone (ADR-0003 rule 6), which is what `-PnoDevMods` is for.

### A dimension's generator settings are frozen into the world the first time it's created

Edit `dimension/moon.json` after `run/server/ascension-dev` already has a Moon &mdash; nothing
happens. Minecraft snapshots each dimension's `ChunkGenerator` config into `level.dat` the moment
that dimension is first touched in a save, and never re-reads the datapack for it again on later
starts. This bit us for real: flipping the flat generator's `"features"` flag from `false` to
`true` so Lunar Helium Ore could place did nothing for the existing test world, in any chunk, no
matter how far from spawn &mdash; the frozen `false` from the Moon's original M2.2 creation kept
governing every chunk generated afterward.

**Biome content is not subject to this.** A biome's own `features` list, and anything a
`neoforge:add_features`/`remove_features` biome modifier patches onto one, is read fresh from the
registry at each chunk's generation — which is why Titanium Ore worked on Earth immediately and
Helium Ore did not on the Moon, in the same session, from the same kind of edit.

**The fix is a new world, every time a dimension's generator settings change** — deleting only
that dimension's own subfolder is not enough, since the stale setting lives in `level.dat`, not
in the per-dimension terrain files. Stop the server first (`Get-Process`/`Stop-Process` on the
`DevLaunch` java process, or the process holding Distant Horizons' `.sqlite` files, if `rm -rf`
refuses with "resource busy") before deleting `run/server/ascension-dev`.

The instance is MC 1.21.1 / neoforge-21.1.249, matching what we compile against. `Devil0701` is
opped at level 4 in `run/server/ops.json`, using the offline-mode UUID because the dev server
runs `online-mode=false`.

**Restart the server after every rebuild** — the jar is read at startup.

### Third-party mods: the dev runs mirror the instance

This is a **development environment**, not a modpack.
[ADR-0002](../decisions/0002-custom-mods-not-curated-modpack.md) still stands and
[`mod-list.md`](mod-list.md) is still a landscape survey, not a dependency list. The performance
set and the reasoning behind it is [`optimisation-stack.md`](optimisation-stack.md).

Install mods through the CurseForge app for the instance, so it resolves the correct
1.21.1 / NeoForge build and any dependencies. **Then do nothing else** — the Gradle dev runs
read that folder and load whatever is in it:

```bash
./gradlew devMods
```

`dev_mods_dir` in `gradle.properties` points at the instance's mods folder. `prepareClientRun`
and `prepareServerRun` copy from there into `run/client/mods` and `run/server/mods`, so what a
run will load is a directory you can list:

```bash
ls run/server/mods
```

Our own jars are always skipped: the dev run already has that code from source, and loading the
built jar alongside it is a duplicate mod id and an immediate crash. The target folder is
**cleared** each time — a mod removed from the instance has to disappear here too, or the server
ends up requiring a channel the client no longer has.

> **Not the runtime classpath.** The first version of this added the jars to
> `clientAdditionalRuntimeClasspath` / `serverAdditionalRuntimeClasspath`. Everything about that
> looked right from the build's side: coordinates resolved, jars appeared in the generated
> classpath file, server booted clean. **None of them loaded.** FML does not discover mods by
> scanning the runtime classpath in a dev run, and a mod that never loads breaks nothing at
> startup — so the failure was completely silent until a client tried to connect and was refused
> over a missing channel. `<gameDir>/mods` is the folder FML genuinely scans.

#### Why mirroring rather than a list of versions

The dev server must carry the same mods as the client, and **both directions bite.** Curios
registers a network channel, so a client that has it refuses a server that does not:

```
Curios break channel of mod curios api failed to connect:
the channel is missing on the server side but required on the client
```

— and a server that has it refuses a client that does not. That second case is not
hypothetical: it is what happens if a mod is removed from the instance while a build file still
names it.

Two mods pinned by version in `gradle.properties` was already a list that could drift. Fourteen
would be a list that *would* drift, silently, in whichever direction someone last clicked in
CurseForge — and the symptom is a connection refused, which does not look like a stale build
file at all. Mirroring makes the two impossible to disagree.

JEI needs its server half too, incidentally. Recipe *viewing* works from a client alone because
recipe data is synced anyway, but recipe **transfer** — the `+` button that fills a crafting
grid — sends a packet nothing was there to receive.

#### Client-only mods are kept off the server automatically

`@Mod(dist = Dist.CLIENT)` is *not* enough. Sodium registers an early-bootstrap window service,
which FML loads through `ServiceLoader` **before** mod loading — so the dist annotation never
gets consulted and the dedicated server dies before printing a single mod name:

```
Exception in thread "main" java.lang.NoClassDefFoundError: org/lwjgl/Version
    at ...sodium.client.compatibility.checks.PreLaunchChecks.isUsingKnownCompatibleLwjglVersion
```

So the build works it out from each jar. NeoForge has no mod-level `side` field in
`neoforge.mods.toml` — the toml carries a `side` on each *dependency* — and a mod whose every
declared dependency is `CLIENT` is asserting it needs nothing from a server. Across this
instance that reads exactly right: it picks out Sodium, ImmediatelyFast and BadOptimizations,
and correctly leaves ModernFix alone, which has one client-side soft dependency but genuinely
runs on both.

It is a heuristic, so `./gradlew devMods` reports the split rather than applying it silently:

```
  client   sodium-neoforge-0.8.13+mc1.21.1.jar  (declares client-only dependencies)
  both     lithium-neoforge-0.15.4+mc1.21.1.jar
```

For anything the heuristic misses — a mod that declares `BOTH` and then crashes the server
anyway — name it by filename fragment:

```
dev_mods_server_exclude=some-mod,another
```

This asymmetry is correct and matches how a real server pack is built: the client gets the
renderer, the server does not.

#### Checking the standalone case

```bash
./gradlew :modules:atmosphere:runServer -PnoDevMods
```

(A module's own run, deliberately — this is the one case where loading less is the point.)

Loads no third-party mods at all, which is how to confirm a Tier 1 module works alone
(ADR-0003 rule 6). A client with those mods installed will refuse to connect, which is the
point: that configuration is for verifying the module loads, not for playing.

**None of this weakens rule 6.** What enforces "atmosphere works with only `core` present" is
the *compile* classpath, and none of these are on it — Tier 1 cannot reference a class it cannot
see, and a jar present at dev runtime cannot create a compile dependency.

#### A start that dies with "Found unused register callbacks" (Create)

Start the game again. It is a race between Create and Create Aeronautics, not a fault of ours, and **it cannot stop a player's game**: Registrate, the library inside Create that throws it, does so only when
FML says it is a development start (`isDevEnvironment()` in `AbstractRegistrate.onRegister`). In a real installation it empties the list and goes on. It hit 2 of the 587 starts with Create whose logs were kept
until 2026-12-25 (2026-10-18 and 2026-12-25).

- **What happens.** FML builds mods on several threads and only waits for another mod when `neoforge.mods.toml` says `AFTER`. Aeronautics, Offroad and Simulated 1.3.2 say `NONE` towards Create, so they are
  built beside it. Aeronautics' `AeroBlocks` reads `AllBlocks.SHAFT` as it loads, which makes *its* thread fill Create's registration while Create's own thread does the same. The list there is a plain
  `HashMultimap`, not made for two threads.
- **How it shows.** Registrate names every callback left over before it throws, and both logs name none: the list was empty and only its count was wrong. The two threads are read from the code, not caught in the act.
- **Our jars are not in it.** The two that touch Create are ordered already (`ascension_compat_create` comes after Create; `ascension_compat_sable` touches it only in play).
- **If it ever matters:** FML can be told to build Aeronautics after Create, with `[dependencyOverrides]` in `config/fml.toml` (`aeronautics = ["+create"]`). Not tried, not shipped.

### Profiling a run

```bash
./gradlew runDevServer -Pjfr
```

Adds a Java Flight Recorder recording to the run, written to `run/server/ascension-server.jfr`
when the server exits **cleanly**. Needs no mod: JFR is in the JDK the build already pins. Full
instructions, including how to read the file, are in
[`performance-log.md`](performance-log.md#profiling-with-jfr).

### Debug commands

```
/ascension atmosphere query      breathability, drain, lung reserve, valve state
/ascension atmosphere why        every provider that claimed this position, and which won
/ascension atmosphere volumes    emitter count, pressurised blocks, whether your head is inside one
/ascension atmosphere debug vacuum | clear
/ascension atmosphere debug oxygen <units>
/ascension atmosphere debug tank <units>    charge of the tank in your main hand
```

`why` and `volumes` exist because two separate bugs were invisible without them: a provider
losing to a higher band looks exactly like a provider that does not work.

```
/ascension worlds weather                       this planet's storm clock
/ascension worlds weather force                 (op) flip it next tick
/ascension worlds gateway goto <planet>         (op) teleport in front of that planet's gateway:
                                                the attuned one, else the pre-generated one
                                                (generates its chunk if nobody has been there)
/ascension worlds gateway build [active]        (op) a complete frame 2 blocks in front of you,
                                                dormant, or attuned and lit
/ascension worlds gateway travel <planet>       what the destination screen does; non-ops need
                                                to have just used a lit portal
/ascension worlds gateway light <id>            (op) mark a gate lit in the network, no frame
                                                needed; any id (ascension_worlds:test_3...) steps
                                                the mark through stages that have no world yet
/ascension worlds gateway unlight <id>          (op) put it out again; the mark steps back down
/ascension worlds archive tablet <entry>        (op) a tablet carrying that archive entry
/ascension worlds archive plinth <entry>        (op) point the plinth you're looking at at an entry
/ascension worlds debug chunks                  (permission 3) vanilla's debug report per dimension; see "What is holding chunks in memory"
/ascension sable carry <dimension> <x y z>      (op, compat-sable) carry the ship you stand on, crew
                                                and all, with its centre at that point
/ascension sable carry ship <ship> <dim> <xyz>  (op) the same for a ship named by a Sable selector
                                                (@l latest made, @n nearest, @e all); works on RCON
/ascension sable cross ship <ship> <dim> <xyz>  (op) a real crossing: readies the chunks there, waits,
                                                then carries (ADR-0035); `carry` is the raw move
/ascension sable ledger                         (op) ships whose crossing left a saved copy
/ascension sable restore <ship id>              (op) put a kept ship back where it left
```

The lore text itself lives in `tools/archive-lore.py`; run it after editing to regenerate the
entry files and the lore lang file.

Items that are otherwise behind a boss or a Warden:

```
/give @s ascension_worlds:warden_tendril
/give @s ascension_worlds:gateway_key[ascension_worlds:gateway_key_for_planet="ascension_worlds:moon"]
```

The gateway key needs that component: a key without it opens nothing (`GatewayRules.keyOpens`).

### The ship lab (the starter ship on a server that stays up)

Put `lab=true` in `flight-checks.txt` (with `schematic=` and `origin=` as above) and `FlightChecks` stops after assembling: the ship stands fuelled on its pad at the origin,
the server keeps running, and nothing is flown. Use a throwaway `level-name`, `enable-rcon=true`, a random `rcon.password`, and `server-ip=127.0.0.1` (so the game port and RCON are
local only), run `./gradlew runDevServer` in the background, and run `chunky pause` over RCON as soon as `RCON running` appears (see above). The log says `LAB READY` when the ship is built.
These op commands exist only in lab mode (permission 4, so RCON can run them):

```
ascension lab status                  where the ship is, climb, speed, tilt, mass, fuel, both levers, engine and gyroscope rpm, who is online
ascension lab lever <0|1> <0-15>      the stand-in pilot's right-clicks until the lift (0) or main-engine (1) lever reads that
ascension lab fuel <mB>               every thruster tank emptied and filled to that
ascension lab puffs <server|client>   who makes the flames and smoke: Create Propulsion's server, or each client (ours, ADR-0039)
ascension lab jet <0|1>               the lever of a nose jet, port or starboard, turned over: the ship turns
ascension lab sit                     whoever asks sits down in the pilot's seat (creative or survival, not spectator)
ascension lab pace <sable|held>       the clock ships are drawn by: Sable's own, or the one that waits for late packets (ours, ADR-0041);
                                      only where client and server are one program
```

With RCON that is enough to fly it from a script (`lab lever`, then `lab status` each second, and `sable ...` for the rest); a person who joins (offline mode, `localhost`) can sit in the
seats and fly it too, and `tp <name> 10 209 9` puts them on the deck. Stop it with `rcon_client.py stop`, then put `server.properties` back and delete the world.

**In a client** (`flight-checks.txt` in `run/client/` beside `shader-lab.txt`) the lab ship can be filmed: the shader lab's `chase NAME TICKS ship DX DY DZ 3` goes
along with it in every frame (`shaders.md` section 6), `chase NAME TICKS - 0 0 0 3` films from the seat instead, `look YAW PITCH` turns the head there, and `ShipProbe` writes down where the ship is on the server each tick and where it is drawn, and the eye, each
frame (`shader-lab/ship-server.tsv`, `ship-client.tsv`). A ship that seems to tremble is judged by those numbers first: the film's own camera was the fault once.

### The crossing check with a crew (stand-in player)

`CrossingChecks` (in `ascension-compat-sable`) is dormant unless a file named `crossing-checks.txt` sits in the server's game directory
(`run/server/`; it deletes the file when it starts). On a **throwaway world** (set `level-name` in `run/server/server.properties`; it leaves a
ledger file and player files) it builds a 40 by 40 platform, assembles it into a ship, puts three stand-in players on its deck at three places and a
fourth on a platform beside it, sends the ship into space over the Moon, lets `ShipVoyages` take it down to the Moon by itself, and prints
`PASS` / `FAIL` lines tagged `[crossing-checks]`: the ship is across before its crew moves, all the crew come in the same moment, at least half a second
later, each on the spot of the deck where they stood, at both crossings, the one beside the ship is left where they were, and nothing is left behind.
A fifth stand-in, the pilot, sits in a Create seat first (by the same right-click a player makes) and must be counted as crew, come out in each world
within 3 blocks of the seat, and be sitting in a seat again there (19 checks, 0 failures on 2026-12-15; without Create the pilot is skipped). Then it stops the server. `./gradlew runDevServer` runs it (the stand-in has no client: it is a
real `ServerPlayer` on a connection with nobody on the end, so what a real client does with the arrival is not covered).

### The seat check with a real client

`SeatChecks` (server) and `SeatEyes` (client), both in `ascension-compat-sable`, are dormant unless a file named `seat-checks.txt` sits in the game directory of each. The server's says `clients=1` (people to wait for) and `standins=2`; the
client's may be empty, or say `stall=5000` (stand still that many milliseconds in every new world, as a slow machine does) and `server=127.0.0.1:25565`. Use a **throwaway world**. The client joins by itself from the title screen. The server builds
a small ship with seats, a lever before each, and one more seat on a turning bearing, sits everyone down, takes the ship from Earth to space, to the Moon, back to space and to Earth, then logs everyone out and in again. After each it asks both sides:
does the server have each rider in their own seat, does the client see itself and the others sitting, is it at the seat, can it pull the lever. Lines are tagged `[seat-checks]` in both logs; it says who unseated a rider and closes both games at the end.

### The flight check (the starter ship, with a stand-in pilot)

`FlightChecks` (in `ascension-compat-sable`) is dormant unless a file named `flight-checks.txt` sits in the server's game directory (`run/server/`; it deletes the file when it starts). On a **throwaway world**
it places the starter ship from the same `.nbt` file the book hands out, fills every thruster with a fluid, puts coal in the Portable Engine, pulls the Physics Assembler's lever, right-clicks the two analog levers
as the stand-in pilot, and flies the ship, keeping the pilot on its deck so chunks follow, printing one `[flight-checks]` line a second (height, climb, speed, tilt, gyroscope rpm, fuel left) and a verdict.
The file's lines are `key=value`:

```
schematic=E:/code/Project-Ascension/pack/schematics/starter-spaceship.nbt   (required)
origin=0,200,0        the ship's lowest corner (a stone pad is laid under it)
fuel=petrochem:kerosene   fill=1000      the fluid and the mB each tank takes
throttle=9  main=15    the levers' levels, 0 to 15 (lift, main engines)
seconds=40             how long it flies after the levers are set
trip=true              instead: the whole trip to the Moon and back, about 9 minutes (FlightTrip), with a table of legs at the end
careless=true          with trip: the lift stays on all the way to the Moon, and the flight ends there
thrifty=true           with trip: whole buckets into empty tanks only, no hover, no waiting
floor=0                with trip: another floor for the ship's gravity sensors than the schematic's (0 to 3)
```

Run it with `./gradlew runDevServer` after setting `level-name` to a throwaway name in `run/server/server.properties` (and putting it back). What it checks: 17 thrusters took their fuel, the assembler's lever made one
ship of every block placed (a leftover histogram says which were left), the tanks and thrusters came with it, it left the ground and stayed within 30 degrees of level. It reports, but does not judge, how fast it climbed, its
mass, how long the tanks last and whether Sable carried it to space. The stand-in has no client: it covers the ship's physics, the schematic, the assembler and the crossing, not what a person sees or feels, a seat, or a
Schematicannon. On 2026-12-15 its first runs found the starter ship's three faults (`starter-spaceship.md`).

### Checking ship travel without a client

How the airship road (ADR-0015) was checked on 2026-10-11, over RCON on a throwaway world:

```
forceload add 0 0
execute in ascension_worlds:space run forceload add -16 596 16 628     # where Earth's ships come out
execute in ascension_worlds:moon run forceload add 0 0                 # where the Moon receives them
fill 0 200 0 4 200 4 minecraft:oak_planks
setblock 2 201 2 minecraft:chest{Items:[{Slot:0b,id:"minecraft:diamond",count:5}]}
sable assemble area 0 200 0 4 201 4
sable teleport @l 2 330 2                                              # past the line: goes to space
execute in ascension_worlds:space run sable info @e
execute in ascension_worlds:space run data get block 20481034 129 20481034 Items   # the chest, in the ship's slot
```

- **Load the destination first, or use `cross`.** A ship carried (`ascension sable carry`, the raw
  move) into an unloaded part of space is parked by Sable, invisible to `sable info` and to
  `ShipVoyages`, until its chunks tick; that is the old failure (ADR-0035) and it is how to show it.
  `ascension sable cross ship @l ascension_worlds:space -2000 0 0` is the crossing a ship makes on
  its own: it readies the chunks it needs there, waits, then carries (`waits to cross` and `crossed
  into` in the log), so a big or fast ship stays loaded. With nobody near it a ship still parks again
  when the 30 second tickets end. Give a ship speed with `sable physics impulse @l linear X Y Z
  global` (impulse = mass x speed; wait a second after `sable assemble`, a body added in the same
  tick takes none) and read it with `sable info @l`.
- The chest's address is in the ship's storage slot, not the world; the first ship made on a fresh
  world has slot 0, so the address above holds.
- `sable teleport @e 4000 0 0` in space puts a ship inside the Moon's body, which sends it down.

### Checking generated structures without a client

How the Moon gateway's generation was verified before anyone flew there. Needs nothing beyond
the tools in `tools/worldgen-diagnostics/`, and never touches the real dev world:

1. Make sure no dev server is running (`session.lock` allows one per world).
2. In `run/server/server.properties`: `level-name=<throwaway>`, `enable-rcon=true`, a
   `rcon.password`.
3. `./gradlew runDevServer` in the background; wait for `RCON running` in its log. Since
   2026-10-10 nothing pre-generates on its own (the server pack ships Chunky's
   `continueOnRestart: false`, and `ascension-compat-chunky`'s background pre-generation is off),
   so a throwaway world is left alone. **If either is ever switched back on, run `chunky pause`
   the moment `RCON running` appears, and keep pausing until `chunky progress` says nothing runs.**
   - Chunky's tasks live in `run/server/config/chunky/tasks/`, which is shared by every world, not
     saved per world. A resumed task spends the dev world's progress (`chunks=` in each task file)
     on the throwaway world, and the dev world later skips that strip. Note the `chunks=` values
     before and put them back after; too low only re-checks existing chunks, too high leaves a gap.
   - Edits to `run/server/config/chunky/config.json` do not stick: `syncServerPackConfig` copies
     `serverpack/config` over `run/server/config` on every launch. Change the server pack's copy.
   - Late is not good enough. On 2026-10-10 a pause a minute late let both saved tasks run at once
     on a fresh world, and with no player online the heap filled and the watchdog killed the
     server (the Chunky bug in `plans/m3-vertical-slice.md`).
4. Force-generate the area: `RCON_PASSWORD=... python tools/worldgen-diagnostics/rcon_client.py
   execute in ascension_worlds:moon run forceload add <x1> <z1> <x2> <z2>`, wait a few seconds,
   then `save-all flush`.
5. `python tools/worldgen-diagnostics/structure_starts.py
   run/server/<throwaway>/dimensions/ascension_worlds/moon/region gateway` shows the start, its
   origin and facing. `/locate` cannot find `fixed_position` structures; this can.
6. Find a block wherever a structure put it: `python tools/worldgen-diagnostics/find_blocks.py
   run/server/<throwaway>/dimensions/ascension_worlds/moon/region ascension_worlds:mark_glyph`
   lists each one with its properties (after `save-all flush`). That is how the pylon's glyphs
   were checked lighting with the gates.
7. Spot-check blocks while the area is still force-loaded: `rcon_client.py execute in
   ascension_worlds:moon if block <x> <y> <z> <block>[state]` answers `Test passed` / `failed`.
   (Once `forceload remove` runs the chunks unload and every check reads "not loaded".)
8. `rcon_client.py stop`, put `level-name`, `enable-rcon` and `rcon.password` back, restore
   Chunky's `chunks=` values (step 3), delete the throwaway world.

Terrain shape (holes, heights) has its own scanner, `scan_region.py`; see
[`moon-terrain-tuning.md`](moon-terrain-tuning.md).

### What is holding chunks in memory

`/ascension worlds debug chunks` (permission 3, works over RCON) writes vanilla's own debug
report for every dimension to `run/server/debug/ascension-<time>/<namespace>/<dimension>/`: a
client gets the same from F3 + L, but a dedicated server has no command for it. `chunks.csv` lists
every loaded chunk with its level, status and the ticket holding it (`no_ticket` at level 45 means
marked for unload but not unloaded yet), plus its block and fluid tick counts. Pair it with a heap
histogram for the totals: `jcmd <pid> GC.class_histogram`, counting `LevelChunk`, `ProtoChunk`,
`ChunkHolder` and `ScheduledTick`.

### Leaving a mod out of the dev server

`-Pdev_mods_server_exclude=<name>,<name>` drops every jar whose file name contains one of those
from `run/server/mods`, without touching the CurseForge instance. **It replaces `gradle.properties`'
list rather than adding to it**, and that list keeps `immersivedamageindicators` off the server,
which crashes it. So always include it: `./gradlew runDevServer
-Pdev_mods_server_exclude=immersivedamageindicators,modernfix`. This is how the Chunky bug was
narrowed down.

## Testing expectations

Per [ADR-0008](../decisions/0008-build-and-test-cadence.md), compiling is not evidence.
Every increment is observed in a running client; anything touching world state or sync is also
verified on a dedicated server and across a world unload/reload.

Per [ADR-0007](../decisions/0007-performance-contract.md) rule 12, every milestone ends with a
measurement recorded in `docs/technical/performance-log.md`.
